package com.supermartijn642.launchpads.client.screen.components;

import com.supermartijn642.core.ClientUtils;
import com.supermartijn642.core.gui.widget.WidgetRenderContext;
import com.supermartijn642.launchpads.client.screen.NeonGui;
import com.supermartijn642.launchpads.client.screen.PadScreen;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.List;

public class TextLine extends PadWidget {

    private final Component text, tooltip;

    public TextLine(PadScreen screen, int x, int y, int width, Component text, Component tooltip){
        super(screen, x, y, width, 9);
        this.text = text;
        this.tooltip = tooltip;
    }

    @Override
    public Component getNarrationMessage(){
        return this.text;
    }

    @Override
    public List<Component> tooltip(){
        return wrap(this.tooltip);
    }

    @Override
    protected void draw(WidgetRenderContext context, GuiGraphics graphics, int mouseX, int mouseY){
        Font font = ClientUtils.getFontRenderer();
        NeonGui.text(graphics, font, NeonGui.ellipsize(font, this.text, this.width), this.x, this.y + 1, NeonGui.MUTED);
    }
}
