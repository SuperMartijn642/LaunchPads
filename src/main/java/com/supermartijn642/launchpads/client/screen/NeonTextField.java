package com.supermartijn642.launchpads.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import com.supermartijn642.core.ClientUtils;
import com.supermartijn642.core.gui.ScreenUtils;
import com.supermartijn642.core.gui.widget.WidgetRenderContext;
import com.supermartijn642.core.gui.widget.premade.TextFieldWidget;
import com.supermartijn642.launchpads.pad.NeonColor;
import net.minecraft.Util;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

public class NeonTextField extends TextFieldWidget {

    private static final long DOUBLE_CLICK_TIME = 250;

    private NeonColor color;
    private String hint = "";
    private boolean visible = true;
    private long lastClickTime;
    private boolean dragged;
    private int dragX, dragY;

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
        this.dragged = false;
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
    public void render(WidgetRenderContext context, int mouseX, int mouseY){
        if(!this.visible)
            return;
        // Core Lib doesn't pass drags on to widgets, so they're followed from frame to frame
        if(this.dragged && this.selected && (mouseX != this.dragX || mouseY != this.dragY)){
            this.cursorPosition = this.getMousePositionIndex(mouseX);
            this.dragX = mouseX;
            this.dragY = mouseY;
        }
        super.render(context, mouseX, mouseY);
    }

    @Override
    protected void drawBackground(PoseStack poseStack){
        int edge = this.selected ? NeonGui.core(this.color) : NeonGui.LINE;
        ScreenUtils.fillRect(poseStack, this.x, this.y, this.width, this.height, NeonGui.DARK);
        ScreenUtils.fillRect(poseStack, this.x, this.y, this.width, 1, edge);
        ScreenUtils.fillRect(poseStack, this.x, this.y + this.height - 1, this.width, 1, edge);
        ScreenUtils.fillRect(poseStack, this.x, this.y + 1, 1, this.height - 2, edge);
        ScreenUtils.fillRect(poseStack, this.x + this.width - 1, this.y + 1, 1, this.height - 2, edge);
        if(!this.hint.isEmpty() && this.getText().isEmpty())
            ScreenUtils.drawString(poseStack, ClientUtils.getFontRenderer().plainSubstrByWidth(this.hint, this.width - 8), this.x + 4, this.y + (this.height - 8) / 2, NeonGui.MUTED);
    }

    /**
     * Core Lib's suggestion always gets "..." added, also when it fits.
     */
    public void setHint(String hint){
        this.hint = hint;
    }

    @Override
    public boolean mousePressed(int mouseX, int mouseY, int button, boolean hasBeenHandled){
        if(!hasBeenHandled && this.contains(mouseX, mouseY)){
            this.setSelected(true);
            if(button == InputConstants.MOUSE_BUTTON_RIGHT)
                this.clear();
            else if(button == InputConstants.MOUSE_BUTTON_LEFT){
                String text = this.getText();
                boolean isDoubleClick = Util.getMillis() - this.lastClickTime < DOUBLE_CLICK_TIME;
                this.lastClickTime = Util.getMillis();
                this.dragged = true;
                this.dragX = mouseX;
                this.dragY = mouseY;
                if(isDoubleClick){
                    // Select the word under the mouse
                    int index = Math.clamp(this.getMousePositionIndex(mouseX), 0, text.length());
                    int from = index;
                    while(from > 0 && text.charAt(from - 1) != ' ')
                        from--;
                    int to = index;
                    while(to < text.length() && text.charAt(to) != ' ')
                        to++;
                    this.selectionPos = from;
                    this.cursorPosition = to;
                }else{
                    this.cursorPosition = this.getMousePositionIndex(mouseX);
                    if(!Screen.hasShiftDown())
                        this.selectionPos = this.cursorPosition;
                }
            }
            return true;
        }
        this.setSelected(false);
        return false;
    }

    @Override
    public boolean mouseReleased(int mouseX, int mouseY, int button, boolean hasBeenHandled){
        this.dragged = false;
        return super.mouseReleased(mouseX, mouseY, button, hasBeenHandled);
    }

    private int getMousePositionIndex(int mouseX){
        int offset = Mth.floor(mouseX) - this.x - 4;
        String visible = ClientUtils.getFontRenderer().plainSubstrByWidth(this.getText().substring(this.lineScrollOffset), Math.min(offset, this.width - 8));
        return visible.length() + this.lineScrollOffset;
    }
}
