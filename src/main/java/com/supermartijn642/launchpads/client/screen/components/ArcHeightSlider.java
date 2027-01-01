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

import java.util.List;
import java.util.function.IntConsumer;

public class ArcHeightSlider extends DragWidget {

    private static final int MIN = TargetSlot.MIN_ARC_HEIGHT;

    private final Component label = TextComponents.translation("launchpads.screen.arc_height").get();
    private final int max;
    private final IntConsumer onChange;
    private int value = MIN;

    public ArcHeightSlider(PadScreen screen, int x, int y, int width, int max, IntConsumer onChange){
        super(screen, x, y, width, 18);
        this.max = Math.max(max, MIN + 1);
        this.onChange = onChange;
    }

    public void update(TargetSlot slot){
        this.value = slot.arcHeight();
        this.enabled = slot.hasTarget();
    }

    private void setValue(int value){
        this.value = Math.clamp(value, MIN, this.max);
        this.onChange.accept(this.value);
    }

    @Override
    protected void dragTo(int mouseX, int mouseY){
        float position = Math.clamp((mouseX - this.x - 2) / (float)Math.max(this.width - 5, 1), 0, 1);
        this.setValue(MIN + Math.round(position * (this.max - MIN)));
    }

    @Override
    public boolean mouseScrolled(int mouseX, int mouseY, double scrollAmount, boolean hasBeenHandled){
        if(hasBeenHandled || scrollAmount == 0 || !this.enabled || !this.contains(mouseX, mouseY))
            return false;
        this.setValue(this.value + (scrollAmount > 0 ? 1 : -1));
        return true;
    }

    @Override
    public Component getNarrationMessage(){
        return this.label;
    }

    @Override
    public List<Component> tooltip(){
        return wrap(TextComponents.translation(this.enabled ? "launchpads.screen.arc_height.tooltip" : "launchpads.screen.arc_height.no_target").get());
    }

    @Override
    protected void draw(WidgetRenderContext context, GuiGraphicsHelper helper, int mouseX, int mouseY){
        GuiGraphicsExtractor graphics = context.guiGraphics();
        Font font = context.font();
        NeonColor color = this.screen.color();
        boolean hovered = this.isHeld() || (this.enabled && this.contains(mouseX, mouseY));
        int value = Math.clamp(this.value, MIN, this.max);
        Component valueText = TextComponents.number(value).get();
        int right = this.x + this.width - 4;
        NeonGui.button(graphics, this.x, this.y, this.width, this.height, color, false, hovered);
        NeonGui.text(graphics, font, NeonGui.ellipsize(font, this.label, this.width - 12 - font.width(valueText)), this.x + 4, this.y + 3, NeonGui.INK);
        NeonGui.rightAligned(graphics, font, valueText, right, this.y + 3, NeonGui.core(color));
        int knob = this.x + 4 + Math.round((value - MIN) / (float)(this.max - MIN) * (this.width - 11));
        graphics.fill(this.x + 4, this.y + 13, right, this.y + 15, NeonGui.LINE);
        graphics.fill(this.x + 4, this.y + 13, knob, this.y + 15, NeonGui.glow(color));
        graphics.fill(knob, this.y + 12, knob + 3, this.y + 16, hovered ? NeonGui.INK : NeonGui.hot(color));
        if(!this.enabled)
            NeonGui.greyOut(graphics, this.x, this.y, this.width, this.height);
    }
}
