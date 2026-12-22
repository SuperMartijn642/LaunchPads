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

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * Nine item slots, matched by item, optionally by components and by shared tags. An empty list launches every item.
 */
public record ItemFilter(boolean deny, boolean matchComponents, boolean matchTags, List<Optional<ItemStackTemplate>> slots) {

    public static final int SLOTS = 9;
    public static final ItemFilter EMPTY = new ItemFilter(false, false, false, Collections.nCopies(SLOTS, Optional.empty()));
    private static final Identifier HIDDEN_TAG = Identifier.fromNamespaceAndPath("c", "hidden_from_recipe_viewers");

    private record Slot(int index, ItemStackTemplate item) {
        private static final Codec<Slot> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.intRange(0, SLOTS - 1).fieldOf("slot").forGetter(Slot::index),
            ItemStackTemplate.CODEC.fieldOf("item").forGetter(Slot::item)
        ).apply(instance, Slot::new));
    }

    private static final Codec<List<Optional<ItemStackTemplate>>> SLOTS_CODEC = Slot.CODEC.listOf().xmap(
        list -> {
            List<Optional<ItemStackTemplate>> slots = new ArrayList<>(Collections.nCopies(SLOTS, Optional.empty()));
            for(Slot slot : list)
                slots.set(slot.index(), Optional.of(slot.item()));
            return List.copyOf(slots);
        },
        slots -> {
            List<Slot> list = new ArrayList<>();
            for(int i = 0; i < slots.size(); i++){
                int index = i;
                slots.get(i).ifPresent(item -> list.add(new Slot(index, item)));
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
        ByteBufCodecs.optional(ItemStackTemplate.STREAM_CODEC).apply(ByteBufCodecs.list(SLOTS)).map(ItemFilter::fixSize, slots -> slots), ItemFilter::slots,
        ItemFilter::new
    );

    public ItemFilter {
        slots = fixSize(slots);
    }

    private static List<Optional<ItemStackTemplate>> fixSize(List<Optional<ItemStackTemplate>> slots){
        if(slots.size() == SLOTS)
            return List.copyOf(slots);
        List<Optional<ItemStackTemplate>> fixed = new ArrayList<>(Collections.nCopies(SLOTS, Optional.empty()));
        for(int i = 0; i < Math.min(SLOTS, slots.size()); i++)
            fixed.set(i, slots.get(i));
        return List.copyOf(fixed);
    }

    public boolean isEmpty(){
        return this.slots.stream().noneMatch(Optional::isPresent);
    }

    /**
     * Whether an item entity with the given stack may be launched.
     */
    public boolean allows(ItemStack stack){
        if(this.isEmpty())
            return true;
        boolean matches = this.slots.stream().flatMap(Optional::stream).anyMatch(template -> this.matches(template, stack));
        return matches != this.deny;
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

    public boolean contains(ItemStack stack){
        return this.slots.stream().flatMap(Optional::stream)
            .anyMatch(template -> template.item().value() == stack.getItem() && template.components().equals(stack.getComponentsPatch()));
    }

    /**
     * Copies the stack into the first free slot, unless the same item with the same data is already in the filter.
     */
    public ItemFilter withAdded(ItemStack stack){
        if(stack.isEmpty() || this.contains(stack))
            return this;
        List<Optional<ItemStackTemplate>> slots = new ArrayList<>(this.slots);
        for(int i = 0; i < slots.size(); i++){
            if(slots.get(i).isEmpty()){
                slots.set(i, Optional.of(ItemStackTemplate.fromNonEmptyStack(stack.copyWithCount(1))));
                return new ItemFilter(this.deny, this.matchComponents, this.matchTags, slots);
            }
        }
        return this;
    }

    public ItemFilter withSlot(int index, Optional<ItemStackTemplate> item){
        List<Optional<ItemStackTemplate>> slots = new ArrayList<>(this.slots);
        slots.set(index, item.map(template -> template.withCount(1)));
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
