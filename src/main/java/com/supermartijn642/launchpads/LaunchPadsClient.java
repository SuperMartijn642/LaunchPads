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
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.client.renderer.texture.atlas.SpriteSources;
import net.minecraftforge.client.event.AddGuiOverlayLayersEvent;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.gui.overlay.ForgeLayeredDraw;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

import java.util.function.Consumer;

public class LaunchPadsClient {

    public static void register(IEventBus eventBus){
        ClientRegistrationHandler handler = ClientRegistrationHandler.get(LaunchPads.MODID);

        MinecraftForge.EVENT_BUS.addListener((Consumer<ClientPlayerNetworkEvent.LoggingOut>)e -> {
            PlayerSearchResults.clear();
            AimMode.reset();
            TrajectoryDisplay.clear();
        });
        MinecraftForge.EVENT_BUS.addListener((Consumer<TickEvent.ClientTickEvent.Post>)e -> {
            AimMode.tick();
            FlightTrails.tick();
        });
        MinecraftForge.EVENT_BUS.addListener((Consumer<RenderLevelStageEvent>)LaunchPadsClient::renderTrajectories);
        // Hidden together with the crosshair, all layers before the sleep overlay are skipped while the HUD is hidden
        eventBus.addListener((Consumer<AddGuiOverlayLayersEvent>)e -> e.getLayeredDraw().addAbove(ForgeLayeredDraw.PRE_SLEEP_STACK, LaunchPads.identifier("aim_hud"), ForgeLayeredDraw.CROSSHAIR, AimHud::render));
        SpriteSources.TYPES.put(NeonSprites.TYPE, NeonSprites.SOURCE_TYPE);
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
        double time = minecraft.level.getGameTime() + minecraft.getTimer().getGameTimeDeltaPartialTick(false);
        TrajectoryRenderer.Batch batch = new TrajectoryRenderer.Batch(event.getCamera().getPosition(), time);
        TrajectoryDisplay.render(batch);
        AimArc.render(batch);
        // The camera's rotation is in the model view matrix already, the event's matrix must not be applied again
        batch.submit(minecraft.renderBuffers().bufferSource(), new PoseStack());
    }
}
