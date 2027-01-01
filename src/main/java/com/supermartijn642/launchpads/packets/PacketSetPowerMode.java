package com.supermartijn642.launchpads.packets;

import com.supermartijn642.core.network.PacketContext;
import com.supermartijn642.launchpads.block.LaunchPadBlockEntity;
import com.supermartijn642.launchpads.pad.PowerMode;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;

public class PacketSetPowerMode extends PadPacket {

    private PowerMode power;

    public PacketSetPowerMode(BlockPos pos, PowerMode power){
        super(pos);
        this.power = power;
    }

    public PacketSetPowerMode(){
    }

    @Override
    public void write(FriendlyByteBuf buffer){
        super.write(buffer);
        buffer.writeEnum(this.power);
    }

    @Override
    public void read(FriendlyByteBuf buffer){
        super.read(buffer);
        this.power = buffer.readEnum(PowerMode.class);
    }

    @Override
    protected void handle(LaunchPadBlockEntity pad, PacketContext context){
        if(pad.isViewer(context.getPlayer()))
            pad.setPower(this.power);
    }
}
