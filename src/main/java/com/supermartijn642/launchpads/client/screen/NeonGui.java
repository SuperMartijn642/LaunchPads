package com.supermartijn642.launchpads.client.screen;

import com.mojang.blaze3d.systems.RenderSystem;
import com.supermartijn642.core.TextComponents;
import com.supermartijn642.launchpads.LaunchPads;
import com.supermartijn642.launchpads.pad.NeonColor;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

public final class NeonGui {

    public static final int INK = 0xFFD9FBFF, MUTED = 0xFF86A5AE, WARNING = 0xFFFFD0D0;
    public static final int BAD = 0xFFFF5D5D, OK = 0xFF6DFF9C;
    public static final int LINE = 0xFF27505B, BACKGROUND = 0xF20B1014, BUTTON = 0xFF0F1A1F, DARK = 0xFF070A0D;
    public static final int MESSAGE_BACKGROUND = 0xF02D0E12;
    private static final int ADVANCED_TRIM = 0xFF6F8692;
    private static final int VIEW_INNER = 0xFF2A4250, VIEW_OUTER = 0xFF101A20;
    private static final float GREY_ALPHA = 0.45f;
    private static final int TEXT_HEIGHT = 7;
    private static final String ELLIPSIS = "\u2026";

    private NeonGui(){
    }

    public enum Icon {
        CROSS(0, 0, 5, 5),
        BAD(6, 0, 7, 6),
        BACK(14, 0, 7, 5),
        PENCIL(22, 0, 9, 9),
        TRASH(32, 0, 7, 8),
        FUNNEL(40, 0, 9, 8),
        CHECK(50, 0, 8, 5),
        WARNING(0, 10, 9, 8),
        LEFT(10, 10, 4, 7),
        RIGHT(15, 10, 4, 7),
        ACTIVE(20, 10, 5, 5);

        private static final ResourceLocation TEXTURE = LaunchPads.identifier("textures/gui/icons.png");
        private static final int TEXTURE_WIDTH = 64, TEXTURE_HEIGHT = 32;

        private final int u, v, width, height;

        Icon(int u, int v, int width, int height){
            this.u = u;
            this.v = v;
            this.width = width;
            this.height = height;
        }

        public int width(){
            return this.width;
        }

        public void draw(GuiGraphics graphics, int x, int y, int color){
            RenderSystem.enableBlend();
            graphics.setColor((color >> 16 & 0xFF) / 255f, (color >> 8 & 0xFF) / 255f, (color & 0xFF) / 255f, (color >>> 24) / 255f);
            graphics.blit(TEXTURE, x, y, this.u, this.v, this.width, this.height, TEXTURE_WIDTH, TEXTURE_HEIGHT);
            graphics.setColor(1, 1, 1, 1);
            RenderSystem.disableBlend();
        }

        public void drawCentered(GuiGraphics graphics, int x, int y, int width, int height, int color){
            this.draw(graphics, x + (width - this.width) / 2, y + (height - this.height) / 2, color);
        }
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

    public static int fade(int argb, float alpha){
        int a = Math.round(((argb >>> 24) & 0xFF) * Math.clamp(alpha, 0, 1));
        return (a << 24) | (argb & 0xFFFFFF);
    }

    public static int lerp(int from, int to, float t){
        t = Math.clamp(t, 0, 1);
        int a = Math.round(((from >>> 24) & 0xFF) + (((to >>> 24) & 0xFF) - ((from >>> 24) & 0xFF)) * t);
        int r = Math.round(((from >> 16) & 0xFF) + (((to >> 16) & 0xFF) - ((from >> 16) & 0xFF)) * t);
        int g = Math.round(((from >> 8) & 0xFF) + (((to >> 8) & 0xFF) - ((from >> 8) & 0xFF)) * t);
        int b = Math.round((from & 0xFF) + ((to & 0xFF) - (from & 0xFF)) * t);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    public static void text(GuiGraphics graphics, Font font, Component text, int x, int y, int color){
        graphics.drawString(font, text.getVisualOrderText(), x, y, color, false);
    }

    public static void text(GuiGraphics graphics, Font font, FormattedCharSequence text, int x, int y, int color){
        graphics.drawString(font, text, x, y, color, false);
    }

    public static void centered(GuiGraphics graphics, Font font, Component text, int x, int width, int y, int color){
        text(graphics, font, text, x + (width - font.width(text) + 1) / 2, y, color);
    }

    public static void centered(GuiGraphics graphics, Font font, FormattedCharSequence text, int x, int width, int y, int color){
        text(graphics, font, text, x + (width - font.width(text) + 1) / 2, y, color);
    }

    public static void rightAligned(GuiGraphics graphics, Font font, Component text, int right, int y, int color){
        text(graphics, font, text, right - font.width(text) + 1, y, color);
    }

    public static int middle(int y, int height){
        return y + (height - TEXT_HEIGHT) / 2;
    }

    public static Component ellipsize(Font font, Component text, int maxWidth){
        if(font.width(text) <= maxWidth)
            return text;
        int available = maxWidth - font.width(ELLIPSIS);
        if(available <= 0)
            return TextComponents.string(ELLIPSIS).get();
        FormattedText cut = font.substrByWidth(text, available);
        return TextComponents.string(cut.getString().stripTrailing() + ELLIPSIS).get().withStyle(text.getStyle());
    }

    /**
     * A one pixel line around the area, drawn right away. The game's own {@code submitOutline} draws on top of everything.
     */
    public static void outline(GuiGraphics graphics, int x, int y, int width, int height, int color){
        graphics.fill(x, y, x + width, y + 1, color);
        graphics.fill(x, y + height - 1, x + width, y + height, color);
        graphics.fill(x, y + 1, x + 1, y + height - 1, color);
        graphics.fill(x + width - 1, y + 1, x + width, y + height - 1, color);
    }

    public static void frame(GuiGraphics graphics, int x, int y, int width, int height, NeonColor color, boolean advanced){
        outline(graphics, x, y, width, height, advanced ? core(color) : dim(color));
        outline(graphics, x + 1, y + 1, width - 2, height - 2, advanced ? ADVANCED_TRIM : core(color));
        outline(graphics, x + 2, y + 2, width - 4, height - 4, 0xFF000000);
        graphics.fill(x + 3, y + 3, x + width - 3, y + height - 3, BACKGROUND);
    }

    public static void dot(GuiGraphics graphics, int x, int y, NeonColor color){
        graphics.fill(x, y, x + 7, y + 7, dim(color));
        graphics.fill(x + 1, y + 1, x + 6, y + 6, core(color));
    }

    public static void view(GuiGraphics graphics, int x, int y, int width, int height){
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
        shape.submit(graphics, null);
    }

    private static int viewColor(int x, int y, int width, int height, float px, float py){
        float dx = px - (x + width * 0.5f), dy = py - (y + height * 0.35f);
        float radius = (float)Math.sqrt(width * width * 0.25f + height * height * 0.65f * 0.65f);
        float distance = (float)Math.sqrt(dx * dx + dy * dy) / radius;
        return lerp(VIEW_INNER, VIEW_OUTER, distance / 0.85f);
    }

    public static void button(GuiGraphics graphics, int x, int y, int width, int height, NeonColor color, boolean on, boolean hovered){
        graphics.fill(x, y, x + width, y + height, BUTTON);
        if(on)
            graphics.fill(x, y, x + width, y + height, fade(core(color), hovered ? 0.22f : 0.13f));
        else if(hovered)
            graphics.fill(x, y, x + width, y + height, fade(core(color), 0.06f));
        outline(graphics, x, y, width, height, on ? hovered ? hot(color) : core(color) : hovered ? glow(color) : LINE);
    }

    public static void greyOut(GuiGraphics graphics, int x, int y, int width, int height){
        graphics.fill(x, y, x + width, y + height, fade(DARK, 1 - GREY_ALPHA));
    }

    public static ItemStack blockIcon(Block block){
        ItemStack stack = new ItemStack(block);
        if(!stack.isEmpty())
            return stack;
        // Fluids have no item, so they're shown as their bucket
        BlockState state = block.defaultBlockState();
        return state.getFluidState().isEmpty() ? ItemStack.EMPTY : new ItemStack(state.getFluidState().getType().getBucket());
    }

    public static boolean inside(double mouseX, double mouseY, int x, int y, int width, int height){
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }
}
