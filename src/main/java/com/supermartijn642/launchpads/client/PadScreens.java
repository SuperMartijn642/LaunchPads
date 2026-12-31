package com.supermartijn642.launchpads.client;

import com.supermartijn642.core.ClientUtils;
import com.supermartijn642.core.gui.WidgetScreen;
import com.supermartijn642.launchpads.block.LaunchPadBlockEntity;
import com.supermartijn642.launchpads.client.screen.MainPadScreen;
import com.supermartijn642.launchpads.client.screen.PadScreenState;

public final class PadScreens {

    public static void open(LaunchPadBlockEntity pad){
        if(pad.getLevel() == null)
            return;
        ClientUtils.displayScreen(WidgetScreen.of(MainPadScreen.of(pad, new PadScreenState(pad))));
    }
}
