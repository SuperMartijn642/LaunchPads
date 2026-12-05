package com.supermartijn642.launchpads.compat.jade;

import com.supermartijn642.launchpads.LaunchPads;
import com.supermartijn642.launchpads.block.LaunchPadBlock;
import com.supermartijn642.launchpads.block.LaunchPadBlockEntity;
import com.supermartijn642.launchpads.pad.PadData;
import com.supermartijn642.launchpads.pad.PadType;
import com.supermartijn642.launchpads.pad.TargetSlot;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import snownee.jade.api.*;
import snownee.jade.api.config.IPluginConfig;

/**
 * Shows the pad's active target and its status, and on the Advanced pad which target is active and the target mode.
 */
@WailaPlugin(LaunchPads.MODID)
public class LaunchPadsJadePlugin implements IBlockComponentProvider, IWailaPlugin {

    @Override
    public Identifier getUid(){
        return LaunchPads.identifier("launch_pad");
    }

    @Override
    public void registerClient(IWailaClientRegistration registration){
        registration.registerBlockComponent(this, LaunchPadBlock.class);
    }

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config){
        if(!(accessor.getBlockEntity() instanceof LaunchPadBlockEntity pad))
            return;
        PadType type = pad.getPadType();
        PadData data = pad.getData();
        TargetSlot target = data.active();
        if(type.isAdvanced()){
            tooltip.add(Component.translatable("launchpads.waila.active_target", data.activeTarget() + 1, type.targets()));
            tooltip.add(Component.translatable("launchpads.waila.target_mode", Component.translatable(data.targetMode().translationKey())));
        }
        if(target.pos().isPresent()){
            BlockPos pos = target.pos().get().pos();
            Component coordinates = Component.translatable("launchpads.coordinates", pos.getX(), pos.getY(), pos.getZ());
            tooltip.add(Component.translatable("launchpads.waila.target", target.displayName(), coordinates));
        }
        tooltip.add(pad.getCheck(data.activeTarget()).statusText(type).copy().withStyle(ChatFormatting.GRAY));
    }
}
