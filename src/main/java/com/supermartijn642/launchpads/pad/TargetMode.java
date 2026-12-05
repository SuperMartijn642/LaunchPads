package com.supermartijn642.launchpads.pad;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;

public enum TargetMode implements StringRepresentable {
    MANUAL(false), CYCLE(false), RANDOM(false), SORT_BY_FILTER(false), ROUND_TRIP(false),
    PULSE_CYCLES(true), SIGNAL_STRENGTH_PICKS(true), PULSE_RANDOMIZES(true);

    public static final Codec<TargetMode> CODEC = StringRepresentable.fromEnum(TargetMode::values);
    public static final StreamCodec<ByteBuf,TargetMode> STREAM_CODEC = PadCodecs.enumStreamCodec(values());

    private final boolean usesRedstone;

    TargetMode(boolean usesRedstone){
        this.usesRedstone = usesRedstone;
    }

    /**
     * Redstone target modes force the power mode to Always on.
     */
    public boolean usesRedstone(){
        return this.usesRedstone;
    }

    public TargetMode next(){
        return values()[(this.ordinal() + 1) % values().length];
    }

    public TargetMode previous(){
        return values()[(this.ordinal() + values().length - 1) % values().length];
    }

    public String translationKey(){
        return "launchpads.target_mode." + this.getSerializedName();
    }

    @Override
    public String getSerializedName(){
        return this.name().toLowerCase(Locale.ROOT);
    }
}
