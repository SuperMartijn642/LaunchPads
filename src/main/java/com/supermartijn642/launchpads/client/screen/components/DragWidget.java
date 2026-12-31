package com.supermartijn642.launchpads.client.screen.components;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.cursor.CursorType;
import com.supermartijn642.core.gui.CursorTypes;
import com.supermartijn642.launchpads.client.screen.PadScreen;
import net.minecraft.client.input.MouseButtonInfo;
import org.jetbrains.annotations.Nullable;

public abstract class DragWidget extends PadWidget {

    protected boolean enabled;
    private boolean held;

    public DragWidget(PadScreen screen, int x, int y, int width, int height){
        super(screen, x, y, width, height);
    }

    public boolean isHeld(){
        return this.enabled && this.held;
    }

    public void release(){
        this.held = false;
    }

    protected abstract void dragTo(int mouseX, int mouseY);

    @Override
    public @Nullable CursorType curser(int mouseX, int mouseY){
        return this.enabled ? CursorTypes.pointingHand() : null;
    }

    @Override
    public boolean mousePressed(int mouseX, int mouseY, MouseButtonInfo info, boolean isDoubleClick, boolean hasBeenHandled){
        if(hasBeenHandled || !this.enabled || info.button() != InputConstants.MOUSE_BUTTON_LEFT || !this.contains(mouseX, mouseY))
            return false;
        this.held = true;
        this.dragTo(mouseX, mouseY);
        return true;
    }

    @Override
    public boolean mouseDragged(int mouseX, int mouseY, MouseButtonInfo info, double deltaX, double deltaY, boolean hasBeenHandled){
        if(hasBeenHandled || !this.held)
            return false;
        this.dragTo(mouseX, mouseY);
        return true;
    }

    @Override
    public boolean mouseReleased(int mouseX, int mouseY, MouseButtonInfo info, boolean hasBeenHandled){
        this.release();
        return false;
    }
}
