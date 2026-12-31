package com.supermartijn642.launchpads.client.screen;

import com.supermartijn642.core.TextComponents;
import com.supermartijn642.core.gui.GuiGraphicsHelper;
import com.supermartijn642.core.gui.widget.WidgetRenderContext;
import com.supermartijn642.launchpads.LaunchPads;
import com.supermartijn642.launchpads.LaunchPadsConfig;
import com.supermartijn642.launchpads.LaunchPadsSounds;
import com.supermartijn642.launchpads.block.LaunchPadBlockEntity;
import com.supermartijn642.launchpads.client.AimMode;
import com.supermartijn642.launchpads.client.screen.components.*;
import com.supermartijn642.launchpads.packets.PacketPadSetting;
import com.supermartijn642.launchpads.packets.PacketTargetSetting;
import com.supermartijn642.launchpads.pad.*;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

public abstract class MainPadScreen extends PadScreen {

    public static MainPadScreen of(LaunchPadBlockEntity pad, PadScreenState state){
        return pad.getPadType().isAdvanced() ? new AdvancedLaunchPadScreen(pad, state) : new LaunchPadScreen(pad, state);
    }

    private final PadType type;
    private final int targetX, targetWidth, infoY, previewY, previewHeight;
    private final List<KindButton> kindButtons = new ArrayList<>();
    private final List<FilterButton> filterButtons = new ArrayList<>();
    private NeonTextField renameField;
    private InfoBar infoBar;
    private IconButton saveNameButton, clearButton, renameButton;
    private SettingRow powerRow;
    protected ArcHeightSlider arcHeightSlider;

    public MainPadScreen(LaunchPadBlockEntity pad, PadScreenState state, int height, int targetX, int infoY, int targetWidth, int previewHeight){
        super(pad, state, 316, height);
        this.type = pad.getPadType();
        this.targetX = targetX;
        this.targetWidth = targetWidth;
        this.infoY = infoY;
        this.previewY = infoY + InfoBar.HEIGHT + 3;
        this.previewHeight = previewHeight;
    }

    @Override
    protected void addWidgets(LaunchPadBlockEntity pad){
        super.addWidgets(pad);
        this.renameField = this.addWidget(new NeonTextField(this.targetX + 25, this.infoY + 5, 130, 16, TargetSlot.MAX_NAME_LENGTH, null, this.color()));
        this.renameField.hide();
        this.infoBar = this.addWidget(new InfoBar(this, this.targetX, this.infoY, this.targetWidth, this.type, this.state.preview));
        int right = this.targetX + this.targetWidth, buttonY = this.infoY + 6;
        this.saveNameButton = this.addWidget(new IconButton(this, right - 20, buttonY, 14, NeonGui.Icon.CHECK, "launchpads.screen.rename.save", this::confirmRename));
        this.clearButton = this.addWidget(new IconButton(this, right - 20, buttonY, 14, NeonGui.Icon.TRASH, "launchpads.screen.clear.tooltip", this::clearTarget));
        this.renameButton = this.addWidget(new IconButton(this, right - 36, buttonY, 14, NeonGui.Icon.PENCIL, "launchpads.screen.rename.tooltip", this::openRename));

        int aimY = this.previewY + this.previewHeight + 3;
        PickButton pickButton = this.addWidget(new PickButton(this, right, aimY, () -> AimMode.start(this.object, this.state.shownTarget)));
        this.arcHeightSlider = this.addWidget(new ArcHeightSlider(this, this.targetX, aimY, pickButton.left() - 3 - this.targetX, this.type.maxArcHeight(), this::setArcHeight));
    }

    protected void addKindButton(EntityKind kind, int x, int y, int width){
        int toggleWidth = kind.hasFilter() ? width - 16 : width;
        this.kindButtons.add(this.addWidget(new KindButton(this, kind, x, y, toggleWidth, () -> this.toggleKind(kind))));
        if(kind.hasFilter())
            this.filterButtons.add(this.addWidget(new FilterButton(this, kind, x + toggleWidth + 1, y, () -> this.openFilter(kind))));
    }

    protected void addPowerRow(int x, int y, int width, int height){
        this.powerRow = this.addWidget(new SettingRow(this, x, y, width, height, "launchpads.screen.power", PowerMode.values().length,
            () -> this.setPower(this.data().power().next()), () -> this.setPower(this.data().power().previous())));
    }

    protected void addRangeLine(int x, int y, int width){
        this.addWidget(new TextLine(this, x, y - 1, width, TextComponents.translation("launchpads.screen.range", this.type.range()).get(),
            TextComponents.translation("launchpads.screen.range.tooltip", this.type.range(), this.type.verticalRange()).get()));
    }

    @Override
    protected void update(LaunchPadBlockEntity pad){
        if(pad.getPadType() != this.type){
            this.openPage(of(pad, this.state));
            return;
        }
        // Another player may have cleared the target
        if(this.renameField.isVisible() && !this.target(pad.getData()).hasTarget())
            this.renameField.hide();
        super.update(pad);
    }

    @Override
    protected Component title(LaunchPadBlockEntity pad, PadData data){
        return TextComponents.translation(pad.getPadType().translationKey()).get();
    }

    @Override
    protected int titleX(){
        return 19;
    }

    @Override
    protected void renderPage(WidgetRenderContext context, GuiGraphicsHelper helper, int mouseX, int mouseY, LaunchPadBlockEntity pad, PadData data){
        GuiGraphicsExtractor graphics = context.guiGraphics();
        NeonGui.dot(graphics, 8, 8, this.color());

        // Drawn before the info bar, which shows what the preview finds out
        TargetSlot slot = this.target(data);
        int actualArcHeight = this.target(pad.getData()).arcHeight();
        graphics.outline(this.targetX, this.previewY, this.targetWidth, this.previewHeight, NeonGui.LINE);
        this.state.preview.render(helper, graphics, context.font(), this.targetX + 1, this.previewY + 1, this.targetWidth - 2, this.previewHeight - 2, pad, slot, pad.getCheck(this.state.shownTarget), slot.arcHeight() != actualArcHeight, this.color(), context.partialTicks());
        graphics.fill(this.targetX, this.infoY, this.targetX + this.targetWidth, this.infoY + InfoBar.HEIGHT, NeonGui.DARK);
        graphics.outline(this.targetX, this.infoY, this.targetWidth, InfoBar.HEIGHT, NeonGui.LINE);

        // Not swapped as soon as a rename ends, as the clear button takes the place of the save button and would get the same click
        boolean renaming = this.renameField.isVisible();
        this.infoBar.update(slot, renaming);
        this.saveNameButton.setVisible(slot.hasTarget() && renaming);
        this.clearButton.setVisible(slot.hasTarget() && !renaming);
        this.renameButton.setVisible(slot.hasTarget() && !renaming && this.type.isAdvanced());

        this.arcHeightSlider.update(slot);
        for(KindButton button : this.kindButtons)
            button.update(slot.filters());
        for(FilterButton button : this.filterButtons)
            button.update(slot.filters());
        // The redstone target modes use the signal themselves
        boolean redstone = data.targetMode().usesRedstone();
        PowerMode power = data.effectivePower();
        this.powerRow.setEnabled(!redstone);
        this.powerRow.update(power.ordinal(), TextComponents.translation(power.translationKey()).get(),
            () -> TextComponents.translation(redstone ? "launchpads.screen.power.redstone.tooltip" : power.translationKey() + ".tooltip").get());
    }

    @Override
    protected List<Component> tooltip(int mouseX, int mouseY){
        if(this.widgetAt(mouseX, mouseY) != null)
            return super.tooltip(mouseX, mouseY);
        Component hint = this.state.preview.tooltip(mouseX, mouseY);
        return hint == null ? List.of() : List.of(hint);
    }

    @Override
    protected boolean isDraggingControl(){
        return this.arcHeightSlider.isHeld();
    }

    @Override
    protected boolean isTyping(){
        return this.renameField.isSelected();
    }

    @Override
    protected boolean mousePressed(int mouseX, int mouseY, MouseButtonInfo info, boolean isDoubleClick, boolean hasBeenHandled, LaunchPadBlockEntity pad){
        // Before the click can open another target, as the name belongs to this one
        if(!this.renameField.contains(mouseX, mouseY))
            this.confirmRename();
        hasBeenHandled = hasBeenHandled || this.state.preview.mousePressed(mouseX, mouseY, info.button());
        hasBeenHandled = super.mousePressed(mouseX, mouseY, info, isDoubleClick, hasBeenHandled, pad);
        // The click on the rename button also reaches the field it opened, which deselects the field again
        if(this.renameField.isVisible())
            this.renameField.setSelected(true);
        return hasBeenHandled;
    }

    @Override
    protected boolean mouseDragged(int mouseX, int mouseY, MouseButtonInfo info, double deltaX, double deltaY, boolean hasBeenHandled, LaunchPadBlockEntity pad){
        if(this.state.preview.isDragging()){
            this.state.preview.mouseDragged(deltaX, deltaY);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, info, deltaX, deltaY, hasBeenHandled, pad);
    }

    @Override
    protected boolean mouseReleased(int mouseX, int mouseY, MouseButtonInfo info, boolean hasBeenHandled, LaunchPadBlockEntity pad){
        this.state.preview.mouseReleased();
        return super.mouseReleased(mouseX, mouseY, info, hasBeenHandled, pad);
    }

    @Override
    protected boolean mouseScrolled(int mouseX, int mouseY, double scrollAmount, boolean hasBeenHandled, LaunchPadBlockEntity pad){
        return super.mouseScrolled(mouseX, mouseY, scrollAmount, hasBeenHandled, pad) || this.state.preview.mouseScrolled(mouseX, mouseY, scrollAmount);
    }

    @Override
    protected boolean keyPressed(KeyEvent event, boolean hasBeenHandled, LaunchPadBlockEntity pad){
        if(!hasBeenHandled && this.renameField.isVisible()){
            if(event.isEscape()){
                this.renameField.hide();
                return true;
            }
            if(event.isConfirmation()){
                this.confirmRename();
                return true;
            }
        }
        return super.keyPressed(event, hasBeenHandled, pad);
    }

    private void openRename(){
        TargetSlot slot = this.target(this.data());
        if(!slot.hasTarget())
            return;
        this.renameField.show(slot.name(), slot.block().getName().getString(), this.color());
        this.play(LaunchPadsSounds.SCREEN_ON);
    }

    private void confirmRename(){
        if(!this.renameField.isVisible())
            return;
        String name = this.renameField.getText().trim();
        int index = this.state.shownTarget;
        this.renameField.hide();
        if(!name.equals(this.target(this.data()).name())){
            this.state.names.get(index).set(name);
            LaunchPads.CHANNEL.sendToServer(PacketTargetSetting.name(this.blockEntityPos, index, name));
        }
        this.play(LaunchPadsSounds.SCREEN_OFF);
    }

    private void clearTarget(){
        LaunchPads.CHANNEL.sendToServer(PacketTargetSetting.clear(this.blockEntityPos, this.state.shownTarget));
        this.play(LaunchPadsSounds.SCREEN_OFF);
    }

    private void setArcHeight(int arcHeight){
        if(arcHeight == this.target(this.data()).arcHeight())
            return;
        int index = this.state.shownTarget;
        this.state.arcHeights.get(index).set(arcHeight);
        LaunchPads.CHANNEL.sendToServer(PacketTargetSetting.arcHeight(this.blockEntityPos, index, arcHeight));
        if(LaunchPadsConfig.screenBlips.get())
            this.play(LaunchPadsSounds.SCREEN_SLIDER);
    }

    private void toggleKind(EntityKind kind){
        KindFilters filters = this.filters();
        boolean on = filters.has(kind);
        this.setFilters(filters.withKind(kind, !on));
        this.play(on ? LaunchPadsSounds.SCREEN_OFF : LaunchPadsSounds.SCREEN_ON);
    }

    private void openFilter(EntityKind kind){
        this.openPage(switch(kind){
            case PLAYERS -> new PlayerFilterScreen(this.object, this.state);
            case ITEMS -> new ItemFilterScreen(this.object, this.state);
            default -> new MobFilterScreen(this.object, this.state, kind);
        });
        this.play(LaunchPadsSounds.SCREEN_ON);
    }

    private void setPower(PowerMode power){
        this.state.power.set(power);
        this.send(PacketPadSetting.Setting.POWER, power.ordinal());
        this.play(LaunchPadsSounds.SCREEN_ON);
    }

    protected void setTrajectory(TrajectoryMode trajectory){
        this.state.trajectory.set(trajectory);
        this.send(PacketPadSetting.Setting.TRAJECTORY, trajectory.ordinal());
        this.play(trajectory == TrajectoryMode.OFF ? LaunchPadsSounds.SCREEN_OFF : LaunchPadsSounds.SCREEN_ON);
    }

    protected void send(PacketPadSetting.Setting setting, int value){
        LaunchPads.CHANNEL.sendToServer(new PacketPadSetting(this.blockEntityPos, setting, value));
    }
}
