package com.supermartijn642.launchpads.pad;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ExtraCodecs;
import org.jetbrains.annotations.Nullable;

/**
 * Either an item, or the saved data of one that can't be read, for example because its mod was removed. That data is kept, so
 * the item comes back together with its mod.
 */
public record FilterItem(@Nullable ItemStackTemplate template, @Nullable Tag missing) {

    public static final Codec<FilterItem> CODEC = Codec.either(ItemStackTemplate.CODEC, ExtraCodecs.converter(NbtOps.INSTANCE)).xmap(FilterItem::fromEither, FilterItem::toEither);
    public static final StreamCodec<RegistryFriendlyByteBuf,FilterItem> STREAM_CODEC = ByteBufCodecs.either(ItemStackTemplate.STREAM_CODEC, ByteBufCodecs.TAG).map(FilterItem::fromEither, FilterItem::toEither);

    public FilterItem(ItemStackTemplate template){
        this(template, null);
    }

    private static FilterItem fromEither(Either<ItemStackTemplate,Tag> either){
        return either.map(template -> new FilterItem(template), tag -> new FilterItem(null, tag));
    }

    private Either<ItemStackTemplate,Tag> toEither(){
        return this.isMissing() ? Either.right(this.missing) : Either.left(this.template);
    }

    public boolean isMissing(){
        return this.template == null;
    }

    public String missingId(){
        Tag id = this.missing instanceof CompoundTag compound ? compound.get("id") : this.missing;
        return id instanceof StringTag string ? string.getAsString() : this.missing.toString();
    }

    public FilterItem withCount(int count){
        return this.isMissing() ? this : new FilterItem(this.template.withCount(count));
    }
}
