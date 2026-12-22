package com.supermartijn642.launchpads.packets;

import com.supermartijn642.core.network.PacketContext;
import com.supermartijn642.launchpads.block.LaunchPadBlockEntity;
import com.supermartijn642.launchpads.pad.TargetCheck;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

/**
 * Aim mode: starts or stops aiming a pad's target, sets the aimed block as the target, or opens the pad's screen again once
 * the player has seen the target they set.
 */
public class PacketAim extends PadPacket {

    public enum Action {
        START, STOP, SET, REOPEN
    }

    private Action action;
    private int index;
    private BlockPos target = BlockPos.ZERO;
    private int arcHeight;

    private PacketAim(BlockPos pos, Action action, int index){
        super(pos);
        this.action = action;
        this.index = index;
    }

    public PacketAim(){
    }

    public static PacketAim start(BlockPos pos, int index){
        return new PacketAim(pos, Action.START, index);
    }

    public static PacketAim stop(BlockPos pos){
        return new PacketAim(pos, Action.STOP, 0);
    }

    public static PacketAim reopen(BlockPos pos){
        return new PacketAim(pos, Action.REOPEN, 0);
    }

    public static PacketAim set(BlockPos pos, int index, BlockPos target, int arcHeight){
        PacketAim packet = new PacketAim(pos, Action.SET, index);
        packet.target = target;
        packet.arcHeight = arcHeight;
        return packet;
    }

    @Override
    public void write(FriendlyByteBuf buffer){
        super.write(buffer);
        buffer.writeEnum(this.action);
        buffer.writeVarInt(this.index);
        if(this.action == Action.SET){
            buffer.writeBlockPos(this.target);
            buffer.writeVarInt(this.arcHeight);
        }
    }

    @Override
    public void read(FriendlyByteBuf buffer){
        super.read(buffer);
        this.action = buffer.readEnum(Action.class);
        this.index = buffer.readVarInt();
        if(this.action == Action.SET){
            this.target = buffer.readBlockPos();
            this.arcHeight = buffer.readVarInt();
        }
    }

    @Override
    protected double maxDistance(LaunchPadBlockEntity pad){
        return this.action == Action.STOP || this.action == Action.REOPEN ? Double.MAX_VALUE : pad.aimRange();
    }

    @Override
    protected void handle(LaunchPadBlockEntity pad, PacketContext context){
        Player player = context.getPlayer();
        switch(this.action){
            case START -> {
                if(!pad.isViewer(player) || this.index < 0 || this.index >= pad.getPadType().targets())
                    return;
                pad.closeScreen(player);
                pad.startAiming(player);
            }
            case STOP -> pad.stopAiming(player);
            case SET -> {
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
            case REOPEN -> {
                if(!pad.isAimer(player))
                    return;
                pad.stopAiming(player);
                if(player.isWithinBlockInteractionRange(pad.getBlockPos(), 1))
                    pad.openScreen(player);
            }
        }
    }
}
