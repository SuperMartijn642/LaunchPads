package com.supermartijn642.launchpads.packets;

import com.supermartijn642.core.network.PacketContext;
import com.supermartijn642.launchpads.block.LaunchPadBlockEntity;
import net.minecraft.core.BlockPos;

public class PacketStopAiming extends PadPacket {

    public PacketStopAiming(BlockPos pos){
        super(pos);
    }

    public PacketStopAiming(){
    }

    @Override
    protected double maxDistance(LaunchPadBlockEntity pad){
        return Double.MAX_VALUE;
    }

    @Override
    protected void handle(LaunchPadBlockEntity pad, PacketContext context){
        pad.stopAiming(context.getPlayer());
    }
}
