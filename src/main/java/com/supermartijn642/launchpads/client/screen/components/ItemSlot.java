package com.supermartijn642.launchpads.client.screen.components;

import com.supermartijn642.core.ClientUtils;
import com.supermartijn642.core.TextComponents;
import com.supermartijn642.core.gui.GuiGraphicsHelper;
import com.supermartijn642.core.gui.widget.WidgetRenderContext;
import com.supermartijn642.launchpads.client.screen.NeonGui;
import com.supermartijn642.launchpads.client.screen.PadScreen;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public class ItemSlot extends PadWidget {

    private final @Nullable String emptyTooltipKey;
    private ItemStack stack = ItemStack.EMPTY;
    private boolean on;
    private String actionKey;

    public ItemSlot(PadScreen screen, int x, int y, @Nullable String emptyTooltipKey, Runnable action){
        super(screen, x, y, 18, 18, action, action);
        this.emptyTooltipKey = emptyTooltipKey;
    }

    public void update(ItemStack stack, boolean on, String actionKey){
        this.stack = stack;
        this.on = on;
        this.actionKey = actionKey;
    }

    @Override
    protected boolean isClickable(){
        return !this.stack.isEmpty();
    }

    @Override
    public @Nullable Component getNarrationMessage(){
        return this.stack.isEmpty() ? null : this.stack.getHoverName();
    }

    @Override
    public List<Component> tooltip(){
        if(this.stack.isEmpty())
            return this.emptyTooltipKey == null ? List.of() : wrap(TextComponents.translation(this.emptyTooltipKey).get());
        List<Component> lines = new ArrayList<>(Screen.getTooltipFromItem(ClientUtils.getMinecraft(), this.stack));
        lines.add(TextComponents.translation(this.actionKey).get().withColor(NeonGui.MUTED));
        return lines;
    }

    @Override
    protected void draw(WidgetRenderContext context, GuiGraphicsHelper helper, int mouseX, int mouseY){
        GuiGraphicsExtractor graphics = context.guiGraphics();
        NeonGui.button(graphics, this.x, this.y, this.width, this.height, this.screen.color(), this.on, !this.stack.isEmpty() && this.contains(mouseX, mouseY));
        if(!this.stack.isEmpty())
            graphics.item(this.stack, this.x + 1, this.y + 1);
    }
}
