package com.supermartijn642.launchpads.compat.jade;

import com.supermartijn642.launchpads.LaunchPads;
import com.supermartijn642.launchpads.block.LaunchPadBlock;
import com.supermartijn642.launchpads.block.LaunchPadBlockEntity;
import com.supermartijn642.launchpads.compat.PadInfoLines;
import net.minecraft.resources.ResourceLocation;
import snownee.jade.api.*;
import snownee.jade.api.config.IPluginConfig;

/**
 * Shows the pad's target and status in Jade's tooltip.
 */
@WailaPlugin(LaunchPads.MODID)
public class LaunchPadsJadePlugin implements IBlockComponentProvider, IWailaPlugin {

    @Override
    public ResourceLocation getUid(){
        return LaunchPads.identifier("launch_pad");
    }

    @Override
    public void registerClient(IWailaClientRegistration registration){
        registration.registerBlockComponent(this, LaunchPadBlock.class);
    }

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config){
        if(accessor.getBlockEntity() instanceof LaunchPadBlockEntity pad)
            PadInfoLines.get(pad).forEach(tooltip::add);
    }
}
