package com.supermartijn642.launchpads.packets;

import com.supermartijn642.core.network.PacketContext;
import com.supermartijn642.launchpads.block.LaunchPadBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;

public class PacketSetGroupLaunch extends PadPacket {

    private boolean groupLaunch;

    public PacketSetGroupLaunch(BlockPos pos, boolean groupLaunch){
        super(pos);
        this.groupLaunch = groupLaunch;
    }

    public PacketSetGroupLaunch(){
    }

    @Override
    public void write(FriendlyByteBuf buffer){
        super.write(buffer);
        buffer.writeBoolean(this.groupLaunch);
    }

    @Override
    public void read(FriendlyByteBuf buffer){
        super.read(buffer);
        this.groupLaunch = buffer.readBoolean();
    }

    @Override
    protected void handle(LaunchPadBlockEntity pad, PacketContext context){
        if(pad.isViewer(context.getPlayer()) && pad.getPadType().isAdvanced())
            pad.setGroupLaunch(this.groupLaunch);
    }
}
