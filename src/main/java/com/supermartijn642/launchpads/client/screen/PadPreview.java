package com.supermartijn642.launchpads.client.screen;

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
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;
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
import java.util.Locale;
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
    private static final int AREA_ALPHA = 0xCC, PATH_ALPHA = 0x66;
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
    private static final float FIT = 0.85f;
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

        this.placeCamera(padPos, target, trajectory, partialTicks);
        this.renderBlocks(helper, x, y, width, height);
        if(target != null && trajectory != null)
            this.renderArc(helper, graphics, padPos, target, top, trajectory, check, color);
        this.renderTag(graphics, font, x, y, width, slot, otherDimension, trajectory, check);
        Optional<Component> message = Optional.empty();
        if(otherDimension)
            message = Optional.of(Component.translatable("launchpads.status.other_dimension"));
        else if(target != null)
            message = message(check, pad.getPadType());
        if(message.isPresent())
            this.renderMessage(graphics, font, x, y, width, height, message.get());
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
     * Fits the pad, the target and the arc in the view and turns it.
     */
    private void placeCamera(BlockPos padPos, @Nullable BlockPos target, @Nullable Trajectory trajectory, float partialTicks){
        float[] bounds = {Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
        include(bounds, -AREA_RADIUS, -AREA_RADIUS, -AREA_RADIUS);
        include(bounds, AREA_RADIUS + 1, AREA_RADIUS + 1, AREA_RADIUS + 1);
        if(target != null){
            int tx = target.getX() - padPos.getX(), ty = target.getY() - padPos.getY(), tz = target.getZ() - padPos.getZ();
            include(bounds, tx - AREA_RADIUS, ty - AREA_RADIUS, tz - AREA_RADIUS);
            include(bounds, tx + AREA_RADIUS + 1, ty + AREA_RADIUS + 1, tz + AREA_RADIUS + 1);
        }
        if(trajectory != null){
            for(int i = 0; i <= ARC_SAMPLES; i++){
                Vec3 point = trajectory.pointAt(trajectory.duration() * i / ARC_SAMPLES);
                include(bounds, (float)(point.x - padPos.getX()), (float)(point.y - padPos.getY()), (float)(point.z - padPos.getZ()));
            }
        }
        this.centerX = (bounds[0] + bounds[3]) / 2;
        this.centerY = (bounds[1] + bounds[4]) / 2;
        this.centerZ = (bounds[2] + bounds[5]) / 2;
        float dx = bounds[3] - bounds[0], dy = bounds[4] - bounds[1], dz = bounds[5] - bounds[2];
        this.radius = Math.max((float)Math.sqrt(dx * dx + dy * dy + dz * dz) / 2, 1);
        this.scale = FIT * Math.min(this.viewWidth, this.viewHeight) / (2 * this.radius) * this.zoom;
        float yaw = this.dragging ? this.yaw : this.previousYaw + (this.yaw - this.previousYaw) * partialTicks;
        this.rotation.rotationX((float)Math.toRadians(this.pitch)).rotateY((float)Math.toRadians(yaw));
    }

    private static void include(float[] bounds, float x, float y, float z){
        bounds[0] = Math.min(bounds[0], x);
        bounds[1] = Math.min(bounds[1], y);
        bounds[2] = Math.min(bounds[2], z);
        bounds[3] = Math.max(bounds[3], x);
        bounds[4] = Math.max(bounds[4], y);
        bounds[5] = Math.max(bounds[5], z);
    }

    /**
     * Projects a point relative to the pad onto the screen.
     */
    private void project(double x, double y, double z, float[] out, int index){
        this.rotation.transform((float)(x - this.centerX), (float)(y - this.centerY), (float)(z - this.centerZ), this.scratch);
        out[index * 2] = this.viewX + this.viewWidth / 2f + this.scale * this.scratch.x;
        out[index * 2 + 1] = this.viewY + this.viewHeight / 2f - this.scale * this.scratch.y;
    }

    private void renderBlocks(GuiGraphicsHelper helper, int x, int y, int width, int height){
        if(this.blocks.isEmpty())
            return;
        // Back to front, so the see-through blocks blend right
        PreviewBlock[] sorted = this.blocks.toArray(new PreviewBlock[0]);
        for(PreviewBlock block : sorted)
            block.depth = this.rotation.transform(block.x + 0.5f - this.centerX, block.y + 0.5f - this.centerY, block.z + 0.5f - this.centerZ, this.scratch).z;
        Arrays.sort(sorted, (a, b) -> Float.compare(a.depth, b.depth));

        Quaternionf rotation = new Quaternionf(this.rotation);
        float centerX = this.centerX, centerY = this.centerY, centerZ = this.centerZ, scale = this.scale;
        float guiScale = (float)ClientUtils.getMinecraft().getWindow().getGuiScale();
        float depthScale = Math.min(1, MAX_DEPTH / (guiScale * scale * this.radius));
        helper.submitFeatures(x, y, width, height, (poseStack, collector) -> {
            ClientUtils.getMinecraft().gameRenderer.lighting().setupFor(Lighting.Entry.ITEMS_3D);
            poseStack.pushPose();
            poseStack.translate(width / 2f, height / 2f, 0f);
            poseStack.scale(scale, -scale, -scale * depthScale);
            poseStack.rotate(rotation);
            poseStack.translate(-centerX, -centerY, -centerZ);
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
     * The tag in the top left corner: the target's block, name, position and flight time, and whether it can be reached.
     */
    private void renderTag(GuiGraphicsExtractor graphics, Font font, int x, int y, int width, TargetSlot slot, boolean otherDimension, @Nullable Trajectory trajectory, TargetCheck check){
        int tagX = x + 3, tagY = y + 3, tagHeight = 10;
        float size = 6, smallSize = 5;
        if(slot.pos().isEmpty()){
            Component text = Component.translatable("launchpads.target.none");
            int tagWidth = (int)Math.ceil(NeonGui.width(font, text, size)) + 6;
            graphics.fill(tagX, tagY, tagX + tagWidth, tagY + tagHeight, NeonGui.TAG_BACKGROUND);
            graphics.outline(tagX, tagY, tagWidth, tagHeight, NeonGui.LINE);
            NeonGui.text(graphics, font, text, tagX + 3, NeonGui.middle(tagY, tagHeight, size), size, NeonGui.MUTED);
            return;
        }

        BlockPos pos = slot.pos().get().pos();
        ItemStack icon = new ItemStack(slot.block());
        Component position = trajectory == null || otherDimension
            ? Component.translatable("launchpads.screen.target_coordinates", pos.getX(), pos.getY(), pos.getZ())
            : Component.translatable("launchpads.screen.target_position", pos.getX(), pos.getY(), pos.getZ(), String.format(Locale.ROOT, "%.1f", trajectory.duration() / 20));
        boolean reachable = !otherDimension && check.isUsable() && !check.hitsSomething();
        String mark = reachable ? "✓" : "✗";
        float space = NeonGui.width(font, " ", size);
        float iconWidth = icon.isEmpty() ? 0 : 8 + space;
        float positionWidth = NeonGui.width(font, position, smallSize);
        float markWidth = NeonGui.width(font, mark, size);
        float nameSpace = width - 12 - iconWidth - space - positionWidth - space - markWidth;
        Component name = NeonGui.ellipsize(font, slot.displayName(), Math.max(nameSpace, 0), size);
        float nameWidth = NeonGui.width(font, name, size);
        int tagWidth = (int)Math.ceil(iconWidth + nameWidth + space + positionWidth + space + markWidth) + 6;
        graphics.fill(tagX, tagY, tagX + tagWidth, tagY + tagHeight, NeonGui.TAG_BACKGROUND);
        graphics.outline(tagX, tagY, tagWidth, tagHeight, NeonGui.LINE);

        float cursor = tagX + 3;
        if(!icon.isEmpty()){
            graphics.pose().pushMatrix();
            graphics.pose().translate(cursor, tagY + 1);
            graphics.pose().scale(0.5f, 0.5f);
            graphics.item(icon, 0, 0);
            graphics.pose().popMatrix();
            cursor += iconWidth;
        }
        NeonGui.text(graphics, font, name, cursor, NeonGui.middle(tagY, tagHeight, size), size, NeonGui.INK);
        cursor += nameWidth + space;
        NeonGui.text(graphics, font, position, cursor, NeonGui.middle(tagY, tagHeight, smallSize), smallSize, NeonGui.MUTED);
        cursor += positionWidth + space;
        NeonGui.text(graphics, font, mark, cursor, NeonGui.middle(tagY, tagHeight, size), size, reachable ? NeonGui.OK : NeonGui.BAD);
    }

    /**
     * The warning along the bottom of the view.
     */
    private void renderMessage(GuiGraphicsExtractor graphics, Font font, int x, int y, int width, int height, Component message){
        float size = 5.5f;
        int boxX = x + 3, boxWidth = width - 6;
        List<FormattedCharSequence> lines = font.split(message, (int)((boxWidth - 6) * 7 / size));
        int boxHeight = lines.size() * 8 + 4;
        int boxY = y + height - 3 - boxHeight;
        graphics.fill(boxX, boxY, boxX + boxWidth, boxY + boxHeight, NeonGui.MESSAGE_BACKGROUND);
        graphics.outline(boxX, boxY, boxWidth, boxHeight, NeonGui.BAD);
        for(int i = 0; i < lines.size(); i++)
            NeonGui.text(graphics, font, lines.get(i), boxX + 3, NeonGui.middle(boxY + 2 + i * 8, 8, size), size, NeonGui.WARNING);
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
        if(target != null)
            addArea(alphas, target);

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
                    alphas.put(BlockPos.asLong(center.getX() + x, center.getY() + y, center.getZ() + z), AREA_ALPHA);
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
        if(button != 0 || !this.isHovered(mouseX, mouseY))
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
