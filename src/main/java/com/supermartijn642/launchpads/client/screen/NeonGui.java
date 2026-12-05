package com.supermartijn642.launchpads.client.screen;

import com.supermartijn642.core.gui.GuiGraphicsHelper;
import com.supermartijn642.launchpads.pad.NeonColor;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;
import java.util.Locale;

/**
 * Drawing helpers for the neon screens. Sizes follow the mockup kit, where text size 7 is the font's normal size.
 */
public final class NeonGui {

    public static final int INK = 0xFFD9FBFF, MUTED = 0xFF6F8F99, FOOT = 0xFF3F5D66, RANGE = 0xFF56757F, WARNING = 0xFFFFD0D0;
    public static final int BAD = 0xFFFF5D5D, OK = 0xFF6DFF9C;
    public static final int LINE = 0xFF1D3A42, BACKGROUND = 0xF20B1014, BUTTON = 0xFF0F1A1F, DARK = 0xFF070A0D;
    public static final int ADVANCED_TRIM = 0xFF6F8692, PRIMARY_TEXT = 0xFF031014;
    public static final int VIEW_INNER = 0xFF15222B, VIEW_OUTER = 0xFF070A0D;
    public static final int TAG_BACKGROUND = 0xD9070A0D, MESSAGE_BACKGROUND = 0xEB2D0E12;
    /**
     * Opacity of greyed out controls and icons of toggles that are off.
     */
    public static final float GREY_ALPHA = 0.45f;

    private NeonGui(){
    }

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

    /**
     * The screen's frame: two coloured rings and a black one inside the given size, filled with the background.
     */
    public static void frame(GuiGraphicsExtractor graphics, int x, int y, int width, int height, NeonColor color, boolean advanced){
        graphics.outline(x, y, width, height, advanced ? core(color) : dim(color));
        graphics.outline(x + 1, y + 1, width - 2, height - 2, advanced ? ADVANCED_TRIM : core(color));
        graphics.outline(x + 2, y + 2, width - 4, height - 4, 0xFF000000);
        graphics.fill(x + 3, y + 3, x + width - 3, y + height - 3, BACKGROUND);
    }

    /**
     * The dot in front of a screen's title.
     */
    public static void dot(GuiGraphicsExtractor graphics, int x, int y, NeonColor color){
        graphics.fill(x, y, x + 7, y + 7, dim(color));
        graphics.fill(x + 1, y + 1, x + 6, y + 6, core(color));
    }

    // Text

    public static String upper(Component text){
        return text.getString().toUpperCase(Locale.ROOT);
    }

    public static float width(Font font, Component text, float size){
        return font.width(text) * size / 7;
    }

    public static float width(Font font, String text, float size){
        return font.width(text) * size / 7;
    }

    public static float width(Font font, FormattedCharSequence text, float size){
        return font.width(text) * size / 7;
    }

    /**
     * Draws text whose capitals are {@code size} pixels high, with its top left at the given position.
     */
    public static void text(GuiGraphicsExtractor graphics, Font font, Component text, float x, float y, float size, int color){
        text(graphics, font, text.getVisualOrderText(), x, y, size, color);
    }

    public static void text(GuiGraphicsExtractor graphics, Font font, String text, float x, float y, float size, int color){
        text(graphics, font, Component.literal(text).getVisualOrderText(), x, y, size, color);
    }

    public static void text(GuiGraphicsExtractor graphics, Font font, FormattedCharSequence text, float x, float y, float size, int color){
        if(size == 7 && x == (int)x && y == (int)y){
            graphics.text(font, text, (int)x, (int)y, color, false);
            return;
        }
        float scale = size / 7;
        graphics.pose().pushMatrix();
        graphics.pose().translate(x, y);
        graphics.pose().scale(scale, scale);
        graphics.text(font, text, 0, 0, color, false);
        graphics.pose().popMatrix();
    }

    /**
     * Draws text centred on {@code centerX}.
     */
    public static void centered(GuiGraphicsExtractor graphics, Font font, Component text, float centerX, float y, float size, int color){
        text(graphics, font, text, centerX - width(font, text, size) / 2, y, size, color);
    }

    /**
     * The top of text of the given size centred in a box.
     */
    public static float middle(float y, float height, float size){
        return y + (height - size) / 2;
    }

    /**
     * The size at which text fits in the given width, at most {@code size}.
     */
    public static float fitSize(Font font, Component text, float maxWidth, float size){
        float width = width(font, text, size);
        return width <= maxWidth ? size : Math.max(size * maxWidth / width, 1);
    }

    /**
     * Splits text into lines when shrinking it to one line would make it smaller than 80% of its size.
     * @return the lines, and the size to draw them at in {@code sizeOut[0]}
     */
    public static List<FormattedCharSequence> fitLines(Font font, Component text, float maxWidth, float size, float[] sizeOut){
        float fit = fitSize(font, text, maxWidth, size);
        if(fit >= size * 0.8f){
            sizeOut[0] = fit;
            return List.of(text.getVisualOrderText());
        }
        List<FormattedCharSequence> lines = font.split(text, (int)Math.floor(maxWidth * 7 / size));
        float widest = 0;
        for(FormattedCharSequence line : lines)
            widest = Math.max(widest, width(font, line, size));
        sizeOut[0] = widest <= maxWidth ? size : size * maxWidth / widest;
        return lines;
    }

    /**
     * Cuts text with an ellipsis so it fits in the given width.
     */
    public static Component ellipsize(Font font, Component text, float maxWidth, float size){
        if(width(font, text, size) <= maxWidth)
            return text;
        int available = (int)Math.floor(maxWidth * 7 / size) - font.width("…");
        if(available <= 0)
            return Component.literal("…");
        FormattedText cut = font.substrByWidth(text, available);
        return Component.literal(cut.getString() + "…").withStyle(text.getStyle());
    }

    // Controls

    /**
     * A button's background: plain with a line around it, or lit when it is on.
     */
    public static void button(GuiGraphicsExtractor graphics, int x, int y, int width, int height, NeonColor color, boolean on, boolean hovered){
        if(on){
            graphics.fill(x, y, x + width, y + height, fade(core(color), 0.08f));
            graphics.outline(x, y, width, height, core(color));
        }else{
            graphics.fill(x, y, x + width, y + height, BUTTON);
            graphics.outline(x, y, width, height, hovered ? glow(color) : LINE);
        }
    }

    public static int buttonText(NeonColor color, boolean on){
        return on ? core(color) : INK;
    }

    /**
     * The filled button for the main action.
     */
    public static void primaryButton(GuiGraphicsExtractor graphics, int x, int y, int width, int height, NeonColor color, boolean hovered){
        graphics.outline(x - 1, y - 1, width + 2, height + 2, dim(color));
        graphics.fill(x, y, x + width, y + height, hovered ? lerp(core(color), hot(color), 0.5f) : core(color));
        graphics.outline(x, y, width, height, hot(color));
    }

    /**
     * The width of a small button with the given label.
     */
    public static int smallButtonWidth(Font font, Component label){
        return (int)Math.ceil(width(font, label, 6)) + 6;
    }

    /**
     * A small button with a centred upper case label.
     */
    public static void smallButton(GuiGraphicsExtractor graphics, Font font, int x, int y, int width, int height, Component label, NeonColor color, boolean primary, boolean on, boolean hovered){
        if(primary)
            primaryButton(graphics, x, y, width, height, color, hovered);
        else
            button(graphics, x, y, width, height, color, on, hovered);
        int textColor = primary ? PRIMARY_TEXT : buttonText(color, on);
        centered(graphics, font, label, x + width / 2f, middle(y, height, 6), 6, textColor);
    }

    /**
     * A slider with a fill up to the value, a knob and a centred label.
     * @param value from 0 to 1
     */
    public static void slider(GuiGraphicsExtractor graphics, Font font, int x, int y, int width, int height, float value, Component label, NeonColor color, boolean hovered){
        value = Math.clamp(value, 0, 1);
        graphics.fill(x, y, x + width, y + height, BUTTON);
        graphics.outline(x, y, width, height, hovered ? glow(color) : LINE);
        int fill = Math.round(value * (width - 2));
        if(fill > 0)
            graphics.fill(x + 1, y + 1, x + 1 + fill, y + height - 1, dim(color));
        int knob = x + Math.round(value * (width - 5));
        graphics.fill(knob, y, knob + 5, y + height, core(color));
        centered(graphics, font, label, x + width / 2f, middle(y, height, 6), 6, INK);
    }

    /**
     * The small triangle pointing right on the buttons that open a filter page, 3 wide and 5 high.
     */
    public static void arrow(GuiGraphicsExtractor graphics, int x, int y, int color){
        graphics.fill(x, y, x + 1, y + 5, color);
        graphics.fill(x + 1, y + 1, x + 2, y + 4, color);
        graphics.fill(x + 2, y + 2, x + 3, y + 3, color);
    }

    /**
     * An item slot, 18 by 18.
     */
    public static void slot(GuiGraphicsExtractor graphics, int x, int y, NeonColor color, boolean on, boolean hovered){
        graphics.fill(x, y, x + 18, y + 18, BUTTON);
        graphics.outline(x, y, 18, 18, on ? core(color) : hovered ? glow(color) : LINE);
    }

    /**
     * An upper case section label.
     */
    public static void label(GuiGraphicsExtractor graphics, Font font, Component text, float x, float y){
        text(graphics, font, upper(text), x, y, 5.5f, MUTED);
    }

    /**
     * The background of the 3D view: a radial gradient from a point above the middle, like the mockups.
     */
    public static void view(GuiGraphicsHelper helper, GuiGraphicsExtractor graphics, int x, int y, int width, int height){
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
        return lerp(VIEW_INNER, VIEW_OUTER, distance / 0.75f);
    }

    /**
     * Whether a point lies in a rectangle.
     */
    public static boolean inside(double mouseX, double mouseY, int x, int y, int width, int height){
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }
}
