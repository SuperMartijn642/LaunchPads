package com.supermartijn642.launchpads.client.screen;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.supermartijn642.core.gui.ScreenUtils;
import com.supermartijn642.core.gui.widget.WidgetRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import org.lwjgl.opengl.GL11;

import java.util.function.BiConsumer;

/**
 * Draws into a buffer source, like a block entity renderer does, into a picture in the GUI.
 */
final class GuiFeatures {

    /**
     * The picture is drawn straight onto the screen, clipped to the area. The pose starts at the area's top left corner with
     * the z-axis flipped, and the depth buffer is the picture's alone, so whatever is drawn later is on top of it.
     */
    static void submit(WidgetRenderContext context, int x, int y, int width, int height, BiConsumer<PoseStack,MultiBufferSource.BufferSource> submitter){
        PoseStack poseStack = context.poseStack();
        MultiBufferSource.BufferSource bufferSource = context.buffers();
        bufferSource.endBatch();
        clearDepth();
        ScreenUtils.withScissor(poseStack, x, y, width, height, () -> {
            poseStack.pushPose();
            poseStack.translate(x, y, 0);
            poseStack.scale(1, 1, -1);
            submitter.accept(poseStack, bufferSource);
            bufferSource.endBatch();
            poseStack.popPose();
        });
        Lighting.setupFor3DItems();
        clearDepth();
    }

    private static void clearDepth(){
        RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
    }

    private GuiFeatures(){
    }
}
