package com.supermartijn642.launchpads.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.supermartijn642.core.ClientUtils;
import com.supermartijn642.core.gui.CursorType;
import com.supermartijn642.core.gui.CursorTypes;
import com.supermartijn642.core.gui.widget.BlockEntityBaseWidget;
import com.supermartijn642.core.gui.widget.MutableWidgetRenderContext;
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
import com.supermartijn642.launchpads.pad.ItemStackTemplate;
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
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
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
    private static final int TILE_COLUMNS = 4, TILE_WIDTH = 66, TILE_PITCH = 68, TILES_Y = 64;
    private static final int MOB_ROWS = 2, MOB_TILE_PITCH = 66, MAX_PLAYER_ROWS = 2, PLAYER_TILE_PITCH = 74;
    private static final int SCROLL_X = 281, SCROLL_WIDTH = 6;
    private static final int ITEM_SLOTS_Y = 36;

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

    private record MobEntry(ResourceLocation id, Component name, Mob mob) {
    }

    private record PlayerTile(UUID uuid, String name, boolean selected, boolean online) {
    }

    /**
     * How far the view of a mob looks down, in radians.
     */
    private static final float MOB_TILT = 0.25f;
    /**
     * Where the mobs and players on a filter page start turning, so they're seen from the front and a side when it opens.
     */
    private static final float START_ANGLE = 25;
    /**
     * The height of the box with the target's name and position.
     */
    private static final int INFO_HEIGHT = 26;

    private final PadPreview preview = new PadPreview();
    private final List<Region> regions = new ArrayList<>();
    private Page page = Page.MAIN;
    private int shownTarget;
    private int mouseX = -1, mouseY = -1;
    /**
     * Where the mouse was at the last drag step.
     */
    private int dragX, dragY;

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
    private final Map<EntityType<?>,ModelBounds> mobBounds = new HashMap<>();
    private final Map<EntityKind,ItemStack> kindIcons = new EnumMap<>(EntityKind.class);
    /**
     * Whether an allow or deny list was picked while nothing is selected yet. The pad stores no difference between that and
     * launching all.
     */
    private boolean listChosen;
    private List<KnownPlayers.Entry> playerResults = List.of();
    private int scrollRow, maxScrollRow, scrollHeight, scrollThumb;
    private boolean scrollDragging;
    private int playerRows = 1;

    // Spinning models
    private float spin, previousSpin;
    private final Map<Object,Float> extraSpin = new HashMap<>(), previousExtraSpin = new HashMap<>();
    private @Nullable Object hoveredTile;
    private Model.@Nullable Simple wideModel, slimModel;

    public PadScreen(Level level, BlockPos pos){
        super(0, 0, 316, 224, level, pos);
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

    /**
     * The pad may be replaced by another block entity while its screen is open.
     */
    @Override
    protected @Nullable LaunchPadBlockEntity getObject(LaunchPadBlockEntity oldPad){
        return this.blockEntityLevel.getBlockEntity(this.blockEntityPos) instanceof LaunchPadBlockEntity pad ? pad : null;
    }

    @Override
    protected int width(LaunchPadBlockEntity pad){
        return switch(this.page){
            case MAIN -> 316;
            case ITEMS -> 192;
            case ANIMALS, MONSTERS, PLAYERS -> 294;
        };
    }

    @Override
    protected int height(LaunchPadBlockEntity pad){
        return switch(this.page){
            case MAIN -> pad.getPadType().isAdvanced() ? 236 : 224;
            case ITEMS -> 218;
            case ANIMALS, MONSTERS -> 213;
            case PLAYERS -> TILES_Y + this.playerRows * PLAYER_TILE_PITCH + 17;
        };
    }

    @Override
    protected void initialize(LaunchPadBlockEntity pad){
        this.shownTarget = pad.getPadType().isAdvanced() ? Math.clamp(pad.getData().activeTarget(), 0, pad.getPadType().targets() - 1) : 0;
        super.initialize(pad);
    }

    @Override
    protected void update(LaunchPadBlockEntity pad){
        // Another player may have cleared the target
        if(!this.data(pad).target(this.shownTarget).hasTarget())
            this.closeRename();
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
        if(this.scrollDragging || this.isOnScrollBar(mouseX, mouseY))
            return CursorTypes.pointingHand();
        for(Region region : this.regions){
            if(region.clickable() && region.contains(mouseX, mouseY))
                return CursorTypes.pointingHand();
        }
        return null;
    }

    /**
     * Tooltips are kept on the screen based on their position in the window, so they have to be placed in the window rather than in this widget.
     */
    @Override
    protected void renderTooltips(WidgetRenderContext context, int mouseX, int mouseY, LaunchPadBlockEntity pad){
        int offsetX = context.windowWidgetXOffset(), offsetY = context.windowWidgetYOffset();
        context.poseStack().pushPose();
        context.poseStack().translate(-offsetX, -offsetY, 0);
        super.renderTooltips(context, mouseX + offsetX, mouseY + offsetY, pad);
        context.poseStack().popPose();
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
    protected boolean mousePressed(int mouseX, int mouseY, int button, boolean hasBeenHandled, LaunchPadBlockEntity pad){
        this.dragX = mouseX;
        this.dragY = mouseY;
        hasBeenHandled = super.mousePressed(mouseX, mouseY, button, hasBeenHandled, pad);
        if(this.renameField != null && !this.renameField.isSelected())
            this.confirmRename(pad);
        if(hasBeenHandled)
            return true;
        if(this.page == Page.MAIN){
            if(this.preview.mousePressed(mouseX, mouseY, button))
                return true;
            if(button == InputConstants.MOUSE_BUTTON_LEFT && this.sliderEnabled && NeonGui.inside(mouseX, mouseY, this.sliderX, this.sliderY, this.sliderWidth, this.sliderHeight)){
                this.sliderDragging = true;
                this.setSliderFromMouse(pad, mouseX);
                return true;
            }
        }else if(button == InputConstants.MOUSE_BUTTON_LEFT && this.isOnScrollBar(mouseX, mouseY)){
            this.scrollDragging = true;
            this.setScrollFromMouse(mouseY);
            return true;
        }
        for(int i = this.regions.size() - 1; i >= 0; i--){
            Region region = this.regions.get(i);
            if(region.contains(mouseX, mouseY)){
                Runnable action = button == InputConstants.MOUSE_BUTTON_LEFT ? region.left() : button == InputConstants.MOUSE_BUTTON_RIGHT ? region.right() : null;
                if(action != null){
                    action.run();
                    return true;
                }
                return region.clickable();
            }
        }
        return false;
    }

    /**
     * Core Lib doesn't pass drags on to widgets, so this is called from frame to frame while a mouse button is held.
     */
    private void mouseDragged(int mouseX, int mouseY, double deltaX, double deltaY, LaunchPadBlockEntity pad){
        if(this.preview.isDragging())
            this.preview.mouseDragged(deltaX, deltaY);
        else if(this.sliderDragging)
            this.setSliderFromMouse(pad, mouseX);
        else if(this.scrollDragging)
            this.setScrollFromMouse(mouseY);
    }

    @Override
    protected boolean mouseReleased(int mouseX, int mouseY, int button, boolean hasBeenHandled, LaunchPadBlockEntity pad){
        this.preview.mouseReleased();
        this.sliderDragging = false;
        this.scrollDragging = false;
        return super.mouseReleased(mouseX, mouseY, button, hasBeenHandled, pad);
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
    protected boolean keyPressed(int keyCode, boolean hasBeenHandled, LaunchPadBlockEntity pad){
        if(!hasBeenHandled && this.renameField != null){
            if(keyCode == InputConstants.KEY_ESCAPE){
                this.closeRename();
                return true;
            }
            if(keyCode == InputConstants.KEY_RETURN || keyCode == InputConstants.KEY_NUMPADENTER){
                this.confirmRename(pad);
                return true;
            }
        }
        if(!hasBeenHandled && this.page != Page.MAIN && keyCode == InputConstants.KEY_ESCAPE){
            this.openPage(Page.MAIN);
            this.play(LaunchPadsSounds.SCREEN_OFF);
            return true;
        }
        boolean handled = super.keyPressed(keyCode, hasBeenHandled, pad);
        // Don't let the inventory key close the screen while typing
        if(!handled && this.isTyping() && Minecraft.getInstance().options.keyInventory.matches(keyCode, InputConstants.UNKNOWN.getValue()))
            return true;
        return handled;
    }

    private boolean isOnScrollBar(int mouseX, int mouseY){
        return this.page != Page.MAIN && this.page != Page.ITEMS && this.maxScrollRow > 0 && NeonGui.inside(mouseX, mouseY, SCROLL_X, TILES_Y, SCROLL_WIDTH, this.scrollHeight);
    }

    private boolean isTyping(){
        return (this.renameField != null && this.renameField.isSelected()) || (this.searchField != null && this.searchField.isSelected());
    }

    // Rendering

    @Override
    protected void render(WidgetRenderContext context, int mouseX, int mouseY, LaunchPadBlockEntity pad){
        if(this.dragging && (mouseX != this.dragX || mouseY != this.dragY)){
            this.mouseDragged(mouseX, mouseY, mouseX - this.dragX, mouseY - this.dragY, pad);
            this.dragX = mouseX;
            this.dragY = mouseY;
        }
        this.mouseX = mouseX;
        this.mouseY = mouseY;
        this.regions.clear();
        this.hoveredTile = null;
        this.sliderEnabled = false;
        GuiGraphics graphics = ((MutableWidgetRenderContext)context).guiGraphics();
        Font font = ClientUtils.getFontRenderer();
        PadData data = this.data(pad);
        NeonColor color = NeonColor.of(data.color());
        this.head(graphics, font, pad, data, color);
        switch(this.page){
            case MAIN -> {
                if(pad.getPadType().isAdvanced())
                    this.renderAdvanced(context, graphics, font, pad, data, color);
                else
                    this.renderPad(context, graphics, font, pad, data, color);
            }
            case ITEMS -> this.renderItems(graphics, font, pad, data, color);
            case ANIMALS, MONSTERS -> this.renderMobs(context, graphics, font, pad, data, color, this.page.kind);
            case PLAYERS -> this.renderPlayers(context, graphics, font, pad, data, color);
        }
        super.render(context, mouseX, mouseY, pad);
    }

    private boolean isHovered(int x, int y, int width, int height){
        return NeonGui.inside(this.mouseX, this.mouseY, x, y, width, height);
    }

    /**
     * The frame, the title and the buttons in the title bar.
     */
    private void head(GuiGraphics graphics, Font font, LaunchPadBlockEntity pad, PadData data, NeonColor color){
        int width = this.width(pad), height = this.height(pad);
        NeonGui.frame(graphics, 0, 0, width, height, color, pad.getPadType().isAdvanced());
        int titleX = 19;
        Component title = Component.translatable(pad.getPadType().translationKey());
        if(this.page.kind == null)
            NeonGui.dot(graphics, 8, 8, color);
        else{
            titleX = 23;
            title = Component.translatable("launchpads.screen.filter_title", Component.translatable(this.page.kind.translationKey()), data.target(this.shownTarget).displayName());
            this.iconButton(graphics, 6, 5, 13, 13, NeonGui.Icon.BACK, color, true, () -> {
                this.openPage(Page.MAIN);
                this.play(LaunchPadsSounds.SCREEN_OFF);
            }, Component.translatable("launchpads.screen.back"));
        }
        this.iconButton(graphics, width - 19, 5, 13, 13, NeonGui.Icon.CROSS, color, true, PadScreen::closeScreen, null);
        NeonGui.text(graphics, font, NeonGui.ellipsize(font, title, width - 24 - titleX), titleX, 8, NeonGui.core(color));
        graphics.fill(6, 20, width - 6, 21, NeonGui.LINE);
    }

    private void iconButton(GuiGraphics graphics, int x, int y, int width, int height, NeonGui.Icon icon, NeonColor color, boolean enabled, Runnable action, @Nullable Component tooltip){
        boolean hovered = enabled && this.isHovered(x, y, width, height);
        NeonGui.button(graphics, x, y, width, height, color, false, hovered);
        icon.drawCentered(graphics, x, y, width, height, hovered ? NeonGui.core(color) : NeonGui.INK);
        if(!enabled)
            NeonGui.greyOut(graphics, x, y, width, height);
        this.regions.add(new Region(x, y, width, height, enabled ? action : null, null, tooltip == null ? null : () -> this.wrap(tooltip)));
    }

    // Main pages

    private void renderPad(WidgetRenderContext context, GuiGraphics graphics, Font font, LaunchPadBlockEntity pad, PadData data, NeonColor color){
        // The target
        this.preview(context, graphics, font, pad, data, color, 7, 53, 190, 145);
        this.infoBar(graphics, font, pad, data, color, 7, 24, 190);
        this.aimRow(graphics, font, pad, data, color, 7, 201, 190);

        // What it launches and how
        int x = 202, width = 107;
        NeonGui.text(graphics, font, Component.translatable("launchpads.screen.launches"), x, 26, NeonGui.MUTED);
        int y = 37;
        for(EntityKind kind : EntityKind.values()){
            if(!KindFilters.isKindAllowedByConfig(kind))
                continue;
            this.kindButton(graphics, font, pad, data.target(0).filters(), kind, color, x, y, width);
            y += 19;
        }
        y += 5;
        NeonGui.text(graphics, font, Component.translatable("launchpads.screen.behaviour"), x, y, NeonGui.MUTED);
        y += 11;
        this.powerSetting(graphics, font, pad, data, color, x, y, width, 28);
        boolean shown = data.trajectory() != TrajectoryMode.OFF;
        Runnable toggle = () -> this.setTrajectory(pad, shown ? TrajectoryMode.OFF : TrajectoryMode.ACTIVE);
        this.setting(graphics, font, color, x, y + 30, width, 28, Component.translatable("launchpads.screen.show_trajectory"), Component.translatable(shown ? "launchpads.screen.on" : "launchpads.screen.off"),
            shown ? 1 : 0, 2, true, toggle, toggle, Component.translatable("launchpads.screen.show_trajectory.tooltip"));
        this.range(graphics, font, pad.getPadType(), x, y + 63, width);
    }

    private void renderAdvanced(WidgetRenderContext context, GuiGraphics graphics, Font font, LaunchPadBlockEntity pad, PadData data, NeonColor color){
        PadType type = pad.getPadType();
        int targets = Math.min(type.targets(), data.targets().size());
        this.shownTarget = Math.clamp(this.shownTarget, 0, Math.max(targets - 1, 0));

        // Settings of the whole pad
        int x = 7, width = 108, height = 34;
        NeonGui.text(graphics, font, Component.translatable("launchpads.screen.whole_pad"), x, 26, NeonGui.MUTED);
        int y = 37;
        TargetMode targetMode = data.targetMode();
        this.setting(graphics, font, color, x, y, width, height, Component.translatable("launchpads.screen.target_mode"), Component.translatable(targetMode.translationKey()),
            targetMode.ordinal(), TargetMode.values().length, true,
            () -> this.setTargetMode(pad, targetMode.next()), () -> this.setTargetMode(pad, targetMode.previous()),
            Component.translatable(targetMode.translationKey() + ".tooltip"));
        y += 36;
        boolean group = data.groupLaunch();
        Runnable toggleGroup = () -> this.setGroupLaunch(pad, data, !group);
        this.setting(graphics, font, color, x, y, width, height, Component.translatable("launchpads.screen.group_launch"), Component.translatable(group ? "launchpads.screen.on" : "launchpads.screen.off"),
            group ? 1 : 0, 2, true, toggleGroup, toggleGroup,
            Component.translatable("launchpads.screen.group_launch.tooltip", LaunchPadsConfig.groupLaunchMaxEntities.get(), LaunchPadsConfig.groupLaunchMaxPlayers.get()));
        y += 36;
        int delay = data.launchDelay(), delays = PadData.MAX_LAUNCH_DELAY + 1;
        this.setting(graphics, font, color, x, y, width, height, Component.translatable("launchpads.screen.launch_delay"), delayText(delay),
            delay, delays, true,
            () -> this.setLaunchDelay(pad, (delay + 1) % delays), () -> this.setLaunchDelay(pad, (delay + delays - 1) % delays),
            Component.translatable("launchpads.screen.launch_delay.tooltip"));
        y += 36;
        this.powerSetting(graphics, font, pad, data, color, x, y, width, height);
        y += 36;
        TrajectoryMode trajectory = data.trajectory();
        TrajectoryMode[] trajectories = TrajectoryMode.values();
        this.setting(graphics, font, color, x, y, width, height, Component.translatable("launchpads.screen.show_trajectory"), Component.translatable(trajectory.translationKey()),
            trajectory.ordinal(), trajectories.length, true,
            () -> this.setTrajectory(pad, trajectories[(trajectory.ordinal() + 1) % trajectories.length]),
            () -> this.setTrajectory(pad, trajectories[(trajectory.ordinal() + trajectories.length - 1) % trajectories.length]),
            Component.translatable("launchpads.screen.show_trajectory.tooltip"));
        this.range(graphics, font, type, x, 221, width);

        // The open target, with a tab per target on top
        int panelX = 120, panelY = 41, panelWidth = 189;
        NeonGui.outline(graphics, panelX, panelY, panelWidth, 188, NeonGui.core(color));
        for(int i = 0; i < targets; i++){
            int from = Math.round(i * (panelWidth + 2) / (float)targets), to = Math.round((i + 1) * (panelWidth + 2) / (float)targets) - 2;
            this.tab(graphics, font, pad, data, color, i, panelX + from, panelY, to - from);
        }
        x = panelX + 5;
        width = panelWidth - 10;
        this.preview(context, graphics, font, pad, data, color, x, 75, width, 70);
        this.infoBar(graphics, font, pad, data, color, x, 46, width);
        this.aimRow(graphics, font, pad, data, color, x, 148, width);
        int index = 0;
        for(EntityKind kind : EntityKind.values()){
            if(!KindFilters.isKindAllowedByConfig(kind))
                continue;
            this.kindButton(graphics, font, pad, data.target(this.shownTarget).filters(), kind, color, x + 91 * (index % 2), 169 + 19 * (index / 2), 88);
            index++;
        }
    }

    /**
     * The tab of a target: its number, its block and a dot when it's the active one. The open tab is one with the panel below.
     */
    private void tab(GuiGraphics graphics, Font font, LaunchPadBlockEntity pad, PadData data, NeonColor color, int index, int x, int bottom, int width){
        TargetSlot slot = data.target(index);
        boolean open = index == this.shownTarget;
        int y = open ? bottom - 19 : bottom - 17, height = bottom - y;
        boolean hovered = this.isHovered(x, y, width, height);
        if(open){
            int core = NeonGui.core(color);
            graphics.fill(x, y, x + width, y + 2, core);
            graphics.fill(x, y, x + 1, bottom + 1, core);
            graphics.fill(x + width - 1, y, x + width, bottom + 1, core);
            graphics.fill(x + 1, bottom, x + width - 1, bottom + 1, NeonGui.opaque(NeonGui.BACKGROUND));
        }else{
            graphics.fill(x, y, x + width, bottom, NeonGui.BUTTON);
            int edge = hovered ? NeonGui.glow(color) : NeonGui.LINE;
            graphics.fill(x, y, x + width, y + 1, edge);
            graphics.fill(x, y, x + 1, bottom, edge);
            graphics.fill(x + width - 1, y, x + width, bottom, edge);
        }

        boolean hasTarget = slot.hasTarget();
        boolean active = hasTarget && index == data.activeTarget();
        int contentY = bottom - 17;
        NeonGui.text(graphics, font, Component.literal(Integer.toString(index + 1)), x + 5, contentY + 5, open ? NeonGui.core(color) : hovered ? NeonGui.INK : NeonGui.MUTED);
        if(hasTarget){
            graphics.renderItem(NeonGui.blockIcon(slot.block()), x + 14, contentY + 1);
            if(active)
                NeonGui.Icon.ACTIVE.draw(graphics, x + width - 10, contentY + 6, NeonGui.core(color));
        }else
            NeonGui.text(graphics, font, Component.literal("+"), x + 19, contentY + 5, NeonGui.MUTED);

        Runnable select = () -> this.selectTab(pad, index);
        // The panel below already says that the open tab has no target
        this.regions.add(new Region(x, y, width, height, select, select, open && !hasTarget ? null : () -> this.titled(color, hasTarget ? slot.displayName() : Component.translatable("launchpads.target.none"),
            active ? Component.translatable("launchpads.screen.active_target.tooltip") : hasTarget ? null : Component.translatable("launchpads.screen.empty_target.tooltip"))));
    }

    private void preview(WidgetRenderContext context, GuiGraphics graphics, Font font, LaunchPadBlockEntity pad, PadData data, NeonColor color, int x, int y, int width, int height){
        NeonGui.outline(graphics, x, y, width, height, NeonGui.LINE);
        this.preview.render(context, graphics, font, x + 1, y + 1, width - 2, height - 2, pad, data.target(this.shownTarget), pad.getCheck(this.shownTarget), this.isArcPending(pad, this.shownTarget), color, context.partialTicks());
    }

    /**
     * The target's block, name, position, flight time and whether it can be reached, with the buttons to rename and clear it.
     */
    private void infoBar(GuiGraphics graphics, Font font, LaunchPadBlockEntity pad, PadData data, NeonColor color, int x, int y, int width){
        TargetSlot slot = data.target(this.shownTarget);
        graphics.fill(x, y, x + width, y + INFO_HEIGHT, NeonGui.DARK);
        NeonGui.outline(graphics, x, y, width, INFO_HEIGHT, NeonGui.LINE);
        if(slot.pos().isEmpty()){
            NeonGui.text(graphics, font, Component.translatable("launchpads.target.none"), x + 6, y + 5, NeonGui.INK);
            NeonGui.text(graphics, font, NeonGui.ellipsize(font, Component.translatable("launchpads.screen.no_target.hint"), width - 12), x + 6, y + 14, NeonGui.MUTED);
            return;
        }

        graphics.renderItem(NeonGui.blockIcon(slot.block()), x + 5, y + 5);
        int right = x + width - 20;
        if(this.renameField != null){
            this.iconButton(graphics, right, y + 6, 14, 14, NeonGui.Icon.CHECK, color, true, () -> this.confirmRename(pad), Component.translatable("launchpads.screen.rename.save"));
            return;
        }
        this.iconButton(graphics, right, y + 6, 14, 14, NeonGui.Icon.TRASH, color, true, () -> this.clearTarget(pad), Component.translatable("launchpads.screen.clear.tooltip"));
        if(pad.getPadType().isAdvanced()){
            right -= 16;
            this.iconButton(graphics, right, y + 6, 14, 14, NeonGui.Icon.PENCIL, color, true, () -> this.openRename(pad), Component.translatable("launchpads.screen.rename.tooltip"));
        }
        right -= 4;

        boolean reachable = this.preview.isReachable();
        NeonGui.Icon mark = reachable ? NeonGui.Icon.CHECK : NeonGui.Icon.BAD;
        mark.drawCentered(graphics, right - mark.width(), y, mark.width(), INFO_HEIGHT, reachable ? NeonGui.OK : NeonGui.BAD);
        int textX = x + 26;
        NeonGui.text(graphics, font, NeonGui.ellipsize(font, slot.displayName(), right - 12 - textX), textX, y + 5, NeonGui.INK);
        BlockPos pos = slot.pos().get().pos();
        Component coordinates = Component.translatable("launchpads.screen.target_coordinates", pos.getX(), pos.getY(), pos.getZ());
        double time = this.preview.flightTime();
        Component flight = time < 0 ? null : Component.translatable("launchpads.aim.flight", String.format(Locale.ROOT, "%.1f", time / 20));
        Component line = flight == null ? coordinates : Component.translatable("launchpads.aim.line", coordinates, flight);
        NeonGui.text(graphics, font, font.width(line) <= right - textX ? line : NeonGui.ellipsize(font, coordinates, right - textX), textX, y + 14, NeonGui.MUTED);

        this.regions.add(new Region(x, y, right - x, INFO_HEIGHT, null, null, () -> {
            List<Component> lines = this.titled(color, slot.displayName(), coordinates);
            if(flight != null)
                lines.add(flight);
            lines.add(this.preview.shownCheck().statusText(pad.getPadType()).copy().withColor(reachable ? NeonGui.OK : NeonGui.BAD));
            return lines;
        }));
    }

    /**
     * The arc height slider, with the button to pick a target behind it.
     */
    private void aimRow(GuiGraphics graphics, Font font, LaunchPadBlockEntity pad, PadData data, NeonColor color, int x, int y, int width){
        TargetSlot slot = data.target(this.shownTarget);
        boolean hasTarget = slot.hasTarget();
        Component pick = Component.translatable("launchpads.screen.pick");
        int pickWidth = font.width(pick) + 11;
        int pickX = x + width - pickWidth;

        int min = TargetSlot.MIN_ARC_HEIGHT, max = Math.max(pad.getPadType().maxArcHeight(), min + 1);
        int arc = Math.clamp(slot.arcHeight(), min, max);
        this.sliderX = x;
        this.sliderY = y;
        this.sliderWidth = pickX - 3 - x;
        this.sliderHeight = 18;
        this.sliderEnabled = hasTarget;
        boolean sliderHovered = hasTarget && (this.sliderDragging || this.isHovered(x, y, this.sliderWidth, 18));
        NeonGui.slider(graphics, font, x, y, this.sliderWidth, (arc - min) / (float)(max - min), Component.translatable("launchpads.screen.arc_height"), Component.literal(Integer.toString(arc)), color, sliderHovered);
        if(!hasTarget)
            NeonGui.greyOut(graphics, x, y, this.sliderWidth, 18);
        this.regions.add(new Region(x, y, this.sliderWidth, 18, null, null,
            () -> this.wrap(Component.translatable(hasTarget ? "launchpads.screen.arc_height.tooltip" : "launchpads.screen.arc_height.no_target"))));

        NeonGui.primaryButton(graphics, pickX, y, pickWidth, 18, color, this.isHovered(pickX, y, pickWidth, 18));
        NeonGui.centered(graphics, font, pick, pickX, pickWidth, NeonGui.middle(y, 18) + 1, NeonGui.PRIMARY_TEXT);
        this.regions.add(new Region(pickX, y, pickWidth, 18, () -> AimMode.start(pad, this.shownTarget), null,
            () -> this.wrap(Component.translatable("launchpads.screen.pick.tooltip", Minecraft.getInstance().options.keyAttack.getTranslatedKeyMessage()))));
    }

    /**
     * A kind's toggle, with the button that opens its filter page behind it.
     */
    private void kindButton(GuiGraphics graphics, Font font, LaunchPadBlockEntity pad, KindFilters filters, EntityKind kind, NeonColor color, int x, int y, int width){
        boolean on = filters.has(kind);
        int toggleWidth = kind.hasFilter() ? width - 16 : width;
        NeonGui.button(graphics, x, y, toggleWidth, 18, color, on, this.isHovered(x, y, toggleWidth, 18));
        graphics.renderItem(this.kindIcon(kind), x + 4, y + 1);
        if(on)
            graphics.fill(x + 1, y + 1, x + 3, y + 17, NeonGui.core(color));
        else{
            // Above the item, which is drawn with depth
            graphics.pose().pushPose();
            graphics.pose().translate(0, 0, 200);
            graphics.fill(x + 4, y + 1, x + 20, y + 17, NeonGui.fade(NeonGui.BUTTON, 0.6f));
            graphics.pose().popPose();
        }
        Component name = Component.translatable(kind.translationKey());
        NeonGui.text(graphics, font, NeonGui.ellipsize(font, name, toggleWidth - 24), x + 22, NeonGui.middle(y, 18) + 1, on ? NeonGui.INK : NeonGui.MUTED);
        Runnable toggle = () -> this.toggleKind(pad, filters, kind);
        this.regions.add(new Region(x, y, toggleWidth, 18, toggle, toggle, () -> {
            List<Component> lines = this.titled(color, name, kind == EntityKind.OTHER ? Component.translatable("launchpads.screen.other.tooltip") : null);
            lines.add(launchedText(on));
            return lines;
        }));
        if(!kind.hasFilter())
            return;
        int filterX = x + toggleWidth + 1;
        boolean hovered = this.isHovered(filterX, y, 15, 18);
        boolean filtered = isFiltered(filters, kind);
        NeonGui.button(graphics, filterX, y, 15, 18, color, filtered, hovered);
        NeonGui.Icon.FUNNEL.drawCentered(graphics, filterX, y, 15, 18, filtered || hovered ? NeonGui.core(color) : NeonGui.MUTED);
        this.regions.add(new Region(filterX, y, 15, 18, () -> {
            this.openPage(Page.of(kind));
            this.play(LaunchPadsSounds.SCREEN_ON);
        }, null, () -> this.titled(color, Component.translatable("launchpads.screen.filter." + kind.getSerializedName() + ".tooltip"), filterText(filters, kind))));
    }

    private void toggleKind(LaunchPadBlockEntity pad, KindFilters filters, EntityKind kind){
        boolean on = filters.has(kind);
        this.setFilters(pad, filters.withKind(kind, !on));
        this.play(on ? LaunchPadsSounds.SCREEN_OFF : LaunchPadsSounds.SCREEN_ON);
    }

    private static Component launchedText(boolean launched){
        return Component.translatable(launched ? "launchpads.screen.launched" : "launchpads.screen.not_launched").withColor(launched ? NeonGui.OK : NeonGui.BAD);
    }

    private static int filterSize(KindFilters filters, EntityKind kind){
        return switch(kind){
            case PLAYERS -> filters.players().players().size();
            case ANIMALS, MONSTERS -> filters.mobFilter(kind).types().size();
            case ITEMS -> (int)filters.items().slots().stream().filter(Optional::isPresent).count();
            case OTHER -> 0;
        };
    }

    private static boolean isFiltered(KindFilters filters, EntityKind kind){
        return filterSize(filters, kind) > 0;
    }

    /**
     * What a kind's filter lets through, in words.
     */
    private static Component filterText(KindFilters filters, EntityKind kind){
        int size = filterSize(filters, kind);
        if(size == 0)
            return Component.translatable("launchpads.screen.launches_all." + kind.getSerializedName());
        boolean deny = switch(kind){
            case PLAYERS -> filters.players().deny();
            case ANIMALS, MONSTERS -> filters.mobFilter(kind).deny();
            case ITEMS -> filters.items().deny();
            case OTHER -> false;
        };
        return Component.translatable(deny ? "launchpads.screen.launches_but" : "launchpads.screen.launches_only", size);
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

    private void powerSetting(GuiGraphics graphics, Font font, LaunchPadBlockEntity pad, PadData data, NeonColor color, int x, int y, int width, int height){
        // The redstone target modes use the signal themselves
        boolean redstone = data.targetMode().usesRedstone();
        PowerMode power = redstone ? PowerMode.ALWAYS_ON : data.power();
        this.setting(graphics, font, color, x, y, width, height, Component.translatable("launchpads.screen.power"), Component.translatable(power.translationKey()),
            power.ordinal(), PowerMode.values().length, !redstone,
            () -> this.setPower(pad, power.next()), () -> this.setPower(pad, power.previous()),
            Component.translatable(redstone ? "launchpads.screen.power.redstone.tooltip" : power.translationKey() + ".tooltip"));
    }

    /**
     * A setting with a few options. The left arrow and right-click go to the previous option, a click anywhere else to the next.
     */
    private void setting(GuiGraphics graphics, Font font, NeonColor color, int x, int y, int width, int height, Component label, Component value, int index, int count, boolean enabled,
                         Runnable next, Runnable previous, Component description){
        int arrowWidth = 12;
        int side = !enabled || !this.isHovered(x, y, width, height) ? 0 : this.mouseX < x + arrowWidth ? -1 : 1;
        NeonGui.selector(graphics, font, x, y, width, height, label, value, index, count, color, side);
        Supplier<List<Component>> tooltip = () -> this.titled(color, value, description);
        if(enabled){
            this.regions.add(new Region(x, y, arrowWidth, height, previous, previous, tooltip));
            this.regions.add(new Region(x + arrowWidth, y, width - arrowWidth, height, next, previous, tooltip));
        }else{
            NeonGui.greyOut(graphics, x, y, width, height);
            this.regions.add(new Region(x, y, width, height, null, null, tooltip));
        }
    }

    private void range(GuiGraphics graphics, Font font, PadType type, int x, int y, int width){
        NeonGui.text(graphics, font, NeonGui.ellipsize(font, Component.translatable("launchpads.screen.range", type.range()), width), x, y, NeonGui.MUTED);
        this.regions.add(new Region(x, y - 1, width, 9, null, null, () -> this.wrap(Component.translatable("launchpads.screen.range.tooltip", type.range(), type.verticalRange()))));
    }

    // Items page

    private void renderItems(GuiGraphics graphics, Font font, LaunchPadBlockEntity pad, PadData data, NeonColor color){
        KindFilters filters = data.target(this.shownTarget).filters();
        ItemFilter items = filters.items();

        // Filter slots
        NeonGui.text(graphics, font, Component.translatable("launchpads.screen.item_list"), 7, 26, NeonGui.MUTED);
        for(int i = 0; i < ItemFilter.SLOTS; i++){
            int x = 7 + 20 * i, y = ITEM_SLOTS_Y;
            Optional<ItemStackTemplate> template = items.slots().get(i);
            NeonGui.slot(graphics, x, y, color, template.isPresent(), template.isPresent() && this.isHovered(x, y, 18, 18));
            if(template.isEmpty()){
                this.regions.add(new Region(x, y, 18, 18, null, null, () -> this.wrap(Component.translatable("launchpads.screen.empty_slot.tooltip"))));
                continue;
            }
            ItemStack stack = template.get().create();
            graphics.renderItem(stack, x + 1, y + 1);
            int index = i;
            Runnable remove = () -> {
                this.setFilters(pad, filters.withItems(items.withSlot(index, Optional.empty())));
                this.play(LaunchPadsSounds.SCREEN_OFF);
            };
            this.regions.add(new Region(x, y, 18, 18, remove, remove, () -> this.itemTooltip(stack, "launchpads.screen.item.remove")));
        }

        // How the list is used
        this.filterButtons(graphics, font, color, EntityKind.ITEMS, 58, 57, 178, items.isEmpty(), items.deny(),
            () -> this.setFilters(pad, filters.withItems(items.cleared())),
            deny -> this.setFilters(pad, filters.withItems(items.withDeny(deny))));
        this.checkbox(graphics, font, color, 7, 79, "launchpads.screen.match_components", items.matchComponents(),
            () -> this.setFilters(pad, filters.withItems(items.withMatchComponents(!items.matchComponents()))));
        this.checkbox(graphics, font, color, 7, 92, "launchpads.screen.match_tags", items.matchTags(),
            () -> this.setFilters(pad, filters.withItems(items.withMatchTags(!items.matchTags()))));

        // Inventory
        Player player = Minecraft.getInstance().player;
        if(player == null)
            return;
        boolean full = items.slots().stream().allMatch(Optional::isPresent);
        NeonGui.text(graphics, font, Component.translatable("launchpads.screen.your_inventory"), 7, 108, NeonGui.MUTED);
        NeonGui.rightAligned(graphics, font, Component.translatable(full ? "launchpads.screen.list_full" : "launchpads.screen.click_to_add"), 185, 108, full ? NeonGui.WARNING : NeonGui.MUTED);
        for(int slot = 0; slot < 36; slot++){
            int x = 7 + 20 * (slot % 9);
            int y = slot < 9 ? 181 : 119 + 20 * (slot / 9 - 1);
            ItemStack stack = player.getInventory().getItem(slot);
            boolean contained = !stack.isEmpty() && items.contains(stack);
            NeonGui.slot(graphics, x, y, color, contained, !stack.isEmpty() && this.isHovered(x, y, 18, 18));
            if(stack.isEmpty())
                continue;
            graphics.renderItem(stack, x + 1, y + 1);
            ItemStack copy = stack.copy();
            Runnable toggle = () -> this.toggleItem(pad, filters, items, copy);
            this.regions.add(new Region(x, y, 18, 18, toggle, toggle,
                () -> this.itemTooltip(copy, contained ? "launchpads.screen.item.remove" : full ? "launchpads.screen.list_full" : "launchpads.screen.item.add")));
        }
        this.foot(graphics, font, pad, filters, EntityKind.ITEMS, items.isEmpty(), 192, 204);
    }

    private List<Component> itemTooltip(ItemStack stack, String action){
        List<Component> lines = new ArrayList<>(Screen.getTooltipFromItem(Minecraft.getInstance(), stack));
        lines.add(Component.translatable(action).withColor(NeonGui.MUTED));
        return lines;
    }

    private void checkbox(GuiGraphics graphics, Font font, NeonColor color, int x, int y, String key, boolean on, Runnable action){
        Component label = Component.translatable(key);
        int width = 13 + font.width(label);
        NeonGui.checkbox(graphics, font, x, y, label, color, on, this.isHovered(x, y - 1, width, 11));
        this.regions.add(new Region(x, y - 1, width, 11, this.toggled(action, !on), null, () -> this.titled(color, label, Component.translatable(key + ".tooltip"))));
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
            slots.add(new int[]{7 + 20 * i, ITEM_SLOTS_Y, 18, 18});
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
        this.setFilters(pad, filters.withItems(items.withSlot(slot, Optional.of(ItemStackTemplate.fromNonEmptyStack(stack.copyWithCount(1))))));
        this.play(LaunchPadsSounds.SCREEN_ON);
    }

    // Mob pages

    private void renderMobs(WidgetRenderContext context, GuiGraphics graphics, Font font, LaunchPadBlockEntity pad, PadData data, NeonColor color, EntityKind kind){
        KindFilters filters = data.target(this.shownTarget).filters();
        MobFilter filter = filters.mobFilter(kind);
        this.filterButtons(graphics, font, color, kind, 24, 100, 280, filter.types().isEmpty(), filter.deny(),
            () -> this.setFilters(pad, filters.withMobFilter(kind, filter.cleared())),
            deny -> this.setFilters(pad, filters.withMobFilter(kind, filter.withDeny(deny))));

        // Catalog
        String search = this.search.trim().toLowerCase(Locale.ROOT);
        List<MobEntry> shown = new ArrayList<>();
        for(MobEntry entry : this.catalog(kind, pad.getLevel())){
            if(search.isEmpty() || entry.name().getString().toLowerCase(Locale.ROOT).contains(search) || entry.id().toString().contains(search))
                shown.add(entry);
        }
        this.scrollBar(graphics, color, (shown.size() + TILE_COLUMNS - 1) / TILE_COLUMNS, MOB_ROWS, MOB_ROWS * MOB_TILE_PITCH - 2);
        if(shown.isEmpty())
            NeonGui.centered(graphics, font, Component.translatable("launchpads.screen.nothing_found"), 7, 280, 120, NeonGui.MUTED);
        float partialTicks = context.partialTicks();

        // Frames and models first, then the dimming and the marks on top
        List<Runnable> overlays = new ArrayList<>();
        for(int i = 0; i < TILE_COLUMNS * MOB_ROWS; i++){
            int index = this.scrollRow * TILE_COLUMNS + i;
            if(index >= shown.size())
                break;
            MobEntry entry = shown.get(index);
            int x = 7 + TILE_PITCH * (i % TILE_COLUMNS), y = TILES_Y + MOB_TILE_PITCH * (i / TILE_COLUMNS);
            boolean selected = filter.types().contains(entry.id());
            boolean launched = filter.allows(entry.mob().getType());
            this.tile(graphics, color, entry.id(), x, y, MOB_TILE_PITCH - 2, 40, selected, filter.deny(), launched, overlays);
            this.submitMob(context, entry.mob(), x + 2, y + 2, TILE_WIDTH - 4, 40, this.angle(entry.id(), partialTicks));
            List<FormattedCharSequence> lines = font.split(entry.name(), TILE_WIDTH - 4);
            int textColor = selected ? NeonGui.core(color) : launched ? NeonGui.INK : NeonGui.MUTED;
            for(int line = 0; line < Math.min(lines.size(), 2); line++)
                NeonGui.centered(graphics, font, lines.get(line), x + 2, TILE_WIDTH - 4, y + (lines.size() == 1 ? 49 : 45 + 9 * line), textColor);
            Runnable toggle = this.toggled(() -> this.setFilters(pad, filters.withMobFilter(kind, filter.toggled(entry.id()))), !selected);
            this.regions.add(new Region(x, y, TILE_WIDTH, MOB_TILE_PITCH - 2, toggle, toggle, () -> this.tileTooltip(color, entry.name(), launched && filters.has(kind), selected)));
        }
        overlays.forEach(Runnable::run);
        this.foot(graphics, font, pad, filters, kind, filter.types().isEmpty(), 294, 200);
    }

    /**
     * The frame and the lit background of a mob or player, with a mark once it's selected. What isn't launched is dimmed.
     */
    private void tile(GuiGraphics graphics, NeonColor color, Object key, int x, int y, int height, int viewHeight, boolean selected, boolean deny, boolean launched, List<Runnable> overlays){
        boolean hovered = this.isHovered(x, y, TILE_WIDTH, height);
        if(hovered)
            this.hoveredTile = key;
        NeonGui.button(graphics, x, y, TILE_WIDTH, height, color, selected, hovered);
        NeonGui.view(graphics, x + 2, y + 2, TILE_WIDTH - 4, viewHeight);
        overlays.add(() -> {
            if(!launched)
                graphics.fill(x + 2, y + 2, x + TILE_WIDTH - 2, y + 2 + viewHeight, NeonGui.fade(NeonGui.DARK, 0.6f));
            if(selected){
                int markX = x + TILE_WIDTH - 14, markColor = deny ? NeonGui.BAD : NeonGui.core(color);
                graphics.fill(markX, y + 2, markX + 12, y + 13, NeonGui.DARK);
                (deny ? NeonGui.Icon.BAD : NeonGui.Icon.CHECK).drawCentered(graphics, markX, y + 2, 12, 11, markColor);
            }
        });
    }

    private List<Component> tileTooltip(NeonColor color, Component name, boolean launched, boolean selected){
        List<Component> lines = this.titled(color, name, null);
        lines.add(launchedText(launched));
        lines.add(Component.translatable(selected ? "launchpads.screen.tile.remove" : "launchpads.screen.tile.add").withColor(NeonGui.MUTED));
        return lines;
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

    private void submitMob(WidgetRenderContext context, Mob mob, int x, int y, int width, int height, float angle){
        EntityRenderDispatcher dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
        EntityRenderer<? super Mob,?> renderer;
        EntityRenderState created;
        try{
            renderer = dispatcher.getRenderer(mob);
            created = renderer.createRenderState(mob, 1.0f);
        }catch(Exception e){
            LaunchPads.LOGGER.debug("Could not render {} in the filter screen", mob.getType(), e);
            return;
        }
        EntityRenderState state = created;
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
        ModelBounds bounds = this.mobBounds.computeIfAbsent(mob.getType(), type -> this.measure(dispatcher, renderer, state));
        float middle = bounds.isEmpty() ? state.boundingBoxHeight / 2 : bounds.middle();
        float radius = Math.max(bounds.isEmpty() ? state.boundingBoxWidth / 2 : bounds.radius(), 0.1f);
        // The view looks down a little, which adds some of the depth to the height
        float seenHeight = Math.max(bounds.isEmpty() ? state.boundingBoxHeight : bounds.height(), 0.1f) + 2 * radius * (float)Math.sin(MOB_TILT);
        float scale = Math.min(Math.min((height - 4) / seenHeight, (width - 4) / (2 * radius)), 32);
        GuiFeatures.submit(context, x, y, width, height, (pose, bufferSource) -> {
            Lighting.setupForEntityInInventory();
            pose.translate(width / 2f, height / 2f, 0);
            pose.scale(scale, scale, scale);
            Quaternionf tilt = new Quaternionf().rotateX(-MOB_TILT);
            pose.mulPose(new Quaternionf().rotateZ((float)Math.PI).mul(tilt));
            pose.translate(0, -middle, 0);
            dispatcher.overrideCameraOrientation(tilt.conjugate(new Quaternionf()).rotateY((float)Math.PI));
            try{
                drawState(renderer, state, pose, bufferSource);
            }catch(Exception e){
                LaunchPads.LOGGER.debug("Could not render {} in the filter screen", mob.getType(), e);
            }
        });
    }

    private ModelBounds measure(EntityRenderDispatcher dispatcher, EntityRenderer<?,?> renderer, EntityRenderState state){
        ModelBounds bounds = new ModelBounds();
        dispatcher.overrideCameraOrientation(new Quaternionf());
        try{
            drawState(renderer, state, new PoseStack(), bounds);
        }catch(Exception e){
            LaunchPads.LOGGER.debug("Could not measure a mob for the filter screen", e);
        }
        return bounds;
    }

    /**
     * This version's dispatcher only draws entities, which would read the changed render state from the entity again, so the renderer
     * gets the state directly. No shadow is drawn this way.
     */
    @SuppressWarnings("unchecked")
    private static <S extends EntityRenderState> void drawState(EntityRenderer<?,S> renderer, EntityRenderState state, PoseStack pose, MultiBufferSource bufferSource){
        S typed = (S)state;
        Vec3 offset = renderer.getRenderOffset(typed);
        pose.pushPose();
        pose.translate(offset.x, offset.y, offset.z);
        renderer.render(typed, pose, bufferSource, 15728880);
        pose.popPose();
    }

    // Players page

    private void renderPlayers(WidgetRenderContext context, GuiGraphics graphics, Font font, LaunchPadBlockEntity pad, PadData data, NeonColor color){
        KindFilters filters = data.target(this.shownTarget).filters();
        PlayerFilter filter = filters.players();
        this.filterButtons(graphics, font, color, EntityKind.PLAYERS, 24, 100, 280, filter.players().isEmpty(), filter.deny(),
            () -> this.setFilters(pad, filters.withPlayers(filter.cleared())),
            deny -> this.setFilters(pad, filters.withPlayers(filter.withDeny(deny))));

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
        int rows = (tiles.size() + TILE_COLUMNS - 1) / TILE_COLUMNS;
        this.scrollBar(graphics, color, rows, this.playerRows, this.playerRows * PLAYER_TILE_PITCH - 2);
        if(tiles.isEmpty())
            NeonGui.centered(graphics, font, Component.translatable("launchpads.screen.nothing_found"), 7, 280, TILES_Y + 32, NeonGui.MUTED);
        float partialTicks = context.partialTicks();

        List<Runnable> overlays = new ArrayList<>();
        for(int i = 0; i < TILE_COLUMNS * this.playerRows; i++){
            int index = this.scrollRow * TILE_COLUMNS + i;
            if(index >= tiles.size())
                break;
            PlayerTile tile = tiles.get(index);
            int x = 7 + TILE_PITCH * (i % TILE_COLUMNS), y = TILES_Y + PLAYER_TILE_PITCH * (i / TILE_COLUMNS);
            boolean launched = filter.allows(tile.uuid());
            this.tile(graphics, color, tile.uuid(), x, y, PLAYER_TILE_PITCH - 2, 46, tile.selected(), filter.deny(), launched, overlays);
            this.submitPlayer(context, tile.uuid(), x + 2, y + 2, TILE_WIDTH - 4, 46, this.angle(tile.uuid(), partialTicks));
            Component name = Component.literal(tile.name());
            NeonGui.centered(graphics, font, NeonGui.ellipsize(font, name, TILE_WIDTH - 4), x, TILE_WIDTH, y + 51, tile.selected() ? NeonGui.core(color) : launched ? NeonGui.INK : NeonGui.MUTED);
            NeonGui.centered(graphics, font, Component.translatable(tile.online() ? "launchpads.screen.online" : "launchpads.screen.offline"), x, TILE_WIDTH, y + 61, tile.online() ? NeonGui.OK : NeonGui.MUTED);
            Runnable toggle = this.toggled(() -> this.setFilters(pad, filters.withPlayers(filter.toggled(tile.uuid(), tile.name()))), !tile.selected());
            this.regions.add(new Region(x, y, TILE_WIDTH, PLAYER_TILE_PITCH - 2, toggle, toggle, () -> this.tileTooltip(color, name, launched && filters.has(EntityKind.PLAYERS), tile.selected())));
        }
        overlays.forEach(Runnable::run);
        this.foot(graphics, font, pad, filters, EntityKind.PLAYERS, filter.players().isEmpty(), 294, this.height(pad) - 13);

        // Room for a second row from the next frame on. It never shrinks while the page is open, so nothing jumps while typing
        if(rows > this.playerRows)
            this.playerRows = Math.min(rows, MAX_PLAYER_ROWS);
    }

    private void submitPlayer(WidgetRenderContext context, UUID uuid, int x, int y, int width, int height, float angle){
        PlayerProfileCache.Skin skin = PlayerProfileCache.get(true).getSkinOrDefault(uuid);
        Model.Simple model = this.playerModel(skin.modelType() == PlayerProfileCache.Skin.ModelType.SLIM);
        float scale = (height - 4) / 2f;
        GuiFeatures.submit(context, x, y, width, height, (pose, bufferSource) -> {
            Lighting.setupForEntityInInventory();
            pose.translate(width / 2f, height / 2f, 0);
            pose.scale(scale, scale, scale);
            pose.mulPose(Axis.XP.rotation(0.25f));
            pose.mulPose(Axis.YP.rotationDegrees(angle));
            pose.translate(0, -0.5f, 0);
            model.renderToBuffer(pose, bufferSource.getBuffer(model.renderType(skin.body())), 15728880, OverlayTexture.NO_OVERLAY);
        });
    }

    private Model.Simple playerModel(boolean slim){
        if(slim){
            if(this.slimModel == null)
                this.slimModel = new Model.Simple(Minecraft.getInstance().getEntityModels().bakeLayer(ModelLayers.PLAYER_SLIM), RenderType::entityTranslucent);
            return this.slimModel;
        }
        if(this.wideModel == null)
            this.wideModel = new Model.Simple(Minecraft.getInstance().getEntityModels().bakeLayer(ModelLayers.PLAYER), RenderType::entityTranslucent);
        return this.wideModel;
    }

    // Filter page parts

    /**
     * The choice between launching all of the kind, an allow list and a deny list. Exactly one is lit.
     */
    private void filterButtons(GuiGraphics graphics, Font font, NeonColor color, EntityKind kind, int y, int allWidth, int width, boolean empty, boolean deny, Runnable clear, Consumer<Boolean> setDeny){
        boolean all = empty && !this.listChosen;
        this.labelButton(graphics, font, color, 7, y, allWidth, Component.translatable("launchpads.screen.all." + kind.getSerializedName()), all, () -> {
            if(all)
                return;
            this.listChosen = false;
            if(!empty)
                clear.run();
            this.play(LaunchPadsSounds.SCREEN_ON);
        }, "launchpads.screen.all.tooltip");
        int x = 7 + allWidth + 3, half = (width - allWidth - 6) / 2, denyX = x + half + 3;
        for(boolean side : new boolean[]{false, true}){
            String key = side ? "launchpads.screen.deny_list" : "launchpads.screen.allow_list";
            this.labelButton(graphics, font, color, side ? denyX : x, y, side ? 7 + width - denyX : half, Component.translatable(key), !all && deny == side, () -> {
                if(!all && deny == side)
                    return;
                this.listChosen = true;
                if(deny != side)
                    setDeny.accept(side);
                this.play(LaunchPadsSounds.SCREEN_ON);
            }, key + ".tooltip");
        }
    }

    private void labelButton(GuiGraphics graphics, Font font, NeonColor color, int x, int y, int width, Component label, boolean on, Runnable action, String tooltipKey){
        boolean hovered = this.isHovered(x, y, width, 16);
        NeonGui.button(graphics, x, y, width, 16, color, on, hovered);
        NeonGui.centered(graphics, font, NeonGui.ellipsize(font, label, width - 4), x, width, y + 5, on ? NeonGui.core(color) : hovered ? NeonGui.INK : NeonGui.MUTED);
        this.regions.add(new Region(x, y, width, 16, action, null, () -> this.wrap(Component.translatable(tooltipKey))));
    }

    /**
     * What the filter does right now, or that the kind is switched off altogether, with a click to switch it on.
     */
    private void foot(GuiGraphics graphics, Font font, LaunchPadBlockEntity pad, KindFilters filters, EntityKind kind, boolean empty, int width, int y){
        boolean on = filters.has(kind);
        Component text = on ? empty && this.listChosen ? Component.translatable("launchpads.screen.list_empty." + kind.getSerializedName()) : filterText(filters, kind) : Component.translatable("launchpads.screen.kind_off", Component.translatable(kind.translationKey()));
        boolean hovered = !on && this.isHovered(7, y - 2, width - 14, 11);
        NeonGui.text(graphics, font, NeonGui.ellipsize(font, text, width - 14), 7, y, on ? NeonGui.MUTED : hovered ? NeonGui.INK : NeonGui.WARNING);
        if(!on)
            this.regions.add(new Region(7, y - 2, width - 14, 11, () -> this.toggleKind(pad, filters, kind), null, null));
    }

    /**
     * Keeps the scrolled row in range and draws the bar next to the tiles when there are more rows than fit.
     */
    private void scrollBar(GuiGraphics graphics, NeonColor color, int rows, int visibleRows, int height){
        this.maxScrollRow = Math.max(rows - visibleRows, 0);
        this.scrollRow = Math.clamp(this.scrollRow, 0, this.maxScrollRow);
        this.scrollHeight = height;
        this.scrollThumb = this.maxScrollRow == 0 ? height : Math.max(height * visibleRows / rows, 12);
        graphics.fill(SCROLL_X, TILES_Y, SCROLL_X + SCROLL_WIDTH, TILES_Y + height, NeonGui.BUTTON);
        if(this.maxScrollRow == 0)
            return;
        int y = TILES_Y + Math.round((height - this.scrollThumb) * this.scrollRow / (float)this.maxScrollRow);
        boolean hovered = this.scrollDragging || this.isHovered(SCROLL_X, TILES_Y, SCROLL_WIDTH, height);
        graphics.fill(SCROLL_X, y, SCROLL_X + SCROLL_WIDTH, y + this.scrollThumb, hovered ? NeonGui.core(color) : NeonGui.glow(color));
    }

    private void setScrollFromMouse(int mouseY){
        float value = (mouseY - TILES_Y - this.scrollThumb / 2f) / Math.max(this.scrollHeight - this.scrollThumb, 1);
        this.scrollRow = Math.round(Math.clamp(value, 0, 1) * this.maxScrollRow);
    }

    /**
     * An action with the blip for switching something on or off.
     */
    private Runnable toggled(Runnable action, boolean on){
        return () -> {
            action.run();
            this.play(on ? LaunchPadsSounds.SCREEN_ON : LaunchPadsSounds.SCREEN_OFF);
        };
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
        this.listChosen = false;
        this.search = "";
        this.scrollRow = 0;
        this.maxScrollRow = 0;
        this.scrollDragging = false;
        this.sliderDragging = false;
        this.playerRows = 1;
        this.spin = this.previousSpin = START_ANGLE;
        this.extraSpin.clear();
        this.previousExtraSpin.clear();
        if(page == Page.ANIMALS || page == Page.MONSTERS || page == Page.PLAYERS){
            int maxLength = page == Page.PLAYERS ? KnownPlayers.MAX_NAME_LENGTH : 64;
            this.searchField = this.addWidget(new NeonTextField(7, 44, 280, 16, "", maxLength, this::onSearchChanged, this.color()));
            this.searchField.setHint(Component.translatable("launchpads.screen.search." + page.kind.getSerializedName()).getString());
            if(page == Page.PLAYERS){
                this.playerResults = List.of();
                PlayerSearchResults.request(this.blockEntityPos, "", this::onPlayerResults);
            }
        }
    }

    private void onSearchChanged(String text){
        this.search = text;
        this.scrollRow = 0;
        if(this.page == Page.PLAYERS)
            PlayerSearchResults.request(this.blockEntityPos, text.trim(), this::onPlayerResults);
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
        this.renameField = this.addWidget(new NeonTextField(150, 51, 130, 16, slot.name(), TargetSlot.MAX_NAME_LENGTH, text -> {
        }, this.color()));
        this.renameField.setHint(slot.block().getName().getString());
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

    /**
     * A tooltip with a title in the pad's colour and an explanation below it.
     */
    private List<Component> titled(NeonColor color, Component title, @Nullable Component text){
        List<Component> lines = new ArrayList<>();
        lines.add(title.copy().withColor(NeonGui.core(color)));
        if(text != null)
            lines.addAll(this.wrap(text));
        return lines;
    }

    private static Component delayText(int delay){
        if(delay == 0)
            return Component.translatable("launchpads.screen.off");
        String seconds = (delay / 2) + (delay % 2 == 1 ? ".5" : "");
        return Component.translatable("launchpads.screen.launch_delay.seconds", seconds);
    }

    private static void closeScreen(){
        Screen screen = Minecraft.getInstance().screen;
        if(screen != null)
            screen.onClose();
    }
}
