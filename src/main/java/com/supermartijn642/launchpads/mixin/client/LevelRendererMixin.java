package com.supermartijn642.launchpads.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.supermartijn642.launchpads.LaunchPadsClient;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.state.LevelRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Submits the trajectories together with the block entities, before water is drawn. Fabric API for 1.21.9 has no event for that.
 */
@Mixin(LevelRenderer.class)
public class LevelRendererMixin {

    @Inject(
        method = "submitBlockEntities",
        at = @At("TAIL")
    )
    private void submitBlockEntities(PoseStack poseStack, LevelRenderState state, SubmitNodeStorage storage, CallbackInfo ci){
        LaunchPadsClient.renderTrajectories(poseStack, state, storage);
    }
}
