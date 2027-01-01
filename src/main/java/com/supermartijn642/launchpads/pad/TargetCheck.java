package com.supermartijn642.launchpads.pad;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;
import java.util.Optional;

/**
 * @param unloaded whether the target's chunk wasn't loaded; the status is then the last known one
 * @param top      the height entities land at, kept for when the target's chunk isn't loaded; NaN when unknown
 */
public record TargetCheck(Status status, int distance, boolean unloaded, @Nullable BlockPos pathHit, Block pathHitBlock, double top) {

    public static final TargetCheck NO_TARGET = new TargetCheck(Status.NO_TARGET, 0, false, null, Blocks.AIR, Double.NaN);
    public static final Codec<TargetCheck> CODEC = RecordCodecBuilder.create(instance -> instance.group(
        Status.CODEC.fieldOf("status").forGetter(TargetCheck::status),
        Codec.INT.optionalFieldOf("distance", 0).forGetter(TargetCheck::distance),
        Codec.BOOL.optionalFieldOf("unloaded", false).forGetter(TargetCheck::unloaded),
        BlockPos.CODEC.optionalFieldOf("path_hit").forGetter(check -> Optional.ofNullable(check.pathHit)),
        BuiltInRegistries.BLOCK.byNameCodec().optionalFieldOf("path_hit_block", Blocks.AIR).forGetter(TargetCheck::pathHitBlock),
        Codec.DOUBLE.optionalFieldOf("top", Double.NaN).forGetter(TargetCheck::top)
    ).apply(instance, (status, distance, unloaded, pathHit, pathHitBlock, top) -> new TargetCheck(status, distance, unloaded, pathHit.orElse(null), pathHitBlock, top)));

    public static TargetCheck of(Status status, int distance, double top){
        return new TargetCheck(status, distance, false, null, Blocks.AIR, top);
    }

    public enum Status implements StringRepresentable {
        NO_TARGET, OTHER_DIMENSION, OUT_OF_RANGE, NOTHING_TO_LAND_ON, NO_ROOM, USABLE;

        public static final Codec<Status> CODEC = StringRepresentable.fromEnum(Status::values);

        @Override
        public String getSerializedName(){
            return this.name().toLowerCase(Locale.ROOT);
        }
    }

    public boolean isUsable(){
        return this.status == Status.USABLE;
    }

    public boolean hitsSomething(){
        return this.pathHit != null;
    }

    public TargetCheck withPathHit(@Nullable BlockPos pathHit, Block pathHitBlock){
        return new TargetCheck(this.status, this.distance, this.unloaded, pathHit, pathHitBlock, this.top);
    }

    public TargetCheck withUnloaded(boolean unloaded){
        return new TargetCheck(this.status, this.distance, unloaded, this.pathHit, this.pathHitBlock, this.top);
    }

    public boolean hasTop(){
        return !Double.isNaN(this.top);
    }

    public Component statusText(PadType type){
        return switch(this.status){
            case NO_TARGET -> Component.translatable("launchpads.status.no_target");
            case OTHER_DIMENSION -> Component.translatable("launchpads.status.other_dimension");
            // Within the horizontal range it's the height that's too much
            case OUT_OF_RANGE -> this.distance > type.range()
                ? Component.translatable("launchpads.status.out_of_range", this.distance, type.range())
                : Component.translatable("launchpads.status.out_of_height", type.verticalRange());
            case NOTHING_TO_LAND_ON -> Component.translatable("launchpads.status.nothing_to_land_on");
            case NO_ROOM -> Component.translatable("launchpads.status.no_room");
            case USABLE -> {
                if(this.unloaded)
                    yield Component.translatable("launchpads.status.unloaded");
                if(this.pathHit != null)
                    yield Component.translatable("launchpads.status.hits", this.pathHitBlock.getName());
                yield Component.translatable("launchpads.status.clear_path");
            }
        };
    }

    public @Nullable Component warningText(){
        if(this.pathHit == null)
            return null;
        return Component.translatable("launchpads.warning.hits", this.pathHitBlock.getName(), this.pathHit.getX(), this.pathHit.getY(), this.pathHit.getZ());
    }
}
