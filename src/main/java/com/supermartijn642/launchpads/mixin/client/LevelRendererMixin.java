package com.supermartijn642.launchpads.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.supermartijn642.launchpads.LaunchPadsClient;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Draws the trajectories right after the block entities, before water is drawn. Forge has no event for that.
 */
@Mixin(LevelRenderer.class)
public class LevelRendererMixin {

    @Inject(
        method = "renderBlockEntities",
        at = @At("RETURN")
    )
    private void renderBlockEntities(PoseStack poseStack, MultiBufferSource.BufferSource bufferSource, MultiBufferSource.BufferSource crumblingBufferSource, Camera camera, float partialTicks, Frustum frustum, CallbackInfoReturnable<Boolean> ci){
        // Block entities which haven't been drawn yet would cover the trajectories in front of them
        bufferSource.endBatch();
        LaunchPadsClient.renderTrajectories(poseStack, camera);
    }
}
