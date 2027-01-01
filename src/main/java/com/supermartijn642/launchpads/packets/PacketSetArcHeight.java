package com.supermartijn642.launchpads.packets;

import com.supermartijn642.core.network.PacketContext;
import com.supermartijn642.launchpads.block.LaunchPadBlockEntity;
import com.supermartijn642.launchpads.pad.TargetSlot;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;

public class PacketSetArcHeight extends PadPacket {

    private int index;
    private int arcHeight;

    public PacketSetArcHeight(BlockPos pos, int index, int arcHeight){
        super(pos);
        this.index = index;
        this.arcHeight = arcHeight;
    }

    public PacketSetArcHeight(){
    }

    @Override
    public void write(FriendlyByteBuf buffer){
        super.write(buffer);
        buffer.writeVarInt(this.index);
        buffer.writeVarInt(this.arcHeight);
    }

    @Override
    public void read(FriendlyByteBuf buffer){
        super.read(buffer);
        this.index = buffer.readVarInt();
        this.arcHeight = buffer.readVarInt();
    }

    @Override
    public boolean verify(PacketContext context){
        return this.index >= 0 && this.arcHeight >= TargetSlot.MIN_ARC_HEIGHT;
    }

    @Override
    protected void handle(LaunchPadBlockEntity pad, PacketContext context){
        if(pad.isViewer(context.getPlayer()))
            pad.setArcHeight(this.index, this.arcHeight);
    }
}
