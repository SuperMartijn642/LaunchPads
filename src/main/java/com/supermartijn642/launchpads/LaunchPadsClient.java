package com.supermartijn642.launchpads;

import com.supermartijn642.core.registry.ClientRegistrationHandler;
import com.supermartijn642.launchpads.client.AimArc;
import com.supermartijn642.launchpads.client.AimHud;
import com.supermartijn642.launchpads.client.AimMode;
import com.supermartijn642.launchpads.client.FlightTrails;
import com.supermartijn642.launchpads.client.LaunchPadRenderer;
import com.supermartijn642.launchpads.client.NeonSprites;
import com.supermartijn642.launchpads.client.PadItemModel;
import com.supermartijn642.launchpads.client.PlayerSearchResults;
import com.supermartijn642.launchpads.client.TrajectoryDisplay;
import com.supermartijn642.launchpads.client.TrajectoryRenderer;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudLayerRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.IdentifiedLayer;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.atlas.SpriteSources;

public class LaunchPadsClient implements ClientModInitializer {

    @Override
    public void onInitializeClient(){
        ClientRegistrationHandler handler = ClientRegistrationHandler.get(LaunchPads.MODID);

        ClientPlayConnectionEvents.DISCONNECT.register((listener, client) -> {
            PlayerSearchResults.clear();
            AimMode.reset();
            TrajectoryDisplay.clear();
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            AimMode.tick();
            FlightTrails.tick();
        });
        HudLayerRegistrationCallback.EVENT.register(layers -> layers.attachLayerAfter(IdentifiedLayer.CROSSHAIR, LaunchPads.identifier("aim_hud"), AimHud::render));
        // After the entities and block entities, before the see-through blocks
        WorldRenderEvents.BEFORE_DEBUG_RENDER.register(LaunchPadsClient::renderTrajectories);
        // This version's Fabric API can't register sprite sources, see the access widener
        SpriteSources.TYPES.put(NeonSprites.TYPE, NeonSprites.SOURCE_TYPE);
        handler.registerItemModelType(PadItemModel.TYPE, PadItemModel.Unbaked.CODEC);
        handler.registerBlockEntityRenderer(() -> LaunchPads.launch_pad_tile, LaunchPadRenderer::new);
        // The neon on the sides has transparent pixels
        handler.registerBlockModelCutoutRenderType(() -> LaunchPads.launch_pad);
        handler.registerBlockModelCutoutRenderType(() -> LaunchPads.advanced_launch_pad);
    }

    private static void renderTrajectories(WorldRenderContext context){
        Minecraft minecraft = Minecraft.getInstance();
        if(minecraft.level == null)
            return;
        double time = minecraft.level.getGameTime() + minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        TrajectoryRenderer.Batch batch = new TrajectoryRenderer.Batch(context.camera().getPosition(), time);
        TrajectoryDisplay.render(batch);
        AimArc.render(batch);
        batch.submit((MultiBufferSource.BufferSource)context.consumers(), context.matrixStack());
    }
}
