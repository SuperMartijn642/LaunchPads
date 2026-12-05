package com.supermartijn642.launchpads.pad;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/**
 * Whether a pad shows its trajectory in the world. The Launch Pad only uses {@link #OFF} and {@link #ACTIVE}.
 */
public enum TrajectoryMode implements StringRepresentable {
    OFF, ACTIVE, ALL;

    public static final Codec<TrajectoryMode> CODEC = StringRepresentable.fromEnum(TrajectoryMode::values);
    public static final StreamCodec<ByteBuf,TrajectoryMode> STREAM_CODEC = PadCodecs.enumStreamCodec(values());

    @Override
    public String getSerializedName(){
        return this.name().toLowerCase(Locale.ROOT);
    }

    public String translationKey(){
        return "launchpads.trajectory." + this.getSerializedName();
    }
}
