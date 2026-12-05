package com.supermartijn642.launchpads;

import com.supermartijn642.core.registry.ClientRegistrationHandler;
import com.supermartijn642.launchpads.client.PlayerSearchResults;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;

public class LaunchPadsClient implements ClientModInitializer {

    @Override
    public void onInitializeClient(){
        ClientRegistrationHandler handler = ClientRegistrationHandler.get(LaunchPads.MODID);

        ClientPlayConnectionEvents.DISCONNECT.register((listener, client) -> PlayerSearchResults.clear());
    }
}
