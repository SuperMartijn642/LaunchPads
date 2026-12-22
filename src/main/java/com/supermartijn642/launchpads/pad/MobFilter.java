package com.supermartijn642.launchpads.pad;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;

import java.util.ArrayList;
import java.util.List;

/**
 * A list of entity types, by id so types of removed mods are kept. An empty list launches every mob of the kind.
 */
public record MobFilter(boolean deny, List<ResourceLocation> types) {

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
        types = List.copyOf(types.size() > MAX_TYPES ? types.subList(0, MAX_TYPES) : types);
    }

    public boolean allows(EntityType<?> type){
        if(this.types.isEmpty())
            return true;
        return this.types.contains(BuiltInRegistries.ENTITY_TYPE.getKey(type)) != this.deny;
    }

    public MobFilter toggled(ResourceLocation type){
        List<ResourceLocation> types = new ArrayList<>(this.types);
        if(!types.remove(type)){
            if(types.size() >= MAX_TYPES)
                return this;
            types.add(type);
        }
        return new MobFilter(this.deny, types);
    }

    public MobFilter withDeny(boolean deny){
        return new MobFilter(deny, this.types);
    }

    public MobFilter cleared(){
        return new MobFilter(this.deny, List.of());
    }
}
