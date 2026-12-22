package com.supermartijn642.launchpads.client.screen;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.Font;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.BlockStateModel;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.HitboxesRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.CameraRenderState;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Measures how large an entity is drawn, by collecting its models instead of drawing them. Hitboxes don't work for fitting
 * entities in a frame: a horse sticks far out of its hitbox and a ghast's tentacles hang below it.
 */
final class ModelBounds implements SubmitNodeCollector {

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

    /**
     * The largest distance from the vertical axis, so a turning model fits at every angle.
     */
    float radius(){
        return this.radius;
    }

    @Override
    public OrderedSubmitNodeCollector order(int order){
        return this;
    }

    @Override
    public <S> void submitModel(Model<? super S> model, S state, PoseStack poseStack, RenderType renderType, int lightCoords, int overlayCoords, int tintedColor, @Nullable TextureAtlasSprite sprite, int outlineColor, @Nullable ModelFeatureRenderer.CrumblingOverlay crumblingOverlay){
        model.setupAnim(state);
        this.measure(model.root(), poseStack);
    }

    @Override
    public void submitModelPart(ModelPart modelPart, PoseStack poseStack, RenderType renderType, int lightCoords, int overlayCoords, @Nullable TextureAtlasSprite sprite, boolean sheeted, boolean hasFoil, int tintedColor, @Nullable ModelFeatureRenderer.CrumblingOverlay crumblingOverlay, int outlineColor){
        this.measure(modelPart, poseStack);
    }

    private void measure(ModelPart part, PoseStack poseStack){
        Set<Vector3f> points = new HashSet<>();
        part.getExtentsForGui(poseStack, points);
        points.forEach(point -> {
            this.minY = Math.min(this.minY, point.y());
            this.maxY = Math.max(this.maxY, point.y());
            this.radius = Math.max(this.radius, (float)Math.sqrt(point.x() * point.x() + point.z() * point.z()));
        });
    }

    @Override
    public void submitHitbox(PoseStack poseStack, EntityRenderState renderState, HitboxesRenderState hitboxes){
    }

    @Override
    public void submitShadow(PoseStack poseStack, float radius, List<EntityRenderState.ShadowPiece> pieces){
    }

    @Override
    public void submitNameTag(PoseStack poseStack, @Nullable Vec3 nameTagAttachment, int offset, Component name, boolean seeThrough, int lightCoords, double distanceToCameraSq, CameraRenderState camera){
    }

    @Override
    public void submitText(PoseStack poseStack, float x, float y, FormattedCharSequence string, boolean dropShadow, Font.DisplayMode displayMode, int lightCoords, int color, int backgroundColor, int outlineColor){
    }

    @Override
    public void submitFlame(PoseStack poseStack, EntityRenderState renderState, Quaternionf rotation){
    }

    @Override
    public void submitLeash(PoseStack poseStack, EntityRenderState.LeashState leashState){
    }

    @Override
    public void submitMovingBlock(PoseStack poseStack, MovingBlockRenderState movingBlockRenderState){
    }

    @Override
    public void submitBlock(PoseStack poseStack, BlockState state, int lightCoords, int overlayCoords, int outlineColor){
    }

    @Override
    public void submitBlockModel(PoseStack poseStack, RenderType renderType, BlockStateModel model, float red, float green, float blue, int lightCoords, int overlayCoords, int outlineColor){
    }

    @Override
    public void submitItem(PoseStack poseStack, ItemDisplayContext displayContext, int lightCoords, int overlayCoords, int outlineColor, int[] tintLayers, List<BakedQuad> quads, RenderType renderType, ItemStackRenderState.FoilType foilType){
    }

    @Override
    public void submitCustomGeometry(PoseStack poseStack, RenderType renderType, SubmitNodeCollector.CustomGeometryRenderer customGeometryRenderer){
    }

    @Override
    public void submitParticleGroup(SubmitNodeCollector.ParticleGroupRenderer particleGroupRenderer){
    }
}
