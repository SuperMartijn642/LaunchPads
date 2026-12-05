package com.supermartijn642.launchpads.pad;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;

public enum PowerMode implements StringRepresentable {
    ALWAYS_ON, OFF_WHILE_POWERED, OFF_WHILE_UNPOWERED, TOGGLE_ON_PULSE, LAUNCH_ON_PULSE;

    public static final PowerMode DEFAULT = OFF_WHILE_POWERED;
    public static final Codec<PowerMode> CODEC = StringRepresentable.fromEnum(PowerMode::values);
    public static final StreamCodec<ByteBuf,PowerMode> STREAM_CODEC = PadCodecs.enumStreamCodec(values());

    public PowerMode next(){
        return values()[(this.ordinal() + 1) % values().length];
    }

    public PowerMode previous(){
        return values()[(this.ordinal() + values().length - 1) % values().length];
    }

    public String translationKey(){
        return "launchpads.power." + this.getSerializedName();
    }

    @Override
    public String getSerializedName(){
        return this.name().toLowerCase(Locale.ROOT);
    }
}
