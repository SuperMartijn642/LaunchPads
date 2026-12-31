package com.supermartijn642.launchpads.client.screen.components;

import com.supermartijn642.core.TextComponents;
import com.supermartijn642.core.gui.GuiGraphicsHelper;
import com.supermartijn642.core.gui.widget.WidgetRenderContext;
import com.supermartijn642.launchpads.client.screen.NeonGui;
import com.supermartijn642.launchpads.client.screen.PadScreen;
import com.supermartijn642.launchpads.pad.NeonColor;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.function.Supplier;

public class SettingRow extends PadWidget {

    private static final int ARROW_WIDTH = 12;

    private final Component label;
    private final int options;
    private int option;
    private Component value;
    private Supplier<Component> description;
    private boolean enabled = true;

    public SettingRow(PadScreen screen, int x, int y, int width, int height, String translationKey, int options, Runnable next, Runnable previous){
        super(screen, x, y, width, height, next, previous);
        this.label = TextComponents.translation(translationKey).get();
        this.options = options;
    }

    public void update(int option, Component value, Supplier<Component> description){
        this.option = option;
        this.value = value;
        this.description = description;
    }

    public void setEnabled(boolean enabled){
        this.enabled = enabled;
    }

    @Override
    protected boolean isClickable(){
        return this.enabled;
    }

    @Override
    protected void leftClicked(int mouseX){
        if(mouseX < this.x + ARROW_WIDTH)
            this.rightClicked();
        else
            super.leftClicked(mouseX);
    }

    @Override
    public Component getNarrationMessage(){
        return this.label;
    }

    @Override
    public List<Component> tooltip(){
        return this.titled(this.value, this.description.get());
    }

    @Override
    protected void draw(WidgetRenderContext context, GuiGraphicsHelper helper, int mouseX, int mouseY){
        GuiGraphicsExtractor graphics = context.guiGraphics();
        Font font = context.font();
        NeonColor color = this.screen.color();
        boolean hovered = this.enabled && this.contains(mouseX, mouseY);
        boolean onLeftArrow = hovered && mouseX < this.x + ARROW_WIDTH;
        int extra = (this.height - 28) / 2;
        NeonGui.button(graphics, this.x, this.y, this.width, this.height, color, false, hovered);
        NeonGui.centered(graphics, font, NeonGui.ellipsize(font, this.label, this.width - 6), this.x, this.width, this.y + 3 + extra, NeonGui.MUTED);
        int valueY = this.y + 14 + extra;
        NeonGui.centered(graphics, font, NeonGui.ellipsize(font, this.value, this.width - 20), this.x, this.width, valueY, NeonGui.core(color));
        NeonGui.Icon.LEFT.draw(graphics, this.x + 3, valueY, onLeftArrow ? NeonGui.INK : NeonGui.glow(color));
        NeonGui.Icon.RIGHT.draw(graphics, this.x + this.width - 7, valueY, hovered && !onLeftArrow ? NeonGui.INK : NeonGui.glow(color));

        // One part per option
        int barX = this.x + 4, barWidth = this.width - 8, barY = this.y + this.height - 4;
        for(int i = 0; i < this.options; i++){
            int from = barX + Math.round(i * (barWidth + 1) / (float)this.options);
            int to = barX + Math.round((i + 1) * (barWidth + 1) / (float)this.options) - 1;
            graphics.fill(from, barY, to, barY + 2, i == this.option ? NeonGui.core(color) : NeonGui.LINE);
        }
        if(!this.enabled)
            NeonGui.greyOut(graphics, this.x, this.y, this.width, this.height);
    }
}
