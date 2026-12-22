package com.supermartijn642.launchpads;

import com.mojang.serialization.MapCodec;
import com.supermartijn642.core.registry.ClientRegistrationHandler;
import com.supermartijn642.core.render.RenderWorldEvent;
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
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.renderer.texture.atlas.SpriteSource;
import net.minecraftforge.client.event.AddGuiOverlayLayersEvent;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.gui.overlay.ForgeLayeredDraw;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.bus.BusGroup;
import net.minecraftforge.registries.DeferredRegister;

public class LaunchPadsClient {

    public static void register(BusGroup modBusGroup){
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
        AddGuiOverlayLayersEvent.BUS.addListener(e -> e.getLayeredDraw().addAbove(ForgeLayeredDraw.PRE_SLEEP_STACK, LaunchPads.identifier("aim_hud"), ForgeLayeredDraw.CROSSHAIR, (graphics, deltaTracker) -> AimHud.render(graphics)));
        RenderWorldEvent.EVENT_BUS.addListener(LaunchPadsClient::renderTrajectories);
        DeferredRegister<MapCodec<? extends SpriteSource>> spriteSources = DeferredRegister.create(ClientRegistries.SPRITE_SOURCE_TYPE, LaunchPads.MODID);
        spriteSources.register(NeonSprites.TYPE.getPath(), () -> NeonSprites.CODEC);
        spriteSources.register(modBusGroup);
        handler.registerItemModelType(PadItemModel.TYPE, PadItemModel.Unbaked.CODEC);
        handler.registerBlockEntityRenderer(() -> LaunchPads.launch_pad_tile, LaunchPadRenderer::new);
    }

    private static void renderTrajectories(RenderWorldEvent event){
        Minecraft minecraft = Minecraft.getInstance();
        if(minecraft.level == null)
            return;
        double time = minecraft.level.getGameTime() + minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        event.submitFeatures((poseStack, output) -> {
            TrajectoryRenderer.Batch batch = new TrajectoryRenderer.Batch(event.getLevelRenderState().cameraRenderState.pos, time);
            TrajectoryDisplay.render(batch);
            AimArc.render(batch);
            batch.submit(output, poseStack);
        });
    }
}
