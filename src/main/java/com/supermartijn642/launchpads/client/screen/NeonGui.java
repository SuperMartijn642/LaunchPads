package com.supermartijn642.launchpads.client.screen;

import com.supermartijn642.core.gui.GuiGraphicsHelper;
import com.supermartijn642.launchpads.pad.NeonColor;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Drawing helpers for the neon screens. Text is always drawn at the font's own size on whole pixels, so it stays sharp.
 */
public final class NeonGui {

    public static final int INK = 0xFFD9FBFF, MUTED = 0xFF86A5AE, WARNING = 0xFFFFD0D0;
    public static final int BAD = 0xFFFF5D5D, OK = 0xFF6DFF9C;
    public static final int LINE = 0xFF27505B, BACKGROUND = 0xF20B1014, BUTTON = 0xFF0F1A1F, DARK = 0xFF070A0D;
    public static final int ADVANCED_TRIM = 0xFF6F8692, PRIMARY_TEXT = 0xFF031014;
    public static final int VIEW_INNER = 0xFF2A4250, VIEW_OUTER = 0xFF101A20;
    public static final int MESSAGE_BACKGROUND = 0xF02D0E12;
    /**
     * Opacity of greyed out controls and of icons that are off.
     */
    public static final float GREY_ALPHA = 0.45f;
    /**
     * Height of the font's capitals and digits.
     */
    public static final int TEXT_HEIGHT = 7;
    /**
     * Distance between two lines of text.
     */
    public static final int LINE_HEIGHT = 10;

    private NeonGui(){
    }

    /**
     * A small one colour picture, drawn pixel by pixel.
     */
    public enum Icon {
        CROSS(
            "#...#",
            ".#.#.",
            "..#..",
            ".#.#.",
            "#...#"
        ),
        BAD(
            "##...##",
            ".##.##.",
            "..###..",
            "..###..",
            ".##.##.",
            "##...##"
        ),
        BACK(
            "..#....",
            ".##....",
            "#######",
            ".##....",
            "..#...."
        ),
        PENCIL(
            "......##.",
            ".....#.##",
            "....#.#.#",
            "...#...#.",
            "..#...#..",
            ".#...#...",
            "##..#....",
            "####.....",
            "###......"
        ),
        TRASH(
            "..###..",
            "#######",
            ".......",
            "#######",
            "#.#.#.#",
            "#.#.#.#",
            "#.#.#.#",
            "#######"
        ),
        FUNNEL(
            "#########",
            "#.......#",
            ".#.....#.",
            "..#...#..",
            "...#.#...",
            "...#.#...",
            "...#.#...",
            "...##...."
        ),
        CHECK(
            "......##",
            ".....##.",
            "##..##..",
            ".####...",
            "..##...."
        ),
        WARNING(
            "....#....",
            "...###...",
            "...#.#...",
            "..##.##..",
            "..##.##..",
            ".#######.",
            ".###.###.",
            "#########"
        ),
        LEFT(
            "...#",
            "..##",
            ".###",
            "####",
            ".###",
            "..##",
            "...#"
        ),
        RIGHT(
            "#...",
            "##..",
            "###.",
            "####",
            "###.",
            "##..",
            "#..."
        ),
        ACTIVE(
            ".###.",
            "#####",
            "#####",
            "#####",
            ".###."
        );

        private final String[] rows;

        Icon(String... rows){
            this.rows = rows;
        }

        public int width(){
            return this.rows[0].length();
        }

        public int height(){
            return this.rows.length;
        }

        public void draw(GuiGraphics graphics, int x, int y, int color){
            for(int row = 0; row < this.rows.length; row++){
                String pixels = this.rows[row];
                int start = -1;
                for(int column = 0; column <= pixels.length(); column++){
                    boolean set = column < pixels.length() && pixels.charAt(column) == '#';
                    if(set && start < 0)
                        start = column;
                    else if(!set && start >= 0){
                        graphics.fill(x + start, y + row, x + column, y + row + 1, color);
                        start = -1;
                    }
                }
            }
        }

        /**
         * Draws the icon in the middle of a box.
         */
        public void drawCentered(GuiGraphics graphics, int x, int y, int width, int height, int color){
            this.draw(graphics, x + (width - this.width()) / 2, y + (height - this.height()) / 2, color);
        }
    }

    // Colours

    public static int opaque(int rgb){
        return 0xFF000000 | rgb;
    }

    public static int core(NeonColor color){
        return opaque(color.core());
    }

    public static int glow(NeonColor color){
        return opaque(color.glow());
    }

    public static int dim(NeonColor color){
        return opaque(color.dim());
    }

    public static int hot(NeonColor color){
        return opaque(color.hot());
    }

    /**
     * Multiplies the alpha of an ARGB colour.
     */
    public static int fade(int argb, float alpha){
        int a = Math.round(((argb >>> 24) & 0xFF) * Math.clamp(alpha, 0, 1));
        return (a << 24) | (argb & 0xFFFFFF);
    }

    /**
     * Blends two ARGB colours.
     */
    public static int lerp(int from, int to, float t){
        t = Math.clamp(t, 0, 1);
        int a = Math.round(((from >>> 24) & 0xFF) + (((to >>> 24) & 0xFF) - ((from >>> 24) & 0xFF)) * t);
        int r = Math.round(((from >> 16) & 0xFF) + (((to >> 16) & 0xFF) - ((from >> 16) & 0xFF)) * t);
        int g = Math.round(((from >> 8) & 0xFF) + (((to >> 8) & 0xFF) - ((from >> 8) & 0xFF)) * t);
        int b = Math.round((from & 0xFF) + ((to & 0xFF) - (from & 0xFF)) * t);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    // Text

    public static void text(GuiGraphics graphics, Font font, Component text, int x, int y, int color){
        graphics.drawString(font, text.getVisualOrderText(), x, y, color, false);
    }

    public static void text(GuiGraphics graphics, Font font, FormattedCharSequence text, int x, int y, int color){
        graphics.drawString(font, text, x, y, color, false);
    }

    /**
     * Draws text in the middle of the given width.
     */
    public static void centered(GuiGraphics graphics, Font font, Component text, int x, int width, int y, int color){
        text(graphics, font, text, x + (width - font.width(text) + 1) / 2, y, color);
    }

    public static void centered(GuiGraphics graphics, Font font, FormattedCharSequence text, int x, int width, int y, int color){
        text(graphics, font, text, x + (width - font.width(text) + 1) / 2, y, color);
    }

    /**
     * Draws text that ends at {@code right}.
     */
    public static void rightAligned(GuiGraphics graphics, Font font, Component text, int right, int y, int color){
        text(graphics, font, text, right - font.width(text) + 1, y, color);
    }

    /**
     * The top of a line of text in the middle of a box.
     */
    public static int middle(int y, int height){
        return y + (height - TEXT_HEIGHT) / 2;
    }

    /**
     * Cuts text with an ellipsis so it fits in the given width.
     */
    public static Component ellipsize(Font font, Component text, int maxWidth){
        if(font.width(text) <= maxWidth)
            return text;
        int available = maxWidth - font.width("…");
        if(available <= 0)
            return Component.literal("…");
        FormattedText cut = font.substrByWidth(text, available);
        return Component.literal(cut.getString().stripTrailing() + "…").withStyle(text.getStyle());
    }

    // Panels

    /**
     * A one pixel line around the area, drawn right away. The game's own {@code submitOutline} draws on top of everything.
     */
    public static void outline(GuiGraphics graphics, int x, int y, int width, int height, int color){
        graphics.fill(x, y, x + width, y + 1, color);
        graphics.fill(x, y + height - 1, x + width, y + height, color);
        graphics.fill(x, y + 1, x + 1, y + height - 1, color);
        graphics.fill(x + width - 1, y + 1, x + width, y + height - 1, color);
    }

    /**
     * The screen's frame: two coloured rings and a black one inside the given size, filled with the background.
     */
    public static void frame(GuiGraphics graphics, int x, int y, int width, int height, NeonColor color, boolean advanced){
        outline(graphics, x, y, width, height, advanced ? core(color) : dim(color));
        outline(graphics, x + 1, y + 1, width - 2, height - 2, advanced ? ADVANCED_TRIM : core(color));
        outline(graphics, x + 2, y + 2, width - 4, height - 4, 0xFF000000);
        graphics.fill(x + 3, y + 3, x + width - 3, y + height - 3, BACKGROUND);
    }

    /**
     * The dot in front of a screen's title.
     */
    public static void dot(GuiGraphics graphics, int x, int y, NeonColor color){
        graphics.fill(x, y, x + 7, y + 7, dim(color));
        graphics.fill(x + 1, y + 1, x + 6, y + 6, core(color));
    }

    /**
     * The background of a 3D view: a soft light from a point above the middle.
     */
    public static void view(GuiGraphicsHelper helper, GuiGraphics graphics, int x, int y, int width, int height){
        NeonShape.Builder shape = NeonShape.builder();
        int columns = 16, rows = 10;
        for(int column = 0; column < columns; column++){
            float x0 = x + width * column / (float)columns, x1 = x + width * (column + 1) / (float)columns;
            for(int row = 0; row < rows; row++){
                float y0 = y + height * row / (float)rows, y1 = y + height * (row + 1) / (float)rows;
                shape.gradientQuad(
                    x0, y0, viewColor(x, y, width, height, x0, y0),
                    x0, y1, viewColor(x, y, width, height, x0, y1),
                    x1, y1, viewColor(x, y, width, height, x1, y1),
                    x1, y0, viewColor(x, y, width, height, x1, y0)
                );
            }
        }
        shape.submit(helper, graphics.pose(), null);
    }

    private static int viewColor(int x, int y, int width, int height, float px, float py){
        float dx = px - (x + width * 0.5f), dy = py - (y + height * 0.35f);
        float radius = (float)Math.sqrt(width * width * 0.25f + height * height * 0.65f * 0.65f);
        float distance = (float)Math.sqrt(dx * dx + dy * dy) / radius;
        return lerp(VIEW_INNER, VIEW_OUTER, distance / 0.85f);
    }

    // Controls

    /**
     * A button's background: plain with a line around it, or lit when it is on.
     */
    public static void button(GuiGraphics graphics, int x, int y, int width, int height, NeonColor color, boolean on, boolean hovered){
        graphics.fill(x, y, x + width, y + height, BUTTON);
        if(on)
            graphics.fill(x, y, x + width, y + height, fade(core(color), hovered ? 0.22f : 0.13f));
        else if(hovered)
            graphics.fill(x, y, x + width, y + height, fade(core(color), 0.06f));
        outline(graphics, x, y, width, height, on ? hovered ? hot(color) : core(color) : hovered ? glow(color) : LINE);
    }

    /**
     * The filled button for the main action.
     */
    public static void primaryButton(GuiGraphics graphics, int x, int y, int width, int height, NeonColor color, boolean hovered){
        graphics.fill(x, y, x + width, y + height, hovered ? lerp(core(color), hot(color), 0.5f) : core(color));
        outline(graphics, x, y, width, height, hot(color));
    }

    /**
     * Darkens a control that can't be used right now.
     */
    public static void greyOut(GuiGraphics graphics, int x, int y, int width, int height){
        graphics.fill(x, y, x + width, y + height, fade(DARK, 1 - GREY_ALPHA));
    }

    /**
     * A setting with a few options: its name, the current option between two arrows, and a bar with one part per option, of
     * which the current one is lit.
     * @param side -1 when the mouse is on the left arrow, 1 when it's on the rest and 0 when it's somewhere else
     */
    public static void selector(GuiGraphics graphics, Font font, int x, int y, int width, int height, Component label, Component value, int index, int count, NeonColor color, int side){
        int extra = (height - 28) / 2;
        button(graphics, x, y, width, height, color, false, side != 0);
        centered(graphics, font, ellipsize(font, label, width - 6), x, width, y + 3 + extra, MUTED);
        int valueY = y + 14 + extra;
        centered(graphics, font, ellipsize(font, value, width - 20), x, width, valueY, core(color));
        Icon.LEFT.draw(graphics, x + 3, valueY, side < 0 ? INK : glow(color));
        Icon.RIGHT.draw(graphics, x + width - 7, valueY, side > 0 ? INK : glow(color));

        // One part per option
        int barX = x + 4, barWidth = width - 8, barY = y + height - 4;
        for(int i = 0; i < count; i++){
            int from = barX + Math.round(i * (barWidth + 1) / (float)count);
            int to = barX + Math.round((i + 1) * (barWidth + 1) / (float)count) - 1;
            graphics.fill(from, barY, to, barY + 2, i == index ? core(color) : LINE);
        }
    }

    /**
     * A slider with its name and value above the track, 18 high.
     * @param value from 0 to 1
     */
    public static void slider(GuiGraphics graphics, Font font, int x, int y, int width, float value, Component label, Component valueText, NeonColor color, boolean hovered){
        button(graphics, x, y, width, 18, color, false, hovered);
        int valueWidth = font.width(valueText);
        text(graphics, font, ellipsize(font, label, width - 12 - valueWidth), x + 4, y + 3, INK);
        rightAligned(graphics, font, valueText, x + width - 4, y + 3, core(color));
        int knob = x + 4 + Math.round(Math.clamp(value, 0, 1) * (width - 11));
        graphics.fill(x + 4, y + 13, x + width - 4, y + 15, LINE);
        graphics.fill(x + 4, y + 13, knob, y + 15, glow(color));
        graphics.fill(knob, y + 12, knob + 3, y + 16, hovered ? INK : hot(color));
    }

    /**
     * A box to tick with its name behind it, 9 high.
     */
    public static void checkbox(GuiGraphics graphics, Font font, int x, int y, Component label, NeonColor color, boolean on, boolean hovered){
        button(graphics, x, y, 9, 9, color, on, hovered);
        if(on)
            Icon.CHECK.drawCentered(graphics, x, y, 9, 9, core(color));
        text(graphics, font, label, x + 13, y + 1, on || hovered ? INK : MUTED);
    }

    /**
     * An item slot, 18 by 18.
     */
    public static void slot(GuiGraphics graphics, int x, int y, NeonColor color, boolean on, boolean hovered){
        button(graphics, x, y, 18, 18, color, on, hovered);
    }

    /**
     * The icon of a block: its item, or its bucket for fluids. Empty when it has neither.
     */
    public static ItemStack blockIcon(Block block){
        ItemStack stack = new ItemStack(block);
        if(!stack.isEmpty())
            return stack;
        BlockState state = block.defaultBlockState();
        return state.getFluidState().isEmpty() ? ItemStack.EMPTY : new ItemStack(state.getFluidState().getType().getBucket());
    }

    /**
     * Whether a point lies in a rectangle.
     */
    public static boolean inside(double mouseX, double mouseY, int x, int y, int width, int height){
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }
}
