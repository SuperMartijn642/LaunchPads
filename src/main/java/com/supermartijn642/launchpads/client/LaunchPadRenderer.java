package com.supermartijn642.launchpads.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.supermartijn642.launchpads.LaunchPads;
import com.supermartijn642.launchpads.block.LaunchPadBlock;
import com.supermartijn642.launchpads.block.LaunchPadBlockEntity;
import com.supermartijn642.launchpads.pad.PadData;
import com.supermartijn642.launchpads.pad.PadType;
import com.supermartijn642.launchpads.pad.TargetCheck;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

public class LaunchPadRenderer implements BlockEntityRenderer<LaunchPadBlockEntity> {

    public static final String CHEVRON_TEXTURE = "lp_chevrons";

    private static final RenderType CUTOUT = RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS);
    private static final RenderType CUTOUT_CULL = RenderType.entityCutout(TextureAtlas.LOCATION_BLOCKS);
    private static final RenderType TRANSLUCENT = RenderType.entityTranslucent(TextureAtlas.LOCATION_BLOCKS);

    public static final int RISE_TICKS = 2, HOLD_TICKS = 2, SETTLE_TICKS = 8, FLASH_TICKS = 10;
    private static final float OVERSHOOT = 0.03f;
    private static final float PLATE_RISE = 8, PLATE_TILT = 22.5f;
    private static final float SLEEVE_HEIGHT = 3.5f, COLLAR_HALF_WIDTH = 6;
    private static final float[] SLEEVE_HALF_WIDTHS = {5, 4, 3};
    private static final float[] SLEEVE_LEANS = {4, 5, 6};
    private static final float PLATE_HALF_WIDTH = 7, PLATE_THICKNESS = 1, PLATE_SUNK = 0.5f, CHEVRONS_HALF_WIDTH = 5, CHEVRONS_HEIGHT = 0.25f;
    private static final int[] PLATE_ROWS = {5, 3, 2, 1, 1, 0, 0, 0, 0, 1, 1, 2, 3, 5};
    private static final int COUNTDOWN_STEPS = 8;
    private static final int ALL_SIDES = 0b1111;
    private static final float SIDES_VIEW_SCALE = 0.99975586f;

    public LaunchPadRenderer(BlockEntityRendererProvider.Context context){
    }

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

    @Override
    public void render(LaunchPadBlockEntity entity, float partialTicks, PoseStack poseStack, MultiBufferSource bufferSource, int light, int overlay){
        State state = this.createRenderState();
        state.lightCoords = light;
        this.extractRenderState(entity, state, partialTicks);
        this.submit(state, poseStack, bufferSource);
    }

    private State createRenderState(){
        return new State();
    }

    private void extractRenderState(LaunchPadBlockEntity entity, State state, float partialTicks){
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

        String plate = type.plateTexture();
        String plateState;
        state.countdownStep = -1;
        if(type.isAdvanced() && entity.getCountdownEnd() >= 0 && time < entity.getCountdownEnd()){
            plateState = "_countdown";
            double progress = (time - entity.getCountdownStart()) / Math.max(1, entity.getCountdownEnd() - entity.getCountdownStart());
            state.countdownStep = Mth.clamp((int)(progress * COUNTDOWN_STEPS), 0, COUNTDOWN_STEPS - 1);
        }
        else if(entity.isReady())
            plateState = "_ready";
        else if(!entity.isOn())
            plateState = "_off";
        else if(entity.getCheck(Mth.clamp(data.activeTarget(), 0, type.targets() - 1)).status() == TargetCheck.Status.NO_TARGET)
            plateState = "_none";
        else
            plateState = "_range";
        String chevrons = CHEVRON_TEXTURE + (entity.isReady() ? "_ready" : "_off");

        DyeColor color = data.color();
        state.plate = this.sprite(plate + plateState, color, false);
        state.plateNeon = this.sprite(plate + plateState, color, true);
        state.plateFlash = this.sprite(plate + "_flash", color, false);
        state.chevrons = this.sprite(chevrons, color, false);
        state.chevronsNeon = this.sprite(chevrons, color, true);
        state.sleeve = this.sprite("lp_sleeve", color, false);
        state.sleeveNeon = this.sprite("lp_sleeve", color, true);
        state.sleeveTop = this.sprite("lp_sleeve_top");
        state.plateBottom = this.sprite("lp_plate_bottom");

        // At full light the block model's own neon is bright, and the pad screen's preview can't have the offset of the sides
        if(level != null && state.lightCoords != LightTexture.FULL_BRIGHT)
            this.extractSides(entity, state, level, type);
    }

    private void extractSides(LaunchPadBlockEntity entity, State state, Level level, PadType type){
        BlockState blockState = entity.getBlockState();
        state.advanced = type.isAdvanced();
        if(state.advanced)
            state.sides = ALL_SIDES;
        else{
            BlockPos pos = entity.getBlockPos();
            BlockPos.MutableBlockPos neighbor = new BlockPos.MutableBlockPos();
            for(int i = 0; i < 4; i++){
                Direction side = Direction.from2DDataValue(i);
                if(Block.shouldRenderFace(blockState, level, pos, side, neighbor.setWithOffset(pos, side)))
                    state.sides |= 1 << i;
            }
        }
        if(state.sides != 0)
            state.sideNeon = this.sprite(type.sideTexture() + (blockState.getValue(LaunchPadBlock.LIT) ? "" : "_off"), blockState.getValue(LaunchPadBlock.COLOR), true);
    }

    private TextureAtlasSprite sprite(String name){
        return new Material(TextureAtlas.LOCATION_BLOCKS, ResourceLocation.fromNamespaceAndPath(LaunchPads.MODID, "block/" + name)).sprite();
    }

    private TextureAtlasSprite sprite(String name, DyeColor color, boolean neon){
        return new Material(TextureAtlas.LOCATION_BLOCKS, NeonSprites.sprite(name, color, neon)).sprite();
    }

    private void submit(State state, PoseStack poseStack, MultiBufferSource output){
        float extension = state.extension, lift = Math.max(extension, 0);
        float sleeveLean = 0;
        int light = state.lightCoords;

        if(state.sides != 0)
            submitSides(state, poseStack, output);

        poseStack.pushPose();
        // The underside of the plate, which is also where every sleeve ends at rest
        poseStack.translate(0.5, (state.top - PLATE_SUNK) / 16, 0.5);
        // From here on -z points at the target
        poseStack.mulPose(Axis.YP.rotationDegrees(-state.yaw));

        // The sleeves come out one after the other, each from inside the one below it
        if(lift > 0){
            this.submitSleeve(state, poseStack, output, 0, COLLAR_HALF_WIDTH);
            for(int i = 0; i < SLEEVE_HALF_WIDTHS.length; i++){
                float out = Mth.clamp(SLEEVE_HALF_WIDTHS.length * lift - i, 0, 1);
                if(out <= 0)
                    break;
                poseStack.mulPose(Axis.XP.rotationDegrees(-SLEEVE_LEANS[i] * out));
                poseStack.translate(0, out * PLATE_RISE / SLEEVE_HALF_WIDTHS.length / 16, 0);
                this.submitSleeve(state, poseStack, output, i + 1, SLEEVE_HALF_WIDTHS[i]);
                sleeveLean += SLEEVE_LEANS[i] * out;
            }
        }

        // The plate lies on the last sleeve and tilts further, but doesn't turn with the chevrons
        poseStack.translate(0, PLATE_RISE * (extension - lift) / 16, 0);
        poseStack.mulPose(Axis.XP.rotationDegrees(-(PLATE_TILT * lift - sleeveLean)));
        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(state.yaw));
        float w = PLATE_HALF_WIDTH;
        // The countdown's pictures are 14 pixels high, the other plates have a border of 1 pixel
        float v0 = state.countdownStep < 0 ? 1 : 16f * state.countdownStep / COUNTDOWN_STEPS;
        float v1 = state.countdownStep < 0 ? 15 : 16f * (state.countdownStep + 1) / COUNTDOWN_STEPS;
        submitTwice(poseStack, output, state.plate, state.plateNeon, light, (pose, buffer, sprite, lightCoords) ->
            up(pose, buffer, sprite, -w, PLATE_THICKNESS, -w, w, w, 1, v0, 15, v1, lightCoords, -1)
        );
        TextureAtlasSprite plateBottom = state.plateBottom;
        VertexConsumer bottomBuffer = output.getBuffer(CUTOUT);
        down(poseStack.last(), bottomBuffer, plateBottom, -w, 0, -w, w, w, 1, 1, 15, 15, light, -1);
        plateEdge(poseStack.last(), bottomBuffer, plateBottom, light);
        if(state.flash > 0){
            int color = FastColor.ARGB32.color(Mth.floor(state.flash * 255), 255, 255, 255);
            TextureAtlasSprite flash = state.plateFlash;
            up(poseStack.last(), output.getBuffer(TRANSLUCENT), flash, -w, PLATE_THICKNESS + 0.01f, -w, w, w, 1, 1, 15, 15, LightTexture.FULL_BRIGHT, color);
        }
        poseStack.popPose();

        // The chevron insert, pointing at the target
        float c = CHEVRONS_HALF_WIDTH;
        submitTwice(poseStack, output, state.chevrons, state.chevronsNeon, light, (pose, buffer, sprite, lightCoords) ->
            up(pose, buffer, sprite, -c, PLATE_THICKNESS + CHEVRONS_HEIGHT, -c, c, c, 8 - c, 8 - c, 8 + c, 8 + c, lightCoords, -1)
        );

        poseStack.popPose();
    }

    private static void submitSides(State state, PoseStack poseStack, MultiBufferSource output){
        poseStack.pushPose();
        // The block model has the same faces, so move these slightly towards the camera
        poseStack.last().pose().scaleLocal(SIDES_VIEW_SCALE);
        VertexConsumer buffer = output.getBuffer(CUTOUT_CULL);
        for(int i = 0; i < 4; i++){
            if((state.sides & 1 << i) == 0)
                continue;
            Direction side = Direction.from2DDataValue(i);
            if(state.advanced)
                neonSide(poseStack.last(), buffer, state.sideNeon, side, 7, 2, 4);
            else
                neonSide(poseStack.last(), buffer, state.sideNeon, side, 8, 0, 5);
        }
        poseStack.popPose();
    }

    private void submitSleeve(State state, PoseStack poseStack, MultiBufferSource output, int index, float halfWidth){
        int light = state.lightCoords;
        submitTwice(poseStack, output, state.sleeve, state.sleeveNeon, light, (pose, buffer, sprite, lightCoords) ->
            sides(pose, buffer, sprite, -halfWidth, -SLEEVE_HEIGHT, -halfWidth, halfWidth, 0, halfWidth, 8 - halfWidth, 4 * index, 8 + halfWidth, 4 * index + SLEEVE_HEIGHT, lightCoords, -1)
        );
        TextureAtlasSprite top = state.sleeveTop;
        up(poseStack.last(), output.getBuffer(CUTOUT), top, -halfWidth, 0, -halfWidth, halfWidth, halfWidth, 8 - halfWidth, 8 - halfWidth, 8 + halfWidth, 8 + halfWidth, light, -1);
    }

    private static void plateEdge(PoseStack.Pose pose, VertexConsumer buffer, TextureAtlasSprite sprite, int light){
        int size = PLATE_ROWS.length;
        for(int row = 0; row < size; row++){
            float x0 = PLATE_ROWS[row] - PLATE_HALF_WIDTH, x1 = -x0, z0 = row - PLATE_HALF_WIDTH, z1 = z0 + 1;
            westEast(pose, buffer, sprite, x0, 0, z0, x1, PLATE_THICKNESS, z1, 0.5f, 0.5f, 1.5f, 1.5f, light, -1);
            // Only the part of the row that sticks out past the row before and after it
            int before = row == 0 ? size / 2 : PLATE_ROWS[row - 1], after = row == size - 1 ? size / 2 : PLATE_ROWS[row + 1];
            if(before > PLATE_ROWS[row]){
                north(pose, buffer, sprite, x0, 0, z0, before - PLATE_HALF_WIDTH, PLATE_THICKNESS, 0.5f, 0.5f, 1.5f, 1.5f, light, -1);
                north(pose, buffer, sprite, PLATE_HALF_WIDTH - before, 0, z0, x1, PLATE_THICKNESS, 0.5f, 0.5f, 1.5f, 1.5f, light, -1);
            }
            if(after > PLATE_ROWS[row]){
                south(pose, buffer, sprite, x0, 0, z1, after - PLATE_HALF_WIDTH, PLATE_THICKNESS, 0.5f, 0.5f, 1.5f, 1.5f, light, -1);
                south(pose, buffer, sprite, PLATE_HALF_WIDTH - after, 0, z1, x1, PLATE_THICKNESS, 0.5f, 0.5f, 1.5f, 1.5f, light, -1);
            }
        }
    }

    private static void submitTwice(PoseStack poseStack, MultiBufferSource output, TextureAtlasSprite sprite, TextureAtlasSprite neon, int light, Part part){
        VertexConsumer buffer = output.getBuffer(CUTOUT);
        part.draw(poseStack.last(), buffer, sprite, light);
        part.draw(poseStack.last(), buffer, neon, LightTexture.FULL_BRIGHT);
    }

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

    private static void sides(PoseStack.Pose pose, VertexConsumer buffer, TextureAtlasSprite sprite, float x0, float y0, float z0, float x1, float y1, float z1, float u0, float v0, float u1, float v1, int light, int color){
        north(pose, buffer, sprite, x0, y0, z0, x1, y1, u0, v0, u1, v1, light, color);
        south(pose, buffer, sprite, x0, y0, z1, x1, y1, u0, v0, u1, v1, light, color);
        westEast(pose, buffer, sprite, x0, y0, z0, x1, y1, z1, u0, v0, u1, v1, light, color);
    }

    private static void north(PoseStack.Pose pose, VertexConsumer buffer, TextureAtlasSprite sprite, float x0, float y0, float z, float x1, float y1, float u0, float v0, float u1, float v1, int light, int color){
        vertex(pose, buffer, sprite, x1, y1, z, u0, v0, 0, 0, -1, light, color);
        vertex(pose, buffer, sprite, x1, y0, z, u0, v1, 0, 0, -1, light, color);
        vertex(pose, buffer, sprite, x0, y0, z, u1, v1, 0, 0, -1, light, color);
        vertex(pose, buffer, sprite, x0, y1, z, u1, v0, 0, 0, -1, light, color);
    }

    private static void south(PoseStack.Pose pose, VertexConsumer buffer, TextureAtlasSprite sprite, float x0, float y0, float z, float x1, float y1, float u0, float v0, float u1, float v1, int light, int color){
        vertex(pose, buffer, sprite, x0, y1, z, u0, v0, 0, 0, 1, light, color);
        vertex(pose, buffer, sprite, x0, y0, z, u0, v1, 0, 0, 1, light, color);
        vertex(pose, buffer, sprite, x1, y0, z, u1, v1, 0, 0, 1, light, color);
        vertex(pose, buffer, sprite, x1, y1, z, u1, v0, 0, 0, 1, light, color);
    }

    private static void westEast(PoseStack.Pose pose, VertexConsumer buffer, TextureAtlasSprite sprite, float x0, float y0, float z0, float x1, float y1, float z1, float u0, float v0, float u1, float v1, int light, int color){
        vertex(pose, buffer, sprite, x0, y1, z0, u0, v0, -1, 0, 0, light, color);
        vertex(pose, buffer, sprite, x0, y0, z0, u0, v1, -1, 0, 0, light, color);
        vertex(pose, buffer, sprite, x0, y0, z1, u1, v1, -1, 0, 0, light, color);
        vertex(pose, buffer, sprite, x0, y1, z1, u1, v0, -1, 0, 0, light, color);
        vertex(pose, buffer, sprite, x1, y1, z1, u0, v0, 1, 0, 0, light, color);
        vertex(pose, buffer, sprite, x1, y0, z1, u0, v1, 1, 0, 0, light, color);
        vertex(pose, buffer, sprite, x1, y0, z0, u1, v1, 1, 0, 0, light, color);
        vertex(pose, buffer, sprite, x1, y1, z0, u1, v0, 1, 0, 0, light, color);
    }

    private static void neonSide(PoseStack.Pose pose, VertexConsumer buffer, TextureAtlasSprite sprite, Direction side, float halfWidth, float y0, float y1){
        Direction left = side.getClockWise();
        float x0 = 8 + halfWidth * (side.getStepX() + left.getStepX()), z0 = 8 + halfWidth * (side.getStepZ() + left.getStepZ());
        float x1 = 8 + halfWidth * (side.getStepX() - left.getStepX()), z1 = 8 + halfWidth * (side.getStepZ() - left.getStepZ());
        float u0 = 8 - halfWidth, v0 = 16 - y1, u1 = 8 + halfWidth, v1 = 16 - y0;
        // An upwards normal keeps the entity shading out, the color has the shade of the block model instead
        int color = side.getAxis() == Direction.Axis.Z ? 0xffcccccc : 0xff999999;
        vertex(pose, buffer, sprite, x0, y1, z0, u0, v0, 0, 1, 0, LightTexture.FULL_BRIGHT, color);
        vertex(pose, buffer, sprite, x0, y0, z0, u0, v1, 0, 1, 0, LightTexture.FULL_BRIGHT, color);
        vertex(pose, buffer, sprite, x1, y0, z1, u1, v1, 0, 1, 0, LightTexture.FULL_BRIGHT, color);
        vertex(pose, buffer, sprite, x1, y1, z1, u1, v0, 0, 1, 0, LightTexture.FULL_BRIGHT, color);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, TextureAtlasSprite sprite, float x, float y, float z, float u, float v, float nx, float ny, float nz, int light, int color){
        buffer.addVertex(pose, x / 16, y / 16, z / 16)
            .setColor(color)
            .setUv(sprite.getU(u / 16), sprite.getV(v / 16))
            .setOverlay(OverlayTexture.NO_OVERLAY)
            .setLight(light)
            .setNormal(pose, nx, ny, nz);
    }

    @FunctionalInterface
    private interface Part {
        void draw(PoseStack.Pose pose, VertexConsumer buffer, TextureAtlasSprite sprite, int light);
    }

    public static class State {

        private int lightCoords;
        private float top;
        private float yaw;
        private float extension, flash;
        private int countdownStep = -1;
        private boolean advanced;
        private int sides;
        private TextureAtlasSprite plate, plateNeon, plateFlash, plateBottom, chevrons, chevronsNeon, sleeve, sleeveNeon, sleeveTop, sideNeon;
    }
}
