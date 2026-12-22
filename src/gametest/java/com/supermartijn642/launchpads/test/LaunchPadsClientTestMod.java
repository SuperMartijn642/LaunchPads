package com.supermartijn642.launchpads.test;

import com.supermartijn642.launchpads.test.client.ClientTestRunner;

/**
 * Starts the client game tests in the 'clientGameTest' run.
 */
public class LaunchPadsClientTestMod {

    public static void register(){
        if(ClientTestRunner.isEnabled())
            ClientTestRunner.schedule(new LaunchPadsClientGameTests());
    }
}
