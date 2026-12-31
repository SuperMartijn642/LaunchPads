package com.supermartijn642.launchpads.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import com.supermartijn642.core.ClientUtils;
import com.supermartijn642.core.TextComponents;
import com.supermartijn642.core.gui.CursorType;
import com.supermartijn642.core.gui.CursorTypes;
import com.supermartijn642.core.gui.ScreenUtils;
import com.supermartijn642.core.gui.WidgetScreen;
import com.supermartijn642.core.gui.widget.BlockEntityBaseWidget;
import com.supermartijn642.core.gui.widget.MutableWidgetRenderContext;
import com.supermartijn642.core.gui.widget.Widget;
import com.supermartijn642.core.gui.widget.WidgetRenderContext;
import com.supermartijn642.launchpads.LaunchPads;
import com.supermartijn642.launchpads.LaunchPadsConfig;
import com.supermartijn642.launchpads.block.LaunchPadBlockEntity;
import com.supermartijn642.launchpads.client.PlayerSearchResults;
import com.supermartijn642.launchpads.client.screen.components.DragWidget;
import com.supermartijn642.launchpads.client.screen.components.IconButton;
import com.supermartijn642.launchpads.client.screen.components.PadWidget;
import com.supermartijn642.launchpads.packets.PacketPadSetting;
import com.supermartijn642.launchpads.packets.PacketTargetSetting;
import com.supermartijn642.launchpads.pad.KindFilters;
import com.supermartijn642.launchpads.pad.NeonColor;
import com.supermartijn642.launchpads.pad.PadData;
import com.supermartijn642.launchpads.pad.TargetSlot;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public abstract class PadScreen extends BlockEntityBaseWidget<LaunchPadBlockEntity> {

    protected final PadScreenState state;
    private NeonColor color;
    /**
     * Where the mouse was at the last drag step.
     */
    private int dragX, dragY;

    public PadScreen(LaunchPadBlockEntity pad, PadScreenState state, int width, int height){
        super(0, 0, width, height, pad.getLevel(), pad.getBlockPos());
        this.state = state;
        this.color = NeonColor.of(pad.getData().color());
    }

    @Override
    protected Component getNarrationMessage(LaunchPadBlockEntity pad){
        return TextComponents.translation(pad.getPadType().translationKey()).get();
    }

    @Override
    protected @Nullable LaunchPadBlockEntity getObject(LaunchPadBlockEntity oldPad){
        // The pad may be replaced by another block, or by a pad with fewer targets
        if(!(this.blockEntityLevel.getBlockEntity(this.blockEntityPos) instanceof LaunchPadBlockEntity pad))
            return null;
        this.state.shownTarget = Math.min(this.state.shownTarget, pad.getPadType().targets() - 1);
        return pad;
    }

    @Override
    protected void addWidgets(LaunchPadBlockEntity pad){
        this.addWidget(new IconButton(this, this.width - 19, 5, 13, NeonGui.Icon.CROSS, null, PadScreen::closeScreen));
    }

    @Override
    protected void update(LaunchPadBlockEntity pad){
        this.state.preview.update();
        super.update(pad);
    }

    @Override
    public void discard(){
        super.discard();
        LaunchPads.CHANNEL.sendToServer(new PacketPadSetting(this.blockEntityPos, PacketPadSetting.Setting.SCREEN_CLOSED, 0));
        PlayerSearchResults.clear();
    }

    protected abstract Component title(LaunchPadBlockEntity pad, PadData data);

    protected abstract int titleX();

    protected abstract void renderPage(WidgetRenderContext context, GuiGraphics graphics, int mouseX, int mouseY, LaunchPadBlockEntity pad, PadData data);

    @Override
    protected void render(WidgetRenderContext context, int mouseX, int mouseY, LaunchPadBlockEntity pad){
        if(this.dragging && (mouseX != this.dragX || mouseY != this.dragY)){
            this.mouseDragged(mouseX, mouseY, mouseX - this.dragX, mouseY - this.dragY, pad);
            this.dragX = mouseX;
            this.dragY = mouseY;
        }
        PadData data = this.data();
        this.color = NeonColor.of(data.color());
        GuiGraphics graphics = ((MutableWidgetRenderContext)context).guiGraphics();
        int width = this.width(pad), titleX = this.titleX();
        NeonGui.frame(graphics, 0, 0, width, this.height(pad), this.color, pad.getPadType().isAdvanced());
        NeonGui.text(graphics, ClientUtils.getFontRenderer(), NeonGui.ellipsize(ClientUtils.getFontRenderer(), this.title(pad, data), width - 24 - titleX), titleX, 8, NeonGui.core(this.color));
        graphics.fill(6, 20, width - 6, 21, NeonGui.LINE);
        this.renderPage(context, graphics, mouseX, mouseY, pad, data);
        super.render(context, mouseX, mouseY, pad);
    }

    @Override
    protected void renderTooltips(WidgetRenderContext context, int mouseX, int mouseY, LaunchPadBlockEntity pad){
        if(!this.isFocused() || this.isTextFieldFocused())
            return;
        // Core Lib keeps the focused widget whilst a button is held, the tooltip is always for the control under the mouse
        List<Component> tooltip = this.tooltip(mouseX, mouseY);
        // Tooltips are kept in the window based on their position, so they have to be placed in the window rather than in this widget
        int offsetX = context.windowWidgetXOffset(), offsetY = context.windowWidgetYOffset();
        context.poseStack().pushPose();
        context.poseStack().translate(-offsetX, -offsetY, 0);
        ScreenUtils.drawTooltip(context.poseStack(), tooltip, mouseX + offsetX, mouseY + offsetY);
        context.poseStack().popPose();
    }

    protected List<Component> tooltip(int mouseX, int mouseY){
        return this.widgetAt(mouseX, mouseY) instanceof PadWidget widget ? widget.tooltip() : List.of();
    }

    protected @Nullable Widget widgetAt(int mouseX, int mouseY){
        for(Widget widget : this.widgets){
            if(NeonGui.inside(mouseX, mouseY, widget.left(), widget.top(), widget.width(), widget.height()))
                return widget;
        }
        return null;
    }

    @Override
    public @Nullable CursorType curser(int mouseX, int mouseY){
        if(this.dragging && this.isTextFieldFocused())
            return this.focusedWidget.curser(mouseX, mouseY);
        Widget widget = this.widgetAt(mouseX, mouseY);
        if(this.isDraggingControl() && !(widget instanceof NeonTextField))
            return CursorTypes.pointingHand();
        return widget == null ? null : widget.curser(mouseX, mouseY);
    }

    private boolean isTextFieldFocused(){
        return this.focusedWidget instanceof NeonTextField field && field.isVisible();
    }

    protected boolean isDraggingControl(){
        return false;
    }

    protected boolean isTyping(){
        return false;
    }

    @Override
    protected boolean mousePressed(int mouseX, int mouseY, int button, boolean hasBeenHandled, LaunchPadBlockEntity pad){
        this.dragX = mouseX;
        this.dragY = mouseY;
        return super.mousePressed(mouseX, mouseY, button, hasBeenHandled, pad);
    }

    /**
     * Core Lib doesn't pass drags on to widgets, so this is called from frame to frame while a mouse button is held.
     */
    protected void mouseDragged(int mouseX, int mouseY, double deltaX, double deltaY, LaunchPadBlockEntity pad){
        for(Widget widget : this.widgets){
            if(widget instanceof DragWidget dragWidget)
                dragWidget.mouseDragged(mouseX, mouseY);
        }
    }

    @Override
    protected boolean keyPressed(int keyCode, boolean hasBeenHandled, LaunchPadBlockEntity pad){
        boolean handled = super.keyPressed(keyCode, hasBeenHandled, pad);
        // Don't let the inventory key close the screen while typing
        return handled || (this.isTyping() && ClientUtils.getMinecraft().options.keyInventory.matches(keyCode, InputConstants.UNKNOWN.getValue()));
    }

    public NeonColor color(){
        return this.color;
    }

    protected PadData data(){
        return this.state.apply(this.object.getData());
    }

    protected TargetSlot target(PadData data){
        return data.target(this.state.shownTarget);
    }

    protected KindFilters filters(){
        return this.target(this.data()).filters();
    }

    protected void setFilters(KindFilters filters){
        int index = this.state.shownTarget;
        this.state.filters.get(index).set(filters);
        LaunchPads.CHANNEL.sendToServer(PacketTargetSetting.filters(this.blockEntityPos, index, filters));
    }

    protected void openPage(PadScreen page){
        // Before the page opens, as the players page asks for results at once
        PlayerSearchResults.clear();
        ClientUtils.displayScreen(WidgetScreen.of(page));
    }

    protected void play(SoundEvent blip){
        SimpleSoundInstance sound = LaunchPadsConfig.screenBlips.get() ? SimpleSoundInstance.forUI(blip, 1.0f) : SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f);
        ClientUtils.getMinecraft().getSoundManager().play(sound);
    }

    private static void closeScreen(){
        // ClientUtils#closeScreen skips Screen#onClose, so the server wouldn't hear that the screen closed
        Screen screen = ClientUtils.getMinecraft().screen;
        if(screen != null)
            screen.onClose();
    }
}
