package com.supermartijn642.launchpads.client.screen;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.supermartijn642.core.gui.GuiGraphicsHelper;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.gui.render.state.GuiElementRenderState;
import net.minecraft.client.renderer.RenderPipelines;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;

import java.util.Arrays;

/**
 * Free-form coloured quads in a screen: thick and dashed lines, rings and discs at sub-pixel positions, which plain fills
 * can't draw. All quads of one shape are one GUI element.
 */
public final class NeonShape implements GuiElementRenderState {

    private final Matrix3x2f pose;
    private final float[] positions;
    private final int[] colors;
    private final int vertices;
    private final @Nullable ScreenRectangle scissorArea, bounds;

    private NeonShape(Matrix3x2f pose, float[] positions, int[] colors, int vertices, @Nullable ScreenRectangle scissorArea, @Nullable ScreenRectangle bounds){
        this.pose = pose;
        this.positions = positions;
        this.colors = colors;
        this.vertices = vertices;
        this.scissorArea = scissorArea;
        this.bounds = bounds;
    }

    @Override
    public void buildVertices(VertexConsumer consumer, float z){
        for(int i = 0; i < this.vertices; i++)
            consumer.addVertexWith2DPose(this.pose, this.positions[i * 2], this.positions[i * 2 + 1], z).setColor(this.colors[i]);
    }

    @Override
    public RenderPipeline pipeline(){
        return RenderPipelines.GUI;
    }

    @Override
    public TextureSetup textureSetup(){
        return TextureSetup.noTexture();
    }

    @Override
    public @Nullable ScreenRectangle scissorArea(){
        return this.scissorArea;
    }

    @Override
    public @Nullable ScreenRectangle bounds(){
        return this.bounds;
    }

    public static Builder builder(){
        return new Builder();
    }

    /**
     * Collects quads. Colours are ARGB.
     */
    public static final class Builder {

        private float[] positions = new float[64];
        private int[] colors = new int[32];
        private int vertices;
        private float minX = Float.MAX_VALUE, minY = Float.MAX_VALUE, maxX = -Float.MAX_VALUE, maxY = -Float.MAX_VALUE;

        private Builder(){
        }

        public boolean isEmpty(){
            return this.vertices == 0;
        }

        private void vertex(float x, float y, int color){
            if(this.vertices * 2 + 2 > this.positions.length){
                this.positions = Arrays.copyOf(this.positions, this.positions.length * 2);
                this.colors = Arrays.copyOf(this.colors, this.colors.length * 2);
            }
            this.positions[this.vertices * 2] = x;
            this.positions[this.vertices * 2 + 1] = y;
            this.colors[this.vertices] = color;
            this.vertices++;
            this.minX = Math.min(this.minX, x);
            this.minY = Math.min(this.minY, y);
            this.maxX = Math.max(this.maxX, x);
            this.maxY = Math.max(this.maxY, y);
        }

        /**
         * A quad through four corners, in order around it.
         */
        public Builder quad(float x0, float y0, float x1, float y1, float x2, float y2, float x3, float y3, int color){
            this.vertex(x0, y0, color);
            this.vertex(x1, y1, color);
            this.vertex(x2, y2, color);
            this.vertex(x3, y3, color);
            return this;
        }

        /**
         * A quad through four corners with a colour per corner.
         */
        public Builder gradientQuad(float x0, float y0, int c0, float x1, float y1, int c1, float x2, float y2, int c2, float x3, float y3, int c3){
            this.vertex(x0, y0, c0);
            this.vertex(x1, y1, c1);
            this.vertex(x2, y2, c2);
            this.vertex(x3, y3, c3);
            return this;
        }

        public Builder rect(float x, float y, float width, float height, int color){
            return this.quad(x, y, x, y + height, x + width, y + height, x + width, y, color);
        }

        /**
         * A straight line of the given width with square ends.
         */
        public Builder line(float x0, float y0, float x1, float y1, float width, int color){
            float dx = x1 - x0, dy = y1 - y0;
            float length = (float)Math.sqrt(dx * dx + dy * dy);
            if(length < 1e-4f)
                return this;
            float nx = -dy / length * width / 2, ny = dx / length * width / 2;
            return this.quad(x0 + nx, y0 + ny, x1 + nx, y1 + ny, x1 - nx, y1 - ny, x0 - nx, y0 - ny, color);
        }

        /**
         * A line through the given points, {@code x0, y0, x1, y1, ...}, with mitred joins, so a see-through line doesn't get
         * darker where two of its parts meet.
         */
        public Builder polyline(float[] points, int count, float width, int color){
            // Leave out points on top of the previous one
            float[] clean = new float[count * 2];
            int n = 0;
            for(int i = 0; i < count; i++){
                float px = points[i * 2], py = points[i * 2 + 1];
                if(n > 0 && Math.abs(px - clean[n * 2 - 2]) < 1e-3f && Math.abs(py - clean[n * 2 - 1]) < 1e-3f)
                    continue;
                clean[n * 2] = px;
                clean[n * 2 + 1] = py;
                n++;
            }
            if(n < 2)
                return this;
            float half = width / 2;
            float[] offsets = new float[n * 2];
            for(int i = 0; i < n; i++){
                // Normals of the parts before and after this point
                float n0x = 0, n0y = 0, n1x = 0, n1y = 0;
                if(i > 0){
                    float dx = clean[i * 2] - clean[i * 2 - 2], dy = clean[i * 2 + 1] - clean[i * 2 - 1];
                    float length = (float)Math.sqrt(dx * dx + dy * dy);
                    n0x = -dy / length;
                    n0y = dx / length;
                }
                if(i + 1 < n){
                    float dx = clean[i * 2 + 2] - clean[i * 2], dy = clean[i * 2 + 3] - clean[i * 2 + 1];
                    float length = (float)Math.sqrt(dx * dx + dy * dy);
                    n1x = -dy / length;
                    n1y = dx / length;
                }
                if(i == 0){
                    n0x = n1x;
                    n0y = n1y;
                }else if(i == n - 1){
                    n1x = n0x;
                    n1y = n0y;
                }
                float mx = n0x + n1x, my = n0y + n1y;
                float length = (float)Math.sqrt(mx * mx + my * my);
                if(length < 1e-4f){
                    // The line turns back on itself
                    mx = n1x;
                    my = n1y;
                }else{
                    mx /= length;
                    my /= length;
                }
                float cos = Math.max(mx * n1x + my * n1y, 0.25f);
                offsets[i * 2] = mx * half / cos;
                offsets[i * 2 + 1] = my * half / cos;
            }
            for(int i = 0; i + 1 < n; i++){
                float x0 = clean[i * 2], y0 = clean[i * 2 + 1], x1 = clean[i * 2 + 2], y1 = clean[i * 2 + 3];
                float o0x = offsets[i * 2], o0y = offsets[i * 2 + 1], o1x = offsets[i * 2 + 2], o1y = offsets[i * 2 + 3];
                this.quad(x0 + o0x, y0 + o0y, x1 + o1x, y1 + o1y, x1 - o1x, y1 - o1y, x0 - o0x, y0 - o0y, color);
            }
            return this;
        }

        /**
         * A dashed line through the given points.
         * @param offset how far along the line the first dash starts; increasing it makes the dashes flow toward the end
         */
        public Builder dashedPolyline(float[] points, int count, float width, float dash, float gap, float offset, int color){
            float period = dash + gap;
            // Dashes start at multiples of the period; the line starts at -offset
            float position = -(((offset % period) + period) % period);
            for(int i = 0; i + 1 < count; i++){
                float x0 = points[i * 2], y0 = points[i * 2 + 1], x1 = points[i * 2 + 2], y1 = points[i * 2 + 3];
                float dx = x1 - x0, dy = y1 - y0;
                float length = (float)Math.sqrt(dx * dx + dy * dy);
                if(length < 1e-4f)
                    continue;
                // Walk the dashes that overlap this segment
                float start = position;
                float end = position + length;
                float dashStart = (float)Math.floor(start / period) * period;
                while(dashStart < end){
                    float from = Math.max(dashStart, start), to = Math.min(dashStart + dash, end);
                    if(to > from){
                        float t0 = (from - start) / length, t1 = (to - start) / length;
                        this.line(x0 + dx * t0, y0 + dy * t0, x0 + dx * t1, y0 + dy * t1, width, color);
                    }
                    dashStart += period;
                }
                position = end;
            }
            return this;
        }

        /**
         * An ellipse outline.
         */
        public Builder ellipse(float cx, float cy, float rx, float ry, float width, int color){
            int segments = segments(rx, ry);
            float[] points = new float[(segments + 1) * 2];
            for(int i = 0; i <= segments; i++){
                double angle = Math.PI * 2 * i / segments;
                points[i * 2] = cx + (float)Math.cos(angle) * rx;
                points[i * 2 + 1] = cy + (float)Math.sin(angle) * ry;
            }
            return this.ring(points, segments, cx, cy, width, color);
        }

        /**
         * A dashed ellipse outline.
         */
        public Builder dashedEllipse(float cx, float cy, float rx, float ry, float width, float dash, float gap, int color){
            int segments = segments(rx, ry);
            float[] points = new float[(segments + 1) * 2];
            for(int i = 0; i <= segments; i++){
                double angle = Math.PI * 2 * i / segments;
                points[i * 2] = cx + (float)Math.cos(angle) * rx;
                points[i * 2 + 1] = cy + (float)Math.sin(angle) * ry;
            }
            return this.dashedPolyline(points, segments + 1, width, dash, gap, 0, color);
        }

        /**
         * A filled ellipse.
         */
        public Builder disc(float cx, float cy, float rx, float ry, int color){
            int segments = segments(rx, ry);
            for(int i = 0; i < segments; i += 2){
                double a0 = Math.PI * 2 * i / segments, a1 = Math.PI * 2 * (i + 1) / segments, a2 = Math.PI * 2 * Math.min(i + 2, segments) / segments;
                this.quad(
                    cx, cy,
                    cx + (float)Math.cos(a0) * rx, cy + (float)Math.sin(a0) * ry,
                    cx + (float)Math.cos(a1) * rx, cy + (float)Math.sin(a1) * ry,
                    cx + (float)Math.cos(a2) * rx, cy + (float)Math.sin(a2) * ry,
                    color
                );
            }
            return this;
        }

        /**
         * A ring through closed points, with mitred corners so the alpha doesn't double up.
         */
        private Builder ring(float[] points, int segments, float cx, float cy, float width, int color){
            float half = width / 2;
            for(int i = 0; i < segments; i++){
                float x0 = points[i * 2], y0 = points[i * 2 + 1], x1 = points[i * 2 + 2], y1 = points[i * 2 + 3];
                float d0x = x0 - cx, d0y = y0 - cy, d1x = x1 - cx, d1y = y1 - cy;
                float l0 = Math.max((float)Math.sqrt(d0x * d0x + d0y * d0y), 1e-4f), l1 = Math.max((float)Math.sqrt(d1x * d1x + d1y * d1y), 1e-4f);
                this.quad(
                    x0 - d0x / l0 * half, y0 - d0y / l0 * half,
                    x0 + d0x / l0 * half, y0 + d0y / l0 * half,
                    x1 + d1x / l1 * half, y1 + d1y / l1 * half,
                    x1 - d1x / l1 * half, y1 - d1y / l1 * half,
                    color
                );
            }
            return this;
        }

        private static int segments(float rx, float ry){
            return Math.clamp(Math.round(Math.max(rx, ry) * 2.5f) & ~1, 16, 96);
        }

        /**
         * A diagonal cross.
         */
        public Builder cross(float cx, float cy, float size, float width, int color){
            this.line(cx - size, cy - size, cx + size, cy + size, width, color);
            return this.line(cx - size, cy + size, cx + size, cy - size, width, color);
        }

        /**
         * Adds the shape to the screen.
         * @param pose        the screen's current pose
         * @param scissorArea the area to clip to, in the pose's coordinates, or {@code null} for none
         */
        public void submit(GuiGraphicsHelper graphics, Matrix3x2fc pose, @Nullable ScreenRectangle scissorArea){
            if(this.vertices == 0)
                return;
            Matrix3x2f matrix = new Matrix3x2f(pose);
            ScreenRectangle screenScissor = scissorArea == null ? null : scissorArea.transformMaxBounds(matrix);
            int x = (int)Math.floor(this.minX), y = (int)Math.floor(this.minY);
            ScreenRectangle bounds = new ScreenRectangle(x, y, (int)Math.ceil(this.maxX) - x + 1, (int)Math.ceil(this.maxY) - y + 1).transformMaxBounds(matrix);
            if(screenScissor != null)
                bounds = screenScissor.intersection(bounds);
            if(bounds == null)
                return;
            graphics.submitGuiElement(new NeonShape(matrix, Arrays.copyOf(this.positions, this.vertices * 2), Arrays.copyOf(this.colors, this.vertices), this.vertices, screenScissor, bounds));
        }
    }
}
