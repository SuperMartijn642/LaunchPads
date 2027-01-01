package com.supermartijn642.launchpads.packets;

import com.supermartijn642.core.network.PacketContext;
import com.supermartijn642.launchpads.block.LaunchPadBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Player;

public class PacketStartAiming extends PadPacket {

    private int index;

    public PacketStartAiming(BlockPos pos, int index){
        super(pos);
        this.index = index;
    }

    public PacketStartAiming(){
    }

    @Override
    public void write(FriendlyByteBuf buffer){
        super.write(buffer);
        buffer.writeVarInt(this.index);
    }

    @Override
    public void read(FriendlyByteBuf buffer){
        super.read(buffer);
        this.index = buffer.readVarInt();
    }

    @Override
    public boolean verify(PacketContext context){
        return this.index >= 0;
    }

    @Override
    protected double maxDistance(LaunchPadBlockEntity pad){
        return pad.aimRange();
    }

    @Override
    protected void handle(LaunchPadBlockEntity pad, PacketContext context){
        Player player = context.getPlayer();
        if(!pad.isViewer(player) || this.index >= pad.getPadType().targets())
            return;
        pad.closeScreen(player);
        pad.startAiming(player);
    }
}
