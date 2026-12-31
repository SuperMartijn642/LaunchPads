package com.supermartijn642.launchpads.block;

import com.supermartijn642.core.TextComponents;
import com.supermartijn642.launchpads.pad.TargetSlot;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

final class LaunchPadMessages {

    static @Nullable Component waitReason(LaunchPadBlockEntity pad, LaunchPadLauncher launcher, Player player){
        if(!pad.isOn())
            return TextComponents.translation("launchpads.wait.off").get();
        if(pad.isWaterlogged() || player.isInLiquid())
            return TextComponents.translation("launchpads.wait.liquid").get();
        if(!pad.isReady())
            return status(pad, pad.getData().activeTarget());
        return launcher.targetFor(player) >= 0 ? null : TextComponents.translation("launchpads.wait.filtered").get();
    }

    static Component onlyTarget(LaunchPadBlockEntity pad, int index){
        return TextComponents.translation("launchpads.action.only_target", pad.coloredName(index)).get()
            .append(" \u00B7 ").append(status(pad, index));
    }

    static Component switched(LaunchPadBlockEntity pad, int index){
        Component number = TextComponents.number(index + 1).color(ChatFormatting.GOLD).get();
        return TextComponents.translation("launchpads.action.switched", number, pad.coloredName(index)).get()
            .append(" \u00B7 ").append(status(pad, index));
    }

    static Component target(LaunchPadBlockEntity pad, int index){
        Component status = status(pad, index);
        TargetSlot slot = pad.getData().target(index);
        if(slot.pos().isEmpty())
            return status;
        BlockPos pos = slot.pos().get().pos();
        Component coordinates = TextComponents.translation("launchpads.coordinates", pos.getX(), pos.getY(), pos.getZ()).color(ChatFormatting.GOLD).get();
        return TextComponents.translation("launchpads.action.target", pad.coloredName(index), coordinates, status).get();
    }

    private static Component status(LaunchPadBlockEntity pad, int index){
        return pad.getCheck(index).statusText(pad.getPadType());
    }

    private LaunchPadMessages(){
    }
}
