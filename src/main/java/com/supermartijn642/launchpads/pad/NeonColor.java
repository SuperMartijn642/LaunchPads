package com.supermartijn642.launchpads.pad;

import net.minecraft.world.item.DyeColor;

import java.util.EnumMap;
import java.util.Map;

/**
 * The four neon colours of each dye: core, glow, dim glow and hot white.
 */
public record NeonColor(int core, int glow, int dim, int hot) {

    public static final DyeColor DEFAULT = DyeColor.CYAN;
    private static final Map<DyeColor,NeonColor> COLORS = new EnumMap<>(DyeColor.class);

    static{
        COLORS.put(DyeColor.WHITE, new NeonColor(0xffffff, 0xd3e2ea, 0x5d6b74, 0xffffff));
        COLORS.put(DyeColor.LIGHT_GRAY, new NeonColor(0xa9b6bc, 0x6f7e86, 0x39444a, 0xe3ebef));
        COLORS.put(DyeColor.GRAY, new NeonColor(0x61737d, 0x41505a, 0x11181c, 0xb4c3cb));
        COLORS.put(DyeColor.BLACK, new NeonColor(0x6b4dff, 0x3d2a99, 0x1c1447, 0xd8ccff));
        COLORS.put(DyeColor.BROWN, new NeonColor(0xa5602f, 0x6e3b18, 0x3a1e0b, 0xf0c8a0));
        COLORS.put(DyeColor.RED, new NeonColor(0xff5a5a, 0xc22b2b, 0x5c1212, 0xffe0dc));
        COLORS.put(DyeColor.ORANGE, new NeonColor(0xff9f43, 0xc96a16, 0x5e2f08, 0xfff0dc));
        COLORS.put(DyeColor.YELLOW, new NeonColor(0xffe94d, 0xc9aa1a, 0x5c4c08, 0xfffbdc));
        COLORS.put(DyeColor.LIME, new NeonColor(0xa6ff4d, 0x5fbf1f, 0x2a5a0c, 0xf1ffe0));
        COLORS.put(DyeColor.GREEN, new NeonColor(0x3fe07a, 0x1c9a4c, 0x0c4723, 0xddffe9));
        COLORS.put(DyeColor.CYAN, new NeonColor(0x7ff6ff, 0x23b8c9, 0x0f5560, 0xe8ffff));
        COLORS.put(DyeColor.LIGHT_BLUE, new NeonColor(0x7fc4ff, 0x2f86d6, 0x123f66, 0xe6f4ff));
        COLORS.put(DyeColor.BLUE, new NeonColor(0x5a86ff, 0x2a4fd0, 0x122566, 0xdfe7ff));
        COLORS.put(DyeColor.PURPLE, new NeonColor(0xb46bff, 0x7a2fd0, 0x391463, 0xf1e2ff));
        COLORS.put(DyeColor.MAGENTA, new NeonColor(0xff6bdf, 0xc02a9e, 0x5a1249, 0xffe6fa));
        COLORS.put(DyeColor.PINK, new NeonColor(0xff9ecb, 0xd65c93, 0x662a45, 0xffeaf4));
    }

    public static NeonColor of(DyeColor color){
        return COLORS.get(color);
    }

    /**
     * Blends two RGB colours, {@code t} = 0 gives {@code from}, 1 gives {@code to}.
     */
    public static int blend(int from, int to, float t){
        int r = Math.round(((from >> 16) & 255) * (1 - t) + ((to >> 16) & 255) * t);
        int g = Math.round(((from >> 8) & 255) * (1 - t) + ((to >> 8) & 255) * t);
        int b = Math.round((from & 255) * (1 - t) + (to & 255) * t);
        return (r << 16) | (g << 8) | b;
    }

    public static int withAlpha(int rgb, float alpha){
        return (Math.round(alpha * 255) << 24) | (rgb & 0xffffff);
    }
}
