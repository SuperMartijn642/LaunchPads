package com.supermartijn642.launchpads.compat.theoneprobe;

import com.supermartijn642.launchpads.LaunchPads;
import com.supermartijn642.launchpads.block.LaunchPadBlockEntity;
import com.supermartijn642.launchpads.compat.PadInfoLines;
import mcjty.theoneprobe.api.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.fml.InterModComms;
import net.minecraftforge.fml.event.lifecycle.InterModEnqueueEvent;

import java.util.function.Function;

/**
 * Shows the pad's target and status in The One Probe's overlay.
 */
public class LaunchPadsTheOneProbePlugin {

    public static void interModEnqueue(InterModEnqueueEvent e){
        // The provider is only loaded once The One Probe asks for it, so this class also loads without The One Probe
        //noinspection Convert2MethodRef
        InterModComms.sendTo("theoneprobe", "getTheOneProbe", () -> new ProbeInfoProvider());
    }

    public static class ProbeInfoProvider implements IProbeInfoProvider, Function<ITheOneProbe,Void> {

        @Override
        public Void apply(ITheOneProbe theOneProbe){
            theOneProbe.registerProvider(this);
            return null;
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
}
