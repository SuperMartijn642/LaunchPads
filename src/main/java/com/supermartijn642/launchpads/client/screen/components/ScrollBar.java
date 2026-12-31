package com.supermartijn642.launchpads.client.screen.components;

import com.supermartijn642.core.gui.GuiGraphicsHelper;
import com.supermartijn642.core.gui.widget.WidgetRenderContext;
import com.supermartijn642.launchpads.client.screen.NeonGui;
import com.supermartijn642.launchpads.client.screen.PadScreen;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

public class ScrollBar extends DragWidget {

    private int row, maxRow, thumbHeight;

    public ScrollBar(PadScreen screen, int x, int y){
        super(screen, x, y, 6, 0);
    }

    public void update(int rows, int visibleRows, int height){
        this.height = height;
        this.maxRow = Math.max(rows - visibleRows, 0);
        this.row = Math.min(this.row, this.maxRow);
        this.enabled = this.maxRow > 0;
        this.thumbHeight = this.enabled ? Math.max(height * visibleRows / rows, 12) : height;
    }

    public int row(){
        return this.row;
    }

    public void reset(){
        this.row = 0;
    }

    @Override
    protected void dragTo(int mouseX, int mouseY){
        float position = (mouseY - this.y - this.thumbHeight / 2f) / Math.max(this.height - this.thumbHeight, 1);
        this.row = Math.round(Math.clamp(position, 0, 1) * this.maxRow);
    }

    /**
     * Scrolls with the mouse anywhere on the page.
     */
    @Override
    public boolean mouseScrolled(int mouseX, int mouseY, double scrollAmount, boolean hasBeenHandled){
        if(hasBeenHandled)
            return false;
        int oldRow = this.row;
        this.row = Math.clamp(this.row - (int)Math.signum(scrollAmount), 0, this.maxRow);
        return this.row != oldRow;
    }

    @Override
    public @Nullable Component getNarrationMessage(){
        return null;
    }

    @Override
    protected void draw(WidgetRenderContext context, GuiGraphicsHelper helper, int mouseX, int mouseY){
        GuiGraphicsExtractor graphics = context.guiGraphics();
        graphics.fill(this.x, this.y, this.x + this.width, this.y + this.height, NeonGui.BUTTON);
        if(!this.enabled)
            return;
        int thumbY = this.y + Math.round((this.height - this.thumbHeight) * this.row / (float)this.maxRow);
        boolean hovered = this.isHeld() || this.contains(mouseX, mouseY);
        graphics.fill(this.x, thumbY, this.x + this.width, thumbY + this.thumbHeight, hovered ? NeonGui.core(this.screen.color()) : NeonGui.glow(this.screen.color()));
    }
}
