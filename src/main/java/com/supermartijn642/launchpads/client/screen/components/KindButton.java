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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;

public class KindButton extends PadWidget {

    private final EntityKind kind;
    private final Component name;
    private final ItemStack icon;
    private boolean on;

    public KindButton(PadScreen screen, EntityKind kind, int x, int y, int width, Runnable action){
        super(screen, x, y, width, 18, action, action);
        this.kind = kind;
        this.name = TextComponents.translation(kind.translationKey()).get();
        this.icon = new ItemStack(switch(kind){
            case PLAYERS -> Items.PLAYER_HEAD;
            case ANIMALS -> Items.COW_SPAWN_EGG;
            case MONSTERS -> Items.ZOMBIE_SPAWN_EGG;
            case ITEMS -> Items.WHEAT;
            case OTHER -> Items.MINECART;
        });
    }

    public void update(KindFilters filters){
        this.on = filters.has(this.kind);
    }

    @Override
    public Component getNarrationMessage(){
        return this.name;
    }

    @Override
    public List<Component> tooltip(){
        List<Component> lines = this.titled(this.name, this.kind == EntityKind.OTHER ? TextComponents.translation("launchpads.screen.other.tooltip").get() : null);
        lines.add(FilterTexts.launched(this.on));
        return lines;
    }

    @Override
    protected void draw(WidgetRenderContext context, GuiGraphics graphics, int mouseX, int mouseY){
        Font font = ClientUtils.getFontRenderer();
        NeonGui.button(graphics, this.x, this.y, this.width, this.height, this.screen.color(), this.on, this.contains(mouseX, mouseY));
        graphics.renderItem(this.icon, this.x + 4, this.y + 1);
        if(this.on)
            graphics.fill(this.x + 1, this.y + 1, this.x + 3, this.y + 17, NeonGui.core(this.screen.color()));
        else{
            // Above the item, which is drawn with depth
            graphics.pose().pushPose();
            graphics.pose().translate(0, 0, 200);
            graphics.fill(this.x + 4, this.y + 1, this.x + 20, this.y + 17, NeonGui.fade(NeonGui.BUTTON, 0.6f));
            graphics.pose().popPose();
        }
        NeonGui.text(graphics, font, NeonGui.ellipsize(font, this.name, this.width - 24), this.x + 22, NeonGui.middle(this.y, this.height) + 1, this.on ? NeonGui.INK : NeonGui.MUTED);
    }
}
