package com.supermartijn642.launchpads.client.screen.components;

import com.supermartijn642.core.TextComponents;
import com.supermartijn642.core.gui.GuiGraphicsHelper;
import com.supermartijn642.core.gui.widget.WidgetRenderContext;
import com.supermartijn642.launchpads.client.screen.NeonGui;
import com.supermartijn642.launchpads.client.screen.PadScreen;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

import java.util.List;

public class LabelButton extends PadWidget {

    private final Component label;
    private final String tooltipKey;
    private boolean on;

    public LabelButton(PadScreen screen, int x, int y, int width, String labelKey, String tooltipKey, Runnable action){
        super(screen, x, y, width, 16, action, null);
        this.label = TextComponents.translation(labelKey).get();
        this.tooltipKey = tooltipKey;
    }

    public void update(boolean on){
        this.on = on;
    }

    @Override
    public Component getNarrationMessage(){
        return this.label;
    }

    @Override
    public List<Component> tooltip(){
        return wrap(TextComponents.translation(this.tooltipKey).get());
    }

    @Override
    protected void draw(WidgetRenderContext context, GuiGraphicsHelper helper, int mouseX, int mouseY){
        GuiGraphicsExtractor graphics = context.guiGraphics();
        Font font = context.font();
        boolean hovered = this.contains(mouseX, mouseY);
        NeonGui.button(graphics, this.x, this.y, this.width, this.height, this.screen.color(), this.on, hovered);
        NeonGui.centered(graphics, font, NeonGui.ellipsize(font, this.label, this.width - 4), this.x, this.width, this.y + 5, this.on ? NeonGui.core(this.screen.color()) : hovered ? NeonGui.INK : NeonGui.MUTED);
    }
}
