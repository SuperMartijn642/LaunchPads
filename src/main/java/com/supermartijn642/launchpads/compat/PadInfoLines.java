package com.supermartijn642.launchpads.compat;

import com.supermartijn642.launchpads.block.LaunchPadBlockEntity;
import com.supermartijn642.launchpads.pad.PadData;
import com.supermartijn642.launchpads.pad.PadType;
import com.supermartijn642.launchpads.pad.TargetSlot;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * The lines which mods like Jade and The One Probe show when looking at a pad: its active target and that target's
 * status, and on the Advanced pad also which target is active and the target mode.
 */
public class PadInfoLines {

    public static List<Component> get(LaunchPadBlockEntity pad){
        List<Component> lines = new ArrayList<>();
        PadType type = pad.getPadType();
        PadData data = pad.getData();
        TargetSlot target = data.active();
        if(type.isAdvanced()){
            lines.add(Component.translatable("launchpads.waila.active_target", data.activeTarget() + 1, type.targets()));
            lines.add(Component.translatable("launchpads.waila.target_mode", Component.translatable(data.targetMode().translationKey())));
        }
        if(target.pos().isPresent()){
            BlockPos pos = target.pos().get().pos();
            Component coordinates = Component.translatable("launchpads.coordinates", pos.getX(), pos.getY(), pos.getZ());
            lines.add(Component.translatable("launchpads.waila.target", target.displayName(), coordinates));
        }
        lines.add(pad.getCheck(data.activeTarget()).statusText(type).copy().withStyle(ChatFormatting.GRAY));
        return lines;
    }
}
