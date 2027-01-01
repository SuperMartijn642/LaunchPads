package com.supermartijn642.launchpads.packets;

import com.supermartijn642.core.network.PacketContext;
import com.supermartijn642.launchpads.block.LaunchPadBlockEntity;
import com.supermartijn642.launchpads.pad.TargetCheck;
import com.supermartijn642.launchpads.pad.TargetSlot;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

public class PacketSetTarget extends PadPacket {

    private int index;
    private BlockPos target;
    private int arcHeight;

    public PacketSetTarget(BlockPos pos, int index, BlockPos target, int arcHeight){
        super(pos);
        this.index = index;
        this.target = target;
        this.arcHeight = arcHeight;
    }

    public PacketSetTarget(){
    }

    @Override
    public void write(FriendlyByteBuf buffer){
        super.write(buffer);
        buffer.writeVarInt(this.index);
        buffer.writeBlockPos(this.target);
        buffer.writeVarInt(this.arcHeight);
    }

    @Override
    public void read(FriendlyByteBuf buffer){
        super.read(buffer);
        this.index = buffer.readVarInt();
        this.target = buffer.readBlockPos();
        this.arcHeight = buffer.readVarInt();
    }

    @Override
    public boolean verify(PacketContext context){
        return this.index >= 0 && this.arcHeight >= TargetSlot.MIN_ARC_HEIGHT;
    }

    @Override
    protected double maxDistance(LaunchPadBlockEntity pad){
        return pad.aimRange();
    }

    @Override
    protected void handle(LaunchPadBlockEntity pad, PacketContext context){
        Player player = context.getPlayer();
        if(!pad.isAimer(player))
            return;
        TargetCheck failed = pad.setTarget(this.index, this.target, this.arcHeight);
        if(failed == null)
            player.displayClientMessage(Component.translatable("launchpads.action.target_set", pad.coloredName(this.index)), true);
        else
            player.displayClientMessage(failed.statusText(pad.getPadType()), true);
        // Players close to the pad stay busy with it until its screen opens again
        if(failed != null || !player.isWithinBlockInteractionRange(pad.getBlockPos(), 1))
            pad.stopAiming(player);
    }
}
