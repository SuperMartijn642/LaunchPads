package com.supermartijn642.launchpads.packets;

import com.supermartijn642.core.network.PacketContext;
import com.supermartijn642.launchpads.block.LaunchPadBlockEntity;
import com.supermartijn642.launchpads.pad.TrajectoryMode;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;

public class PacketSetTrajectoryMode extends PadPacket {

    private TrajectoryMode trajectory;

    public PacketSetTrajectoryMode(BlockPos pos, TrajectoryMode trajectory){
        super(pos);
        this.trajectory = trajectory;
    }

    public PacketSetTrajectoryMode(){
    }

    @Override
    public void write(FriendlyByteBuf buffer){
        super.write(buffer);
        buffer.writeEnum(this.trajectory);
    }

    @Override
    public void read(FriendlyByteBuf buffer){
        super.read(buffer);
        this.trajectory = buffer.readEnum(TrajectoryMode.class);
    }

    @Override
    protected void handle(LaunchPadBlockEntity pad, PacketContext context){
        if(pad.isViewer(context.getPlayer()))
            pad.setTrajectory(this.trajectory);
    }
}
