package com.supermartijn642.launchpads.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.supermartijn642.core.ClientUtils;
import com.supermartijn642.core.gui.GuiGraphicsHelper;
import com.supermartijn642.launchpads.block.LaunchPadBlockEntity;
import com.supermartijn642.launchpads.flight.Trajectory;
import com.supermartijn642.launchpads.pad.NeonColor;
import com.supermartijn642.launchpads.pad.PadType;
import com.supermartijn642.launchpads.pad.TargetCheck;
import com.supermartijn642.launchpads.pad.TargetChecker;
import com.supermartijn642.launchpads.pad.TargetSlot;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongIterator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockColors;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.BlockStateModelSet;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Util;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * The 3D view in the pad screens: the blocks around the pad and the target, see-through, with the arc and the landing
 * marker drawn over them. Drag to turn, scroll to zoom; while left alone it turns slowly.
 */
public class PadPreview {

    private static final float DEFAULT_PITCH = 30, MIN_PITCH = 5, MAX_PITCH = 85;
    /**
     * The default view turns the line from the pad to the target this far, so the target sits a bit toward the viewer.
     */
    private static final float DEFAULT_YAW_OFFSET = -25;
    private static final float DRAG_DEGREES_PER_PIXEL = 0.8f;
    private static final float ZOOM_STEP = 1.1f, MIN_ZOOM = 0.5f, MAX_ZOOM = 4;
    private static final float IDLE_DEGREES_PER_TICK = 0.3f;
    /**
     * How long the view waits after the player turned it before it turns by itself again, and how long the mouse rests on
     * it before the hint shows, in milliseconds.
     */
    private static final long IDLE_DELAY = 2000, HINT_DELAY = 600;
    private static final int AREA_RADIUS = 2;
    /**
     * How solid the blocks are: the pad and the target themselves, the ground around them, what stands on it, and the path.
     */
    private static final int SOLID_ALPHA = 0xFF, GROUND_ALPHA = 0xE6, ABOVE_ALPHA = 0x66, PATH_ALPHA = 0x80;
    /**
     * How far around, below and above the pad and the target the view always reaches, in blocks.
     */
    private static final float FIT_RADIUS = 1.6f, FIT_BELOW = -1, FIT_ABOVE = 1.3f;
    private static final int MESSAGE_LINE = 10;
    private static final double PATH_MARGIN = 1, PATH_STEP = 0.5;
    private static final int MAX_PATH_SAMPLES = 2048;
    private static final int REBUILD_INTERVAL = 20;
    private static final int ARC_SAMPLES = 48;
    /**
     * How deep the scene may reach into the picture's depth range of 1000 on either side.
     */
    private static final float MAX_DEPTH = 900;
    /**
     * How much of the view the scene fills at zoom 1.
     */
    private static final float FIT = 0.92f;
    /**
     * How fast the dashes of a clear arc flow from the pad to the target, in pixels per second.
     */
    private static final float DASH_SPEED = 20;
    /**
     * The faces of a cube: the normal, then the corners around the face as bits x = 1, y = 2, z = 4.
     */
    private static final int[][] FACES = {
        {0, -1, 0, 0, 1, 5, 4},
        {0, 1, 0, 2, 3, 7, 6},
        {0, 0, -1, 0, 1, 3, 2},
        {0, 0, 1, 4, 5, 7, 6},
        {-1, 0, 0, 0, 2, 6, 4},
        {1, 0, 0, 1, 3, 7, 5}
    };

    private float yaw, previousYaw, pitch = DEFAULT_PITCH, zoom = 1;
    private boolean dragging, used;
    private long lastInteraction = Util.getMillis(), hoverStart = -1;
    private boolean cameraPlaced;
    private @Nullable BlockPos cameraTarget;

    // The view as last drawn
    private int viewX, viewY, viewWidth, viewHeight;
    private final Quaternionf rotation = new Quaternionf();
    private final Vector3f scratch = new Vector3f();
    private float centerX, centerY, centerZ, radius = 1, scale = 1;
    private float middleY;
    private double flightTime = -1;
    private TargetCheck check = TargetCheck.NO_TARGET;

    // The blocks in the view
    private List<PreviewBlock> blocks = List.of();
    private @Nullable Scene scene;
    private int ticksSinceRebuild;
    private Optional<TargetChecker.PathHit> clientHit = Optional.empty();

    /**
     * Draws the view.
     * @param slot        the shown target, with an arc height the player is still changing already applied
     * @param serverCheck the pad's last check of the target
     * @param arcPending  whether the arc height differs from the pad's, so the client looks for blocks in the way itself
     */
    public void render(GuiGraphicsHelper helper, GuiGraphicsExtractor graphics, Font font, int x, int y, int width, int height, LaunchPadBlockEntity pad, TargetSlot slot, TargetCheck serverCheck, boolean arcPending, NeonColor color, float partialTicks){
        this.viewX = x;
        this.viewY = y;
        this.viewWidth = width;
        this.viewHeight = height;
        this.flightTime = -1;
        this.check = serverCheck;
        NeonGui.view(helper, graphics, x, y, width, height);
        Level level = pad.getLevel();
        if(level == null)
            return;
        BlockPos padPos = pad.getBlockPos();

        // The target, when it's in this dimension
        BlockPos target = null;
        boolean otherDimension = false;
        if(slot.pos().isPresent()){
            GlobalPos global = slot.pos().get();
            if(global.dimension().equals(level.dimension()))
                target = global.pos();
            else
                otherDimension = true;
        }
        if(!this.cameraPlaced || !Objects.equals(target, this.cameraTarget)){
            this.cameraPlaced = true;
            this.cameraTarget = target;
            this.yaw = defaultYaw(padPos, target);
            this.previousYaw = this.yaw;
        }

        // The arc as the pad would fly it
        Trajectory trajectory = null;
        double top = 0;
        if(target != null){
            top = topOf(level, target, serverCheck);
            Vec3 start = pad.launchPoint();
            trajectory = Trajectory.create(start, new Vec3(target.getX() + 0.5, top, target.getZ() + 0.5), Trajectory.apexY(start.y, top, pad.arcHeight(slot)), Trajectory.DEFAULT_GRAVITY);
        }
        Scene scene = new Scene(padPos, target, target == null ? 0 : pad.arcHeight(slot), top);
        if(!scene.equals(this.scene) || this.ticksSinceRebuild >= REBUILD_INTERVAL){
            this.scene = scene;
            this.ticksSinceRebuild = 0;
            this.rebuild(level, padPos, target, trajectory);
        }

        // While the arc height is still changing, the client finds what's in the way until the pad has checked it
        TargetCheck check = serverCheck;
        if(arcPending && trajectory != null && serverCheck.isUsable()){
            Optional<BlockPos> hit = this.clientHit.map(TargetChecker.PathHit::pos);
            check = serverCheck.withPathHit(hit, hit.map(pos -> level.getBlockState(pos).getBlock()).orElse(Blocks.AIR));
        }

        this.check = check;
        if(trajectory != null)
            this.flightTime = trajectory.duration();
        Component message = null;
        if(otherDimension)
            message = Component.translatable("launchpads.status.other_dimension");
        else if(target != null)
            message = message(check, pad.getPadType()).orElse(null);
        List<FormattedCharSequence> lines = message == null ? List.of() : font.split(message, width - 14);
        int messageHeight = lines.isEmpty() ? 0 : lines.size() * MESSAGE_LINE + 5;

        this.placeCamera(padPos, target, trajectory, messageHeight == 0 ? height : height - messageHeight - 3, partialTicks);
        this.renderBlocks(helper, x, y, width, height, pad, partialTicks);
        if(target != null && trajectory != null)
            this.renderArc(helper, graphics, padPos, target, top, trajectory, check, color);
        if(!lines.isEmpty())
            renderMessage(graphics, font, x + 3, y + height - 3 - messageHeight, width - 6, messageHeight, lines);
    }

    /**
     * The flight time of the shown arc in ticks, or -1 without one.
     */
    public double flightTime(){
        return this.flightTime;
    }

    /**
     * Whether the shown target can be reached with the shown arc.
     */
    public boolean isReachable(){
        return this.flightTime >= 0 && this.check.isUsable() && !this.check.hitsSomething();
    }

    /**
     * What's shown right now, with the arc height the player is still changing.
     */
    public TargetCheck shownCheck(){
        return this.check;
    }

    private static float defaultYaw(BlockPos padPos, @Nullable BlockPos target){
        if(target == null)
            return DEFAULT_YAW_OFFSET;
        double dx = target.getX() - padPos.getX(), dz = target.getZ() - padPos.getZ();
        return (float)Math.toDegrees(Math.atan2(dz, dx)) + DEFAULT_YAW_OFFSET;
    }

    /**
     * Where the arc lands: the pad's last check knows best, else the client looks, else the top of a full block.
     */
    private static double topOf(Level level, BlockPos target, TargetCheck check){
        if(check.hasTop())
            return check.top();
        if(level.isLoaded(target)){
            Double top = TargetChecker.landingTop(level, target);
            if(top != null)
                return top;
        }
        return target.getY() + 1;
    }

    private static Optional<Component> message(TargetCheck check, PadType type){
        return switch(check.status()){
            case OUT_OF_RANGE, NOTHING_TO_LAND_ON, NO_ROOM, OTHER_DIMENSION -> Optional.of(check.statusText(type));
            case USABLE -> check.unloaded() ? Optional.of(check.statusText(type)) : check.warningText();
            case NO_TARGET -> Optional.empty();
        };
    }

    /**
     * Turns the view around the middle of the pad, the target and the arc, and scales it so they fit whichever way it's turned.
     * The scale doesn't depend on the turn, so the view never zooms by itself while it turns.
     * @param height the height left above the message
     */
    private void placeCamera(BlockPos padPos, @Nullable BlockPos target, @Nullable Trajectory trajectory, int height, float partialTicks){
        float yaw = this.dragging ? this.yaw : this.previousYaw + (this.yaw - this.previousYaw) * partialTicks;
        this.rotation.rotationX((float)Math.toRadians(this.pitch)).rotateY((float)Math.toRadians(yaw));

        int tx = target == null ? 0 : target.getX() - padPos.getX();
        int ty = target == null ? 0 : target.getY() - padPos.getY();
        int tz = target == null ? 0 : target.getZ() - padPos.getZ();
        this.centerX = tx / 2f + 0.5f;
        this.centerZ = tz / 2f + 0.5f;

        // What has to fit: distances from the vertical axis through the middle, and heights
        int count = 4 + (trajectory == null ? 0 : ARC_SAMPLES + 1);
        float[] distances = new float[count], heights = new float[count];
        float areaDistance = (float)Math.sqrt(tx * tx + tz * tz) / 2 + FIT_RADIUS * (float)Math.sqrt(2);
        for(int i = 0; i < 4; i++){
            distances[i] = areaDistance;
            heights[i] = ((i & 1) == 0 ? 0 : ty) + ((i & 2) == 0 ? FIT_BELOW : FIT_ABOVE);
        }
        for(int i = 4; i < count; i++){
            Vec3 point = trajectory.pointAt(trajectory.duration() * (i - 4) / ARC_SAMPLES);
            distances[i] = (float)Math.hypot(point.x - padPos.getX() - this.centerX, point.z - padPos.getZ() - this.centerZ);
            heights[i] = (float)(point.y - padPos.getY());
        }

        // Turned all the way around, a point covers an ellipse on the screen. Center them at the default pitch
        float sin = (float)Math.sin(Math.toRadians(DEFAULT_PITCH)), cos = (float)Math.cos(Math.toRadians(DEFAULT_PITCH));
        float low = Float.MAX_VALUE, high = -Float.MAX_VALUE;
        for(int i = 0; i < count; i++){
            low = Math.min(low, heights[i] * cos - distances[i] * sin);
            high = Math.max(high, heights[i] * cos + distances[i] * sin);
        }
        this.centerY = (low + high) / 2 / cos;

        // Fit them at the default pitch and seen from the side; from above, the view only cuts off corners
        float halfWidth = 0.5f, halfHeight = 0.5f, radius = 1;
        for(int i = 0; i < count; i++){
            float y = Math.abs(heights[i] - this.centerY);
            halfWidth = Math.max(halfWidth, distances[i]);
            halfHeight = Math.max(halfHeight, Math.max(y * cos + distances[i] * sin, y));
            radius = Math.max(radius, (float)Math.hypot(distances[i], y));
        }
        this.middleY = height / 2f;
        this.radius = radius + 2 * AREA_RADIUS;
        this.scale = FIT * Math.min(this.viewWidth / halfWidth, height / halfHeight) / 2 * this.zoom;
    }

    /**
     * Projects a point relative to the pad onto the screen.
     */
    private void project(double x, double y, double z, float[] out, int index){
        this.rotation.transform((float)(x - this.centerX), (float)(y - this.centerY), (float)(z - this.centerZ), this.scratch);
        out[index * 2] = this.viewX + this.viewWidth / 2f + this.scale * this.scratch.x;
        out[index * 2 + 1] = this.viewY + this.middleY - this.scale * this.scratch.y;
    }

    private void renderBlocks(GuiGraphicsHelper helper, int x, int y, int width, int height, LaunchPadBlockEntity pad, float partialTicks){
        if(this.blocks.isEmpty())
            return;
        // Back to front, so the see-through blocks blend right
        PreviewBlock[] sorted = this.blocks.toArray(new PreviewBlock[0]);
        for(PreviewBlock block : sorted)
            block.depth = this.rotation.transform(block.x + 0.5f - this.centerX, block.y + 0.5f - this.centerY, block.z + 0.5f - this.centerZ, this.scratch).z;
        Arrays.sort(sorted, (a, b) -> Float.compare(a.depth, b.depth));

        Quaternionf rotation = new Quaternionf(this.rotation);
        float centerX = this.centerX, centerY = this.centerY, centerZ = this.centerZ, scale = this.scale;
        float middleY = this.middleY;
        float guiScale = (float)ClientUtils.getMinecraft().getWindow().getGuiScale();
        float depthScale = Math.min(1, MAX_DEPTH / (guiScale * scale * this.radius));
        // The pad's plate, sleeves and chevrons are drawn by its block entity renderer
        BlockEntityRenderer<LaunchPadBlockEntity,BlockEntityRenderState> renderer = ClientUtils.getMinecraft().getBlockEntityRenderDispatcher().getRenderer(pad);
        BlockEntityRenderState state = renderer == null ? null : renderer.createRenderState();
        if(state != null){
            renderer.extractRenderState(pad, state, partialTicks, Vec3.atCenterOf(pad.getBlockPos()), null);
            state.lightCoords = 15728880;
        }
        helper.submitFeatures(x, y, width, height, (poseStack, collector) -> {
            ClientUtils.getMinecraft().gameRenderer.getLighting().setupFor(Lighting.Entry.ITEMS_3D);
            poseStack.pushPose();
            poseStack.translate(width / 2f, middleY, 0f);
            poseStack.scale(scale, -scale, -scale * depthScale);
            poseStack.mulPose(rotation);
            poseStack.translate(-centerX, -centerY, -centerZ);
            if(state != null)
                renderer.submit(state, poseStack, collector, new CameraRenderState());
            collector.submitCustomGeometry(poseStack, Sheets.translucentBlockItemSheet(), (pose, buffer) -> {
                QuadInstance instance = new QuadInstance();
                for(PreviewBlock block : sorted){
                    PoseStack.Pose blockPose = pose.copy();
                    blockPose.translate(block.x, block.y, block.z);
                    for(int i = 0; i < block.quads.length; i++){
                        instance.setColor(block.colors[i]);
                        buffer.putBakedQuad(blockPose, block.quads[i], instance);
                    }
                }
            });
            poseStack.popPose();
        });
        // The picture is drawn after everything else in its stratum, so the arc goes in the next one
        helper.nextStratum();
    }

    private void renderArc(GuiGraphicsHelper helper, GuiGraphicsExtractor graphics, BlockPos padPos, BlockPos target, double top, Trajectory trajectory, TargetCheck check, NeonColor color){
        NeonShape.Builder shape = NeonShape.builder();
        int core = NeonGui.core(color);
        TargetCheck.Status status = check.status();
        boolean bad = status == TargetCheck.Status.OUT_OF_RANGE || status == TargetCheck.Status.NOTHING_TO_LAND_ON || status == TargetCheck.Status.NO_ROOM;
        boolean hits = !bad && check.hitsSomething();
        double duration = trajectory.duration();
        double hitTime = 0;
        if(bad){
            float[] points = this.arcPoints(trajectory, padPos, 0, duration, ARC_SAMPLES + 1);
            shape.polyline(points, ARC_SAMPLES + 1, 7, NeonGui.fade(NeonGui.BAD, 0.25f));
            shape.polyline(points, ARC_SAMPLES + 1, 2.2f, NeonGui.BAD);
        }else if(hits){
            // Red up to the block in the way, faint after it
            BlockPos hit = check.pathHit().orElseThrow();
            hitTime = this.hitTime(hit, trajectory);
            this.blockFaces(shape, padPos, hit);
            int before = Math.clamp(Math.round(ARC_SAMPLES * (float)(hitTime / duration)), 1, ARC_SAMPLES - 1) + 1;
            int after = ARC_SAMPLES + 2 - before;
            float[] blocked = this.arcPoints(trajectory, padPos, 0, hitTime, before);
            float[] rest = this.arcPoints(trajectory, padPos, hitTime, duration, after);
            shape.polyline(blocked, before, 7, NeonGui.fade(NeonGui.BAD, 0.25f));
            shape.polyline(blocked, before, 2.2f, NeonGui.BAD);
            shape.dashedPolyline(rest, after, 1.2f, 2, 4, 0, NeonGui.fade(core, 0.45f));
        }else{
            float[] points = this.arcPoints(trajectory, padPos, 0, duration, ARC_SAMPLES + 1);
            float flow = (Util.getMillis() % 1_000_000L) / 1000f * DASH_SPEED;
            shape.polyline(points, ARC_SAMPLES + 1, 7, NeonGui.fade(NeonGui.glow(color), 0.3f));
            shape.dashedPolyline(points, ARC_SAMPLES + 1, 2.2f, 6, 4, flow, core);
        }

        // The landing marker, a flat ring on the target
        float[] landing = new float[2];
        this.project(target.getX() + 0.5 - padPos.getX(), top - padPos.getY(), target.getZ() + 0.5 - padPos.getZ(), landing, 0);
        int markerColor = bad ? NeonGui.BAD : core;
        float radiusX = Math.max(13, 0.9f * this.scale);
        float radiusY = Math.max(2, radiusX * Math.abs((float)Math.sin(Math.toRadians(this.pitch))));
        shape.ellipse(landing[0], landing[1], radiusX, radiusY, 1.5f, markerColor);
        shape.dashedEllipse(landing[0], landing[1], radiusX * 7 / 13, radiusY * 7 / 13, 1, 2, 2, markerColor);

        // A cross where the arc runs into the block
        if(hits){
            Vec3 point = trajectory.pointAt(hitTime);
            float[] cross = new float[2];
            this.project(point.x - padPos.getX(), point.y - padPos.getY(), point.z - padPos.getZ(), cross, 0);
            shape.cross(cross[0], cross[1], 4, 2.2f, 0xFFFFFFFF);
        }
        shape.submit(helper, graphics.pose(), new ScreenRectangle(this.viewX, this.viewY, this.viewWidth, this.viewHeight));
    }

    private float[] arcPoints(Trajectory trajectory, BlockPos padPos, double from, double to, int count){
        float[] points = new float[count * 2];
        for(int i = 0; i < count; i++){
            Vec3 point = trajectory.pointAt(from + (to - from) * i / (count - 1));
            this.project(point.x - padPos.getX(), point.y - padPos.getY(), point.z - padPos.getZ(), points, i);
        }
        return points;
    }

    /**
     * When the arc runs into the given block: the client's own find when it's the same block, else the closest point.
     */
    private double hitTime(BlockPos hit, Trajectory trajectory){
        if(this.clientHit.isPresent() && this.clientHit.get().pos().equals(hit))
            return this.clientHit.get().time();
        Vec3 center = Vec3.atCenterOf(hit);
        int samples = ARC_SAMPLES * 4;
        double best = 0, bestDistance = Double.MAX_VALUE;
        for(int i = 0; i <= samples; i++){
            double time = trajectory.duration() * i / samples;
            double distance = trajectory.pointAt(time).distanceToSqr(center);
            if(distance < bestDistance){
                bestDistance = distance;
                best = time;
            }
        }
        return best;
    }

    /**
     * Marks the faces of a block that face the viewer.
     */
    private void blockFaces(NeonShape.Builder shape, BlockPos padPos, BlockPos block){
        float[] corners = new float[16];
        for(int i = 0; i < 8; i++)
            this.project(block.getX() - padPos.getX() + (i & 1), block.getY() - padPos.getY() + ((i >> 1) & 1), block.getZ() - padPos.getZ() + ((i >> 2) & 1), corners, i);
        int fill = NeonGui.fade(NeonGui.BAD, 0.18f);
        for(int[] face : FACES){
            if(this.rotation.transform(face[0], face[1], face[2], this.scratch).z <= 0)
                continue;
            int a = face[3] * 2, b = face[4] * 2, c = face[5] * 2, d = face[6] * 2;
            shape.quad(corners[a], corners[a + 1], corners[b], corners[b + 1], corners[c], corners[c + 1], corners[d], corners[d + 1], fill);
            shape.line(corners[a], corners[a + 1], corners[b], corners[b + 1], 1.4f, NeonGui.BAD);
            shape.line(corners[b], corners[b + 1], corners[c], corners[c + 1], 1.4f, NeonGui.BAD);
            shape.line(corners[c], corners[c + 1], corners[d], corners[d + 1], 1.4f, NeonGui.BAD);
            shape.line(corners[d], corners[d + 1], corners[a], corners[a + 1], 1.4f, NeonGui.BAD);
        }
    }

    /**
     * The warning along the bottom of the view.
     */
    private static void renderMessage(GuiGraphicsExtractor graphics, Font font, int x, int y, int width, int height, List<FormattedCharSequence> lines){
        graphics.fill(x, y, x + width, y + height, NeonGui.MESSAGE_BACKGROUND);
        graphics.outline(x, y, width, height, NeonGui.BAD);
        for(int i = 0; i < lines.size(); i++)
            NeonGui.text(graphics, font, lines.get(i), x + 4, y + 4 + i * MESSAGE_LINE, NeonGui.WARNING);
    }

    /**
     * Collects the blocks to show: around the pad and the target, and along the path more see-through.
     */
    private void rebuild(Level level, BlockPos padPos, @Nullable BlockPos target, @Nullable Trajectory trajectory){
        this.clientHit = trajectory == null ? Optional.empty() : TargetChecker.findFirstHit(level, trajectory);

        // How see-through each block is; the path first, so the areas around the pad and the target win
        Long2IntOpenHashMap alphas = new Long2IntOpenHashMap();
        if(trajectory != null){
            double speed = Math.sqrt(trajectory.maxSpeedSqr());
            int samples = Math.max(1, (int)Math.min(Math.ceil(trajectory.duration() * speed / PATH_STEP), MAX_PATH_SAMPLES));
            double halfWidth = TargetChecker.BOX_WIDTH / 2 + PATH_MARGIN;
            for(int i = 0; i <= samples; i++){
                Vec3 point = trajectory.pointAt(trajectory.duration() * i / samples);
                int minX = (int)Math.floor(point.x - halfWidth), maxX = (int)Math.floor(point.x + halfWidth);
                int minY = (int)Math.floor(point.y - PATH_MARGIN), maxY = (int)Math.floor(point.y + TargetChecker.PATH_BOX_HEIGHT + PATH_MARGIN);
                int minZ = (int)Math.floor(point.z - halfWidth), maxZ = (int)Math.floor(point.z + halfWidth);
                for(int bx = minX; bx <= maxX; bx++){
                    for(int by = minY; by <= maxY; by++){
                        for(int bz = minZ; bz <= maxZ; bz++)
                            alphas.put(BlockPos.asLong(bx, by, bz), PATH_ALPHA);
                    }
                }
            }
        }
        addArea(alphas, padPos);
        if(target != null){
            addArea(alphas, target);
            alphas.put(target.asLong(), SOLID_ALPHA);
        }
        alphas.put(padPos.asLong(), SOLID_ALPHA);

        // Only loaded blocks with a model
        Long2ObjectOpenHashMap<BlockState> states = new Long2ObjectOpenHashMap<>();
        LongIterator keys = alphas.keySet().iterator();
        while(keys.hasNext()){
            long key = keys.nextLong();
            BlockPos pos = BlockPos.of(key);
            if(!level.isLoaded(pos))
                continue;
            BlockState state = level.getBlockState(pos);
            if(!state.isAir() && state.getRenderShape() == RenderShape.MODEL)
                states.put(key, state);
        }

        Minecraft minecraft = ClientUtils.getMinecraft();
        BlockStateModelSet models = minecraft.getModelManager().getBlockStateModelSet();
        BlockColors blockColors = minecraft.getBlockColors();
        RandomSource random = RandomSource.create();
        List<BlockStateModelPart> parts = new ArrayList<>();
        List<BakedQuad> quads = new ArrayList<>();
        List<PreviewBlock> blocks = new ArrayList<>();
        keys = states.keySet().iterator();
        while(keys.hasNext()){
            long key = keys.nextLong();
            BlockPos pos = BlockPos.of(key);
            BlockState state = states.get(key);
            random.setSeed(state.getSeed(pos));
            parts.clear();
            models.get(state).collectParts(random, parts);
            quads.clear();
            for(BlockStateModelPart part : parts){
                for(Direction direction : Direction.values()){
                    // Leave out faces hidden by another block in the view
                    BlockState neighbour = states.get(BlockPos.offset(key, direction));
                    if(neighbour == null || Block.shouldRenderFace(state, neighbour, direction))
                        quads.addAll(part.getQuads(direction));
                }
                quads.addAll(part.getQuads(null));
            }
            if(quads.isEmpty())
                continue;

            List<BlockTintSource> sources = blockColors.getTintSources(state);
            int[] tints = new int[sources.size()];
            for(int i = 0; i < tints.length; i++)
                tints[i] = level instanceof BlockAndTintGetter tintGetter ? sources.get(i).colorInWorld(state, tintGetter, pos) : 0xFFFFFF;
            int alpha = alphas.get(key) << 24;
            int[] colors = new int[quads.size()];
            for(int i = 0; i < colors.length; i++){
                int tintIndex = quads.get(i).materialInfo().tintIndex();
                colors[i] = alpha | (tintIndex >= 0 && tintIndex < tints.length ? tints[tintIndex] & 0xFFFFFF : 0xFFFFFF);
            }
            Vec3 offset = state.getOffset(pos);
            blocks.add(new PreviewBlock(
                (float)(pos.getX() - padPos.getX() + offset.x),
                (float)(pos.getY() - padPos.getY() + offset.y),
                (float)(pos.getZ() - padPos.getZ() + offset.z),
                quads.toArray(new BakedQuad[0]),
                colors
            ));
        }
        // A new list, so a frame that is still being drawn keeps the old one
        this.blocks = blocks;
    }

    private static void addArea(Long2IntOpenHashMap alphas, BlockPos center){
        for(int x = -AREA_RADIUS; x <= AREA_RADIUS; x++){
            for(int y = -AREA_RADIUS; y <= AREA_RADIUS; y++){
                for(int z = -AREA_RADIUS; z <= AREA_RADIUS; z++)
                    alphas.put(BlockPos.asLong(center.getX() + x, center.getY() + y, center.getZ() + z), y <= 0 ? GROUND_ALPHA : ABOVE_ALPHA);
            }
        }
    }

    /**
     * Turns the view while nobody touches it. Called every tick.
     */
    public void update(){
        this.ticksSinceRebuild++;
        this.previousYaw = this.yaw;
        if(!this.dragging && Util.getMillis() - this.lastInteraction > IDLE_DELAY)
            this.yaw += IDLE_DEGREES_PER_TICK;
    }

    public boolean isHovered(double mouseX, double mouseY){
        return NeonGui.inside(mouseX, mouseY, this.viewX, this.viewY, this.viewWidth, this.viewHeight);
    }

    public boolean isDragging(){
        return this.dragging;
    }

    /**
     * Starts turning the view with the left mouse button.
     */
    public boolean mousePressed(double mouseX, double mouseY, int button){
        if(button != InputConstants.MOUSE_BUTTON_LEFT || !this.isHovered(mouseX, mouseY))
            return false;
        this.dragging = true;
        this.used = true;
        this.lastInteraction = Util.getMillis();
        return true;
    }

    public void mouseDragged(double deltaX, double deltaY){
        if(!this.dragging)
            return;
        this.yaw += (float)deltaX * DRAG_DEGREES_PER_PIXEL;
        this.previousYaw = this.yaw;
        this.pitch = Math.clamp(this.pitch + (float)deltaY * DRAG_DEGREES_PER_PIXEL, MIN_PITCH, MAX_PITCH);
        this.lastInteraction = Util.getMillis();
    }

    public void mouseReleased(){
        if(!this.dragging)
            return;
        this.dragging = false;
        this.lastInteraction = Util.getMillis();
    }

    public boolean mouseScrolled(double mouseX, double mouseY, double amount){
        if(!this.isHovered(mouseX, mouseY))
            return false;
        this.zoom = Math.clamp(this.zoom * (float)Math.pow(ZOOM_STEP, amount), MIN_ZOOM, MAX_ZOOM);
        this.used = true;
        this.lastInteraction = Util.getMillis();
        return true;
    }

    /**
     * The hint, once the mouse rests on the view, until the player has turned or zoomed it.
     */
    public @Nullable Component tooltip(double mouseX, double mouseY){
        if(this.used || this.dragging || !this.isHovered(mouseX, mouseY)){
            this.hoverStart = -1;
            return null;
        }
        long now = Util.getMillis();
        if(this.hoverStart < 0)
            this.hoverStart = now;
        return now - this.hoverStart >= HINT_DELAY ? Component.translatable("launchpads.screen.preview.tooltip") : null;
    }

    /**
     * What the blocks were built for.
     */
    private record Scene(BlockPos pad, @Nullable BlockPos target, int arcHeight, double top) {
    }

    /**
     * A block's quads with their colours, placed relative to the pad.
     */
    private static final class PreviewBlock {

        private final float x, y, z;
        private final BakedQuad[] quads;
        private final int[] colors;
        private float depth;

        private PreviewBlock(float x, float y, float z, BakedQuad[] quads, int[] colors){
            this.x = x;
            this.y = y;
            this.z = z;
            this.quads = quads;
            this.colors = colors;
        }
    }
}
