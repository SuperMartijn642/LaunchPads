package com.supermartijn642.launchpads.client.screen.components;

import com.supermartijn642.core.TextComponents;
import com.supermartijn642.core.gui.widget.MutableWidgetRenderContext;
import com.supermartijn642.core.gui.widget.WidgetRenderContext;
import com.supermartijn642.launchpads.client.screen.NeonGui;
import com.supermartijn642.launchpads.client.screen.PadScreen;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Consumer;

public abstract class Tile<T extends Tile.Entry> extends PadWidget {

    public interface Entry {

        Object key();

        Component name();
    }

    public record State(boolean selected, boolean deny, boolean allowed, boolean kindOn) {
    }

    private static final int WIDTH = 66;

    private final int viewHeight;
    private final Consumer<T> onToggle;
    private @Nullable T entry;
    private State state;
    private float angle;

    public Tile(PadScreen screen, int x, int y, int height, int viewHeight, Consumer<T> onToggle){
        super(screen, x, y, WIDTH, height);
        this.viewHeight = viewHeight;
        this.onToggle = onToggle;
        this.setVisible(false);
    }

    public void update(T entry, State state, float angle){
        this.entry = entry;
        this.state = state;
        this.angle = angle;
        this.setVisible(true);
    }

    @Override
    protected boolean isClickable(){
        return true;
    }

    @Override
    protected void leftClicked(int mouseX){
        this.onToggle.accept(this.entry);
    }

    @Override
    protected void rightClicked(){
        this.onToggle.accept(this.entry);
    }

    @Override
    public @Nullable Component getNarrationMessage(){
        return this.entry == null ? null : this.entry.name();
    }

    @Override
    public List<Component> tooltip(){
        List<Component> lines = this.titled(this.entry.name(), null);
        lines.add(FilterTexts.launched(this.state.allowed() && this.state.kindOn()));
        lines.add(TextComponents.translation(this.state.selected() ? "launchpads.screen.tile.remove" : "launchpads.screen.tile.add").get().withColor(NeonGui.MUTED));
        return lines;
    }

    protected abstract void drawModel(WidgetRenderContext context, T entry, int x, int y, int width, int height, float angle);

    protected abstract void drawText(GuiGraphics graphics, T entry, int color);

    @Override
    protected void draw(WidgetRenderContext context, GuiGraphics graphics, int mouseX, int mouseY){
        NeonGui.button(graphics, this.x, this.y, this.width, this.height, this.screen.color(), this.state.selected(), this.contains(mouseX, mouseY));
        NeonGui.view(graphics, this.x + 2, this.y + 2, this.width - 4, this.viewHeight);
        this.drawModel(context, this.entry, this.x + 2, this.y + 2, this.width - 4, this.viewHeight, this.angle);
        this.drawText(graphics, this.entry, this.state.selected() ? NeonGui.core(this.screen.color()) : this.state.allowed() ? NeonGui.INK : NeonGui.MUTED);
    }

    /**
     * The dimming and the marks go on top of the models of all tiles.
     */
    @Override
    public void renderForeground(WidgetRenderContext context, int mouseX, int mouseY){
        if(!this.isVisible())
            return;
        GuiGraphics graphics = ((MutableWidgetRenderContext)context).guiGraphics();
        if(!this.state.allowed())
            graphics.fill(this.x + 2, this.y + 2, this.x + this.width - 2, this.y + 2 + this.viewHeight, NeonGui.fade(NeonGui.DARK, 0.6f));
        if(this.state.selected()){
            int markX = this.x + this.width - 14;
            graphics.fill(markX, this.y + 2, markX + 12, this.y + 13, NeonGui.DARK);
            (this.state.deny() ? NeonGui.Icon.BAD : NeonGui.Icon.CHECK).drawCentered(graphics, markX, this.y + 2, 12, 11, this.state.deny() ? NeonGui.BAD : NeonGui.core(this.screen.color()));
        }
    }
}
