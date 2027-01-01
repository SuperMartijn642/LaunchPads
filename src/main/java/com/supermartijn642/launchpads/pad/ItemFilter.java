package com.supermartijn642.launchpads.pad;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import org.jetbrains.annotations.Nullable;

import java.util.*;

/**
 * Free slots are {@code null}. An empty list launches every item.
 */
public record ItemFilter(boolean deny, boolean matchComponents, boolean matchTags, List<@Nullable FilterItem> slots) {

    public static final int SLOTS = 9;
    public static final ItemFilter EMPTY = new ItemFilter(false, false, false, Collections.nCopies(SLOTS, null));
    private static final Identifier HIDDEN_TAG = Identifier.fromNamespaceAndPath("c", "hidden_from_recipe_viewers");

    private record Slot(int index, FilterItem item) {
        private static final Codec<Slot> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.intRange(0, SLOTS - 1).fieldOf("slot").forGetter(Slot::index),
            FilterItem.CODEC.fieldOf("item").forGetter(Slot::item)
        ).apply(instance, Slot::new));
    }

    private static final Codec<List<@Nullable FilterItem>> SLOTS_CODEC = Slot.CODEC.listOf().xmap(
        list -> {
            FilterItem[] slots = new FilterItem[SLOTS];
            for(Slot slot : list)
                slots[slot.index()] = slot.item();
            return Arrays.asList(slots);
        },
        slots -> {
            List<Slot> list = new ArrayList<>();
            for(int i = 0; i < slots.size(); i++){
                FilterItem item = slots.get(i);
                if(item != null)
                    list.add(new Slot(i, item));
            }
            return list;
        }
    );
    public static final Codec<ItemFilter> CODEC = RecordCodecBuilder.create(instance -> instance.group(
        Codec.BOOL.optionalFieldOf("deny", false).forGetter(ItemFilter::deny),
        Codec.BOOL.optionalFieldOf("match_components", false).forGetter(ItemFilter::matchComponents),
        Codec.BOOL.optionalFieldOf("match_tags", false).forGetter(ItemFilter::matchTags),
        SLOTS_CODEC.optionalFieldOf("items", EMPTY.slots).forGetter(ItemFilter::slots)
    ).apply(instance, ItemFilter::new));
    public static final StreamCodec<RegistryFriendlyByteBuf,ItemFilter> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.BOOL, ItemFilter::deny,
        ByteBufCodecs.BOOL, ItemFilter::matchComponents,
        ByteBufCodecs.BOOL, ItemFilter::matchTags,
        ByteBufCodecs.optional(FilterItem.STREAM_CODEC).map(item -> item.orElse(null), Optional::ofNullable).apply(ByteBufCodecs.list(SLOTS)), ItemFilter::slots,
        ItemFilter::new
    );

    public ItemFilter {
        slots = fixSlots(slots);
    }

    private static List<@Nullable FilterItem> fixSlots(List<@Nullable FilterItem> slots){
        FilterItem[] fixed = new FilterItem[SLOTS];
        for(int i = 0; i < Math.min(SLOTS, slots.size()); i++){
            FilterItem item = slots.get(i);
            if(item != null)
                fixed[i] = item.withCount(1);
        }
        return Collections.unmodifiableList(Arrays.asList(fixed));
    }

    public int count(){
        int count = 0;
        for(FilterItem item : this.slots){
            if(item != null)
                count++;
        }
        return count;
    }

    public boolean isEmpty(){
        return this.count() == 0;
    }

    public boolean allows(ItemStack stack){
        if(this.isEmpty())
            return true;
        for(FilterItem item : this.slots){
            if(item != null && !item.isMissing() && this.matches(item.template(), stack))
                return !this.deny;
        }
        return this.deny;
    }

    /**
     * XP orbs count as items without a type: they are launched with an empty list or a deny list.
     */
    public boolean allowsExperience(){
        return this.isEmpty() || this.deny;
    }

    private boolean matches(ItemStackTemplate template, ItemStack stack){
        boolean sameItem = template.item().value() == stack.getItem();
        if(!sameItem && !(this.matchTags && sharesTag(template.item().value(), stack)))
            return false;
        return !this.matchComponents || template.components().equals(stack.getComponentsPatch());
    }

    private static boolean sharesTag(Item item, ItemStack stack){
        return item.builtInRegistryHolder().tags().anyMatch(tag -> isMatchingTag(tag) && stack.is(tag));
    }

    private static boolean isMatchingTag(TagKey<Item> tag){
        Identifier id = tag.location();
        if(id.getNamespace().equals("c"))
            return !id.equals(HIDDEN_TAG);
        if(id.getNamespace().equals("minecraft"))
            return BuiltInRegistries.BLOCK.get(TagKey.create(Registries.BLOCK, id)).isPresent();
        return false;
    }

    public int indexOf(ItemStack stack){
        for(int i = 0; i < this.slots.size(); i++){
            FilterItem item = this.slots.get(i);
            if(item == null || item.isMissing())
                continue;
            ItemStackTemplate template = item.template();
            if(template.item().value() == stack.getItem() && template.components().equals(stack.getComponentsPatch()))
                return i;
        }
        return -1;
    }

    public boolean contains(ItemStack stack){
        return this.indexOf(stack) >= 0;
    }

    public ItemFilter withAdded(ItemStack stack){
        if(stack.isEmpty() || this.contains(stack))
            return this;
        int index = this.slots.indexOf(null);
        return index < 0 ? this : this.withSlot(index, new FilterItem(ItemStackTemplate.fromNonEmptyStack(stack.copyWithCount(1))));
    }

    public ItemFilter withSlot(int index, @Nullable FilterItem item){
        List<FilterItem> slots = new ArrayList<>(this.slots);
        slots.set(index, item);
        return new ItemFilter(this.deny, this.matchComponents, this.matchTags, slots);
    }

    public ItemFilter cleared(){
        return new ItemFilter(this.deny, this.matchComponents, this.matchTags, EMPTY.slots);
    }

    public ItemFilter withDeny(boolean deny){
        return new ItemFilter(deny, this.matchComponents, this.matchTags, this.slots);
    }

    public ItemFilter withMatchComponents(boolean matchComponents){
        return new ItemFilter(this.deny, matchComponents, this.matchTags, this.slots);
    }

    public ItemFilter withMatchTags(boolean matchTags){
        return new ItemFilter(this.deny, this.matchComponents, matchTags, this.slots);
    }
}
