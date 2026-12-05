package com.supermartijn642.launchpads;

import com.supermartijn642.core.registry.ClientRegistrationHandler;
import com.supermartijn642.launchpads.client.AimArc;
import com.supermartijn642.launchpads.client.AimHud;
import com.supermartijn642.launchpads.client.AimMode;
import com.supermartijn642.launchpads.client.PlayerSearchResults;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;

public class LaunchPadsClient implements ClientModInitializer {

    @Override
    public void onInitializeClient(){
        ClientRegistrationHandler handler = ClientRegistrationHandler.get(LaunchPads.MODID);

        ClientPlayConnectionEvents.DISCONNECT.register((listener, client) -> {
            PlayerSearchResults.clear();
            AimMode.reset();
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> AimMode.tick());
        HudElementRegistry.attachElementAfter(VanillaHudElements.CROSSHAIR, LaunchPads.identifier("aim_hud"), AimHud::render);
        LevelRenderEvents.BEFORE_GIZMOS.register(context -> AimArc.render());
    }
}
