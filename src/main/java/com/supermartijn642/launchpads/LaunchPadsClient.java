package com.supermartijn642.launchpads;

import com.supermartijn642.core.ClientUtils;
import com.supermartijn642.core.registry.ClientRegistrationHandler;
import com.supermartijn642.launchpads.client.*;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.*;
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
            if(!ClientUtils.getMinecraft().options.hideGui)
                AimHud.render(graphics, deltaTracker);
        }));
        NeoForge.EVENT_BUS.addListener(LaunchPadsClient::renderTrajectories);
        eventBus.addListener((Consumer<RegisterSpriteSourcesEvent>)e -> e.register(NeonSprites.TYPE, NeonSprites.CODEC));
        handler.registerItemModelType(PadItemModel.TYPE, PadItemModel.Unbaked.CODEC);
        handler.registerBlockEntityRenderer(() -> LaunchPads.launch_pad_tile, LaunchPadRenderer::new);
        // The neon on the sides has transparent pixels
        handler.registerBlockModelCutoutRenderType(() -> LaunchPads.launch_pad);
        handler.registerBlockModelCutoutRenderType(() -> LaunchPads.advanced_launch_pad);
    }

    /**
     * Before the entities, so what's submitted here is drawn together with theirs.
     */
    private static void renderTrajectories(RenderLevelStageEvent.AfterOpaqueBlocks event){
        Minecraft minecraft = ClientUtils.getMinecraft();
        if(minecraft.level == null)
            return;
        double time = minecraft.level.getGameTime() + minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        TrajectoryRenderer.Batch batch = new TrajectoryRenderer.Batch(event.getLevelRenderState().cameraRenderState.pos, time);
        TrajectoryDisplay.render(batch);
        AimArc.render(batch);
        batch.submit(minecraft.gameRenderer.getFeatureRenderDispatcher().getSubmitNodeStorage(), event.getPoseStack());
    }
}
