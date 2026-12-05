package com.supermartijn642.launchpads.pad;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

public final class PadCodecs {

    public static <T extends Enum<T>> StreamCodec<ByteBuf,T> enumStreamCodec(T[] values){
        return ByteBufCodecs.VAR_INT.map(i -> values[Math.clamp(i, 0, values.length - 1)], Enum::ordinal);
    }

    private PadCodecs(){
    }
}
