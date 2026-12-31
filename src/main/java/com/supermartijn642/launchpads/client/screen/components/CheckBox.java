package com.supermartijn642.launchpads.client.screen.components;

import com.supermartijn642.core.ClientUtils;
import com.supermartijn642.core.TextComponents;
import com.supermartijn642.core.gui.GuiGraphicsHelper;
import com.supermartijn642.core.gui.widget.WidgetRenderContext;
import com.supermartijn642.launchpads.client.screen.NeonGui;
import com.supermartijn642.launchpads.client.screen.PadScreen;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

import java.util.List;

public class CheckBox extends PadWidget {

    private static final int BOX_SIZE = 9;

    private final String translationKey;
    private final Component label;
    private boolean checked;

    public CheckBox(PadScreen screen, int x, int y, String translationKey, Runnable action){
        super(screen, x, y, 0, BOX_SIZE + 2, action, null);
        this.translationKey = translationKey;
        this.label = TextComponents.translation(translationKey).get();
        this.width = 13 + ClientUtils.getFontRenderer().width(this.label);
    }

    public void update(boolean checked){
        this.checked = checked;
    }

    @Override
    public Component getNarrationMessage(){
        return this.label;
    }

    @Override
    public List<Component> tooltip(){
        return this.titled(this.label, TextComponents.translation(this.translationKey + ".tooltip").get());
    }

    @Override
    protected void draw(WidgetRenderContext context, GuiGraphicsHelper helper, int mouseX, int mouseY){
        GuiGraphicsExtractor graphics = context.guiGraphics();
        boolean hovered = this.contains(mouseX, mouseY);
        int boxY = this.y + 1;
        NeonGui.button(graphics, this.x, boxY, BOX_SIZE, BOX_SIZE, this.screen.color(), this.checked, hovered);
        if(this.checked)
            NeonGui.Icon.CHECK.drawCentered(graphics, this.x, boxY, BOX_SIZE, BOX_SIZE, NeonGui.core(this.screen.color()));
        NeonGui.text(graphics, context.font(), this.label, this.x + 13, boxY + 1, this.checked || hovered ? NeonGui.INK : NeonGui.MUTED);
    }
}
