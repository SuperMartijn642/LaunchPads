package com.supermartijn642.launchpads.pad;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.util.Optional;

/**
 * One target of a pad: where it goes, its name, the arc height and which entities it launches.
 */
public record TargetSlot(Optional<GlobalPos> pos, Block block, String name, int arcHeight, KindFilters filters) {

    public static final int MAX_NAME_LENGTH = 32;
    public static final int DEFAULT_ARC_HEIGHT = 8;
    public static final int MIN_ARC_HEIGHT = 2;
    public static final TargetSlot EMPTY = new TargetSlot(Optional.empty(), Blocks.AIR, "", DEFAULT_ARC_HEIGHT, KindFilters.DEFAULT);
    public static final Codec<TargetSlot> CODEC = RecordCodecBuilder.create(instance -> instance.group(
        GlobalPos.CODEC.optionalFieldOf("pos").forGetter(TargetSlot::pos),
        BuiltInRegistries.BLOCK.byNameCodec().optionalFieldOf("block", Blocks.AIR).forGetter(TargetSlot::block),
        Codec.string(0, MAX_NAME_LENGTH).optionalFieldOf("name", "").forGetter(TargetSlot::name),
        Codec.intRange(MIN_ARC_HEIGHT, 1024).optionalFieldOf("arc_height", DEFAULT_ARC_HEIGHT).forGetter(TargetSlot::arcHeight),
        KindFilters.CODEC.optionalFieldOf("filters", KindFilters.DEFAULT).forGetter(TargetSlot::filters)
    ).apply(instance, TargetSlot::new));
    public static final StreamCodec<RegistryFriendlyByteBuf,TargetSlot> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.optional(GlobalPos.STREAM_CODEC), TargetSlot::pos,
        ByteBufCodecs.registry(Registries.BLOCK), TargetSlot::block,
        ByteBufCodecs.stringUtf8(MAX_NAME_LENGTH), TargetSlot::name,
        ByteBufCodecs.VAR_INT, TargetSlot::arcHeight,
        KindFilters.STREAM_CODEC, TargetSlot::filters,
        TargetSlot::new
    );

    public TargetSlot {
        if(name.length() > MAX_NAME_LENGTH)
            name = name.substring(0, MAX_NAME_LENGTH);
        arcHeight = Math.max(MIN_ARC_HEIGHT, arcHeight);
    }

    public boolean hasTarget(){
        return this.pos.isPresent();
    }

    /**
     * The name shown for this target: the typed name, else the target block's name.
     */
    public Component displayName(){
        if(!this.name.isEmpty())
            return Component.literal(this.name);
        if(this.pos.isEmpty())
            return Component.translatable("launchpads.target.none");
        return this.block.getName();
    }

    public TargetSlot withTarget(GlobalPos pos, Block block){
        return new TargetSlot(Optional.of(pos), block, this.name, this.arcHeight, this.filters);
    }

    /**
     * Removes the target position, block and name; the arc height and filters stay.
     */
    public TargetSlot withoutTarget(){
        return new TargetSlot(Optional.empty(), Blocks.AIR, "", this.arcHeight, this.filters);
    }

    public TargetSlot withName(String name){
        return new TargetSlot(this.pos, this.block, name.strip(), this.arcHeight, this.filters);
    }

    public TargetSlot withArcHeight(int arcHeight){
        return new TargetSlot(this.pos, this.block, this.name, arcHeight, this.filters);
    }

    public TargetSlot withFilters(KindFilters filters){
        return new TargetSlot(this.pos, this.block, this.name, this.arcHeight, filters);
    }
}
