package com.supermartijn642.launchpads.client;

import com.supermartijn642.launchpads.LaunchPads;
import com.supermartijn642.launchpads.block.LaunchPadBlockEntity;
import com.supermartijn642.launchpads.packets.PacketAim;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import org.jetbrains.annotations.Nullable;

/**
 * Aim mode: the player picks a target for one of a pad's target slots by looking at a block.
 */
public final class AimMode {

    private static @Nullable BlockPos pad;
    private static int index;

    public static void start(LaunchPadBlockEntity padEntity, int targetIndex){
        pad = padEntity.getBlockPos();
        index = targetIndex;
        Screen screen = Minecraft.getInstance().gui.screen();
        if(screen != null)
            screen.onClose();
        LaunchPads.CHANNEL.sendToServer(PacketAim.start(pad, index));
    }

    public static void stop(){
        if(pad == null)
            return;
        LaunchPads.CHANNEL.sendToServer(PacketAim.stop(pad));
        pad = null;
    }

    public static boolean isAiming(){
        return pad != null;
    }

    public static @Nullable BlockPos pad(){
        return pad;
    }

    public static int index(){
        return index;
    }
}
