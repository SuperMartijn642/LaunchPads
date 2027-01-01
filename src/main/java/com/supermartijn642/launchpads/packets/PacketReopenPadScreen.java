package com.supermartijn642.launchpads.packets;

import com.supermartijn642.core.network.PacketContext;
import com.supermartijn642.launchpads.block.LaunchPadBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;

public class PacketReopenPadScreen extends PadPacket {

    public PacketReopenPadScreen(BlockPos pos){
        super(pos);
    }

    public PacketReopenPadScreen(){
    }

    @Override
    protected double maxDistance(LaunchPadBlockEntity pad){
        return Double.MAX_VALUE;
    }

    @Override
    protected void handle(LaunchPadBlockEntity pad, PacketContext context){
        Player player = context.getPlayer();
        if(!pad.isAimer(player))
            return;
        pad.stopAiming(player);
        if(player.isWithinBlockInteractionRange(pad.getBlockPos(), 1))
            pad.openScreen(player);
    }
}
