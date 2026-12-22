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
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.LevelRenderState;
import net.minecraft.client.renderer.texture.atlas.SpriteSources;
import net.minecraftforge.client.event.AddGuiOverlayLayersEvent;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.gui.overlay.ForgeLayeredDraw;
import net.minecraftforge.event.TickEvent;

public class LaunchPadsClient {

    public static void register(){
        ClientRegistrationHandler handler = ClientRegistrationHandler.get(LaunchPads.MODID);

        ClientPlayerNetworkEvent.LoggingOut.BUS.addListener(e -> {
            PlayerSearchResults.clear();
            AimMode.reset();
            TrajectoryDisplay.clear();
        });
        TickEvent.ClientTickEvent.Post.BUS.addListener(e -> {
            AimMode.tick();
            FlightTrails.tick();
        });
        // Hidden together with the crosshair, all layers before the sleep overlay are skipped while the HUD is hidden
        AddGuiOverlayLayersEvent.BUS.addListener(e -> e.getLayeredDraw().addAbove(ForgeLayeredDraw.PRE_SLEEP_STACK, LaunchPads.identifier("aim_hud"), ForgeLayeredDraw.CROSSHAIR, AimHud::render));
        SpriteSources.ID_MAPPER.put(NeonSprites.TYPE, NeonSprites.CODEC);
        handler.registerItemModelType(PadItemModel.TYPE, PadItemModel.Unbaked.CODEC);
        handler.registerBlockEntityRenderer(() -> LaunchPads.launch_pad_tile, LaunchPadRenderer::new);
        // The neon on the sides has transparent pixels
        handler.registerBlockModelCutoutRenderType(() -> LaunchPads.launch_pad);
        handler.registerBlockModelCutoutRenderType(() -> LaunchPads.advanced_launch_pad);
    }

    // Called from a mixin, as Core Lib's event comes after water has been drawn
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
