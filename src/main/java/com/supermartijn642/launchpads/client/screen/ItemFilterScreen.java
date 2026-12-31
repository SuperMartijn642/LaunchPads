package com.supermartijn642.launchpads.client.screen;

import com.supermartijn642.core.ClientUtils;
import com.supermartijn642.core.TextComponents;
import com.supermartijn642.core.gui.GuiGraphicsHelper;
import com.supermartijn642.core.gui.widget.WidgetRenderContext;
import com.supermartijn642.launchpads.LaunchPadsSounds;
import com.supermartijn642.launchpads.block.LaunchPadBlockEntity;
import com.supermartijn642.launchpads.client.screen.components.CheckBox;
import com.supermartijn642.launchpads.client.screen.components.ItemSlot;
import com.supermartijn642.launchpads.pad.EntityKind;
import com.supermartijn642.launchpads.pad.ItemFilter;
import com.supermartijn642.launchpads.pad.KindFilters;
import com.supermartijn642.launchpads.pad.PadData;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class ItemFilterScreen extends FilterScreen {

    private static final int INVENTORY_SLOTS = 36;

    private final List<ItemSlot> filterSlots = new ArrayList<>();
    private final List<ItemSlot> inventorySlots = new ArrayList<>();
    private CheckBox componentsBox, tagsBox;
    private @Nullable ItemFilter shownItems;
    private List<ItemStack> shownStacks = List.of();

    public ItemFilterScreen(LaunchPadBlockEntity pad, PadScreenState state){
        super(pad, state, EntityKind.ITEMS, 192, 218, 58, 57, 202);
    }

    @Override
    protected void addWidgets(LaunchPadBlockEntity pad){
        super.addWidgets(pad);
        for(int i = 0; i < ItemFilter.SLOTS; i++){
            int index = i;
            this.filterSlots.add(this.addWidget(new ItemSlot(this, 7 + 20 * i, 36, "launchpads.screen.empty_slot.tooltip", () -> this.removeItem(index))));
        }
        this.componentsBox = this.addWidget(new CheckBox(this, 7, 78, "launchpads.screen.match_components", this::toggleMatchComponents));
        this.tagsBox = this.addWidget(new CheckBox(this, 7, 91, "launchpads.screen.match_tags", this::toggleMatchTags));
        for(int i = 0; i < INVENTORY_SLOTS; i++){
            int slot = i;
            int y = slot < 9 ? 181 : 119 + 20 * (slot / 9 - 1);
            this.inventorySlots.add(this.addWidget(new ItemSlot(this, 7 + 20 * (slot % 9), y, null, () -> this.toggleItem(slot))));
        }
    }

    @Override
    protected KindFilters cleared(KindFilters filters){
        return filters.withItems(filters.items().cleared());
    }

    @Override
    protected KindFilters withDeny(KindFilters filters, boolean deny){
        return filters.withItems(filters.items().withDeny(deny));
    }

    @Override
    protected void renderPage(WidgetRenderContext context, GuiGraphicsHelper helper, int mouseX, int mouseY, LaunchPadBlockEntity pad, PadData data){
        super.renderPage(context, helper, mouseX, mouseY, pad, data);
        ItemFilter items = this.target(data).filters().items();
        boolean full = items.slots().stream().allMatch(Optional::isPresent);
        GuiGraphicsExtractor graphics = context.guiGraphics();
        Font font = context.font();
        NeonGui.text(graphics, font, TextComponents.translation("launchpads.screen.item_list").get(), 7, 26, NeonGui.MUTED);
        NeonGui.text(graphics, font, TextComponents.translation("launchpads.screen.your_inventory").get(), 7, 108, NeonGui.MUTED);
        NeonGui.rightAligned(graphics, font, TextComponents.translation(full ? "launchpads.screen.list_full" : "launchpads.screen.click_to_add").get(), 185, 108, full ? NeonGui.WARNING : NeonGui.MUTED);

        if(items != this.shownItems){
            this.shownItems = items;
            this.shownStacks = items.slots().stream().map(template -> template.map(ItemStackTemplate::create).orElse(ItemStack.EMPTY)).toList();
        }
        for(int i = 0; i < ItemFilter.SLOTS; i++){
            ItemStack stack = this.shownStacks.get(i);
            this.filterSlots.get(i).update(stack, !stack.isEmpty(), "launchpads.screen.item.remove");
        }
        this.componentsBox.update(items.matchComponents());
        this.tagsBox.update(items.matchTags());
        Inventory inventory = ClientUtils.getPlayer().getInventory();
        for(int i = 0; i < INVENTORY_SLOTS; i++){
            ItemStack stack = inventory.getItem(i);
            boolean contained = !stack.isEmpty() && items.contains(stack);
            this.inventorySlots.get(i).update(stack, contained, contained ? "launchpads.screen.item.remove" : full ? "launchpads.screen.list_full" : "launchpads.screen.item.add");
        }
    }

    private void setItems(ItemFilter items){
        this.setFilters(this.filters().withItems(items));
    }

    private void removeItem(int index){
        this.setItems(this.filters().items().withSlot(index, Optional.empty()));
        this.play(LaunchPadsSounds.SCREEN_OFF);
    }

    private void toggleItem(int slot){
        ItemStack stack = ClientUtils.getPlayer().getInventory().getItem(slot);
        if(stack.isEmpty())
            return;
        ItemFilter items = this.filters().items();
        for(int i = 0; i < ItemFilter.SLOTS; i++){
            if(isSameItem(items.slots().get(i), stack)){
                this.removeItem(i);
                return;
            }
        }
        // The same filter comes back when the list is full
        ItemFilter added = items.withAdded(stack);
        if(added != items)
            this.setItems(added);
        this.play(added == items ? LaunchPadsSounds.SCREEN_OFF : LaunchPadsSounds.SCREEN_ON);
    }

    private void toggleMatchComponents(){
        ItemFilter items = this.filters().items();
        this.setItems(items.withMatchComponents(!items.matchComponents()));
        this.play(items.matchComponents() ? LaunchPadsSounds.SCREEN_OFF : LaunchPadsSounds.SCREEN_ON);
    }

    private void toggleMatchTags(){
        ItemFilter items = this.filters().items();
        this.setItems(items.withMatchTags(!items.matchTags()));
        this.play(items.matchTags() ? LaunchPadsSounds.SCREEN_OFF : LaunchPadsSounds.SCREEN_ON);
    }

    private static boolean isSameItem(Optional<ItemStackTemplate> template, ItemStack stack){
        return template.isPresent() && template.get().item().value() == stack.getItem() && template.get().components().equals(stack.getComponentsPatch());
    }

    public List<ItemSlot> filterSlots(){
        return this.filterSlots;
    }

    public void acceptGhostItem(int slot, ItemStack stack){
        if(stack.isEmpty() || !this.validateObjectOrClose())
            return;
        // An item that's already in another slot moves
        ItemFilter items = this.filters().items();
        for(int i = 0; i < ItemFilter.SLOTS; i++){
            if(isSameItem(items.slots().get(i), stack))
                items = items.withSlot(i, Optional.empty());
        }
        this.setItems(items.withSlot(slot, Optional.of(ItemStackTemplate.fromNonEmptyStack(stack.copyWithCount(1)))));
        this.play(LaunchPadsSounds.SCREEN_ON);
    }
}
