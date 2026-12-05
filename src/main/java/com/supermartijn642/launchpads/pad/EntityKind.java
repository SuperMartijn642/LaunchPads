package com.supermartijn642.launchpads.pad;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;

import java.util.Locale;

public enum EntityKind implements StringRepresentable {
    PLAYERS, ANIMALS, MONSTERS, ITEMS, OTHER;

    public static final Codec<EntityKind> CODEC = StringRepresentable.fromEnum(EntityKind::values);
    public static final StreamCodec<ByteBuf,EntityKind> STREAM_CODEC = PadCodecs.enumStreamCodec(values());

    public static EntityKind of(Entity entity){
        if(entity instanceof Player)
            return PLAYERS;
        if(entity instanceof Mob)
            return entity.getType().getCategory() == MobCategory.MONSTER ? MONSTERS : ANIMALS;
        if(entity instanceof ItemEntity || entity instanceof ExperienceOrb)
            return ITEMS;
        return OTHER;
    }

    public boolean hasFilter(){
        return this != OTHER;
    }

    public String translationKey(){
        return "launchpads.kind." + this.getSerializedName();
    }

    @Override
    public String getSerializedName(){
        return this.name().toLowerCase(Locale.ROOT);
    }
}
