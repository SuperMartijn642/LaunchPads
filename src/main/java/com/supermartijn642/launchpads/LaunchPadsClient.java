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
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.item.ItemProperties;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterSpriteSourceTypesEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.common.NeoForge;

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
        eventBus.addListener((Consumer<RegisterGuiLayersEvent>)e -> e.registerAbove(VanillaGuiLayers.CROSSHAIR, LaunchPads.identifier("aim_hud"), (graphics, deltaTracker) -> {
            // Hidden together with the crosshair
            if(!Minecraft.getInstance().options.hideGui)
                AimHud.render(graphics, deltaTracker);
        }));
        NeoForge.EVENT_BUS.addListener(LaunchPadsClient::renderTrajectories);
        eventBus.addListener((Consumer<RegisterSpriteSourceTypesEvent>)e -> e.register(NeonSprites.TYPE, NeonSprites.SOURCE_TYPE));
        // For the overrides of the pad items' models. Mods are constructed in parallel and vanilla's map isn't thread safe
        eventBus.addListener((Consumer<FMLClientSetupEvent>)e -> e.enqueueWork(() -> {
            ItemProperties.registerGeneric(LaunchPads.identifier(PadItemModel.TYPE), new PadItemModel());
        }));
        handler.registerBlockEntityRenderer(() -> LaunchPads.launch_pad_tile, LaunchPadRenderer::new);
        // The neon on the sides has transparent pixels
        handler.registerBlockModelCutoutRenderType(() -> LaunchPads.launch_pad);
        handler.registerBlockModelCutoutRenderType(() -> LaunchPads.advanced_launch_pad);
    }

    // After the entities and block entities, before the see-through blocks
    private static void renderTrajectories(RenderLevelStageEvent event){
        Minecraft minecraft = Minecraft.getInstance();
        if(event.getStage() != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES || minecraft.level == null)
            return;
        double time = minecraft.level.getGameTime() + minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        TrajectoryRenderer.Batch batch = new TrajectoryRenderer.Batch(event.getCamera().getPosition(), time);
        TrajectoryDisplay.render(batch);
        AimArc.render(batch);
        batch.submit(minecraft.renderBuffers().bufferSource(), event.getPoseStack());
    }
}
