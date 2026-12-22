package com.supermartijn642.launchpads.test;

import com.supermartijn642.launchpads.test.client.ClientTestRunner;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;

/**
 * Starts the client game tests in the 'clientGameTest' run.
 */
@Mod(value = "launchpads_test", dist = Dist.CLIENT)
public class LaunchPadsClientTestMod {

    public LaunchPadsClientTestMod(){
        if(ClientTestRunner.isEnabled())
            ClientTestRunner.schedule(new LaunchPadsClientGameTests());
    }
}
