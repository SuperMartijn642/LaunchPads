package com.supermartijn642.launchpads.packets;

import com.supermartijn642.core.CoreSide;
import com.supermartijn642.core.network.BlockPosBasePacket;
import com.supermartijn642.core.network.PacketContext;
import com.supermartijn642.launchpads.block.LaunchPadBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * A packet about one pad in the receiving player's level. On the server, the sending player must be near the pad.
 */
public abstract class PadPacket extends BlockPosBasePacket {

    public PadPacket(BlockPos pos){
        super(pos);
    }

    public PadPacket(){
    }

    @Override
    protected void handle(BlockPos pos, PacketContext context){
        Level level = context.getWorld();
        if(level == null || !level.isLoaded(pos) || !(level.getBlockEntity(pos) instanceof LaunchPadBlockEntity pad))
            return;
        if(context.getHandlingSide() == CoreSide.SERVER){
            Player player = context.getPlayer();
            double range = this.maxDistance(pad);
            if(player == null || player.distanceToSqr(Vec3.atCenterOf(pos)) > range * range)
                return;
        }
        this.handle(pad, context);
    }

    /**
     * How far from the pad the sending player may be.
     */
    protected double maxDistance(LaunchPadBlockEntity pad){
        return LaunchPadBlockEntity.VIEWER_RANGE;
    }

    protected abstract void handle(LaunchPadBlockEntity pad, PacketContext context);
}
