package com.supermartijn642.launchpads.test;

import com.supermartijn642.launchpads.test.client.ClientTestRunner;
import net.fabricmc.api.ClientModInitializer;

/**
 * Starts the client game tests in the 'clientGameTest' run.
 */
public class LaunchPadsClientTestMod implements ClientModInitializer {

    @Override
    public void onInitializeClient(){
        if(ClientTestRunner.isEnabled())
            ClientTestRunner.schedule(new LaunchPadsClientGameTests());
    }
}
