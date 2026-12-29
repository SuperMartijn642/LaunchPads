package com.supermartijn642.launchpads.client;

import com.supermartijn642.launchpads.LaunchPads;
import com.supermartijn642.launchpads.LaunchPadsConfig;
import com.supermartijn642.launchpads.LaunchPadsSounds;
import com.supermartijn642.launchpads.pad.NeonColor;
import com.supermartijn642.launchpads.pad.PadType;
import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.*;
import com.supermartijn642.papyrus.api.screen.preview.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * The pictures beside the values in the config screen. They read the edited values, so they show changes before they are saved.
 */
public class ConfigPreviews {

    private static final int HEIGHT = 100;
    private static final ResourceLocation PLAYER_SKIN = ResourceLocation.withDefaultNamespace("textures/entity/player/wide/steve.png");
    private static final NeonColor NEON = NeonColor.of(NeonColor.DEFAULT);

    private static final int LABEL_COLOR = 0xff8f9bb0;
    private static final int LABEL_BACKGROUND_COLOR = 0xc0101420;
    private static final int GROUND_COLOR = 0x608f9bb0;
    private static final int REACH_COLOR = NeonColor.withAlpha(NEON.glow(), 0.15f);
    private static final int REACH_OUTLINE_COLOR = NeonColor.withAlpha(NEON.glow(), 0.5f);
    private static final int ARC_COLOR = NeonColor.withAlpha(NEON.glow(), 1);
    private static final int HIGHLIGHT_COLOR = NeonColor.withAlpha(NEON.core(), 1);

    private static final int ARC_SEGMENTS = 32;
    private static final int RESIZE_DURATION = 300;
    // One launch: the flight and the time until the next one
    private static final int FLIGHT_DURATION = 1800, CYCLE_DURATION = 2700;
    // How far along the arc things are shown when animations are off
    private static final float STILL_PROGRESS = 0.35f;
    // Sizes in pixels
    private static final int PAD_SIZE = 16, HEAD_SIZE = 10;
    // The volume the game plays sounds of screens at
    private static final float SCREEN_SOUND_VOLUME = 0.25f;

    public static Widget ranges(PreviewContext context, PadType type, Dimension highlight){
        return Previews.draw(HEIGHT, new RangePainter(context, type, highlight));
    }

    public static Widget trajectory(PreviewContext context){
        return Previews.draw(HEIGHT, new TrajectoryPainter(context));
    }

    public static Widget effects(PreviewContext context){
        PreviewSound screenSound = PreviewSound.of(
            Message.translatable("config.launchpads.effects.screenBlips.play", "Play screen sound"),
            () -> context.get(LaunchPadsConfig.screenBlips) ? LaunchPadsSounds.SCREEN_ON : SoundEvents.UI_BUTTON_CLICK.value(),
            SoundSource.MASTER
        ).volume(() -> SCREEN_SOUND_VOLUME);
        ContainerWidget preview = new ContainerWidget(new EffectsLayout());
        preview.add(Previews.draw(HEIGHT, new EffectsPainter(context)));
        preview.add(Previews.sound(screenSound));
        return preview;
    }

    public enum Dimension {

        RANGE, VERTICAL_RANGE, ARC_HEIGHT
    }

    private static void drawPad(DrawContext graphics, PadType type, float x, float ground){
        graphics.pushTransform();
        graphics.translate(x - PAD_SIZE / 2f, ground - PAD_SIZE / 2f - 3);
        graphics.item(new ItemStack(LaunchPads.getItem(type)), 0, 0);
        graphics.popTransform();
    }

    private static void drawHead(DrawContext graphics, float x, float y){
        int left = Math.round(x - HEAD_SIZE / 2f), top = Math.round(y - HEAD_SIZE / 2f);
        // Head and hat layer
        graphics.texture(PLAYER_SKIN, left, top, HEAD_SIZE, HEAD_SIZE, 8, 8, 8, 8, 64, 64);
        graphics.texture(PLAYER_SKIN, left, top, HEAD_SIZE, HEAD_SIZE, 40, 8, 8, 8, 64, 64);
    }

    private static void drawLabel(DrawContext graphics, Rect area, String text, float centerX, float centerY, int color){
        int width = graphics.getText().width(text), height = graphics.getText().lineHeight();
        int x = Math.clamp(Math.round(centerX - width / 2f), area.x() + 1, Math.max(area.x() + 1, area.right() - width - 1));
        int y = Math.clamp(Math.round(centerY - height / 2f), area.y() + 1, Math.max(area.y() + 1, area.bottom() - height - 1));
        graphics.fill(x - 1, y - 1, width + 2, height + 1, LABEL_BACKGROUND_COLOR);
        graphics.text(text, x, y, color, false);
    }

    /**
     * An arc between two points at the same height, in pixels.
     */
    private record Arc(float startX, float endX, float ground, float height) {

        float x(float progress){
            return Mth.lerp(progress, this.startX, this.endX);
        }

        float y(float progress){
            return this.ground - this.height * 4 * progress * (1 - progress);
        }

        void draw(DrawContext graphics, float from, float to, float thickness, int color){
            int segments = Math.max(1, Math.round((to - from) * ARC_SEGMENTS));
            for(int i = 0; i < segments; i++){
                float start = Mth.lerp(i / (float)segments, from, to), end = Mth.lerp((i + 1) / (float)segments, from, to);
                graphics.line(this.x(start), this.y(start), this.x(end), this.y(end), thickness, color);
            }
        }
    }

    /**
     * Repeats a launch.
     */
    private static abstract class LaunchPainter implements PreviewPainter {

        protected final PreviewContext context;
        private long startTime = -1;

        protected LaunchPainter(PreviewContext context){
            this.context = context;
        }

        protected long getTime(AnimationClock clock){
            if(this.startTime < 0)
                this.startTime = clock.getMillis();
            return clock.getMillis() - this.startTime;
        }

        protected boolean isAnimated(AnimationClock clock){
            return clock.getMode() == AnimationMode.ON;
        }

        /**
         * How far along the arc the player is, 1 after landing.
         */
        protected float getProgress(AnimationClock clock){
            if(!this.isAnimated(clock))
                return STILL_PROGRESS;
            return Math.min(1, this.getTime(clock) % CYCLE_DURATION / (float)FLIGHT_DURATION);
        }

        @Override
        public void draw(DrawContext graphics, Rect area){
            if(area.width() < PAD_SIZE * 3 || area.height() < PAD_SIZE * 2)
                return;
            graphics.pushClip(area);
            this.drawLaunch(graphics, area, graphics.getClock());
            graphics.popClip();
        }

        protected abstract void drawLaunch(DrawContext graphics, Rect area, AnimationClock clock);
    }

    /**
     * The area a pad can reach seen from the side, with its highest arc to the furthest target.
     */
    private static class RangePainter extends LaunchPainter {

        private static final int MAX_RANGE = 256, MAX_HEIGHT = 128;

        private final PadType type;
        private final Dimension highlight;
        private final AnimatedValue range = new AnimatedValue(0, RESIZE_DURATION, false);
        private final AnimatedValue verticalRange = new AnimatedValue(0, RESIZE_DURATION, false);
        private final AnimatedValue arcHeight = new AnimatedValue(0, RESIZE_DURATION, false);
        private boolean initialized = false;

        RangePainter(PreviewContext context, PadType type, Dimension highlight){
            super(context);
            this.type = type;
            this.highlight = highlight;
        }

        private void update(AnimatedValue value, int size, AnimationClock clock){
            if(!this.initialized)
                value.jump(size);
            else if(value.getTarget() != size)
                value.set(size, clock);
        }

        // Sizes grow with their cube root, so both small and large ones are clear
        private static float scale(float blocks, int maxBlocks, float pixels){
            return (float)Math.cbrt(blocks / maxBlocks) * pixels;
        }

        @Override
        protected void drawLaunch(DrawContext graphics, Rect area, AnimationClock clock){
            boolean advanced = this.type.isAdvanced();
            int range = this.context.get(advanced ? LaunchPadsConfig.advancedLaunchPadRange : LaunchPadsConfig.launchPadRange);
            int verticalRange = this.context.get(advanced ? LaunchPadsConfig.advancedLaunchPadVerticalRange : LaunchPadsConfig.launchPadVerticalRange);
            int arcHeight = this.context.get(advanced ? LaunchPadsConfig.advancedLaunchPadMaxArcHeight : LaunchPadsConfig.launchPadMaxArcHeight);
            this.update(this.range, range, clock);
            this.update(this.verticalRange, verticalRange, clock);
            this.update(this.arcHeight, arcHeight, clock);
            this.initialized = true;

            int labelWidth = graphics.getText().width("+" + MAX_HEIGHT);
            // The range and the arc share one scale, with room for the player at the top of the highest arc
            float ground = area.y() + area.height() / 2f, halfHeight = (area.height() - HEAD_SIZE) / 2f - 2;
            float start = area.x() + PAD_SIZE / 2f + 2;
            float end = start + scale(this.range.get(clock), MAX_RANGE, area.right() - labelWidth - 6 - start);
            float reach = scale(this.verticalRange.get(clock), MAX_HEIGHT, halfHeight);
            Arc arc = new Arc(start, end, ground, scale(this.arcHeight.get(clock), MAX_HEIGHT, halfHeight));

            // The area targets can be in
            int left = Math.round(start), top = Math.round(ground - reach), width = Math.round(end) - left + 1, height = Math.round(ground + reach) - top + 1;
            graphics.fill(left, top, width, height, REACH_COLOR);
            graphics.outline(left, top, width, height, REACH_OUTLINE_COLOR);
            graphics.fill(left, Math.round(ground), width, 1, this.getLineColor(Dimension.RANGE));
            graphics.fill(left + width - 1, top, 1, height, this.getLineColor(Dimension.VERTICAL_RANGE));
            // The highest, level and lowest target
            for(int y : new int[]{top, Math.round(ground), top + height - 1})
                graphics.fill(left + width - 4, y - 1, 7, 2, y == Math.round(ground) ? ARC_COLOR : this.getLineColor(Dimension.VERTICAL_RANGE));

            // The arc and its height
            float middle = arc.x(0.5f), apex = arc.y(0.5f);
            for(int y = Math.round(apex) + 2; y < ground; y += 4)
                graphics.fill(Math.round(middle), y, 1, 2, this.getLineColor(Dimension.ARC_HEIGHT));
            arc.draw(graphics, 0, 1, 1, ARC_COLOR);

            drawPad(graphics, this.type, start, ground);
            float progress = this.getProgress(clock);
            drawHead(graphics, arc.x(progress), arc.y(progress) - HEAD_SIZE / 2f);

            // Labels go on top, the highlighted one last
            for(Dimension dimension : Dimension.values()){
                if(dimension != this.highlight)
                    this.drawLabel(graphics, area, dimension, arc, reach, range, verticalRange, arcHeight);
            }
            if(this.highlight != null)
                this.drawLabel(graphics, area, this.highlight, arc, reach, range, verticalRange, arcHeight);
        }

        private int getLineColor(Dimension dimension){
            return dimension == this.highlight ? HIGHLIGHT_COLOR : GROUND_COLOR;
        }

        private void drawLabel(DrawContext graphics, Rect area, Dimension dimension, Arc arc, float reach, int range, int verticalRange, int arcHeight){
            int color = dimension == this.highlight ? HIGHLIGHT_COLOR : LABEL_COLOR;
            float lineHeight = graphics.getText().lineHeight();
            switch(dimension){
                case RANGE -> ConfigPreviews.drawLabel(graphics, area, String.valueOf(range), arc.x(0.5f), arc.ground() + reach + lineHeight / 2 + 3, color);
                case VERTICAL_RANGE -> {
                    // Targets can be above and below the pad
                    String up = "+" + verticalRange, down = "-" + verticalRange;
                    float offset = Math.max(reach / 2, lineHeight / 2 + 1);
                    ConfigPreviews.drawLabel(graphics, area, up, arc.endX() + graphics.getText().width(up) / 2f + 5, arc.ground() - offset, color);
                    ConfigPreviews.drawLabel(graphics, area, down, arc.endX() + graphics.getText().width(down) / 2f + 5, arc.ground() + offset, color);
                }
                case ARC_HEIGHT -> ConfigPreviews.drawLabel(graphics, area, String.valueOf(arcHeight), arc.x(0.5f), arc.ground() - arc.height() / 2, color);
            }
        }
    }

    /**
     * A player at the furthest distance from which they see an arc, holding a pad now and then if that matters.
     */
    private static class TrajectoryPainter extends LaunchPainter {

        private static final int MAX_DISTANCE = 128, HOLD_DURATION = 1600;

        private final AnimatedValue distance = new AnimatedValue(0, RESIZE_DURATION, false);
        private final AnimatedValue visibility = new AnimatedValue(0, RESIZE_DURATION, true);
        private boolean initialized = false;

        TrajectoryPainter(PreviewContext context){
            super(context);
        }

        @Override
        protected void drawLaunch(DrawContext graphics, Rect area, AnimationClock clock){
            LaunchPadsConfig.TrajectoryDisplay display = this.context.get(LaunchPadsConfig.trajectoryDisplay);
            int distance = this.context.get(LaunchPadsConfig.trajectoryDistance);
            boolean holding = display == LaunchPadsConfig.TrajectoryDisplay.HOLDING_PAD && (!this.isAnimated(clock) || this.getTime(clock) / HOLD_DURATION % 2 == 0);
            boolean visible = holding || display == LaunchPadsConfig.TrajectoryDisplay.ALWAYS;
            if(!this.initialized){
                this.distance.jump(distance);
                this.visibility.jump(visible ? 1 : 0);
                this.initialized = true;
            }
            if(this.distance.getTarget() != distance)
                this.distance.set(distance, clock);
            if(this.visibility.getTarget() != (visible ? 1 : 0))
                this.visibility.set(visible ? 1 : 0, clock);

            float ground = area.bottom() - 16;
            float start = area.x() + PAD_SIZE / 2f + 2, end = area.x() + area.width() * 0.45f;
            float closest = end + PAD_SIZE / 2f + HEAD_SIZE / 2f, furthest = area.right() - PAD_SIZE;
            float player = Mth.lerp(Mth.sqrt(this.distance.get(clock) / MAX_DISTANCE), closest, furthest);

            graphics.fill(area.x(), Math.round(ground), area.width(), 1, GROUND_COLOR);
            float alpha = this.visibility.get(clock);
            if(alpha > 0.01f){
                Arc arc = new Arc(start, end, ground, ground - area.y() - 6);
                arc.draw(graphics, 0, 1, 2, NeonColor.withAlpha(NEON.glow(), alpha));
                graphics.fill(Math.round(end) - 3, Math.round(ground) - 1, 7, 2, NeonColor.withAlpha(NEON.core(), alpha));
            }
            drawPad(graphics, PadType.LAUNCH_PAD, start, ground);

            drawHead(graphics, player, ground - HEAD_SIZE / 2f);
            if(holding){
                graphics.pushTransform();
                graphics.translate(player + 1, ground - 9);
                graphics.scale(0.625f, 0.625f);
                graphics.item(new ItemStack(LaunchPads.launch_pad_item), 0, 0);
                graphics.popTransform();
            }

            if(display != LaunchPadsConfig.TrajectoryDisplay.NEVER){
                int left = Math.round(end), right = Math.round(player), y = Math.round(ground) + 4;
                graphics.fill(left, y, right - left + 1, 1, HIGHLIGHT_COLOR);
                graphics.fill(left, y - 2, 1, 5, HIGHLIGHT_COLOR);
                graphics.fill(right, y - 2, 1, 5, HIGHLIGHT_COLOR);
                drawLabel(graphics, area, String.valueOf(distance), (left + right) / 2f, y + 6, HIGHLIGHT_COLOR);
            }
        }
    }

    /**
     * Places the launch with the sound button below it, or beside it when the preview is a low strip.
     */
    private static class EffectsLayout implements Layout {

        private static final int WIDTH = 150, BUTTON_WIDTH = 140, BUTTON_HEIGHT = 20;
        private static final int LOW_HEIGHT = 70;

        @Override
        public int getPreferredWidth(List<? extends Widget> children){
            return WIDTH;
        }

        @Override
        public int getMinimumWidth(List<? extends Widget> children){
            return 0;
        }

        @Override
        public int getPreferredHeight(List<? extends Widget> children, int width){
            return HEIGHT;
        }

        @Override
        public void arrange(List<? extends Widget> children, Rect area){
            Widget launch = children.get(0), button = children.get(1);
            if(area.height() < LOW_HEIGHT && area.width() >= BUTTON_WIDTH + PAD_SIZE * 3){
                int launchWidth = area.width() - BUTTON_WIDTH;
                launch.setBounds(new Rect(area.x(), area.y(), launchWidth, area.height()));
                button.setBounds(new Rect(area.x() + launchWidth, area.y(), BUTTON_WIDTH, area.height()));
            }else{
                int launchHeight = Math.max(0, area.height() - BUTTON_HEIGHT);
                launch.setBounds(new Rect(area.x(), area.y(), area.width(), launchHeight));
                button.setBounds(new Rect(area.x(), area.y() + launchHeight, area.width(), BUTTON_HEIGHT));
            }
        }
    }

    /**
     * A launch with the effects which are turned on.
     */
    private static class EffectsPainter extends LaunchPainter {

        // Parts of the flight
        private static final float RINGS_DURATION = 0.4f, FLASH_DURATION = 0.15f, TRAIL_LENGTH = 0.3f;
        private static final int RINGS = 2, TRAIL_PARTS = 10;

        EffectsPainter(PreviewContext context){
            super(context);
        }

        @Override
        protected void drawLaunch(DrawContext graphics, Rect area, AnimationClock clock){
            float progress = this.getProgress(clock);
            float ground = area.bottom() - 10;
            float start = area.x() + area.width() * 0.2f, end = area.x() + area.width() * 0.8f;
            Arc arc = new Arc(start, end, ground, ground - area.y() - HEAD_SIZE - 4);

            graphics.fill(area.x(), Math.round(ground), area.width(), 1, GROUND_COLOR);
            boolean animations = this.context.get(LaunchPadsConfig.launchAnimations);
            if(animations)
                this.drawRings(graphics, start, ground - 6, this.isAnimated(clock) ? progress : RINGS_DURATION / 2);
            drawPad(graphics, PadType.LAUNCH_PAD, start, ground);
            if(animations && progress < FLASH_DURATION){
                float strength = 1 - progress / FLASH_DURATION;
                int size = Math.round(6 + 6 * strength);
                graphics.fill(Math.round(start) - size / 2, Math.round(ground) - 7 - size / 4, size, Math.max(1, size / 2), NeonColor.withAlpha(NEON.hot(), strength * 0.8f));
            }

            if(this.context.get(LaunchPadsConfig.flightTrails) && progress < 1){
                float length = Math.min(progress, TRAIL_LENGTH);
                for(int i = 0; i < TRAIL_PARTS; i++){
                    float strength = (i + 1f) / TRAIL_PARTS;
                    float at = progress - length * (1 - strength);
                    int size = strength > 0.5f ? 3 : 2;
                    graphics.fill(Math.round(arc.x(at) - size / 2f), Math.round(arc.y(at) - HEAD_SIZE / 2f - size / 2f), size, size, NeonColor.withAlpha(NEON.core(), strength * 0.9f));
                }
            }
            drawHead(graphics, arc.x(progress), arc.y(progress) - HEAD_SIZE / 2f);
        }

        private void drawRings(DrawContext graphics, float x, float y, float progress){
            for(int i = 0; i < RINGS; i++){
                float ring = progress / RINGS_DURATION - i * 0.3f;
                if(ring <= 0 || ring >= 1)
                    continue;
                float radius = 6 + 14 * ring;
                int color = NeonColor.withAlpha(NEON.core(), 1 - ring);
                int parts = 20;
                for(int j = 0; j < parts; j++){
                    float from = j * Mth.TWO_PI / parts, to = (j + 1) * Mth.TWO_PI / parts;
                    // Seen from the side, so the rings are flat
                    graphics.line(x + Mth.cos(from) * radius, y + Mth.sin(from) * radius / 3, x + Mth.cos(to) * radius, y + Mth.sin(to) * radius / 3, 1, color);
                }
            }
        }
    }
}
