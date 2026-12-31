package com.supermartijn642.launchpads.client.screen.components;

import com.mojang.blaze3d.platform.InputConstants;
import com.supermartijn642.core.gui.CursorType;
import com.supermartijn642.core.gui.CursorTypes;
import com.supermartijn642.launchpads.client.screen.PadScreen;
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
    public boolean mousePressed(int mouseX, int mouseY, int button, boolean hasBeenHandled){
        if(hasBeenHandled || !this.enabled || button != InputConstants.MOUSE_BUTTON_LEFT || !this.contains(mouseX, mouseY))
            return false;
        this.held = true;
        this.dragTo(mouseX, mouseY);
        return true;
    }

    /**
     * Core Lib doesn't pass drags on to widgets, so the screen calls this from frame to frame.
     */
    public void mouseDragged(int mouseX, int mouseY){
        if(this.held)
            this.dragTo(mouseX, mouseY);
    }

    @Override
    public boolean mouseReleased(int mouseX, int mouseY, int button, boolean hasBeenHandled){
        this.release();
        return false;
    }
}
