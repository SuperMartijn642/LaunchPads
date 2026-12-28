package com.supermartijn642.launchpads;

import com.mojang.blaze3d.vertex.PoseStack;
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
import net.fabricmc.fabric.api.client.rendering.v1.AtlasSourceRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.LevelRenderState;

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
        HudElementRegistry.attachElementAfter(VanillaHudElements.CROSSHAIR, LaunchPads.identifier("aim_hud"), AimHud::render);
        AtlasSourceRegistry.register(NeonSprites.TYPE, NeonSprites.CODEC);
        handler.registerItemModelType(PadItemModel.TYPE, PadItemModel.Unbaked.CODEC);
        handler.registerBlockEntityRenderer(() -> LaunchPads.launch_pad_tile, LaunchPadRenderer::new);
        // The neon on the sides has transparent pixels
        handler.registerBlockModelCutoutRenderType(() -> LaunchPads.launch_pad);
        handler.registerBlockModelCutoutRenderType(() -> LaunchPads.advanced_launch_pad);
    }

    // Called from a mixin, as Fabric API for 1.21.9 has no event for it
    public static void renderTrajectories(PoseStack poseStack, LevelRenderState state, SubmitNodeCollector collector){
        Minecraft minecraft = Minecraft.getInstance();
        if(minecraft.level == null)
            return;
        double time = minecraft.level.getGameTime() + minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        TrajectoryRenderer.Batch batch = new TrajectoryRenderer.Batch(state.cameraRenderState.pos, time);
        TrajectoryDisplay.render(batch);
        AimArc.render(batch);
        batch.submit(collector, poseStack);
    }
}
