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

public class PickButton extends PadWidget {

    private static final int TEXT_COLOR = 0xFF031014;

    private final Component label = TextComponents.translation("launchpads.screen.pick").get();

    public PickButton(PadScreen screen, int right, int y, Runnable action){
        super(screen, right, y, 0, 18, action, null);
        this.width = ClientUtils.getFontRenderer().width(this.label) + 11;
        this.x = right - this.width;
    }

    @Override
    public Component getNarrationMessage(){
        return this.label;
    }

    @Override
    public List<Component> tooltip(){
        return wrap(TextComponents.translation("launchpads.screen.pick.tooltip", ClientUtils.getMinecraft().options.keyUse.getTranslatedKeyMessage()).get());
    }

    @Override
    protected void draw(WidgetRenderContext context, GuiGraphicsHelper helper, int mouseX, int mouseY){
        GuiGraphicsExtractor graphics = context.guiGraphics();
        int core = NeonGui.core(this.screen.color()), hot = NeonGui.hot(this.screen.color());
        graphics.fill(this.x, this.y, this.x + this.width, this.y + this.height, this.contains(mouseX, mouseY) ? NeonGui.lerp(core, hot, 0.5f) : core);
        graphics.outline(this.x, this.y, this.width, this.height, hot);
        NeonGui.centered(graphics, context.font(), this.label, this.x, this.width, NeonGui.middle(this.y, this.height) + 1, TEXT_COLOR);
    }
}
