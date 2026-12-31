package com.supermartijn642.launchpads.client.screen.components;

import com.supermartijn642.core.ClientUtils;
import com.supermartijn642.core.TextComponents;
import com.supermartijn642.core.gui.widget.WidgetRenderContext;
import com.supermartijn642.launchpads.client.screen.NeonGui;
import com.supermartijn642.launchpads.client.screen.PadScreen;
import com.supermartijn642.launchpads.pad.EntityKind;
import com.supermartijn642.launchpads.pad.KindFilters;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

public class Footer extends PadWidget {

    private final EntityKind kind;
    private KindFilters filters = KindFilters.DEFAULT;
    private boolean listChosen;

    public Footer(PadScreen screen, EntityKind kind, int x, int y, int width, Runnable action){
        super(screen, x, y, width, 11, action, null);
        this.kind = kind;
    }

    public void update(KindFilters filters, boolean listChosen){
        this.filters = filters;
        this.listChosen = listChosen;
    }

    public void setY(int y){
        this.y = y;
    }

    @Override
    protected boolean isClickable(){
        return !this.filters.has(this.kind);
    }

    @Override
    public Component getNarrationMessage(){
        if(!this.filters.has(this.kind))
            return TextComponents.translation("launchpads.screen.kind_off", TextComponents.translation(this.kind.translationKey()).get()).get();
        if(this.listChosen && FilterTexts.size(this.filters, this.kind) == 0)
            return TextComponents.translation("launchpads.screen.list_empty." + this.kind.getSerializedName()).get();
        return FilterTexts.description(this.filters, this.kind);
    }

    @Override
    protected void draw(WidgetRenderContext context, GuiGraphics graphics, int mouseX, int mouseY){
        Font font = ClientUtils.getFontRenderer();
        int color = !this.isClickable() ? NeonGui.MUTED : this.contains(mouseX, mouseY) ? NeonGui.INK : NeonGui.WARNING;
        NeonGui.text(graphics, font, NeonGui.ellipsize(font, this.getNarrationMessage(), this.width), this.x, this.y + 2, color);
    }
}
