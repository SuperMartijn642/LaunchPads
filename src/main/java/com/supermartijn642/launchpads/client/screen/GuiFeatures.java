package com.supermartijn642.launchpads.client.screen;

import com.mojang.blaze3d.vertex.PoseStack;
import com.supermartijn642.core.ClientUtils;
import com.supermartijn642.core.gui.GuiGraphicsHelper;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;

import java.util.function.BiConsumer;

/**
 * Draws submitted features, like a block entity renderer's, into a picture in the GUI. Core Lib has this from 26.1 on.
 */
final class GuiFeatures {

    static void submit(GuiGraphicsHelper helper, int x, int y, int width, int height, BiConsumer<PoseStack,SubmitNodeCollector> submitter){
        helper.submitCustomRendering(x, y, width, height, (poseStack, bufferSource) -> {
            // The game's dispatcher draws into the same buffer source as the picture's renderer
            FeatureRenderDispatcher features = ClientUtils.getMinecraft().gameRenderer.getFeatureRenderDispatcher();
            submitter.accept(poseStack, features.getSubmitNodeStorage());
            features.renderAllFeatures();
        });
    }

    private GuiFeatures(){
    }
}
