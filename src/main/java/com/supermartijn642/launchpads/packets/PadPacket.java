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
 * Packets that change a pad must check {@link LaunchPadBlockEntity#isViewer(Player)} or {@link LaunchPadBlockEntity#isAimer(Player)}.
 * Only players the server opened the screen for can change settings, so a protected pad stays as it is.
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

    protected double maxDistance(LaunchPadBlockEntity pad){
        return LaunchPadBlockEntity.VIEWER_RANGE;
    }

    protected abstract void handle(LaunchPadBlockEntity pad, PacketContext context);
}
