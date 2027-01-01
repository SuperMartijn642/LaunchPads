package com.supermartijn642.launchpads.packets;

import com.supermartijn642.core.network.PacketContext;
import com.supermartijn642.launchpads.block.LaunchPadBlockEntity;
import com.supermartijn642.launchpads.client.PadScreens;
import net.minecraft.core.BlockPos;

public class PacketOpenPadScreen extends PadPacket {

    public PacketOpenPadScreen(BlockPos pos){
        super(pos);
    }

    public PacketOpenPadScreen(){
    }

    @Override
    protected void handle(LaunchPadBlockEntity pad, PacketContext context){
        PadScreens.open(pad);
    }
}
