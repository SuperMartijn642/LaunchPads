package com.supermartijn642.launchpads.compat.theoneprobe;

import com.supermartijn642.launchpads.LaunchPads;
import com.supermartijn642.launchpads.block.LaunchPadBlockEntity;
import com.supermartijn642.launchpads.compat.PadInfoLines;
import mcjty.theoneprobe.api.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Shows the pad's target and status in The One Probe's overlay.
 */
public class LaunchPadsTheOneProbePlugin implements TheOneProbePlugin, IProbeInfoProvider {

    @Override
    public void register(ITheOneProbe theOneProbe){
        theOneProbe.registerProvider(this);
    }

    @Override
    public ResourceLocation getID(){
        return LaunchPads.identifier("launch_pad");
    }

    @Override
    public void addProbeInfo(ProbeMode mode, IProbeInfo info, Player player, Level level, BlockState state, IProbeHitData data){
        if(level.getBlockEntity(data.getPos()) instanceof LaunchPadBlockEntity pad)
            PadInfoLines.get(pad).forEach(info::text);
    }
}
