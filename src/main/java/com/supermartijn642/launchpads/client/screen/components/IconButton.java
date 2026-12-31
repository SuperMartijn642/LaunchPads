package com.supermartijn642.launchpads.client.screen.components;

import com.supermartijn642.core.TextComponents;
import com.supermartijn642.core.gui.GuiGraphicsHelper;
import com.supermartijn642.core.gui.widget.WidgetRenderContext;
import com.supermartijn642.launchpads.client.screen.NeonGui;
import com.supermartijn642.launchpads.client.screen.PadScreen;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class IconButton extends PadWidget {

    private final NeonGui.Icon icon;
    private final @Nullable Component label;

    public IconButton(PadScreen screen, int x, int y, int size, NeonGui.Icon icon, @Nullable String translationKey, Runnable action){
        super(screen, x, y, size, size, action, null);
        this.icon = icon;
        this.label = translationKey == null ? null : TextComponents.translation(translationKey).get();
    }

    @Override
    public @Nullable Component getNarrationMessage(){
        return this.label;
    }

    @Override
    public List<Component> tooltip(){
        return this.label == null ? List.of() : wrap(this.label);
    }

    @Override
    protected void draw(WidgetRenderContext context, GuiGraphicsHelper helper, int mouseX, int mouseY){
        GuiGraphicsExtractor graphics = context.guiGraphics();
        boolean hovered = this.contains(mouseX, mouseY);
        NeonGui.button(graphics, this.x, this.y, this.width, this.height, this.screen.color(), false, hovered);
        this.icon.drawCentered(graphics, this.x, this.y, this.width, this.height, hovered ? NeonGui.core(this.screen.color()) : NeonGui.INK);
    }
}
