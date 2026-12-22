package com.supermartijn642.launchpads.pad;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The item of a stack with its count and components, comparable by value. Stands in for the game's class of the same name,
 * which this version doesn't have, and reads and writes the same format.
 */
public record ItemStackTemplate(Holder<Item> item, int count, DataComponentPatch components) {

    public static final MapCodec<ItemStackTemplate> MAP_CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
        ItemStack.ITEM_NON_AIR_CODEC.fieldOf("id").forGetter(ItemStackTemplate::item),
        ExtraCodecs.intRange(1, 99).optionalFieldOf("count", 1).forGetter(ItemStackTemplate::count),
        DataComponentPatch.CODEC.optionalFieldOf("components", DataComponentPatch.EMPTY).forGetter(ItemStackTemplate::components)
    ).apply(instance, ItemStackTemplate::new));
    public static final Codec<ItemStackTemplate> CODEC = Codec.withAlternative(MAP_CODEC.codec(), ItemStack.ITEM_NON_AIR_CODEC, item -> new ItemStackTemplate(item));
    public static final StreamCodec<RegistryFriendlyByteBuf,ItemStackTemplate> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.holderRegistry(Registries.ITEM), ItemStackTemplate::item,
        ByteBufCodecs.VAR_INT, ItemStackTemplate::count,
        DataComponentPatch.STREAM_CODEC, ItemStackTemplate::components,
        ItemStackTemplate::new
    );

    public ItemStackTemplate {
        if(count == 0 || item.value() == Items.AIR)
            throw new IllegalStateException("Item must be non-empty");
    }

    public ItemStackTemplate(Holder<Item> item){
        this(item, 1, DataComponentPatch.EMPTY);
    }

    public static ItemStackTemplate fromNonEmptyStack(ItemStack stack){
        if(stack.isEmpty())
            throw new IllegalStateException("Stack must be non-empty");
        return new ItemStackTemplate(stack.getItemHolder(), stack.getCount(), stack.getComponentsPatch());
    }

    public ItemStackTemplate withCount(int count){
        return count == this.count ? this : new ItemStackTemplate(this.item, count, this.components);
    }

    public ItemStack create(){
        ItemStack stack = new ItemStack(this.item, this.count, this.components);
        // The game's strict check is private in this version
        boolean valid = ItemStack.validateComponents(stack.getComponents()).isSuccess() && stack.getCount() <= stack.getMaxStackSize();
        return valid ? stack : ItemStack.EMPTY;
    }
}
