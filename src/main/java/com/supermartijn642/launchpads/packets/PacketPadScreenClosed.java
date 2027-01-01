package com.supermartijn642.launchpads.packets;

import com.supermartijn642.core.network.PacketContext;
import com.supermartijn642.launchpads.block.LaunchPadBlockEntity;
import net.minecraft.core.BlockPos;

public class PacketPadScreenClosed extends PadPacket {

    public PacketPadScreenClosed(BlockPos pos){
        super(pos);
    }

    public PacketPadScreenClosed(){
    }

    @Override
    protected double maxDistance(LaunchPadBlockEntity pad){
        return Double.MAX_VALUE;
    }

    @Override
    protected void handle(LaunchPadBlockEntity pad, PacketContext context){
        pad.closeScreen(context.getPlayer());
    }
}
