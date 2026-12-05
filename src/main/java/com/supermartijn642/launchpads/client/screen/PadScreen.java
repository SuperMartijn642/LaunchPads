package com.supermartijn642.launchpads.client.screen;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.platform.cursor.CursorType;
import com.mojang.math.Axis;
import com.supermartijn642.core.gui.CursorTypes;
import com.supermartijn642.core.gui.GuiGraphicsHelper;
import com.supermartijn642.core.gui.widget.BlockEntityBaseWidget;
import com.supermartijn642.core.gui.widget.WidgetRenderContext;
import com.supermartijn642.core.util.playerprofile.PlayerProfileCache;
import com.supermartijn642.launchpads.LaunchPads;
import com.supermartijn642.launchpads.LaunchPadsConfig;
import com.supermartijn642.launchpads.LaunchPadsSounds;
import com.supermartijn642.launchpads.LaunchPadsTags;
import com.supermartijn642.launchpads.block.LaunchPadBlockEntity;
import com.supermartijn642.launchpads.client.AimMode;
import com.supermartijn642.launchpads.client.PlayerSearchResults;
import com.supermartijn642.launchpads.packets.PacketPadSetting;
import com.supermartijn642.launchpads.packets.PacketTargetSetting;
import com.supermartijn642.launchpads.pad.EntityKind;
import com.supermartijn642.launchpads.pad.ItemFilter;
import com.supermartijn642.launchpads.pad.KindFilters;
import com.supermartijn642.launchpads.pad.KnownPlayers;
import com.supermartijn642.launchpads.pad.MobFilter;
import com.supermartijn642.launchpads.pad.NeonColor;
import com.supermartijn642.launchpads.pad.PadData;
import com.supermartijn642.launchpads.pad.PadType;
import com.supermartijn642.launchpads.pad.PlayerFilter;
import com.supermartijn642.launchpads.pad.PowerMode;
import com.supermartijn642.launchpads.pad.TargetMode;
import com.supermartijn642.launchpads.pad.TargetSlot;
import com.supermartijn642.launchpads.pad.TrajectoryMode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Unit;
import net.minecraft.util.Util;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * The screens of both pads: the main page with the preview and settings, and one page per filter.
 * Settings change at once on the client and are sent to the server; a pending value shows until the server agrees or a second
 * has passed.
 */
public class PadScreen extends BlockEntityBaseWidget<LaunchPadBlockEntity> {

    private static final long PENDING_TIME = 1000;
    private static final float SPIN = 1.5f, HOVER_SPIN = 4.5f;
    private static final int TOOLTIP_WIDTH = 200;
    private static final int MOB_COLUMNS = 4, MOB_ROWS = 2, PLAYER_ROWS = 1;
    private static final int[] TILE_COLUMNS = {6, 59, 112, 165};
    private static final int TILE_WIDTH = 51;

    private enum Page {
        MAIN(null), ITEMS(EntityKind.ITEMS), ANIMALS(EntityKind.ANIMALS), MONSTERS(EntityKind.MONSTERS), PLAYERS(EntityKind.PLAYERS);

        private final @Nullable EntityKind kind;

        Page(@Nullable EntityKind kind){
            this.kind = kind;
        }

        static Page of(EntityKind kind){
            return switch(kind){
                case PLAYERS -> PLAYERS;
                case ANIMALS -> ANIMALS;
                case MONSTERS -> MONSTERS;
                case ITEMS -> ITEMS;
                case OTHER -> MAIN;
            };
        }
    }

    /**
     * A clickable or hoverable area, collected while rendering.
     */
    private record Region(int x, int y, int width, int height, @Nullable Runnable left, @Nullable Runnable right, @Nullable Supplier<List<Component>> tooltip) {

        boolean contains(double mouseX, double mouseY){
            return NeonGui.inside(mouseX, mouseY, this.x, this.y, this.width, this.height);
        }

        boolean clickable(){
            return this.left != null || this.right != null;
        }
    }

    /**
     * A value the player changed which the server hasn't confirmed yet.
     */
    private static final class Pending<V> {

        private @Nullable V value;
        private long time;

        void set(V value){
            this.value = value;
            this.time = Util.getMillis();
        }

        V get(V actual){
            if(this.value != null && (this.value.equals(actual) || Util.getMillis() - this.time > PENDING_TIME))
                this.value = null;
            return this.value == null ? actual : this.value;
        }
    }

    private record MobEntry(Identifier id, Component name, Mob mob) {
    }

    private record PlayerTile(UUID uuid, String name, boolean selected, boolean online) {
    }

    private final PadPreview preview = new PadPreview();
    private final List<Region> regions = new ArrayList<>();
    private Page page = Page.MAIN;
    private int shownTarget;
    private int mouseX = -1, mouseY = -1;

    // Pending settings
    private final Pending<PowerMode> power = new Pending<>();
    private final Pending<TrajectoryMode> trajectory = new Pending<>();
    private final Pending<TargetMode> targetMode = new Pending<>();
    private final Pending<Boolean> groupLaunch = new Pending<>();
    private final Pending<Integer> launchDelay = new Pending<>();
    private final Pending<Integer> activeTarget = new Pending<>();
    private final List<Pending<Integer>> arcHeights = new ArrayList<>();
    private final List<Pending<KindFilters>> filters = new ArrayList<>();
    private final List<Pending<String>> names = new ArrayList<>();

    // Arc height slider
    private int sliderX, sliderY, sliderWidth, sliderHeight;
    private boolean sliderEnabled, sliderDragging;

    // Text fields
    private @Nullable NeonTextField renameField;
    private @Nullable NeonTextField searchField;
    private String search = "";

    // Filter pages
    private final Map<EntityKind,List<MobEntry>> catalogs = new EnumMap<>(EntityKind.class);
    private final Map<EntityKind,ItemStack> kindIcons = new EnumMap<>(EntityKind.class);
    private List<KnownPlayers.Entry> playerResults = List.of();
    private int scrollRow, maxScrollRow;

    // Spinning models
    private float spin, previousSpin;
    private final Map<Object,Float> extraSpin = new HashMap<>(), previousExtraSpin = new HashMap<>();
    private @Nullable Object hoveredTile;
    private Model.@Nullable Simple wideModel, slimModel;

    public PadScreen(Level level, BlockPos pos){
        super(0, 0, 300, 192, level, pos);
        for(int i = 0; i < 4; i++){
            this.arcHeights.add(new Pending<>());
            this.filters.add(new Pending<>());
            this.names.add(new Pending<>());
        }
    }

    // Widget

    @Override
    protected Component getNarrationMessage(LaunchPadBlockEntity pad){
        return Component.translatable(pad.getPadType().translationKey());
    }

    @Override
    protected int width(LaunchPadBlockEntity pad){
        return switch(this.page){
            case MAIN -> 300;
            case ITEMS -> 190;
            case ANIMALS, MONSTERS, PLAYERS -> 222;
        };
    }

    @Override
    protected int height(LaunchPadBlockEntity pad){
        return switch(this.page){
            case MAIN -> pad.getPadType().isAdvanced() ? 203 : 192;
            case ITEMS -> 172;
            case ANIMALS, MONSTERS -> 176;
            case PLAYERS -> 140;
        };
    }

    @Override
    protected void initialize(LaunchPadBlockEntity pad){
        this.shownTarget = pad.getPadType().isAdvanced() ? Math.clamp(pad.getData().activeTarget(), 0, pad.getPadType().targets() - 1) : 0;
        super.initialize(pad);
    }

    @Override
    protected void update(LaunchPadBlockEntity pad){
        this.preview.update();
        this.previousSpin = this.spin;
        this.spin += SPIN;
        this.previousExtraSpin.clear();
        this.previousExtraSpin.putAll(this.extraSpin);
        if(this.hoveredTile != null)
            this.extraSpin.merge(this.hoveredTile, HOVER_SPIN - SPIN, Float::sum);
        super.update(pad);
    }

    @Override
    public void discard(){
        super.discard();
        LaunchPads.CHANNEL.sendToServer(new PacketPadSetting(this.blockEntityPos, PacketPadSetting.Setting.SCREEN_CLOSED, 0));
        PlayerSearchResults.clear();
    }

    @Override
    public @Nullable CursorType curser(int mouseX, int mouseY){
        CursorType type = super.curser(mouseX, mouseY);
        if(type != null)
            return type;
        if(this.sliderEnabled && (this.sliderDragging || NeonGui.inside(mouseX, mouseY, this.sliderX, this.sliderY, this.sliderWidth, this.sliderHeight)))
            return CursorTypes.pointingHand();
        for(Region region : this.regions){
            if(region.clickable() && region.contains(mouseX, mouseY))
                return CursorTypes.pointingHand();
        }
        return null;
    }

    @Override
    protected void getTooltips(Consumer<Component> tooltips, LaunchPadBlockEntity pad){
        super.getTooltips(tooltips, pad);
        for(int i = this.regions.size() - 1; i >= 0; i--){
            Region region = this.regions.get(i);
            if(region.contains(this.mouseX, this.mouseY)){
                if(region.tooltip() != null)
                    region.tooltip().get().forEach(tooltips);
                return;
            }
        }
        if(this.page == Page.MAIN){
            Component hint = this.preview.tooltip(this.mouseX, this.mouseY);
            if(hint != null)
                tooltips.accept(hint);
        }
    }

    // Input

    @Override
    protected boolean mousePressed(int mouseX, int mouseY, MouseButtonInfo info, boolean isDoubleClick, boolean hasBeenHandled, LaunchPadBlockEntity pad){
        hasBeenHandled = super.mousePressed(mouseX, mouseY, info, isDoubleClick, hasBeenHandled, pad);
        if(this.renameField != null && !this.renameField.isSelected())
            this.confirmRename(pad);
        if(hasBeenHandled)
            return true;
        if(this.page == Page.MAIN){
            if(this.preview.mousePressed(mouseX, mouseY, info.button()))
                return true;
            if(info.button() == 0 && this.sliderEnabled && NeonGui.inside(mouseX, mouseY, this.sliderX, this.sliderY, this.sliderWidth, this.sliderHeight)){
                this.sliderDragging = true;
                this.setSliderFromMouse(pad, mouseX);
                return true;
            }
        }
        for(int i = this.regions.size() - 1; i >= 0; i--){
            Region region = this.regions.get(i);
            if(region.contains(mouseX, mouseY)){
                Runnable action = info.button() == 0 ? region.left() : info.button() == 1 ? region.right() : null;
                if(action != null){
                    action.run();
                    return true;
                }
                return region.clickable();
            }
        }
        return false;
    }

    @Override
    protected boolean mouseDragged(int mouseX, int mouseY, MouseButtonInfo info, double deltaX, double deltaY, boolean hasBeenHandled, LaunchPadBlockEntity pad){
        if(this.preview.isDragging()){
            this.preview.mouseDragged(deltaX, deltaY);
            return true;
        }
        if(this.sliderDragging){
            this.setSliderFromMouse(pad, mouseX);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, info, deltaX, deltaY, hasBeenHandled, pad);
    }

    @Override
    protected boolean mouseReleased(int mouseX, int mouseY, MouseButtonInfo info, boolean hasBeenHandled, LaunchPadBlockEntity pad){
        this.preview.mouseReleased();
        this.sliderDragging = false;
        return super.mouseReleased(mouseX, mouseY, info, hasBeenHandled, pad);
    }

    @Override
    protected boolean mouseScrolled(int mouseX, int mouseY, double amount, boolean hasBeenHandled, LaunchPadBlockEntity pad){
        if(super.mouseScrolled(mouseX, mouseY, amount, hasBeenHandled, pad) || hasBeenHandled)
            return true;
        if(this.page == Page.MAIN){
            if(this.sliderEnabled && NeonGui.inside(mouseX, mouseY, this.sliderX, this.sliderY, this.sliderWidth, this.sliderHeight)){
                TargetSlot slot = this.data(pad).target(this.shownTarget);
                this.setArcHeight(pad, slot.arcHeight() + (amount > 0 ? 1 : -1));
                return true;
            }
            return this.preview.mouseScrolled(mouseX, mouseY, amount);
        }
        int row = Math.clamp(this.scrollRow - (int)Math.signum(amount), 0, this.maxScrollRow);
        if(row != this.scrollRow){
            this.scrollRow = row;
            return true;
        }
        return false;
    }

    @Override
    protected boolean keyPressed(KeyEvent event, boolean hasBeenHandled, LaunchPadBlockEntity pad){
        if(!hasBeenHandled && this.renameField != null){
            if(event.isEscape()){
                this.closeRename();
                return true;
            }
            if(event.isConfirmation()){
                this.confirmRename(pad);
                return true;
            }
        }
        if(!hasBeenHandled && this.page != Page.MAIN && event.isEscape()){
            this.openPage(Page.MAIN);
            this.play(LaunchPadsSounds.SCREEN_OFF);
            return true;
        }
        boolean handled = super.keyPressed(event, hasBeenHandled, pad);
        // Don't let the inventory key close the screen while typing
        if(!handled && this.isTyping() && Minecraft.getInstance().options.keyInventory.matches(event))
            return true;
        return handled;
    }

    private boolean isTyping(){
        return (this.renameField != null && this.renameField.isSelected()) || (this.searchField != null && this.searchField.isSelected());
    }

    // Rendering

    @Override
    protected void render(WidgetRenderContext context, GuiGraphicsHelper helper, int mouseX, int mouseY, LaunchPadBlockEntity pad){
        this.mouseX = mouseX;
        this.mouseY = mouseY;
        this.regions.clear();
        this.hoveredTile = null;
        this.sliderEnabled = false;
        GuiGraphicsExtractor graphics = context.guiGraphics();
        Font font = context.font();
        PadData data = this.data(pad);
        NeonColor color = NeonColor.of(data.color());
        switch(this.page){
            case MAIN -> {
                if(pad.getPadType().isAdvanced())
                    this.renderAdvanced(context, helper, graphics, font, pad, data, color);
                else
                    this.renderPad(context, helper, graphics, font, pad, data, color);
            }
            case ITEMS -> this.renderItems(graphics, font, pad, data, color);
            case ANIMALS, MONSTERS -> this.renderMobs(context, helper, graphics, font, pad, data, color);
            case PLAYERS -> this.renderPlayers(context, helper, graphics, font, pad, data, color);
        }
        super.render(context, helper, mouseX, mouseY, pad);
    }

    private void renderPad(WidgetRenderContext context, GuiGraphicsHelper helper, GuiGraphicsExtractor graphics, Font font, LaunchPadBlockEntity pad, PadData data, NeonColor color){
        PadType type = pad.getPadType();
        this.head(graphics, font, Component.translatable(type.translationKey()), 300, color, false, false);

        // Preview and target line
        graphics.outline(6, 21, 190, 166, NeonGui.core(color));
        this.preview.render(helper, graphics, font, 10, 25, 182, 140, pad, data.target(0), pad.getCheck(0), this.isArcPending(pad, 0), color, context.partialTicks());
        this.targetLine(graphics, font, pad, data, color, 10, 168, 182, 14, false);

        // Side panel
        graphics.outline(200, 21, 95, 166, NeonGui.LINE);
        NeonGui.label(graphics, font, Component.translatable("launchpads.screen.launches"), 204, 25);
        int y = 36;
        for(EntityKind kind : EntityKind.values()){
            if(!KindFilters.isKindAllowedByConfig(kind))
                continue;
            this.kindButton(graphics, font, pad, data.target(0).filters(), kind, color, 204, y, kind.hasFilter() ? 72 : 86, 13, 13);
            y += 15;
        }
        y += 3;
        NeonGui.label(graphics, font, Component.translatable("launchpads.screen.behaviour"), 204, y);
        y += 11;
        y = this.powerSet(graphics, font, pad, data, color, 204, y, 87, 2) + 2;
        TrajectoryMode trajectory = data.trajectory() == TrajectoryMode.OFF ? TrajectoryMode.OFF : TrajectoryMode.ACTIVE;
        Component trajectoryText = Component.translatable(trajectory == TrajectoryMode.OFF ? "launchpads.screen.off" : "launchpads.screen.on");
        y = this.set(graphics, font, color, 204, y, 87, 2, Component.translatable("launchpads.screen.show_trajectory"), trajectoryText, true,
            () -> this.setTrajectory(pad, trajectory == TrajectoryMode.OFF ? TrajectoryMode.ACTIVE : TrajectoryMode.OFF),
            () -> this.setTrajectory(pad, trajectory == TrajectoryMode.OFF ? TrajectoryMode.ACTIVE : TrajectoryMode.OFF),
            null);
        this.range(graphics, font, type, 204, y + 3);
    }

    private void renderAdvanced(WidgetRenderContext context, GuiGraphicsHelper helper, GuiGraphicsExtractor graphics, Font font, LaunchPadBlockEntity pad, PadData data, NeonColor color){
        PadType type = pad.getPadType();
        int targets = Math.min(type.targets(), data.targets().size());
        this.shownTarget = Math.clamp(this.shownTarget, 0, Math.max(targets - 1, 0));
        TargetSlot slot = data.target(this.shownTarget);
        this.head(graphics, font, Component.translatable(type.translationKey()), 300, color, true, false);

        // Whole pad
        graphics.outline(6, 21, 83, 17, NeonGui.LINE);
        NeonGui.text(graphics, font, NeonGui.upper(Component.translatable("launchpads.screen.whole_pad")), 10, NeonGui.middle(21, 17, 5.5f), 5.5f, NeonGui.MUTED);
        graphics.outline(6, 37, 83, 161, NeonGui.LINE);
        int y = 41;
        TargetMode targetMode = data.targetMode();
        y = this.set(graphics, font, color, 10, y, 74, 3, Component.translatable("launchpads.screen.target_mode"), Component.translatable(targetMode.translationKey()), true,
            () -> this.setTargetMode(pad, targetMode.next()),
            () -> this.setTargetMode(pad, targetMode.previous()),
            () -> this.wrap(Component.translatable(targetMode.translationKey() + ".tooltip"))) + 2;
        boolean group = data.groupLaunch();
        y = this.set(graphics, font, color, 10, y, 74, 3, Component.translatable("launchpads.screen.group_launch"), Component.translatable(group ? "launchpads.screen.on" : "launchpads.screen.off"), true,
            () -> this.setGroupLaunch(pad, data, !group),
            () -> this.setGroupLaunch(pad, data, !group),
            () -> this.wrap(Component.translatable("launchpads.screen.group_launch.tooltip", LaunchPadsConfig.groupLaunchMaxEntities.get(), LaunchPadsConfig.groupLaunchMaxPlayers.get()))) + 2;
        int delay = data.launchDelay();
        y = this.set(graphics, font, color, 10, y, 74, 3, Component.translatable("launchpads.screen.launch_delay"), delayText(delay), true,
            () -> this.setLaunchDelay(pad, (delay + 1) % (PadData.MAX_LAUNCH_DELAY + 1)),
            () -> this.setLaunchDelay(pad, (delay + PadData.MAX_LAUNCH_DELAY) % (PadData.MAX_LAUNCH_DELAY + 1)),
            () -> this.wrap(Component.translatable("launchpads.screen.launch_delay.tooltip"))) + 2;
        y = this.powerSet(graphics, font, pad, data, color, 10, y, 74, 3) + 2;
        TrajectoryMode trajectory = data.trajectory();
        y = this.set(graphics, font, color, 10, y, 74, 3, Component.translatable("launchpads.screen.show_trajectory"), Component.translatable(trajectory.translationKey()), true,
            () -> this.setTrajectory(pad, TrajectoryMode.values()[(trajectory.ordinal() + 1) % TrajectoryMode.values().length]),
            () -> this.setTrajectory(pad, TrajectoryMode.values()[(trajectory.ordinal() + TrajectoryMode.values().length - 1) % TrajectoryMode.values().length]),
            null);
        this.range(graphics, font, type, 10, y + 4);

        // Tabs
        for(int i = 0; i < targets; i++){
            int x = 93 + Math.round(i * 203 / (float)targets);
            int width = 93 + Math.round((i + 1) * 203 / (float)targets) - x - 2;
            this.tab(graphics, font, pad, data, color, i, x, 21, width, 17);
        }

        // Panel
        graphics.outline(93, 37, 202, 161, NeonGui.core(color));
        this.preview.render(helper, graphics, font, 97, 41, 194, 107, pad, slot, pad.getCheck(this.shownTarget), this.isArcPending(pad, this.shownTarget), color, context.partialTicks());
        if(this.renameField == null)
            this.targetLine(graphics, font, pad, data, color, 97, 151, 194, 13, true);
        int index = 0;
        for(EntityKind kind : EntityKind.values()){
            if(!KindFilters.isKindAllowedByConfig(kind))
                continue;
            int x = 97 + 65 * (index % 3), cellY = 167 + 14 * (index / 3);
            this.kindButton(graphics, font, pad, slot.filters(), kind, color, x, cellY, kind.hasFilter() ? 51 : 63, 12, 11);
            index++;
        }
    }

    private void tab(GuiGraphicsExtractor graphics, Font font, LaunchPadBlockEntity pad, PadData data, NeonColor color, int index, int x, int y, int width, int height){
        TargetSlot slot = data.target(index);
        boolean open = index == this.shownTarget;
        boolean hovered = NeonGui.inside(this.mouseX, this.mouseY, x, y, width, height);
        if(open){
            int core = NeonGui.core(color);
            graphics.fill(x, y, x + width, y + height, NeonGui.fade(core, 0.06f));
            graphics.fill(x, y, x + width, y + 1, core);
            graphics.fill(x, y, x + 1, y + height, core);
            graphics.fill(x + width - 1, y, x + width, y + height, core);
        }else
            graphics.outline(x, y, width, height - 1, hovered ? NeonGui.glow(color) : NeonGui.LINE);
        float textY = NeonGui.middle(y, height, 6);
        String number = Integer.toString(index + 1);
        NeonGui.text(graphics, font, number, x + 4, textY, 6, NeonGui.core(color));
        float textX = x + 6 + NeonGui.width(font, number, 6);
        boolean active = index == data.activeTarget() && slot.hasTarget();
        String suffix = active ? " ●" : "";
        float available = x + width - 3 - textX - NeonGui.width(font, suffix, 6);
        if(slot.hasTarget()){
            Component name = NeonGui.ellipsize(font, slot.displayName(), available, 6);
            NeonGui.text(graphics, font, name, textX, textY, 6, open ? NeonGui.INK : NeonGui.MUTED);
            if(active)
                NeonGui.text(graphics, font, suffix, textX + NeonGui.width(font, name, 6), textY, 6, NeonGui.core(color));
        }else
            NeonGui.text(graphics, font, Component.translatable("launchpads.screen.add"), textX, textY, 6, NeonGui.MUTED);
        Runnable select = () -> this.selectTab(pad, index);
        this.regions.add(new Region(x, y, width, height, select, select, active ? () -> List.of(Component.translatable("launchpads.screen.active_target")) : null));
    }

    /**
     * The arc height slider with Pick, Rename (advanced pad) and Clear behind it.
     */
    private void targetLine(GuiGraphicsExtractor graphics, Font font, LaunchPadBlockEntity pad, PadData data, NeonColor color, int x, int y, int width, int height, boolean rename){
        TargetSlot slot = data.target(this.shownTarget);
        boolean hasTarget = slot.hasTarget();
        Component pick = Component.translatable("launchpads.screen.pick");
        Component renameText = Component.translatable("launchpads.screen.rename");
        Component clear = Component.translatable("launchpads.screen.clear");
        int clearWidth = NeonGui.smallButtonWidth(font, clear);
        int renameWidth = rename ? NeonGui.smallButtonWidth(font, renameText) : 0;
        int pickWidth = NeonGui.smallButtonWidth(font, pick);
        int right = x + width;
        int clearX = right - clearWidth;
        int renameX = rename ? clearX - 2 - renameWidth : clearX;
        int pickX = renameX - 2 - pickWidth;

        // Slider
        PadType type = pad.getPadType();
        int min = TargetSlot.MIN_ARC_HEIGHT, max = Math.max(type.maxArcHeight(), min + 1);
        int arc = Math.clamp(slot.arcHeight(), min, max);
        this.sliderX = x;
        this.sliderY = y;
        this.sliderWidth = pickX - 2 - x;
        this.sliderHeight = height;
        this.sliderEnabled = hasTarget;
        boolean sliderHovered = hasTarget && (this.sliderDragging || NeonGui.inside(this.mouseX, this.mouseY, x, y, this.sliderWidth, height));
        NeonGui.slider(graphics, font, x, y, this.sliderWidth, height, (arc - min) / (float)(max - min), Component.translatable("launchpads.screen.arc_height", arc), color, sliderHovered);
        if(!hasTarget)
            this.greyOut(graphics, x, y, this.sliderWidth, height);

        // Buttons
        this.smallButton(graphics, font, pickX, y, pickWidth, height, pick, color, true, true,
            () -> AimMode.start(pad, this.shownTarget),
            () -> this.wrap(Component.translatable("launchpads.screen.pick.tooltip")));
        if(rename)
            this.smallButton(graphics, font, renameX, y, renameWidth, height, renameText, color, false, hasTarget, () -> this.openRename(pad), null);
        this.smallButton(graphics, font, clearX, y, clearWidth, height, clear, color, false, hasTarget,
            () -> this.clearTarget(pad),
            () -> this.wrap(Component.translatable("launchpads.screen.clear.tooltip")));
    }

    private void smallButton(GuiGraphicsExtractor graphics, Font font, int x, int y, int width, int height, Component label, NeonColor color, boolean primary, boolean enabled,
                             Runnable action, @Nullable Supplier<List<Component>> tooltip){
        boolean hovered = enabled && NeonGui.inside(this.mouseX, this.mouseY, x, y, width, height);
        NeonGui.smallButton(graphics, font, x, y, width, height, label, color, primary && enabled, false, hovered);
        if(enabled)
            this.regions.add(new Region(x, y, width, height, action, null, tooltip));
        else
            this.greyOut(graphics, x, y, width, height);
    }

    /**
     * A kind's toggle, with the button that opens its filter page behind it.
     */
    private void kindButton(GuiGraphicsExtractor graphics, Font font, LaunchPadBlockEntity pad, KindFilters filters, EntityKind kind, NeonColor color, int x, int y, int toggleWidth, int height, int goWidth){
        boolean on = filters.has(kind);
        boolean hovered = NeonGui.inside(this.mouseX, this.mouseY, x, y, toggleWidth, height);
        NeonGui.button(graphics, x, y, toggleWidth, height, color, on, hovered);
        int iconY = y + (height - 9) / 2;
        graphics.pose().pushMatrix();
        graphics.pose().translate(x + 2, iconY);
        graphics.pose().scale(9 / 16f, 9 / 16f);
        graphics.item(this.kindIcon(kind), 0, 0);
        graphics.pose().popMatrix();
        if(!on)
            this.greyOut(graphics, x + 2, iconY, 9, 9);
        Component name = NeonGui.ellipsize(font, Component.translatable(kind.translationKey()), toggleWidth - 16, 6);
        NeonGui.text(graphics, font, name, x + 14, NeonGui.middle(y, height, 6), 6, NeonGui.buttonText(color, on));
        Runnable toggle = () -> {
            this.setFilters(pad, filters.withKind(kind, !on));
            this.play(on ? LaunchPadsSounds.SCREEN_OFF : LaunchPadsSounds.SCREEN_ON);
        };
        this.regions.add(new Region(x, y, toggleWidth, height, toggle, toggle,
            kind == EntityKind.OTHER ? () -> this.wrap(Component.translatable("launchpads.screen.other.tooltip")) : null));
        if(kind.hasFilter()){
            int goX = x + toggleWidth + 1;
            boolean goHovered = NeonGui.inside(this.mouseX, this.mouseY, goX, y, goWidth, height);
            NeonGui.button(graphics, goX, y, goWidth, height, color, false, goHovered);
            NeonGui.arrow(graphics, goX + (goWidth - 3) / 2, y + (height - 5) / 2, goHovered ? NeonGui.core(color) : NeonGui.INK);
            this.regions.add(new Region(goX, y, goWidth, height, () -> {
                this.openPage(Page.of(kind));
                this.play(LaunchPadsSounds.SCREEN_ON);
            }, null, () -> this.wrap(Component.translatable("launchpads.screen.filter." + kind.getSerializedName() + ".tooltip"))));
        }
    }

    /**
     * The kind icons are vanilla items: a player's face, spawn eggs, wheat and a minecart.
     */
    private ItemStack kindIcon(EntityKind kind){
        return this.kindIcons.computeIfAbsent(kind, k -> new ItemStack(switch(k){
            case PLAYERS -> Items.PLAYER_HEAD;
            case ANIMALS -> Items.COW_SPAWN_EGG;
            case MONSTERS -> Items.ZOMBIE_SPAWN_EGG;
            case ITEMS -> Items.WHEAT;
            case OTHER -> Items.MINECART;
        }));
    }

    private int powerSet(GuiGraphicsExtractor graphics, Font font, LaunchPadBlockEntity pad, PadData data, NeonColor color, int x, int y, int width, int padding){
        boolean redstone = data.targetMode().usesRedstone();
        PowerMode power = redstone ? PowerMode.ALWAYS_ON : data.power();
        return this.set(graphics, font, color, x, y, width, padding, Component.translatable("launchpads.screen.power"), Component.translatable(power.translationKey()), !redstone,
            () -> this.setPower(pad, power.next()),
            () -> this.setPower(pad, power.previous()),
            () -> this.wrap(Component.translatable(redstone ? "launchpads.screen.power.redstone.tooltip" : power.translationKey() + ".tooltip")));
    }

    /**
     * A setting box with its name and value; left-click goes to the next value, right-click to the previous one.
     * @return the bottom of the box
     */
    private int set(GuiGraphicsExtractor graphics, Font font, NeonColor color, int x, int y, int width, int padding, Component label, Component value, boolean enabled,
                    Runnable next, Runnable previous, @Nullable Supplier<List<Component>> tooltip){
        float[] size = new float[1];
        List<FormattedCharSequence> lines = NeonGui.fitLines(font, value, width - 6, 6, size);
        int height = 2 * padding + 8 * (1 + lines.size());
        boolean hovered = enabled && NeonGui.inside(this.mouseX, this.mouseY, x, y, width, height);
        NeonGui.button(graphics, x, y, width, height, color, false, hovered);
        NeonGui.text(graphics, font, label, x + 3, y + padding + 1, 6, NeonGui.INK);
        for(int i = 0; i < lines.size(); i++)
            NeonGui.text(graphics, font, lines.get(i), x + 3, y + padding + 9 + 8 * i + (6 - size[0]) / 2, size[0], NeonGui.core(color));
        if(enabled)
            this.regions.add(new Region(x, y, width, height, next, previous, tooltip));
        else{
            this.greyOut(graphics, x, y, width, height);
            this.regions.add(new Region(x, y, width, height, null, null, tooltip));
        }
        return y + height;
    }

    private void range(GuiGraphicsExtractor graphics, Font font, PadType type, int x, int y){
        NeonGui.text(graphics, font, NeonGui.upper(Component.translatable("launchpads.screen.range", type.range(), type.verticalRange())), x, y, 5, NeonGui.RANGE);
    }

    private void greyOut(GuiGraphicsExtractor graphics, int x, int y, int width, int height){
        graphics.fill(x, y, x + width, y + height, NeonGui.fade(NeonGui.DARK, 1 - NeonGui.GREY_ALPHA));
    }

    /**
     * The frame, the title and the close or back button.
     */
    private void head(GuiGraphicsExtractor graphics, Font font, Component title, int width, NeonColor color, boolean advanced, boolean back){
        LaunchPadBlockEntity pad = this.getObject(null);
        int height = pad == null ? this.height : this.height(pad);
        NeonGui.frame(graphics, 0, 0, width, height, color, advanced);
        NeonGui.dot(graphics, 5, 7, color);
        Component right = back ? Component.translatable("launchpads.screen.back") : Component.literal("×");
        float rightWidth = NeonGui.width(font, right, 7);
        int rightX = Math.round(width - 6 - rightWidth);
        Component shownTitle = NeonGui.ellipsize(font, Component.literal(NeonGui.upper(title)), rightX - 6 - 15, 7);
        NeonGui.text(graphics, font, shownTitle, 15, 7, 7, NeonGui.core(color));
        boolean hovered = NeonGui.inside(this.mouseX, this.mouseY, rightX - 2, 4, (int)Math.ceil(rightWidth) + 4, 13);
        NeonGui.text(graphics, font, right, rightX, 7, 7, hovered ? NeonGui.INK : NeonGui.MUTED);
        Runnable action = back ? () -> {
            this.openPage(Page.MAIN);
            this.play(LaunchPadsSounds.SCREEN_OFF);
        } : PadScreen::closeScreen;
        this.regions.add(new Region(rightX - 2, 4, (int)Math.ceil(rightWidth) + 4, 13, action, null, null));
    }

    private void filterHead(GuiGraphicsExtractor graphics, Font font, LaunchPadBlockEntity pad, PadData data, NeonColor color, EntityKind kind, int width){
        Component title = Component.translatable("launchpads.screen.filter_title", Component.translatable(kind.translationKey()), data.target(this.shownTarget).displayName());
        this.head(graphics, font, title, width, color, pad.getPadType().isAdvanced(), true);
    }

    // Items page

    private void renderItems(GuiGraphicsExtractor graphics, Font font, LaunchPadBlockEntity pad, PadData data, NeonColor color){
        KindFilters filters = data.target(this.shownTarget).filters();
        ItemFilter items = filters.items();
        this.filterHead(graphics, font, pad, data, color, EntityKind.ITEMS, 190);

        // Filter slots
        for(int i = 0; i < ItemFilter.SLOTS; i++){
            int x = 10 + 19 * i, y = 21;
            Optional<ItemStackTemplate> template = items.slots().get(i);
            boolean hovered = NeonGui.inside(this.mouseX, this.mouseY, x, y, 18, 18);
            NeonGui.slot(graphics, x, y, color, template.isPresent(), hovered && template.isPresent());
            if(template.isPresent()){
                ItemStack stack = template.get().create();
                graphics.item(stack, x + 1, y + 1);
                int index = i;
                Runnable remove = () -> {
                    this.setFilters(pad, filters.withItems(items.withSlot(index, Optional.empty())));
                    this.play(LaunchPadsSounds.SCREEN_OFF);
                };
                this.regions.add(new Region(x, y, 18, 18, remove, remove, () -> Screen.getTooltipFromItem(Minecraft.getInstance(), stack)));
            }
        }

        // Buttons
        this.toggleButton(graphics, font, color, 6, 43, 88, 12, Component.translatable("launchpads.screen.all.items"), items.isEmpty(),
            () -> this.setFilters(pad, filters.withItems(items.cleared())), "launchpads.screen.all.tooltip");
        this.toggleButton(graphics, font, color, 96, 43, 88, 12, Component.translatable(items.deny() ? "launchpads.screen.deny_list" : "launchpads.screen.allow_list"), items.deny(),
            () -> this.setFilters(pad, filters.withItems(items.withDeny(!items.deny()))), items.deny() ? "launchpads.screen.deny_list.tooltip" : "launchpads.screen.allow_list.tooltip");
        this.toggleButton(graphics, font, color, 6, 57, 88, 12, Component.translatable("launchpads.screen.match_components"), items.matchComponents(),
            () -> this.setFilters(pad, filters.withItems(items.withMatchComponents(!items.matchComponents()))), "launchpads.screen.match_components.tooltip");
        this.toggleButton(graphics, font, color, 96, 57, 88, 12, Component.translatable("launchpads.screen.match_tags"), items.matchTags(),
            () -> this.setFilters(pad, filters.withItems(items.withMatchTags(!items.matchTags()))), "launchpads.screen.match_tags.tooltip");

        // Inventory
        NeonGui.label(graphics, font, Component.translatable("launchpads.screen.your_inventory"), 10, 76);
        Player player = Minecraft.getInstance().player;
        if(player == null)
            return;
        for(int slot = 0; slot < 36; slot++){
            int column = slot % 9;
            int x = 10 + 19 * column;
            int y = slot < 9 ? 148 : 88 + 19 * (slot / 9 - 1);
            ItemStack stack = player.getInventory().getItem(slot);
            boolean contained = !stack.isEmpty() && items.contains(stack);
            boolean hovered = NeonGui.inside(this.mouseX, this.mouseY, x, y, 18, 18);
            NeonGui.slot(graphics, x, y, color, contained, hovered && !stack.isEmpty());
            if(stack.isEmpty())
                continue;
            graphics.item(stack, x + 1, y + 1);
            ItemStack copy = stack.copy();
            Runnable toggle = () -> this.toggleItem(pad, filters, items, copy);
            this.regions.add(new Region(x, y, 18, 18, toggle, toggle, () -> Screen.getTooltipFromItem(Minecraft.getInstance(), copy)));
        }
    }

    private void toggleItem(LaunchPadBlockEntity pad, KindFilters filters, ItemFilter items, ItemStack stack){
        if(items.contains(stack)){
            for(int i = 0; i < ItemFilter.SLOTS; i++){
                Optional<ItemStackTemplate> template = items.slots().get(i);
                if(template.isPresent() && template.get().item().value() == stack.getItem() && template.get().components().equals(stack.getComponentsPatch())){
                    this.setFilters(pad, filters.withItems(items.withSlot(i, Optional.empty())));
                    this.play(LaunchPadsSounds.SCREEN_OFF);
                    return;
                }
            }
            return;
        }
        ItemFilter added = items.withAdded(stack);
        if(added == items){
            // The filter is full
            this.play(LaunchPadsSounds.SCREEN_OFF);
            return;
        }
        this.setFilters(pad, filters.withItems(added));
        this.play(LaunchPadsSounds.SCREEN_ON);
    }

    // JEI / EMI

    /**
     * The item filter slots items can be dragged into from JEI or EMI, as x, y, width and height relative to this widget. Empty
     * on the other pages.
     */
    public List<int[]> ghostItemSlots(){
        if(this.page != Page.ITEMS)
            return List.of();
        List<int[]> slots = new ArrayList<>(ItemFilter.SLOTS);
        for(int i = 0; i < ItemFilter.SLOTS; i++)
            slots.add(new int[]{10 + 19 * i, 21, 18, 18});
        return slots;
    }

    /**
     * Puts an item dragged in from JEI or EMI into the given item filter slot. An item already in another slot moves.
     */
    public void acceptGhostItem(int slot, ItemStack stack){
        if(this.page != Page.ITEMS || stack.isEmpty() || slot < 0 || slot >= ItemFilter.SLOTS || !this.validateObjectOrClose())
            return;
        LaunchPadBlockEntity pad = this.object;
        KindFilters filters = this.data(pad).target(this.shownTarget).filters();
        ItemFilter items = filters.items();
        for(int i = 0; i < ItemFilter.SLOTS; i++){
            Optional<ItemStackTemplate> template = items.slots().get(i);
            if(template.isPresent() && template.get().item().value() == stack.getItem() && template.get().components().equals(stack.getComponentsPatch()))
                items = items.withSlot(i, Optional.empty());
        }
        this.setFilters(pad, filters.withItems(items.withSlot(slot, Optional.of(ItemStackTemplate.fromNonEmptyStack(stack, 1)))));
        this.play(LaunchPadsSounds.SCREEN_ON);
    }

    private void toggleButton(GuiGraphicsExtractor graphics, Font font, NeonColor color, int x, int y, int width, int height, Component label, boolean on, Runnable action, String tooltipKey){
        boolean hovered = NeonGui.inside(this.mouseX, this.mouseY, x, y, width, height);
        NeonGui.smallButton(graphics, font, x, y, width, height, NeonGui.ellipsize(font, label, width - 4, 6), color, false, on, hovered);
        Runnable click = () -> {
            action.run();
            this.play(on ? LaunchPadsSounds.SCREEN_OFF : LaunchPadsSounds.SCREEN_ON);
        };
        this.regions.add(new Region(x, y, width, height, click, null, () -> this.wrap(Component.translatable(tooltipKey))));
    }

    // Mob pages

    private void renderMobs(WidgetRenderContext context, GuiGraphicsHelper helper, GuiGraphicsExtractor graphics, Font font, LaunchPadBlockEntity pad, PadData data, NeonColor color){
        EntityKind kind = this.page.kind;
        if(kind == null)
            return;
        KindFilters filters = data.target(this.shownTarget).filters();
        MobFilter filter = filters.mobFilter(kind);
        this.filterHead(graphics, font, pad, data, color, kind, 222);
        this.filterButtons(graphics, font, color, kind, filter.types().isEmpty(), filter.deny(),
            () -> this.setFilters(pad, filters.withMobFilter(kind, filter.cleared())),
            () -> this.setFilters(pad, filters.withMobFilter(kind, filter.withDeny(!filter.deny()))));

        // Catalog
        String search = this.search.trim().toLowerCase(Locale.ROOT);
        List<MobEntry> shown = new ArrayList<>();
        for(MobEntry entry : this.catalog(kind, pad.getLevel())){
            if(search.isEmpty() || entry.name().getString().toLowerCase(Locale.ROOT).contains(search) || entry.id().toString().contains(search))
                shown.add(entry);
        }
        int rows = (shown.size() + MOB_COLUMNS - 1) / MOB_COLUMNS;
        this.maxScrollRow = Math.max(rows - MOB_ROWS, 0);
        this.scrollRow = Math.clamp(this.scrollRow, 0, this.maxScrollRow);
        float partialTicks = context.partialTicks();

        // Frames and models first, then the dimming and the names on top
        List<Runnable> overlays = new ArrayList<>();
        for(int i = 0; i < MOB_COLUMNS * MOB_ROWS; i++){
            int index = this.scrollRow * MOB_COLUMNS + i;
            if(index >= shown.size())
                break;
            MobEntry entry = shown.get(index);
            int x = TILE_COLUMNS[i % MOB_COLUMNS], y = 54 + 49 * (i / MOB_COLUMNS);
            boolean selected = filter.types().contains(entry.id());
            boolean hovered = NeonGui.inside(this.mouseX, this.mouseY, x, y, TILE_WIDTH, 47);
            if(hovered)
                this.hoveredTile = entry.id();
            NeonGui.button(graphics, x, y, TILE_WIDTH, 47, color, selected, hovered);
            NeonGui.view(helper, graphics, x + 10, y + 3, 30, 30);
            this.submitMob(helper, entry.mob(), x + 10, y + 3, 30, this.angle(entry.id(), partialTicks));
            overlays.add(() -> {
                if(!selected)
                    graphics.fill(x + 10, y + 3, x + 40, y + 33, NeonGui.fade(NeonGui.DARK, 0.5f));
                Component name = NeonGui.ellipsize(font, entry.name(), TILE_WIDTH - 4, 6);
                NeonGui.centered(graphics, font, name, x + TILE_WIDTH / 2f, y + 37, 6, selected ? NeonGui.core(color) : NeonGui.MUTED);
            });
            Runnable toggle = () -> {
                this.setFilters(pad, filters.withMobFilter(kind, filter.toggled(entry.id())));
                this.play(selected ? LaunchPadsSounds.SCREEN_OFF : LaunchPadsSounds.SCREEN_ON);
            };
            this.regions.add(new Region(x, y, TILE_WIDTH, 47, toggle, toggle, () -> List.of(entry.name())));
        }
        helper.nextStratum();
        overlays.forEach(Runnable::run);

        Component left = filter.types().isEmpty()
            ? Component.translatable("launchpads.screen.all." + kind.getSerializedName())
            : Component.translatable("launchpads.screen.selected", filter.types().size());
        this.foot(graphics, font, left, this.maxScrollRow > 0, 222, 160);
    }

    private List<MobEntry> catalog(EntityKind kind, @Nullable Level level){
        List<MobEntry> catalog = this.catalogs.get(kind);
        if(catalog != null || level == null)
            return catalog == null ? List.of() : catalog;
        catalog = new ArrayList<>();
        for(EntityType<?> type : BuiltInRegistries.ENTITY_TYPE){
            if(type.builtInRegistryHolder().is(LaunchPadsTags.NEVER_LAUNCHED) || type.builtInRegistryHolder().is(LaunchPadsTags.BOSSES))
                continue;
            Entity entity;
            try{
                entity = type.create(level, EntitySpawnReason.LOAD);
            }catch(Exception e){
                continue;
            }
            if(entity == null)
                continue;
            // Render states read the entity id (held item models), which a created entity doesn't have yet. Negative ids
            // never clash with the server's
            entity.setId(-1 - catalog.size());
            if(entity instanceof Mob mob && EntityKind.of(mob) == kind)
                catalog.add(new MobEntry(BuiltInRegistries.ENTITY_TYPE.getKey(type), type.getDescription(), mob));
        }
        catalog.sort(Comparator.comparing(entry -> entry.name().getString()));
        this.catalogs.put(kind, catalog);
        return catalog;
    }

    private void submitMob(GuiGraphicsHelper helper, Mob mob, int x, int y, int size, float angle){
        EntityRenderDispatcher dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
        EntityRenderState created;
        try{
            EntityRenderer<? super Mob,?> renderer = dispatcher.getRenderer(mob);
            created = renderer.createRenderState(mob, 1.0f);
        }catch(Exception e){
            LaunchPads.LOGGER.debug("Could not render {} in the filter screen", mob.getType(), e);
            return;
        }
        EntityRenderState state = created;
        state.shadowPieces.clear();
        state.outlineColor = 0;
        state.lightCoords = 15728880;
        if(state instanceof LivingEntityRenderState living){
            living.bodyRot = 180 + angle;
            living.yRot = 0;
            living.xRot = 0;
            if(living.scale != 0){
                state.boundingBoxWidth /= living.scale;
                state.boundingBoxHeight /= living.scale;
            }
            living.scale = 1;
        }
        float scale = Math.min((size - 10) / Math.max(Math.max(state.boundingBoxHeight, state.boundingBoxWidth), 0.1f), 32);
        // Core Lib's picture in picture keeps a texture per tile; vanilla's entity one has a single texture, so eight tiles would
        // all show the last mob
        helper.submitFeatures(x, y, size, size, (pose, collector) -> {
            Minecraft.getInstance().gameRenderer.lighting().setupFor(Lighting.Entry.ENTITY_IN_UI);
            pose.translate(size / 2f, size / 2f, 0);
            pose.scale(scale, scale, scale);
            pose.translate(0, state.boundingBoxHeight / 2f, 0);
            Quaternionf tilt = new Quaternionf().rotateX(-0.25f);
            pose.rotate(new Quaternionf().rotateZ((float)Math.PI).mul(tilt));
            CameraRenderState camera = new CameraRenderState();
            camera.orientation = tilt.conjugate(new Quaternionf()).rotateY((float)Math.PI);
            try{
                dispatcher.submit(state, camera, 0, 0, 0, pose, collector);
            }catch(Exception e){
                LaunchPads.LOGGER.debug("Could not render {} in the filter screen", mob.getType(), e);
            }
        });
    }

    // Players page

    private void renderPlayers(WidgetRenderContext context, GuiGraphicsHelper helper, GuiGraphicsExtractor graphics, Font font, LaunchPadBlockEntity pad, PadData data, NeonColor color){
        KindFilters filters = data.target(this.shownTarget).filters();
        PlayerFilter filter = filters.players();
        this.filterHead(graphics, font, pad, data, color, EntityKind.PLAYERS, 222);
        this.filterButtons(graphics, font, color, EntityKind.PLAYERS, filter.players().isEmpty(), filter.deny(),
            () -> this.setFilters(pad, filters.withPlayers(filter.cleared())),
            () -> this.setFilters(pad, filters.withPlayers(filter.withDeny(!filter.deny()))));

        // Selected players matching the search first, then the server's results
        String search = this.search.trim().toLowerCase(Locale.ROOT);
        List<PlayerTile> tiles = new ArrayList<>();
        for(PlayerFilter.Entry entry : filter.players()){
            if(!search.isEmpty() && !entry.name().toLowerCase(Locale.ROOT).contains(search))
                continue;
            boolean online = this.playerResults.stream().filter(result -> result.uuid().equals(entry.uuid())).findFirst().map(KnownPlayers.Entry::online)
                .orElseGet(() -> Minecraft.getInstance().getConnection() != null && Minecraft.getInstance().getConnection().getPlayerInfo(entry.uuid()) != null);
            tiles.add(new PlayerTile(entry.uuid(), entry.name(), true, online));
        }
        for(KnownPlayers.Entry result : this.playerResults){
            if(!filter.contains(result.uuid()))
                tiles.add(new PlayerTile(result.uuid(), result.name(), false, result.online()));
        }
        int rows = (tiles.size() + MOB_COLUMNS - 1) / MOB_COLUMNS;
        this.maxScrollRow = Math.max(rows - PLAYER_ROWS, 0);
        this.scrollRow = Math.clamp(this.scrollRow, 0, this.maxScrollRow);
        float partialTicks = context.partialTicks();

        List<Runnable> overlays = new ArrayList<>();
        for(int i = 0; i < MOB_COLUMNS * PLAYER_ROWS; i++){
            int index = this.scrollRow * MOB_COLUMNS + i;
            if(index >= tiles.size())
                break;
            PlayerTile tile = tiles.get(index);
            int x = TILE_COLUMNS[i % MOB_COLUMNS], y = 54;
            boolean hovered = NeonGui.inside(this.mouseX, this.mouseY, x, y, TILE_WIDTH, 60);
            if(hovered)
                this.hoveredTile = tile.uuid();
            NeonGui.button(graphics, x, y, TILE_WIDTH, 60, color, tile.selected(), hovered);
            NeonGui.view(helper, graphics, x + 10, y + 3, 30, 36);
            this.submitPlayer(helper, tile.uuid(), x + 10, y + 3, 30, 36, this.angle(tile.uuid(), partialTicks));
            overlays.add(() -> {
                if(!tile.selected())
                    graphics.fill(x + 10, y + 3, x + 40, y + 39, NeonGui.fade(NeonGui.DARK, 0.5f));
                Component name = NeonGui.ellipsize(font, Component.literal(tile.name()), TILE_WIDTH - 4, 6);
                NeonGui.centered(graphics, font, name, x + TILE_WIDTH / 2f, y + 42, 6, tile.selected() ? NeonGui.core(color) : NeonGui.MUTED);
                Component status = Component.translatable(tile.online() ? "launchpads.screen.online" : "launchpads.screen.offline");
                NeonGui.centered(graphics, font, status, x + TILE_WIDTH / 2f, y + 51, 5, tile.online() ? NeonGui.OK : NeonGui.MUTED);
            });
            Runnable toggle = () -> {
                this.setFilters(pad, filters.withPlayers(filter.toggled(tile.uuid(), tile.name())));
                this.play(tile.selected() ? LaunchPadsSounds.SCREEN_OFF : LaunchPadsSounds.SCREEN_ON);
            };
            this.regions.add(new Region(x, y, TILE_WIDTH, 60, toggle, toggle, null));
        }
        helper.nextStratum();
        overlays.forEach(Runnable::run);

        Component left = filter.players().isEmpty()
            ? Component.translatable("launchpads.screen.all.players")
            : Component.translatable("launchpads.screen.selected", filter.players().size());
        this.foot(graphics, font, left, this.maxScrollRow > 0, 222, 122);
    }

    private void submitPlayer(GuiGraphicsHelper helper, UUID uuid, int x, int y, int width, int height, float angle){
        PlayerSkin skin = PlayerProfileCache.get(true).getSkinOrDefault(uuid);
        Model.Simple model = this.playerModel(skin.model() == PlayerModelType.SLIM);
        float scale = (height - 4) / 2f;
        helper.submitFeatures(x, y, width, height, (pose, collector) -> {
            Minecraft.getInstance().gameRenderer.lighting().setupFor(Lighting.Entry.PLAYER_SKIN);
            pose.translate(width / 2f, height / 2f, 0);
            pose.scale(scale, scale, scale);
            pose.rotate(Axis.XP.rotation(0.25f));
            pose.rotate(Axis.YP.rotationDegrees(angle));
            pose.translate(0, -0.5f, 0);
            collector.submitModel(model, Unit.INSTANCE, pose, skin.body().texturePath(), 15728880, OverlayTexture.NO_OVERLAY, 0);
        });
    }

    private Model.Simple playerModel(boolean slim){
        if(slim){
            if(this.slimModel == null)
                this.slimModel = new Model.Simple(Minecraft.getInstance().getEntityModels().bakeLayer(ModelLayers.PLAYER_SLIM), RenderTypes::entityTranslucent);
            return this.slimModel;
        }
        if(this.wideModel == null)
            this.wideModel = new Model.Simple(Minecraft.getInstance().getEntityModels().bakeLayer(ModelLayers.PLAYER), RenderTypes::entityTranslucent);
        return this.wideModel;
    }

    // Filter page parts

    private void filterButtons(GuiGraphicsExtractor graphics, Font font, NeonColor color, EntityKind kind, boolean all, boolean deny, Runnable clear, Runnable toggleDeny){
        this.toggleButton(graphics, font, color, 6, 21, 104, 12, Component.translatable("launchpads.screen.all." + kind.getSerializedName()), all, clear, "launchpads.screen.all.tooltip");
        this.toggleButton(graphics, font, color, 112, 21, 105, 12, Component.translatable(deny ? "launchpads.screen.deny_list" : "launchpads.screen.allow_list"), deny,
            toggleDeny, deny ? "launchpads.screen.deny_list.tooltip" : "launchpads.screen.allow_list.tooltip");
    }

    private void foot(GuiGraphicsExtractor graphics, Font font, Component left, boolean more, int width, int y){
        NeonGui.text(graphics, font, left, 6, y, 5.5f, NeonGui.FOOT);
        if(more){
            Component right = Component.translatable("launchpads.screen.scroll_for_more");
            NeonGui.text(graphics, font, right, width - 6 - NeonGui.width(font, right, 5.5f), y, 5.5f, NeonGui.FOOT);
        }
    }

    private float angle(Object key, float partialTicks){
        float spin = this.previousSpin + (this.spin - this.previousSpin) * partialTicks;
        float extra = this.extraSpin.getOrDefault(key, 0f);
        float previousExtra = this.previousExtraSpin.getOrDefault(key, extra);
        return spin + previousExtra + (extra - previousExtra) * partialTicks;
    }

    // Pages and text fields

    private void openPage(Page page){
        this.closeRename();
        if(this.searchField != null){
            this.removeWidget(this.searchField);
            this.searchField = null;
        }
        this.page = page;
        this.search = "";
        this.scrollRow = 0;
        this.maxScrollRow = 0;
        this.extraSpin.clear();
        this.previousExtraSpin.clear();
        if(page == Page.ANIMALS || page == Page.MONSTERS || page == Page.PLAYERS){
            EntityKind kind = page.kind;
            int maxLength = page == Page.PLAYERS ? KnownPlayers.MAX_NAME_LENGTH : 64;
            this.searchField = this.addWidget(new NeonTextField(6, 36, 211, 15, "", maxLength, this::onSearchChanged, this.color()));
            this.searchField.setHint(Component.translatable("launchpads.screen.search." + kind.getSerializedName()).getString());
            if(page == Page.PLAYERS){
                this.playerResults = List.of();
                PlayerSearchResults.request("", this::onPlayerResults);
            }
        }
    }

    private void onSearchChanged(String text){
        this.search = text;
        this.scrollRow = 0;
        if(this.page == Page.PLAYERS)
            PlayerSearchResults.request(text.trim(), this::onPlayerResults);
    }

    private void onPlayerResults(List<KnownPlayers.Entry> players){
        if(this.page == Page.PLAYERS)
            this.playerResults = List.copyOf(players);
    }

    private void openRename(LaunchPadBlockEntity pad){
        if(this.renameField != null)
            return;
        TargetSlot slot = this.data(pad).target(this.shownTarget);
        if(!slot.hasTarget())
            return;
        this.renameField = this.addWidget(new NeonTextField(97, 151, 194, 13, slot.name(), TargetSlot.MAX_NAME_LENGTH, text -> {
        }, this.color()));
        this.renameField.setSelected(true);
        this.play(LaunchPadsSounds.SCREEN_ON);
    }

    private void confirmRename(LaunchPadBlockEntity pad){
        if(this.renameField == null)
            return;
        String name = this.renameField.getText().trim();
        int index = this.shownTarget;
        this.closeRename();
        if(!name.equals(this.data(pad).target(index).name())){
            this.names.get(index).set(name);
            LaunchPads.CHANNEL.sendToServer(PacketTargetSetting.name(this.blockEntityPos, index, name));
        }
        this.play(LaunchPadsSounds.SCREEN_OFF);
    }

    private void closeRename(){
        if(this.renameField != null){
            this.removeWidget(this.renameField);
            this.renameField = null;
        }
    }

    // Settings

    /**
     * The pad's data with the values the player changed but the server hasn't confirmed yet.
     */
    private PadData data(LaunchPadBlockEntity pad){
        PadData actual = pad.getData();
        List<TargetSlot> targets = new ArrayList<>(actual.targets());
        for(int i = 0; i < Math.min(targets.size(), 4); i++){
            TargetSlot slot = targets.get(i);
            targets.set(i, slot.withArcHeight(this.arcHeights.get(i).get(slot.arcHeight()))
                .withFilters(this.filters.get(i).get(slot.filters()))
                .withName(this.names.get(i).get(slot.name())));
        }
        return new PadData(actual.color(), this.power.get(actual.power()), this.trajectory.get(actual.trajectory()), targets,
            this.activeTarget.get(actual.activeTarget()), this.targetMode.get(actual.targetMode()), this.groupLaunch.get(actual.groupLaunch()),
            this.launchDelay.get(actual.launchDelay()), actual.roundTrip());
    }

    private boolean isArcPending(LaunchPadBlockEntity pad, int index){
        List<TargetSlot> targets = pad.getData().targets();
        if(index >= targets.size())
            return false;
        int actual = targets.get(index).arcHeight();
        return this.arcHeights.get(index).get(actual) != actual;
    }

    private NeonColor color(){
        LaunchPadBlockEntity pad = this.getObject(null);
        return NeonColor.of(pad == null ? NeonColor.DEFAULT : pad.getData().color());
    }

    private void setPower(LaunchPadBlockEntity pad, PowerMode power){
        this.power.set(power);
        this.send(PacketPadSetting.Setting.POWER, power.ordinal());
        this.play(LaunchPadsSounds.SCREEN_ON);
    }

    private void setTrajectory(LaunchPadBlockEntity pad, TrajectoryMode trajectory){
        this.trajectory.set(trajectory);
        this.send(PacketPadSetting.Setting.TRAJECTORY, trajectory.ordinal());
        this.play(trajectory == TrajectoryMode.OFF ? LaunchPadsSounds.SCREEN_OFF : LaunchPadsSounds.SCREEN_ON);
    }

    private void setTargetMode(LaunchPadBlockEntity pad, TargetMode targetMode){
        this.targetMode.set(targetMode);
        this.send(PacketPadSetting.Setting.TARGET_MODE, targetMode.ordinal());
        this.play(LaunchPadsSounds.SCREEN_ON);
    }

    private void setGroupLaunch(LaunchPadBlockEntity pad, PadData data, boolean groupLaunch){
        this.groupLaunch.set(groupLaunch);
        // The server sets a delay of 1 s when group launch is switched on without one
        if(groupLaunch && data.launchDelay() == 0)
            this.launchDelay.set(2);
        this.send(PacketPadSetting.Setting.GROUP_LAUNCH, groupLaunch ? 1 : 0);
        this.play(groupLaunch ? LaunchPadsSounds.SCREEN_ON : LaunchPadsSounds.SCREEN_OFF);
    }

    private void setLaunchDelay(LaunchPadBlockEntity pad, int launchDelay){
        this.launchDelay.set(launchDelay);
        this.send(PacketPadSetting.Setting.LAUNCH_DELAY, launchDelay);
        this.play(launchDelay == 0 ? LaunchPadsSounds.SCREEN_OFF : LaunchPadsSounds.SCREEN_ON);
    }

    private void selectTab(LaunchPadBlockEntity pad, int index){
        if(index != this.shownTarget){
            this.closeRename();
            this.sliderDragging = false;
            this.shownTarget = index;
            this.play(LaunchPadsSounds.SCREEN_ON);
        }
        PadData data = this.data(pad);
        if(data.targetMode() == TargetMode.MANUAL && data.target(index).hasTarget() && data.activeTarget() != index){
            this.activeTarget.set(index);
            this.send(PacketPadSetting.Setting.ACTIVE_TARGET, index);
        }
    }

    private void setFilters(LaunchPadBlockEntity pad, KindFilters filters){
        int index = this.shownTarget;
        this.filters.get(index).set(filters);
        LaunchPads.CHANNEL.sendToServer(PacketTargetSetting.filters(this.blockEntityPos, index, filters));
    }

    private void setArcHeight(LaunchPadBlockEntity pad, int arcHeight){
        int max = Math.max(pad.getPadType().maxArcHeight(), TargetSlot.MIN_ARC_HEIGHT + 1);
        arcHeight = Math.clamp(arcHeight, TargetSlot.MIN_ARC_HEIGHT, max);
        int index = this.shownTarget;
        if(arcHeight == this.data(pad).target(index).arcHeight())
            return;
        this.arcHeights.get(index).set(arcHeight);
        LaunchPads.CHANNEL.sendToServer(PacketTargetSetting.arcHeight(this.blockEntityPos, index, arcHeight));
        if(LaunchPadsConfig.screenBlips.get())
            this.play(LaunchPadsSounds.SCREEN_SLIDER);
    }

    private void setSliderFromMouse(LaunchPadBlockEntity pad, int mouseX){
        int min = TargetSlot.MIN_ARC_HEIGHT, max = Math.max(pad.getPadType().maxArcHeight(), min + 1);
        float value = Math.clamp((mouseX - this.sliderX - 2) / (float)Math.max(this.sliderWidth - 5, 1), 0, 1);
        this.setArcHeight(pad, min + Math.round(value * (max - min)));
    }

    private void clearTarget(LaunchPadBlockEntity pad){
        this.closeRename();
        LaunchPads.CHANNEL.sendToServer(PacketTargetSetting.clear(this.blockEntityPos, this.shownTarget));
        this.play(LaunchPadsSounds.SCREEN_OFF);
    }

    private void send(PacketPadSetting.Setting setting, int value){
        LaunchPads.CHANNEL.sendToServer(new PacketPadSetting(this.blockEntityPos, setting, value));
    }

    // Helpers

    /**
     * Plays a screen blip, or the normal button click when blips are off in the config.
     */
    private void play(SoundEvent blip){
        SimpleSoundInstance sound = LaunchPadsConfig.screenBlips.get() ? SimpleSoundInstance.forUI(blip, 1.0f) : SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f);
        Minecraft.getInstance().getSoundManager().play(sound);
    }

    /**
     * Splits a tooltip into lines of at most {@link #TOOLTIP_WIDTH} pixels.
     */
    private List<Component> wrap(Component text){
        List<Component> lines = new ArrayList<>();
        for(FormattedText line : Minecraft.getInstance().font.getSplitter().splitLines(text, TOOLTIP_WIDTH, Style.EMPTY))
            lines.add(Component.literal(line.getString()));
        return lines;
    }

    private static Component delayText(int delay){
        if(delay == 0)
            return Component.translatable("launchpads.screen.off");
        String seconds = (delay / 2) + (delay % 2 == 1 ? ".5" : "");
        return Component.translatable("launchpads.screen.launch_delay.seconds", seconds);
    }

    private static void closeScreen(){
        Screen screen = Minecraft.getInstance().gui.screen();
        if(screen != null)
            screen.onClose();
    }
}
