package com.supermartijn642.launchpads.packets;

import com.supermartijn642.core.network.PacketContext;
import com.supermartijn642.launchpads.block.LaunchPadBlockEntity;
import com.supermartijn642.launchpads.pad.TargetMode;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;

public class PacketSetTargetMode extends PadPacket {

    private TargetMode targetMode;

    public PacketSetTargetMode(BlockPos pos, TargetMode targetMode){
        super(pos);
        this.targetMode = targetMode;
    }

    public PacketSetTargetMode(){
    }

    @Override
    public void write(FriendlyByteBuf buffer){
        super.write(buffer);
        buffer.writeEnum(this.targetMode);
    }

    @Override
    public void read(FriendlyByteBuf buffer){
        super.read(buffer);
        this.targetMode = buffer.readEnum(TargetMode.class);
    }

    @Override
    protected void handle(LaunchPadBlockEntity pad, PacketContext context){
        if(pad.isViewer(context.getPlayer()) && pad.getPadType().isAdvanced())
            pad.setTargetMode(this.targetMode);
    }
}
