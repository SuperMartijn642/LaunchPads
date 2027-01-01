package com.supermartijn642.launchpads.packets;

import com.supermartijn642.core.network.PacketContext;
import com.supermartijn642.launchpads.block.LaunchPadBlockEntity;
import com.supermartijn642.launchpads.pad.TargetSlot;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;

public class PacketRenameTarget extends PadPacket {

    private int index;
    private String name;

    public PacketRenameTarget(BlockPos pos, int index, String name){
        super(pos);
        this.index = index;
        this.name = name;
    }

    public PacketRenameTarget(){
    }

    @Override
    public void write(FriendlyByteBuf buffer){
        super.write(buffer);
        buffer.writeVarInt(this.index);
        buffer.writeUtf(this.name, TargetSlot.MAX_NAME_LENGTH);
    }

    @Override
    public void read(FriendlyByteBuf buffer){
        super.read(buffer);
        this.index = buffer.readVarInt();
        this.name = buffer.readUtf(TargetSlot.MAX_NAME_LENGTH);
    }

    @Override
    public boolean verify(PacketContext context){
        return this.index >= 0;
    }

    @Override
    protected void handle(LaunchPadBlockEntity pad, PacketContext context){
        if(pad.isViewer(context.getPlayer()))
            pad.setTargetName(this.index, this.name);
    }
}
