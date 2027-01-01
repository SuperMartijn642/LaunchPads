package com.supermartijn642.launchpads.pad;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;

import java.util.List;

/**
 * Entity types are listed by id, so types of removed mods are kept.
 */
public record MobFilter(boolean deny, List<ResourceLocation> types) implements ListFilter<EntityType<?>,ResourceLocation,MobFilter> {

    public static final int MAX_TYPES = 256;
    public static final MobFilter EMPTY = new MobFilter(false, List.of());
    public static final Codec<MobFilter> CODEC = RecordCodecBuilder.create(instance -> instance.group(
        Codec.BOOL.optionalFieldOf("deny", false).forGetter(MobFilter::deny),
        ResourceLocation.CODEC.listOf().optionalFieldOf("types", List.of()).forGetter(MobFilter::types)
    ).apply(instance, MobFilter::new));
    public static final StreamCodec<ByteBuf,MobFilter> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.BOOL, MobFilter::deny,
        ResourceLocation.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_TYPES)), MobFilter::types,
        MobFilter::new
    );

    public MobFilter {
        types = ListFilter.limit(types, MAX_TYPES);
    }

    @Override
    public List<ResourceLocation> entries(){
        return this.types;
    }

    @Override
    public int maxEntries(){
        return MAX_TYPES;
    }

    @Override
    public boolean contains(EntityType<?> type){
        return this.types.contains(BuiltInRegistries.ENTITY_TYPE.getKey(type));
    }

    @Override
    public MobFilter with(boolean deny, List<ResourceLocation> types){
        return new MobFilter(deny, types);
    }
}
