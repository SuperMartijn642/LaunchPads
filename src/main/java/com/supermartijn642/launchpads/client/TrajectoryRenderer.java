package com.supermartijn642.launchpads.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.supermartijn642.launchpads.LaunchPads;
import com.supermartijn642.launchpads.flight.Trajectory;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Draws arcs and landing markers in the world, for the trajectory display and aim mode: a glowing ribbon of dashes that flow from
 * the pad to the target, a flat ring with a chevron on the target and a cross where the path hits a block. Parts behind blocks
 * are drawn a second time without depth test, thinner, fainter and without the glow.
 * <p>
 * The textures in {@code textures/trajectory/} are white and get tinted with the pad's colours.
 */
public final class TrajectoryRenderer {

    public static final ResourceLocation DASH = LaunchPads.identifier("textures/trajectory/dash.png");
    public static final ResourceLocation DASH_GLOW = LaunchPads.identifier("textures/trajectory/dash_glow.png");
    public static final ResourceLocation MARKER = LaunchPads.identifier("textures/trajectory/marker.png");
    public static final ResourceLocation MARKER_GLOW = LaunchPads.identifier("textures/trajectory/marker_glow.png");
    public static final ResourceLocation CHEVRON = LaunchPads.identifier("textures/trajectory/chevron.png");
    public static final ResourceLocation CROSS = LaunchPads.identifier("textures/trajectory/cross.png");

    private static final float CORE_WIDTH = 0.14f, GLOW_WIDTH = 0.5f, HIDDEN_WIDTH = 0.08f;
    private static final float HIDDEN_ALPHA = 0.35f;
    /**
     * Length in blocks of one repeat of the dash texture, and the ticks the dashes take to move one repeat.
     */
    private static final double DASH_LENGTH = 1, DASH_TICKS = 14;
    private static final double STEP = 0.3;
    private static final int MIN_SAMPLES = 16, MAX_SAMPLES = 768;
    private static final float MARKER_SIZE = 1.1f, CHEVRON_SIZE = 0.45f, CROSS_SIZE = 0.6f;
    private static final double PULSE_TICKS = 30;
    /**
     * Raises flat markers above the surface, so they don't flicker with it.
     */
    private static final double SURFACE_OFFSET = 0.02;
    private static final double OUTLINE_OFFSET = 0.01;
    private static final float OUTLINE_WIDTH = 0.05f;
    /**
     * A place along the dash texture inside the dash, for lines without gaps.
     */
    private static final float DASH_SOLID = 0.3f;

    /**
     * A part of an arc between two times, in one colour.
     * @param rgb     the colour of the dashes
     * @param glow    the colour of the glow around them
     * @param alpha   how strongly it's drawn
     * @param flowing whether the dashes move
     */
    public record Span(double from, double to, int rgb, int glow, float alpha, boolean flowing) {
    }

    /**
     * Collects the quads of one frame per texture, then submits them.
     */
    public static final class Batch {

        private final Vec3 camera;
        private final double time;
        private final Map<Layer,List<Quad>> quads = new LinkedHashMap<>();

        /**
         * @param camera the camera position, geometry is drawn relative to it
         * @param time   game time in ticks including the partial tick, for the flow and the pulse
         */
        public Batch(Vec3 camera, double time){
            this.camera = camera;
            this.time = time;
        }

        public double time(){
            return this.time;
        }

        private void add(ResourceLocation texture, boolean hidden, Quad quad){
            this.quads.computeIfAbsent(new Layer(texture, hidden), key -> new ArrayList<>()).add(quad);
        }

        /**
         * Draws an arc as the given spans. Spans should cover the arc from 0 to its duration without overlapping.
         */
        public void arc(Trajectory trajectory, List<Span> spans){
            this.arc(trajectory, spans, 1);
        }

        /**
         * @param width how wide the arc is, relative to its normal width
         */
        public void arc(Trajectory trajectory, List<Span> spans, float width){
            double duration = trajectory.duration();
            double speed = Math.sqrt(trajectory.maxSpeedSqr());
            int samples = Math.clamp((int)Math.ceil(duration * speed / STEP), MIN_SAMPLES, MAX_SAMPLES);
            Vec3[] points = new Vec3[samples + 1];
            double[] lengths = new double[samples + 1];
            for(int i = 0; i <= samples; i++){
                points[i] = trajectory.pointAt(duration * i / samples).subtract(this.camera);
                if(i > 0)
                    lengths[i] = lengths[i - 1] + points[i].distanceTo(points[i - 1]);
            }
            // Texture coordinates are floats, too coarse for the time of an old world
            double flow = this.time / DASH_TICKS % 1;
            for(int i = 0; i < samples; i++){
                double middle = duration * (i + 0.5) / samples;
                Span span = spanAt(spans, middle);
                if(span == null || span.alpha <= 0)
                    continue;
                Vec3 tangent = points[Math.min(i + 2, samples)].subtract(points[Math.max(i - 1, 0)]);
                double offset = span.flowing ? flow : 0;
                float u0 = (float)(lengths[i] / DASH_LENGTH - offset), u1 = (float)(lengths[i + 1] / DASH_LENGTH - offset);
                Vec3 a = points[i], b = points[i + 1];
                this.add(DASH_GLOW, false, ribbon(a, b, tangent, GLOW_WIDTH * width, u0, u1, argb(span.glow, span.alpha)));
                this.add(DASH, false, ribbon(a, b, tangent, CORE_WIDTH * width, u0, u1, argb(span.rgb, span.alpha)));
                this.add(DASH, true, ribbon(a, b, tangent, HIDDEN_WIDTH * width, u0, u1, argb(span.rgb, span.alpha * HIDDEN_ALPHA)));
            }
        }

        /**
         * Draws the landing marker: a flat ring on the target's surface with an upward chevron, pulsing softly. A crossed out
         * marker shows a target that can't be landed on.
         */
        public void marker(Vec3 landing, int rgb, int glow, boolean crossed){
            this.marker(landing, rgb, glow, crossed, 1);
        }

        public void marker(Vec3 landing, int rgb, int glow, boolean crossed, float alpha){
            this.marker(landing, rgb, glow, crossed, alpha, 1, true);
        }

        /**
         * @param scale   the size relative to the normal size
         * @param chevron whether the chevron floats above a marker that isn't crossed out
         */
        public void marker(Vec3 landing, int rgb, int glow, boolean crossed, float alpha, float scale, boolean chevron){
            Vec3 center = landing.add(0, SURFACE_OFFSET, 0).subtract(this.camera);
            double phase = Math.sin(this.time / PULSE_TICKS * Math.PI * 2);
            float pulse = (float)(0.8 + 0.2 * phase) * alpha;
            float size = MARKER_SIZE * scale * (float)(1 + 0.04 * phase);
            Quad ring = flat(center, size, argb(rgb, pulse));
            this.add(MARKER_GLOW, false, flat(center, size * 1.25f, argb(glow, pulse * 0.8f)));
            this.add(MARKER, false, ring);
            this.add(MARKER, true, flat(center, size, argb(rgb, pulse * HIDDEN_ALPHA)));
            if(crossed){
                this.add(CROSS, false, flat(center, size * 0.7f, argb(rgb, alpha)));
                this.add(CROSS, true, flat(center, size * 0.7f, argb(rgb, alpha * HIDDEN_ALPHA)));
            }else if(chevron){
                double bob = 0.08 * phase;
                Vec3 above = center.add(0, 0.45 + bob, 0);
                this.add(CHEVRON, false, upright(above, CHEVRON_SIZE * scale, argb(rgb, pulse)));
                this.add(CHEVRON, true, upright(above, CHEVRON_SIZE * scale, argb(rgb, pulse * HIDDEN_ALPHA)));
            }
        }

        /**
         * Draws a cross facing the camera, where the path hits a block.
         */
        public void cross(Vec3 at, int rgb){
            Vec3 center = at.subtract(this.camera);
            this.add(CROSS, false, billboard(center, CROSS_SIZE, argb(rgb, 1)));
            this.add(CROSS, true, billboard(center, CROSS_SIZE, argb(rgb, HIDDEN_ALPHA)));
        }

        /**
         * Draws the edges of a block, to point it out.
         */
        public void outline(BlockPos block, int rgb, float alpha){
            Vec3 min = Vec3.atLowerCornerOf(block).subtract(OUTLINE_OFFSET, OUTLINE_OFFSET, OUTLINE_OFFSET).subtract(this.camera);
            double size = 1 + 2 * OUTLINE_OFFSET;
            for(int i = 0; i < 4; i++){
                double first = (i & 1) * size, second = (i >> 1) * size;
                this.edge(min.add(0, first, second), new Vec3(size, 0, 0), rgb, alpha);
                this.edge(min.add(first, 0, second), new Vec3(0, size, 0), rgb, alpha);
                this.edge(min.add(first, second, 0), new Vec3(0, 0, size), rgb, alpha);
            }
        }

        private void edge(Vec3 from, Vec3 direction, int rgb, float alpha){
            Vec3 to = from.add(direction);
            this.add(DASH, false, ribbon(from, to, direction, OUTLINE_WIDTH, DASH_SOLID, DASH_SOLID, argb(rgb, alpha)));
            this.add(DASH, true, ribbon(from, to, direction, OUTLINE_WIDTH, DASH_SOLID, DASH_SOLID, argb(rgb, alpha * HIDDEN_ALPHA)));
        }

        public void submit(MultiBufferSource.BufferSource bufferSource, PoseStack poseStack){
            // Each layer is drawn on its own and in order, which keeps the glow behind the dashes and markers
            this.quads.keySet().stream().sorted(Comparator.comparingInt(Layer::order)).forEach(layer -> {
                // Not 'RenderType.eyes', which is additive on this version and would wash the ribbons out to white
                RenderType renderType = layer.hidden ? RenderType.textSeeThrough(layer.texture) : RenderType.EYES.apply(layer.texture, RenderStateShard.TRANSLUCENT_TRANSPARENCY);
                VertexConsumer buffer = bufferSource.getBuffer(renderType);
                for(Quad quad : this.quads.get(layer))
                    quad.emit(poseStack.last(), buffer);
                bufferSource.endBatch(renderType);
            });
            this.quads.clear();
        }
    }

    /**
     * The time at which an entity flying the arc first touches the given block, or the time it's closest to it.
     */
    public static double hitTime(Trajectory trajectory, BlockPos block){
        AABB box = new AABB(block);
        Vec3 center = Vec3.atCenterOf(block);
        double duration = trajectory.duration();
        int steps = Math.max((int)Math.ceil(duration * 4), 1);
        double closest = 0, closestDistance = Double.MAX_VALUE;
        for(int i = 0; i <= steps; i++){
            double time = duration * i / steps;
            Vec3 point = trajectory.pointAt(time);
            AABB entity = new AABB(point.x - 0.3, point.y, point.z - 0.3, point.x + 0.3, point.y + 1.8, point.z + 0.3);
            if(entity.intersects(box))
                return time;
            double distance = point.distanceToSqr(center);
            if(distance < closestDistance){
                closestDistance = distance;
                closest = time;
            }
        }
        return closest;
    }

    /**
     * The nearest distance from a position to the arc, sampled every few blocks.
     */
    public static double distanceTo(Trajectory trajectory, Vec3 position){
        double duration = trajectory.duration();
        double speed = Math.sqrt(trajectory.maxSpeedSqr());
        int samples = Math.clamp((int)Math.ceil(duration * speed / 2), 4, 256);
        double nearest = Double.MAX_VALUE;
        for(int i = 0; i <= samples; i++)
            nearest = Math.min(nearest, trajectory.pointAt(duration * i / samples).distanceToSqr(position));
        return Math.sqrt(nearest);
    }

    private static Span spanAt(List<Span> spans, double time){
        for(Span span : spans){
            if(time >= span.from && time <= span.to)
                return span;
        }
        return null;
    }

    private static int argb(int rgb, float alpha){
        return (Math.clamp(Math.round(alpha * 255), 0, 255) << 24) | (rgb & 0xffffff);
    }

    /**
     * A ribbon segment from a to b that faces the camera, turning around the arc's direction.
     */
    private static Quad ribbon(Vec3 a, Vec3 b, Vec3 tangent, float width, float u0, float u1, int color){
        Vec3 sideA = side(tangent, a, width), sideB = side(tangent, b, width);
        return new Quad(
            new Vertex(a.subtract(sideA), u0, 1),
            new Vertex(a.add(sideA), u0, 0),
            new Vertex(b.add(sideB), u1, 0),
            new Vertex(b.subtract(sideB), u1, 1),
            color
        );
    }

    private static Vec3 side(Vec3 tangent, Vec3 point, float width){
        Vec3 side = tangent.cross(point);
        double length = side.length();
        if(length < 1e-6)
            side = tangent.cross(new Vec3(0, 1, 0));
        length = side.length();
        return length < 1e-6 ? new Vec3(width / 2, 0, 0) : side.scale(width / 2 / length);
    }

    /**
     * A horizontal square centred on the given point.
     */
    private static Quad flat(Vec3 center, float size, int color){
        double half = size / 2;
        return new Quad(
            new Vertex(center.add(-half, 0, -half), 0, 0),
            new Vertex(center.add(-half, 0, half), 0, 1),
            new Vertex(center.add(half, 0, half), 1, 1),
            new Vertex(center.add(half, 0, -half), 1, 0),
            color
        );
    }

    /**
     * An upright square centred on the given point, turned around the vertical axis to face the camera.
     */
    private static Quad upright(Vec3 center, float size, int color){
        Vec3 right = new Vec3(-center.z, 0, center.x);
        double length = right.length();
        right = length < 1e-6 ? new Vec3(size / 2d, 0, 0) : right.scale(size / 2 / length);
        Vec3 up = new Vec3(0, size / 2d, 0);
        return square(center, right, up, color);
    }

    /**
     * A square centred on the given point, facing the camera.
     */
    private static Quad billboard(Vec3 center, float size, int color){
        Vec3 view = center.lengthSqr() < 1e-6 ? new Vec3(0, 0, 1) : center.normalize();
        Vec3 right = view.cross(new Vec3(0, 1, 0));
        if(right.lengthSqr() < 1e-6)
            right = new Vec3(1, 0, 0);
        right = right.normalize();
        Vec3 up = right.cross(view).normalize();
        return square(center, right.scale(size / 2d), up.scale(size / 2d), color);
    }

    private static Quad square(Vec3 center, Vec3 right, Vec3 up, int color){
        return new Quad(
            new Vertex(center.subtract(right).add(up), 0, 0),
            new Vertex(center.subtract(right).subtract(up), 0, 1),
            new Vertex(center.add(right).subtract(up), 1, 1),
            new Vertex(center.add(right).add(up), 1, 0),
            color
        );
    }

    private record Layer(ResourceLocation texture, boolean hidden) {

        /**
         * The glow is drawn first, then the parts behind blocks, then the dashes and markers themselves.
         */
        int order(){
            if(this.texture.equals(DASH_GLOW) || this.texture.equals(MARKER_GLOW))
                return 0;
            return this.hidden ? 1 : 2;
        }
    }

    private record Vertex(Vec3 position, float u, float v) {
    }

    private record Quad(Vertex a, Vertex b, Vertex c, Vertex d, int color) {

        /**
         * Emits the quad in both windings, so it's seen from both sides whether or not the render type culls back faces.
         */
        void emit(PoseStack.Pose pose, VertexConsumer buffer){
            this.vertex(pose, buffer, this.a);
            this.vertex(pose, buffer, this.b);
            this.vertex(pose, buffer, this.c);
            this.vertex(pose, buffer, this.d);
            this.vertex(pose, buffer, this.d);
            this.vertex(pose, buffer, this.c);
            this.vertex(pose, buffer, this.b);
            this.vertex(pose, buffer, this.a);
        }

        private void vertex(PoseStack.Pose pose, VertexConsumer buffer, Vertex vertex){
            buffer.addVertex(pose, (float)vertex.position.x, (float)vertex.position.y, (float)vertex.position.z)
                .setColor(this.color)
                .setUv(vertex.u, vertex.v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT)
                .setNormal(pose, 0, 1, 0);
        }
    }

    private TrajectoryRenderer(){
    }
}
