package com.supermartijn642.launchpads.client.screen.components;

import com.supermartijn642.core.TextComponents;
import com.supermartijn642.core.gui.GuiGraphicsHelper;
import com.supermartijn642.core.gui.widget.WidgetRenderContext;
import com.supermartijn642.launchpads.client.screen.NeonGui;
import com.supermartijn642.launchpads.client.screen.PadScreen;
import com.supermartijn642.launchpads.pad.NeonColor;
import com.supermartijn642.launchpads.pad.TargetSlot;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.List;

public class TargetTab extends PadWidget {

    private static final int HEIGHT = 17, OPEN_HEIGHT = 19;

    private final Component number;
    private final int bottom;
    private TargetSlot slot = TargetSlot.EMPTY;
    private ItemStack icon = ItemStack.EMPTY;
    private boolean open, active;

    public TargetTab(PadScreen screen, int x, int bottom, int width, int index, Runnable action){
        super(screen, x, bottom - HEIGHT, width, HEIGHT, action, action);
        this.number = TextComponents.number(index + 1).get();
        this.bottom = bottom;
    }

    public void update(TargetSlot slot, boolean open, boolean active){
        if(slot.block() != this.slot.block())
            this.icon = NeonGui.blockIcon(slot.block());
        this.slot = slot;
        this.open = open;
        this.active = active && slot.hasTarget();
        this.height = open ? OPEN_HEIGHT : HEIGHT;
        this.y = this.bottom - this.height;
    }

    @Override
    public Component getNarrationMessage(){
        return this.slot.displayName();
    }

    @Override
    public List<Component> tooltip(){
        // The panel below already says that the open tab has no target
        if(this.open && !this.slot.hasTarget())
            return List.of();
        String key = this.active ? "launchpads.screen.active_target.tooltip" : this.slot.hasTarget() ? null : "launchpads.screen.empty_target.tooltip";
        return this.titled(this.slot.hasTarget() ? this.slot.displayName() : TextComponents.translation("launchpads.target.none").get(), key == null ? null : TextComponents.translation(key).get());
    }

    @Override
    protected void draw(WidgetRenderContext context, GuiGraphicsHelper helper, int mouseX, int mouseY){
        GuiGraphicsExtractor graphics = context.guiGraphics();
        Font font = context.font();
        NeonColor color = this.screen.color();
        int core = NeonGui.core(color), right = this.x + this.width;
        boolean hovered = this.contains(mouseX, mouseY);
        if(this.open){
            // One with the panel below
            graphics.fill(this.x, this.y, right, this.y + 2, core);
            graphics.fill(this.x, this.y, this.x + 1, this.bottom + 1, core);
            graphics.fill(right - 1, this.y, right, this.bottom + 1, core);
            graphics.fill(this.x + 1, this.bottom, right - 1, this.bottom + 1, NeonGui.opaque(NeonGui.BACKGROUND));
        }else{
            graphics.fill(this.x, this.y, right, this.bottom, NeonGui.BUTTON);
            int edge = hovered ? NeonGui.glow(color) : NeonGui.LINE;
            graphics.fill(this.x, this.y, right, this.y + 1, edge);
            graphics.fill(this.x, this.y, this.x + 1, this.bottom, edge);
            graphics.fill(right - 1, this.y, right, this.bottom, edge);
        }

        int contentY = this.bottom - 17;
        NeonGui.text(graphics, font, this.number, this.x + 5, contentY + 5, this.open ? core : hovered ? NeonGui.INK : NeonGui.MUTED);
        if(this.slot.hasTarget()){
            graphics.item(this.icon, this.x + 14, contentY + 1);
            if(this.active)
                NeonGui.Icon.ACTIVE.draw(graphics, right - 10, contentY + 6, core);
        }else
            NeonGui.text(graphics, font, TextComponents.string("+").get(), this.x + 19, contentY + 5, NeonGui.MUTED);
    }
}
