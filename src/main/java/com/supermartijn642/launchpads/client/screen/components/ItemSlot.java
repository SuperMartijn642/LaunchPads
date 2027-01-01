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

    private static final Component MISSING_MARK = TextComponents.string("?").get();

    private final @Nullable String emptyTooltipKey;
    private ItemStack stack = ItemStack.EMPTY;
    private @Nullable String missingId;
    private boolean on;
    private String actionKey;

    public ItemSlot(PadScreen screen, int x, int y, @Nullable String emptyTooltipKey, Runnable action){
        super(screen, x, y, 18, 18, action, action);
        this.emptyTooltipKey = emptyTooltipKey;
    }

    public void update(ItemStack stack, boolean on, String actionKey){
        this.stack = stack;
        this.missingId = null;
        this.on = on;
        this.actionKey = actionKey;
    }

    public void updateMissing(String missingId, String actionKey){
        this.stack = ItemStack.EMPTY;
        this.missingId = missingId;
        this.on = true;
        this.actionKey = actionKey;
    }

    private Component missingText(){
        return TextComponents.translation("launchpads.screen.item.missing", this.missingId).get();
    }

    @Override
    protected boolean isClickable(){
        return this.missingId != null || !this.stack.isEmpty();
    }

    @Override
    public @Nullable Component getNarrationMessage(){
        if(this.missingId != null)
            return this.missingText();
        return this.stack.isEmpty() ? null : this.stack.getHoverName();
    }

    @Override
    public List<Component> tooltip(){
        if(!this.isClickable())
            return this.emptyTooltipKey == null ? List.of() : wrap(TextComponents.translation(this.emptyTooltipKey).get());
        List<Component> lines = new ArrayList<>();
        if(this.missingId == null)
            lines.addAll(Screen.getTooltipFromItem(ClientUtils.getMinecraft(), this.stack));
        else{
            for(Component line : wrap(this.missingText()))
                lines.add(line.copy().withColor(NeonGui.BAD));
        }
        lines.add(TextComponents.translation(this.actionKey).get().withColor(NeonGui.MUTED));
        return lines;
    }

    @Override
    protected void draw(WidgetRenderContext context, GuiGraphicsHelper helper, int mouseX, int mouseY){
        GuiGraphicsExtractor graphics = context.guiGraphics();
        NeonGui.button(graphics, this.x, this.y, this.width, this.height, this.screen.color(), this.on, this.isClickable() && this.contains(mouseX, mouseY));
        if(this.missingId != null)
            NeonGui.centered(graphics, context.font(), MISSING_MARK, this.x, this.width, NeonGui.middle(this.y, this.height), NeonGui.BAD);
        else if(!this.stack.isEmpty())
            graphics.item(this.stack, this.x + 1, this.y + 1);
    }
}
