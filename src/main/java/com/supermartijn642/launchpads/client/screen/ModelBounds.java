package com.supermartijn642.launchpads.client.screen;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;

final class ModelBounds implements MultiBufferSource, VertexConsumer {

    /**
     * Hitboxes don't work for this: a horse sticks far out of its hitbox and a ghast's tentacles hang below it.
     */
    private float minY = Float.MAX_VALUE, maxY = -Float.MAX_VALUE, radius;

    boolean isEmpty(){
        return this.minY > this.maxY;
    }

    float middle(){
        return (this.minY + this.maxY) / 2;
    }

    float height(){
        return this.maxY - this.minY;
    }

    float radius(){
        return this.radius;
    }

    @Override
    public VertexConsumer getBuffer(RenderType renderType){
        return this;
    }

    /**
     * Model parts add their vertices with everything at once, only those are measured.
     */
    @Override
    public void addVertex(float x, float y, float z, int color, float u, float v, int overlayCoords, int lightCoords, float normalX, float normalY, float normalZ){
        this.minY = Math.min(this.minY, y);
        this.maxY = Math.max(this.maxY, y);
        this.radius = Math.max(this.radius, (float)Math.sqrt(x * x + z * z));
    }

    /**
     * Quads of held items and blocks don't count.
     */
    @Override
    public void putBulkData(PoseStack.Pose pose, BakedQuad quad, float[] brightness, float red, float green, float blue, float alpha, int[] lightCoords, int overlayCoords, boolean mulColor){
    }

    @Override
    public VertexConsumer addVertex(float x, float y, float z){
        return this;
    }

    @Override
    public VertexConsumer setColor(int red, int green, int blue, int alpha){
        return this;
    }

    @Override
    public VertexConsumer setUv(float u, float v){
        return this;
    }

    @Override
    public VertexConsumer setUv1(int u, int v){
        return this;
    }

    @Override
    public VertexConsumer setUv2(int u, int v){
        return this;
    }

    @Override
    public VertexConsumer setNormal(float x, float y, float z){
        return this;
    }
}
