package com.supermartijn642.launchpads;

import com.mojang.serialization.MapCodec;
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
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.renderer.texture.atlas.SpriteSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterHudLayersEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import net.neoforged.neoforge.client.gui.VanillaHudLayers;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Consumer;

@Mod(value = LaunchPads.MODID, dist = Dist.CLIENT)
public class LaunchPadsClient {

    public LaunchPadsClient(IEventBus eventBus){
        ClientRegistrationHandler handler = ClientRegistrationHandler.get(LaunchPads.MODID);

        NeoForge.EVENT_BUS.addListener((Consumer<ClientPlayerNetworkEvent.LoggingOut>)e -> {
            PlayerSearchResults.clear();
            AimMode.reset();
            TrajectoryDisplay.clear();
        });
        NeoForge.EVENT_BUS.addListener((Consumer<ClientTickEvent.Post>)e -> {
            AimMode.tick();
            FlightTrails.tick();
        });
        eventBus.addListener((Consumer<RegisterHudLayersEvent>)e -> e.registerAbove(VanillaHudLayers.CROSSHAIR, LaunchPads.identifier("aim_hud"), graphics -> {
            // Hidden together with the crosshair
            if(!Minecraft.getInstance().gui.hud.isHidden())
                AimHud.render(graphics);
        }));
        NeoForge.EVENT_BUS.addListener(LaunchPadsClient::renderTrajectories);
        DeferredRegister<MapCodec<? extends SpriteSource>> spriteSources = DeferredRegister.create(ClientRegistries.SPRITE_SOURCE_TYPE, LaunchPads.MODID);
        spriteSources.register(NeonSprites.TYPE.getPath(), () -> NeonSprites.CODEC);
        spriteSources.register(eventBus);
        handler.registerItemModelType(PadItemModel.TYPE, PadItemModel.Unbaked.CODEC);
        handler.registerBlockEntityRenderer(() -> LaunchPads.launch_pad_tile, LaunchPadRenderer::new);
    }

    private static void renderTrajectories(SubmitCustomGeometryEvent event){
        Minecraft minecraft = Minecraft.getInstance();
        if(minecraft.level == null)
            return;
        double time = minecraft.level.getGameTime() + minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        TrajectoryRenderer.Batch batch = new TrajectoryRenderer.Batch(event.getLevelRenderState().cameraRenderState.pos, time);
        TrajectoryDisplay.render(batch);
        AimArc.render(batch);
        batch.submit(event.getSubmitNodeCollector(), event.getPoseStack());
    }
}
