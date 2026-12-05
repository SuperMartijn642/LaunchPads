package com.supermartijn642.launchpads.client;

import com.supermartijn642.core.ClientUtils;
import com.supermartijn642.core.gui.WidgetScreen;
import com.supermartijn642.launchpads.block.LaunchPadBlockEntity;
import com.supermartijn642.launchpads.client.screen.PadScreen;

/**
 * Opens the pad screens on the client.
 */
public final class PadScreens {

    public static void open(LaunchPadBlockEntity pad){
        if(pad.getLevel() == null)
            return;
        ClientUtils.displayScreen(WidgetScreen.of(new PadScreen(pad.getLevel(), pad.getBlockPos())));
    }
}
