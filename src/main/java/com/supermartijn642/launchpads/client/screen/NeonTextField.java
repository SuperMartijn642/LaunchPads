package com.supermartijn642.launchpads.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import com.supermartijn642.core.gui.GuiGraphicsHelper;
import com.supermartijn642.core.gui.widget.premade.TextFieldWidget;
import com.supermartijn642.launchpads.pad.NeonColor;
import net.minecraft.client.input.MouseButtonInfo;

import java.util.function.Consumer;

/**
 * A text field in the neon look. Left-click places the cursor and right-click clears the text.
 */
public class NeonTextField extends TextFieldWidget {

    private final NeonColor color;
    private String hint = "";

    public NeonTextField(int x, int y, int width, int height, String text, int maxLength, Consumer<String> changeListener, NeonColor color){
        super(x, y, width, height, text, maxLength, changeListener);
        this.color = color;
        this.setTextColors(NeonGui.INK, NeonGui.MUTED, NeonGui.MUTED);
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
     * Grey text shown while the field is empty. Core Lib's suggestion always gets "..." added, also when it fits.
     */
    public void setHint(String hint){
        this.hint = hint == null ? "" : hint;
    }

    @Override
    public boolean mousePressed(int mouseX, int mouseY, MouseButtonInfo info, boolean isDoubleClick, boolean hasBeenHandled){
        if(!hasBeenHandled && NeonGui.inside(mouseX, mouseY, this.x, this.y, this.width, this.height)){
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

    /**
     * Core Lib's version reads past the end of the text when moving left from the end (Ctrl+Left, Ctrl+Backspace).
     */
    @Override
    protected int getEndOfWord(int fromIndex, boolean left){
        String text = this.getText();
        int index = Math.clamp(fromIndex, 0, text.length());
        if(left){
            while(index > 0 && text.charAt(index - 1) == ' ')
                index--;
            while(index > 0 && text.charAt(index - 1) != ' ')
                index--;
        }else{
            while(index < text.length() && text.charAt(index) == ' ')
                index++;
            while(index < text.length() && text.charAt(index) != ' ')
                index++;
        }
        return index;
    }
}
