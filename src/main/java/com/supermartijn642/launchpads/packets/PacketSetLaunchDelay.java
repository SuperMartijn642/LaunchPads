package com.supermartijn642.launchpads.packets;

import com.supermartijn642.core.network.PacketContext;
import com.supermartijn642.launchpads.block.LaunchPadBlockEntity;
import com.supermartijn642.launchpads.pad.PadData;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;

public class PacketSetLaunchDelay extends PadPacket {

    private int launchDelay;

    public PacketSetLaunchDelay(BlockPos pos, int launchDelay){
        super(pos);
        this.launchDelay = launchDelay;
    }

    public PacketSetLaunchDelay(){
    }

    @Override
    public void write(FriendlyByteBuf buffer){
        super.write(buffer);
        buffer.writeVarInt(this.launchDelay);
    }

    @Override
    public void read(FriendlyByteBuf buffer){
        super.read(buffer);
        this.launchDelay = buffer.readVarInt();
    }

    @Override
    public boolean verify(PacketContext context){
        return this.launchDelay >= 0 && this.launchDelay <= PadData.MAX_LAUNCH_DELAY;
    }

    @Override
    protected void handle(LaunchPadBlockEntity pad, PacketContext context){
        if(pad.isViewer(context.getPlayer()) && pad.getPadType().isAdvanced())
            pad.setLaunchDelay(this.launchDelay);
    }
}
