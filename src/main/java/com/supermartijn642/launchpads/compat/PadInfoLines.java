package com.supermartijn642.launchpads.compat;

import com.supermartijn642.core.TextComponents;
import com.supermartijn642.launchpads.block.LaunchPadBlockEntity;
import com.supermartijn642.launchpads.pad.PadData;
import com.supermartijn642.launchpads.pad.PadType;
import com.supermartijn642.launchpads.pad.TargetSlot;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

public class PadInfoLines {

    public static List<Component> get(LaunchPadBlockEntity pad){
        List<Component> lines = new ArrayList<>();
        PadType type = pad.getPadType();
        PadData data = pad.getData();
        TargetSlot target = data.active();
        if(type.isAdvanced()){
            lines.add(TextComponents.translation("launchpads.waila.active_target", data.activeTarget() + 1, type.targets()).get());
            lines.add(TextComponents.translation("launchpads.waila.target_mode", TextComponents.translation(data.targetMode().translationKey()).get()).get());
        }
        GlobalPos global = target.pos();
        if(global != null){
            BlockPos pos = global.pos();
            Component coordinates = TextComponents.translation("launchpads.coordinates", pos.getX(), pos.getY(), pos.getZ()).get();
            lines.add(TextComponents.translation("launchpads.waila.target", target.displayName(), coordinates).get());
        }
        Component status = pad.getCheck(data.activeTarget()).statusText(type);
        lines.add(TextComponents.fromTextComponent(status.copy()).color(ChatFormatting.GRAY).get());
        return lines;
    }
}
