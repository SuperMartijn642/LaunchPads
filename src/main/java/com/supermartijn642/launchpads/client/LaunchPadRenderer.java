package com.supermartijn642.launchpads.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.supermartijn642.launchpads.block.LaunchPadBlockEntity;
import com.supermartijn642.launchpads.generators.LaunchPadsModelGenerator;
import com.supermartijn642.launchpads.pad.PadData;
import com.supermartijn642.launchpads.pad.PadType;
import com.supermartijn642.launchpads.pad.TargetCheck;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.sprite.SpriteGetter;
import net.minecraft.client.resources.model.sprite.SpriteId;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Draws a pad's moving parts: the launch plate, the chevron insert on it and the telescopic piston under it. The base is the block
 * model.
 * <p>
 * At rest the plate lies flat on the base and only the chevrons turn to the target. On a launch three sleeves shoot out one after the
 * other, each leaning a little more toward the target, with the plate on top tilted 22.5° toward it; then everything settles back.
 * Every part is drawn twice: in the world's light, and its neon pixels full bright. The sprites are the dyed ones from
 * {@link NeonSprites}.
 */
public class LaunchPadRenderer implements BlockEntityRenderer<LaunchPadBlockEntity,LaunchPadRenderer.State> {

    private static final RenderType CUTOUT = RenderTypes.entityCutout(TextureAtlas.LOCATION_BLOCKS);
    private static final RenderType TRANSLUCENT = RenderTypes.entityTranslucent(TextureAtlas.LOCATION_BLOCKS);

    /**
     * The launch: the plate rises, holds, settles back with a small overshoot, and the neon flash fades, all in ticks
     */
    public static final int RISE_TICKS = 2, HOLD_TICKS = 2, SETTLE_TICKS = 8, FLASH_TICKS = 10;
    private static final float OVERSHOOT = 0.03f;
    /**
     * How far the plate is thrown up, in pixels, and how far it tilts toward the target, in degrees
     */
    private static final float PLATE_RISE = 8, PLATE_TILT = 22.5f;
    /**
     * Each sleeve's height, half width and lean on top of the one below it, in pixels and degrees (4°, 9° and 15° in all)
     */
    private static final float SLEEVE_HEIGHT = 2.5f;
    private static final float[] SLEEVE_HALF_WIDTHS = {4.5f, 3.5f, 2.5f};
    private static final float[] SLEEVE_LEANS = {4, 5, 6};
    /**
     * Rows of 'lp_sleeve' for each sleeve's sides and top, in pixels
     */
    private static final float[] SLEEVE_SIDE_V = {0, 5, 10}, SLEEVE_TOP_V = {0, 6, 11};
    private static final float PLATE_HALF_WIDTH = 7, PLATE_THICKNESS = 0.5f, CHEVRONS_HALF_WIDTH = 4, CHEVRONS_HEIGHT = 0.25f;

    /**
     * How far the plate is up, 1 at the top and slightly below 0 during the overshoot.
     * @param time game time with the partial tick
     */
    public static float extension(PadClientState state, double time){
        if(state.launchTime == Long.MIN_VALUE)
            return 0;
        double sinceLaunch = time - state.launchTime;
        if(sinceLaunch >= HOLD_TICKS + SETTLE_TICKS)
            return 0;
        float rise = (float)Mth.clamp((time - state.raiseTime) / RISE_TICKS, 0, 1);
        float settle = 1;
        if(sinceLaunch > HOLD_TICKS){
            float progress = (float)(sinceLaunch - HOLD_TICKS) / SETTLE_TICKS;
            settle = 1 - smoothstep(Math.min(progress / 0.8f, 1));
            if(progress > 0.7f)
                settle -= OVERSHOOT * Mth.sin((float)Math.PI * (progress - 0.7f) / 0.3f);
        }
        return Math.min(rise, settle);
    }

    private static float smoothstep(float x){
        return x * x * (3 - 2 * x);
    }

    private final SpriteGetter sprites;

    public LaunchPadRenderer(BlockEntityRendererProvider.Context context){
        this.sprites = context.sprites();
    }

    @Override
    public State createRenderState(){
        return new State();
    }

    @Override
    public void extractRenderState(LaunchPadBlockEntity entity, State state, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress){
        BlockEntityRenderer.super.extractRenderState(entity, state, partialTicks, cameraPosition, breakProgress);
        Level level = entity.getLevel();
        PadType type = entity.getPadType();
        PadData data = entity.getData();
        PadClientState clientState = entity.getClientState();
        double time = level == null ? 0 : level.getGameTime() + partialTicks;

        state.top = type.height();
        state.yaw = PadEffects.chevronYaw(entity, partialTicks);
        state.extension = extension(clientState, time);
        double sinceLaunch = time - clientState.launchTime;
        state.flash = clientState.launchTime == Long.MIN_VALUE || sinceLaunch >= FLASH_TICKS ? 0 : 1 - (float)Math.max(0, sinceLaunch) / FLASH_TICKS;

        String plate = LaunchPadsModelGenerator.plateTexture(type);
        String plateState;
        if(type.isAdvanced() && entity.getCountdownEnd() >= 0 && time < entity.getCountdownEnd())
            plateState = "_countdown";
        else if(entity.isReady())
            plateState = "_ready";
        else if(!entity.isOn())
            plateState = "_off";
        else if(entity.getCheck(Mth.clamp(data.activeTarget(), 0, type.targets() - 1)).status() == TargetCheck.Status.NO_TARGET)
            plateState = "_none";
        else
            plateState = "_range";
        String chevrons = entity.isReady() ? "lp_chevrons_ready" : "lp_chevrons_off";

        DyeColor color = data.color();
        state.plate = this.sprite(plate + plateState, color, false);
        state.plateNeon = this.sprite(plate + plateState, color, true);
        state.plateFlash = this.sprite(plate + "_flash", color, false);
        state.chevrons = this.sprite(chevrons, color, false);
        state.chevronsNeon = this.sprite(chevrons, color, true);
        state.sleeve = this.sprite("lp_sleeve", color, false);
        state.sleeveNeon = this.sprite("lp_sleeve", color, true);
    }

    private TextureAtlasSprite sprite(String name, DyeColor color, boolean neon){
        return this.sprites.get(new SpriteId(TextureAtlas.LOCATION_BLOCKS, NeonSprites.sprite(name, color, neon)));
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector output, CameraRenderState camera){
        float extension = state.extension, lift = Math.max(extension, 0);
        int light = state.lightCoords;

        poseStack.pushPose();
        poseStack.translate(0.5, state.top / 16, 0.5);
        // From here on -z points at the target
        poseStack.rotate(Axis.YP.rotationDegrees(-state.yaw));

        // The sleeves come out one after the other, each from inside the one below it
        float raised = 0;
        for(int i = 0; i < SLEEVE_HALF_WIDTHS.length; i++){
            float out = Mth.clamp(3 * lift - i, 0, 1);
            if(out <= 0)
                break;
            poseStack.rotate(Axis.XP.rotationDegrees(-SLEEVE_LEANS[i] * out));
            float bottom = (out - 1) * SLEEVE_HEIGHT, halfWidth = SLEEVE_HALF_WIDTHS[i], sideV = SLEEVE_SIDE_V[i], topV = SLEEVE_TOP_V[i];
            submitTwice(poseStack, output, state.sleeve, state.sleeveNeon, light, (pose, buffer, sprite, lightCoords) -> {
                sides(pose, buffer, sprite, -halfWidth, bottom, -halfWidth, halfWidth, bottom + SLEEVE_HEIGHT, halfWidth, 0, sideV, 16, sideV + 4, lightCoords, -1);
                up(pose, buffer, sprite, -halfWidth, bottom + SLEEVE_HEIGHT, -halfWidth, halfWidth, halfWidth, 0, topV, 16, topV + 1, lightCoords, -1);
            });
            poseStack.translate(0, out * SLEEVE_HEIGHT / 16, 0);
            raised += out * SLEEVE_HEIGHT;
        }

        // The plate goes the rest of the way and tilts further, but doesn't turn with the chevrons
        poseStack.translate(0, (PLATE_RISE * extension - raised) / 16, 0);
        float sleeveLean = 0;
        for(int i = 0; i < SLEEVE_LEANS.length; i++)
            sleeveLean += SLEEVE_LEANS[i] * Mth.clamp(3 * lift - i, 0, 1);
        poseStack.rotate(Axis.XP.rotationDegrees(-(PLATE_TILT * lift - sleeveLean)));
        poseStack.pushPose();
        poseStack.rotate(Axis.YP.rotationDegrees(state.yaw));
        submitTwice(poseStack, output, state.plate, state.plateNeon, light, (pose, buffer, sprite, lightCoords) -> {
            float w = PLATE_HALF_WIDTH, h = PLATE_THICKNESS;
            up(pose, buffer, sprite, -w, h, -w, w, w, 1, 1, 15, 15, lightCoords, -1);
            down(pose, buffer, sprite, -w, 0, -w, w, w, 1, 1, 15, 15, lightCoords, -1);
            sides(pose, buffer, sprite, -w, 0, -w, w, h, w, 1, 1, 15, 1.5f, lightCoords, -1);
        });
        if(state.flash > 0){
            int color = ARGB.white(state.flash);
            TextureAtlasSprite flash = state.plateFlash;
            output.submitCustomGeometry(poseStack, TRANSLUCENT, (pose, buffer) ->
                up(pose, buffer, flash, -PLATE_HALF_WIDTH, PLATE_THICKNESS + 0.01f, -PLATE_HALF_WIDTH, PLATE_HALF_WIDTH, PLATE_HALF_WIDTH, 1, 1, 15, 15, LightCoordsUtil.FULL_BRIGHT, color)
            );
        }
        poseStack.popPose();

        // The chevron insert, pointing at the target
        submitTwice(poseStack, output, state.chevrons, state.chevronsNeon, light, (pose, buffer, sprite, lightCoords) ->
            up(pose, buffer, sprite, -CHEVRONS_HALF_WIDTH, PLATE_THICKNESS + CHEVRONS_HEIGHT, -CHEVRONS_HALF_WIDTH, CHEVRONS_HALF_WIDTH, CHEVRONS_HALF_WIDTH, 4, 4, 12, 12, lightCoords, -1)
        );

        poseStack.popPose();
    }

    /**
     * Draws a part in the world's light, then its neon pixels full bright.
     */
    private static void submitTwice(PoseStack poseStack, SubmitNodeCollector output, TextureAtlasSprite sprite, TextureAtlasSprite neon, int light, Part part){
        output.submitCustomGeometry(poseStack, CUTOUT, (pose, buffer) -> part.draw(pose, buffer, sprite, light));
        output.submitCustomGeometry(poseStack, CUTOUT, (pose, buffer) -> part.draw(pose, buffer, neon, LightCoordsUtil.FULL_BRIGHT));
    }

    @FunctionalInterface
    private interface Part {
        void draw(PoseStack.Pose pose, VertexConsumer buffer, TextureAtlasSprite sprite, int light);
    }

    // The faces below take positions and uvs in pixels, uvs like a block model's

    private static void up(PoseStack.Pose pose, VertexConsumer buffer, TextureAtlasSprite sprite, float x0, float y, float z0, float x1, float z1, float u0, float v0, float u1, float v1, int light, int color){
        vertex(pose, buffer, sprite, x0, y, z0, u0, v0, 0, 1, 0, light, color);
        vertex(pose, buffer, sprite, x0, y, z1, u0, v1, 0, 1, 0, light, color);
        vertex(pose, buffer, sprite, x1, y, z1, u1, v1, 0, 1, 0, light, color);
        vertex(pose, buffer, sprite, x1, y, z0, u1, v0, 0, 1, 0, light, color);
    }

    private static void down(PoseStack.Pose pose, VertexConsumer buffer, TextureAtlasSprite sprite, float x0, float y, float z0, float x1, float z1, float u0, float v0, float u1, float v1, int light, int color){
        vertex(pose, buffer, sprite, x0, y, z1, u0, v0, 0, -1, 0, light, color);
        vertex(pose, buffer, sprite, x0, y, z0, u0, v1, 0, -1, 0, light, color);
        vertex(pose, buffer, sprite, x1, y, z0, u1, v1, 0, -1, 0, light, color);
        vertex(pose, buffer, sprite, x1, y, z1, u1, v0, 0, -1, 0, light, color);
    }

    /**
     * The four sides of a box, each with the same uvs.
     */
    private static void sides(PoseStack.Pose pose, VertexConsumer buffer, TextureAtlasSprite sprite, float x0, float y0, float z0, float x1, float y1, float z1, float u0, float v0, float u1, float v1, int light, int color){
        // North
        vertex(pose, buffer, sprite, x1, y1, z0, u0, v0, 0, 0, -1, light, color);
        vertex(pose, buffer, sprite, x1, y0, z0, u0, v1, 0, 0, -1, light, color);
        vertex(pose, buffer, sprite, x0, y0, z0, u1, v1, 0, 0, -1, light, color);
        vertex(pose, buffer, sprite, x0, y1, z0, u1, v0, 0, 0, -1, light, color);
        // South
        vertex(pose, buffer, sprite, x0, y1, z1, u0, v0, 0, 0, 1, light, color);
        vertex(pose, buffer, sprite, x0, y0, z1, u0, v1, 0, 0, 1, light, color);
        vertex(pose, buffer, sprite, x1, y0, z1, u1, v1, 0, 0, 1, light, color);
        vertex(pose, buffer, sprite, x1, y1, z1, u1, v0, 0, 0, 1, light, color);
        // West
        vertex(pose, buffer, sprite, x0, y1, z0, u0, v0, -1, 0, 0, light, color);
        vertex(pose, buffer, sprite, x0, y0, z0, u0, v1, -1, 0, 0, light, color);
        vertex(pose, buffer, sprite, x0, y0, z1, u1, v1, -1, 0, 0, light, color);
        vertex(pose, buffer, sprite, x0, y1, z1, u1, v0, -1, 0, 0, light, color);
        // East
        vertex(pose, buffer, sprite, x1, y1, z1, u0, v0, 1, 0, 0, light, color);
        vertex(pose, buffer, sprite, x1, y0, z1, u0, v1, 1, 0, 0, light, color);
        vertex(pose, buffer, sprite, x1, y0, z0, u1, v1, 1, 0, 0, light, color);
        vertex(pose, buffer, sprite, x1, y1, z0, u1, v0, 1, 0, 0, light, color);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, TextureAtlasSprite sprite, float x, float y, float z, float u, float v, float nx, float ny, float nz, int light, int color){
        buffer.addVertex(pose, x / 16, y / 16, z / 16)
            .setColor(color)
            .setUv(sprite.getU(u / 16), sprite.getV(v / 16))
            .setOverlay(OverlayTexture.NO_OVERLAY)
            .setLight(light)
            .setNormal(pose, nx, ny, nz);
    }

    public static class State extends BlockEntityRenderState {

        /**
         * Top of the base, in pixels
         */
        private float top;
        /**
         * Where the chevrons point, in degrees, 0 is north
         */
        private float yaw;
        private float extension, flash;
        private TextureAtlasSprite plate, plateNeon, plateFlash, chevrons, chevronsNeon, sleeve, sleeveNeon;
    }
}
