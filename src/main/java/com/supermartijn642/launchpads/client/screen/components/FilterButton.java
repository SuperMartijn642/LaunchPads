package com.supermartijn642.launchpads.client.screen.components;

import com.supermartijn642.core.TextComponents;
import com.supermartijn642.core.gui.GuiGraphicsHelper;
import com.supermartijn642.core.gui.widget.WidgetRenderContext;
import com.supermartijn642.launchpads.client.screen.NeonGui;
import com.supermartijn642.launchpads.client.screen.PadScreen;
import com.supermartijn642.launchpads.pad.EntityKind;
import com.supermartijn642.launchpads.pad.KindFilters;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

import java.util.List;

public class FilterButton extends PadWidget {

    private final EntityKind kind;
    private final Component label;
    private KindFilters filters = KindFilters.DEFAULT;

    public FilterButton(PadScreen screen, EntityKind kind, int x, int y, Runnable action){
        super(screen, x, y, 15, 18, action, null);
        this.kind = kind;
        this.label = TextComponents.translation("launchpads.screen.filter." + kind.getSerializedName() + ".tooltip").get();
    }

    public void update(KindFilters filters){
        this.filters = filters;
    }

    @Override
    public Component getNarrationMessage(){
        return this.label;
    }

    @Override
    public List<Component> tooltip(){
        return this.titled(this.label, FilterTexts.description(this.filters, this.kind));
    }

    @Override
    protected void draw(WidgetRenderContext context, GuiGraphicsHelper helper, int mouseX, int mouseY){
        GuiGraphicsExtractor graphics = context.guiGraphics();
        boolean hovered = this.contains(mouseX, mouseY), filtered = FilterTexts.size(this.filters, this.kind) > 0;
        NeonGui.button(graphics, this.x, this.y, this.width, this.height, this.screen.color(), filtered, hovered);
        NeonGui.Icon.FUNNEL.drawCentered(graphics, this.x, this.y, this.width, this.height, filtered || hovered ? NeonGui.core(this.screen.color()) : NeonGui.MUTED);
    }
}
