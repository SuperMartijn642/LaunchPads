package com.supermartijn642.launchpads.client.screen;

import com.mojang.blaze3d.platform.cursor.CursorType;
import com.supermartijn642.core.ClientUtils;
import com.supermartijn642.core.TextComponents;
import com.supermartijn642.core.gui.CursorTypes;
import com.supermartijn642.core.gui.GuiGraphicsHelper;
import com.supermartijn642.core.gui.WidgetScreen;
import com.supermartijn642.core.gui.widget.BlockEntityBaseWidget;
import com.supermartijn642.core.gui.widget.Widget;
import com.supermartijn642.core.gui.widget.WidgetRenderContext;
import com.supermartijn642.launchpads.LaunchPads;
import com.supermartijn642.launchpads.LaunchPadsConfig;
import com.supermartijn642.launchpads.block.LaunchPadBlockEntity;
import com.supermartijn642.launchpads.client.PlayerSearchResults;
import com.supermartijn642.launchpads.client.screen.components.IconButton;
import com.supermartijn642.launchpads.client.screen.components.PadWidget;
import com.supermartijn642.launchpads.packets.PacketPadSetting;
import com.supermartijn642.launchpads.packets.PacketTargetSetting;
import com.supermartijn642.launchpads.pad.KindFilters;
import com.supermartijn642.launchpads.pad.NeonColor;
import com.supermartijn642.launchpads.pad.PadData;
import com.supermartijn642.launchpads.pad.TargetSlot;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public abstract class PadScreen extends BlockEntityBaseWidget<LaunchPadBlockEntity> {

    protected final PadScreenState state;
    private NeonColor color;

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

    protected abstract void renderPage(WidgetRenderContext context, GuiGraphicsHelper helper, int mouseX, int mouseY, LaunchPadBlockEntity pad, PadData data);

    @Override
    protected void render(WidgetRenderContext context, GuiGraphicsHelper helper, int mouseX, int mouseY, LaunchPadBlockEntity pad){
        PadData data = this.data();
        this.color = NeonColor.of(data.color());
        GuiGraphicsExtractor graphics = context.guiGraphics();
        int width = this.width(pad), titleX = this.titleX();
        NeonGui.frame(graphics, 0, 0, width, this.height(pad), this.color, pad.getPadType().isAdvanced());
        NeonGui.text(graphics, context.font(), NeonGui.ellipsize(context.font(), this.title(pad, data), width - 24 - titleX), titleX, 8, NeonGui.core(this.color));
        graphics.fill(6, 20, width - 6, 21, NeonGui.LINE);
        this.renderPage(context, helper, mouseX, mouseY, pad, data);
        super.render(context, helper, mouseX, mouseY, pad);
    }

    @Override
    protected void renderTooltips(WidgetRenderContext context, GuiGraphicsHelper helper, int mouseX, int mouseY, LaunchPadBlockEntity pad){
        if(!this.isFocused() || this.isTextFieldFocused())
            return;
        // Core Lib keeps the focused widget whilst a button is held, the tooltip is always for the control under the mouse
        List<Component> tooltip = this.tooltip(mouseX, mouseY);
        // Tooltips are kept in the window based on their position, so they have to be placed in the window rather than in this widget
        int offsetX = context.windowWidgetXOffset(), offsetY = context.windowWidgetYOffset();
        context.guiGraphics().pose().pushMatrix();
        context.guiGraphics().pose().translate(-offsetX, -offsetY);
        helper.submitTooltipForTopStratum(c -> c.text(tooltip), mouseX + offsetX, mouseY + offsetY);
        context.guiGraphics().pose().popMatrix();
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
    protected boolean keyPressed(KeyEvent event, boolean hasBeenHandled, LaunchPadBlockEntity pad){
        boolean handled = super.keyPressed(event, hasBeenHandled, pad);
        // Don't let the inventory key close the screen while typing
        return handled || (this.isTyping() && ClientUtils.getMinecraft().options.keyInventory.matches(event));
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
        SimpleSoundInstance sound = LaunchPadsConfig.screenBlips.get() ? SimpleSoundInstance.forUI(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(blip), 1.0f, 0.25f) : SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f, 0.25f);
        ClientUtils.getMinecraft().getSoundManager().play(sound);
    }

    private static void closeScreen(){
        // ClientUtils#closeScreen skips Screen#onClose, so the server wouldn't hear that the screen closed
        ClientUtils.getMinecraft().gui.screen().onClose();
    }
}
