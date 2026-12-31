package com.supermartijn642.launchpads.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import com.supermartijn642.core.gui.GuiGraphicsHelper;
import com.supermartijn642.core.gui.widget.WidgetRenderContext;
import com.supermartijn642.core.gui.widget.premade.TextFieldWidget;
import com.supermartijn642.launchpads.pad.NeonColor;
import net.minecraft.client.input.MouseButtonInfo;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

public class NeonTextField extends TextFieldWidget {

    private NeonColor color;
    private String hint = "";
    private boolean visible = true;

    public NeonTextField(int x, int y, int width, int height, int maxLength, @Nullable Consumer<String> changeListener, NeonColor color){
        super(x, y, width, height, "", maxLength, changeListener);
        this.color = color;
        this.setTextColors(NeonGui.INK, NeonGui.MUTED, NeonGui.MUTED);
    }

    public void show(String text, String hint, NeonColor color){
        this.setTextSuppressed(text);
        this.cursorPosition = this.selectionPos = this.getText().length();
        this.hint = hint;
        this.color = color;
        this.visible = true;
    }

    public void hide(){
        this.visible = false;
        this.setSelected(false);
    }

    public boolean isVisible(){
        return this.visible;
    }

    public boolean contains(int mouseX, int mouseY){
        return NeonGui.inside(mouseX, mouseY, this.x, this.y, this.width(), this.height);
    }

    @Override
    public int width(){
        return this.visible ? super.width() : 0;
    }

    @Override
    public void update(){
        if(this.visible)
            super.update();
    }

    @Override
    public void render(WidgetRenderContext context, GuiGraphicsHelper graphics, int mouseX, int mouseY){
        if(this.visible)
            super.render(context, graphics, mouseX, mouseY);
    }

    @Override
    protected void drawBackground(GuiGraphicsHelper graphics){
        int edge = this.selected ? NeonGui.core(this.color) : NeonGui.LINE;
        graphics.submitRectangle(this.x, this.y, this.width, this.height, p -> p.color(NeonGui.DARK));
        graphics.submitRectangle(this.x, this.y, this.width, 1, p -> p.color(edge));
        graphics.submitRectangle(this.x, this.y + this.height - 1, this.width, 1, p -> p.color(edge));
        graphics.submitRectangle(this.x, this.y + 1, 1, this.height - 2, p -> p.color(edge));
        graphics.submitRectangle(this.x + this.width - 1, this.y + 1, 1, this.height - 2, p -> p.color(edge));
        if(!this.hint.isEmpty() && this.getText().isEmpty())
            graphics.submitText(this.hint, this.x + 4, this.y + (this.height - 8) / 2, p -> p.cutoff(this.width - 8).color(NeonGui.MUTED));
    }

    /**
     * Core Lib's suggestion always gets "..." added, also when it fits.
     */
    public void setHint(String hint){
        this.hint = hint;
    }

    @Override
    public boolean mousePressed(int mouseX, int mouseY, MouseButtonInfo info, boolean isDoubleClick, boolean hasBeenHandled){
        if(!hasBeenHandled && this.contains(mouseX, mouseY)){
            this.setSelected(true);
            if(info.button() == InputConstants.MOUSE_BUTTON_RIGHT)
                this.clear();
            else if(info.button() == InputConstants.MOUSE_BUTTON_LEFT){
                String text = this.getText();
                if(isDoubleClick){
                    // Select the word under the mouse
                    int index = Math.clamp(this.getMousePositionIndex(mouseX, mouseY), 0, text.length());
                    int from = index;
                    while(from > 0 && text.charAt(from - 1) != ' ')
                        from--;
                    int to = index;
                    while(to < text.length() && text.charAt(to) != ' ')
                        to++;
                    this.selectionPos = from;
                    this.cursorPosition = to;
                }else{
                    this.cursorPosition = this.getMousePositionIndex(mouseX, mouseY);
                    if(!info.hasShiftDown())
                        this.selectionPos = this.cursorPosition;
                }
            }
            return true;
        }
        this.setSelected(false);
        return false;
    }

    @Override
    public boolean mouseDragged(int mouseX, int mouseY, MouseButtonInfo info, double deltaX, double deltaY, boolean hasBeenHandled){
        if(!hasBeenHandled && this.selected && info.button() == InputConstants.MOUSE_BUTTON_LEFT)
            this.cursorPosition = this.getMousePositionIndex(mouseX, mouseY);
        return hasBeenHandled;
    }
}
