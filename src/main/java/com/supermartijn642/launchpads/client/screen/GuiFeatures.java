package com.supermartijn642.launchpads.client.screen;

import com.mojang.blaze3d.vertex.PoseStack;
import com.supermartijn642.core.gui.GuiGraphicsHelper;
import net.minecraft.client.renderer.MultiBufferSource;

import java.util.function.BiConsumer;

final class GuiFeatures {

    static void submit(GuiGraphicsHelper helper, int x, int y, int width, int height, BiConsumer<PoseStack,MultiBufferSource.BufferSource> submitter){
        helper.submitCustomRendering(x, y, width, height, submitter);
    }

    private GuiFeatures(){
    }
}
