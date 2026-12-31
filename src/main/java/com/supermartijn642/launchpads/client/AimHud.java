package com.supermartijn642.launchpads.client;

import com.supermartijn642.core.TextComponents;
import com.supermartijn642.launchpads.block.LaunchPadBlockEntity;
import com.supermartijn642.launchpads.client.screen.NeonGui;
import com.supermartijn642.launchpads.pad.NeonColor;
import com.supermartijn642.launchpads.pad.TargetCheck;
import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.Locale;

/**
 * The aim mode HUD: a panel under the crosshair with the aimed block and its flight or what's wrong, and the controls.
 */
public final class AimHud {

    private static final int PANEL_BACKGROUND = 0xE60B1014;
    private static final int PANEL_HEIGHT = 26, PADDING = 5, ICON_WIDTH = 20;
    /**
     * Distance of the panel's top below the crosshair's centre.
     */
    private static final int PANEL_OFFSET = 12;
    /**
     * Distance of the controls' top from the bottom of the screen, above the hotbar, the hearts, armor and the held item's name.
     */
    private static final int CONTROLS_OFFSET = 72;

    public static void render(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker){
        if(!AimMode.isAiming())
            return;
        LaunchPadBlockEntity pad = AimMode.padEntity();
        if(pad == null)
            return;
        Minecraft minecraft = Minecraft.getInstance();
        Font font = minecraft.font;
        NeonColor color = NeonColor.of(pad.getData().color());
        AimMode.Aim aim = AimMode.aim();
        int centerX = graphics.guiWidth() / 2;
        int panelY = graphics.guiHeight() / 2 + PANEL_OFFSET;

        // Panel
        if(aim == null)
            panel(graphics, font, centerX, panelY, ItemStack.EMPTY, Component.translatable("launchpads.aim.look"), Component.translatable("launchpads.aim.no_block"), NeonGui.INK, NeonGui.MUTED, null, 0, NeonGui.core(color));
        else{
            TargetCheck check = aim.check();
            boolean clear = check.isUsable() && !check.hitsSomething();
            Component details = clear
                ? Component.translatable("launchpads.aim.details", TextComponents.string(String.format(Locale.ROOT, "%.1f", aim.trajectory().duration() / 20)).color(ChatFormatting.GOLD).get(), TextComponents.number(AimMode.arcHeight()).color(ChatFormatting.GOLD).get())
                : check.statusText(pad.getPadType());
            // A blocked path can still be set as target, the others can't
            NeonGui.Icon icon = clear ? NeonGui.Icon.CHECK : check.isUsable() ? NeonGui.Icon.WARNING : NeonGui.Icon.BAD;
            int iconColor = clear ? NeonGui.OK : check.isUsable() ? NeonGui.WARNING : NeonGui.BAD;
            panel(graphics, font, centerX, panelY, NeonGui.blockIcon(aim.block()), aim.block().getName(), details, NeonGui.core(color), clear ? NeonGui.MUTED : iconColor, icon, iconColor, clear ? NeonGui.core(color) : iconColor);
            if(check.isUsable() && !clear)
                hint(graphics, font, centerX, panelY + PANEL_HEIGHT + 4, Component.translatable("launchpads.aim.raise_arc", TextComponents.translation("launchpads.aim.scroll_up").color(ChatFormatting.GOLD).get()));
        }

        hint(graphics, font, centerX, graphics.guiHeight() - CONTROLS_OFFSET, Component.translatable(
            "launchpads.aim.controls",
            TextComponents.fromTextComponent(minecraft.options.keyUse.getTranslatedKeyMessage().copy()).color(ChatFormatting.GOLD).get(),
            TextComponents.translation("launchpads.aim.scroll").color(ChatFormatting.GOLD).get(),
            TextComponents.fromTextComponent(minecraft.options.keyAttack.getTranslatedKeyMessage().copy()).color(ChatFormatting.GOLD).get()
        ));
    }

    private static void hint(GuiGraphicsExtractor graphics, Font font, int centerX, int y, Component text){
        graphics.text(font, text, centerX - font.width(text) / 2, y, 0xFFFFFFFF, true);
    }

    private static void panel(GuiGraphicsExtractor graphics, Font font, int centerX, int y, ItemStack item, Component title, Component details, int titleColor, int detailsColor, NeonGui.Icon icon, int iconColor, int border){
        int itemWidth = item.isEmpty() ? 0 : ICON_WIDTH;
        int iconWidth = icon == null ? 0 : icon.width() + 6;
        int width = itemWidth + Math.max(font.width(title) + iconWidth, font.width(details)) + 2 * PADDING;
        int x = centerX - width / 2;
        graphics.fill(x, y, x + width, y + PANEL_HEIGHT, PANEL_BACKGROUND);
        graphics.outline(x, y, width, PANEL_HEIGHT, border);
        if(!item.isEmpty())
            graphics.item(item, x + PADDING, y + 5);
        NeonGui.text(graphics, font, title, x + PADDING + itemWidth, y + 5, titleColor);
        NeonGui.text(graphics, font, details, x + PADDING + itemWidth, y + 15, detailsColor);
        if(icon != null)
            icon.draw(graphics, x + width - PADDING - icon.width(), y + 5, iconColor);
    }

    private AimHud(){
    }
}
