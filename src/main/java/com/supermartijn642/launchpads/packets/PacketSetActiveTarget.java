package com.supermartijn642.launchpads.packets;

import com.supermartijn642.core.network.PacketContext;
import com.supermartijn642.launchpads.block.LaunchPadBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;

public class PacketSetActiveTarget extends PadPacket {

    private int index;

    public PacketSetActiveTarget(BlockPos pos, int index){
        super(pos);
        this.index = index;
    }

    public PacketSetActiveTarget(){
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
    protected void handle(LaunchPadBlockEntity pad, PacketContext context){
        if(pad.isViewer(context.getPlayer()))
            pad.setActiveTarget(this.index);
    }
}
