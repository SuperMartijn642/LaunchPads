package com.supermartijn642.launchpads.client;

import com.supermartijn642.launchpads.block.LaunchPadBlockEntity;
import com.supermartijn642.launchpads.client.screen.NeonGui;
import com.supermartijn642.launchpads.pad.NeonColor;
import com.supermartijn642.launchpads.pad.TargetCheck;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.Locale;

/**
 * The aim mode HUD: a panel under the crosshair with the aimed block, its flight time or what's wrong, and the controls.
 */
public final class AimHud {

    private static final float TEXT_SIZE = 6;
    private static final int LINE_HEIGHT = 8, PADDING_X = 4, PADDING_Y = 2, ICON_SIZE = 8;
    private static final int PANEL_BACKGROUND = 0xD90B1014;
    /**
     * Distance of the panel's top below the crosshair's centre.
     */
    private static final int PANEL_OFFSET = 10;
    /**
     * Distance of the hint's top from the bottom of the screen, above the hotbar, experience bar and held item name.
     */
    private static final int HINT_OFFSET = 50;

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
            panel(graphics, font, centerX, panelY, ItemStack.EMPTY, Component.translatable("launchpads.aim.look"), null, NeonGui.INK, NeonGui.core(color));
        else{
            Component name = aim.block().getName();
            ItemStack icon = new ItemStack(aim.block());
            TargetCheck check = aim.check();
            if(check.isUsable() && !check.hitsSomething()){
                Component flight = Component.translatable("launchpads.aim.flight", String.format(Locale.ROOT, "%.1f", aim.trajectory().duration() / 20));
                panel(graphics, font, centerX, panelY, icon, Component.translatable("launchpads.aim.line", name, flight), "✓", NeonGui.OK, NeonGui.core(color));
            }else{
                Component warning = check.statusText(pad.getPadType()).copy().withColor(NeonGui.BAD);
                panel(graphics, font, centerX, panelY, icon, Component.translatable("launchpads.aim.line", name, warning), null, NeonGui.INK, NeonGui.BAD);
            }
        }

        // Control hint
        Component hint = aim != null && aim.check().isUsable() && aim.check().hitsSomething()
            ? Component.translatable("launchpads.aim.raise_arc")
            : Component.translatable("launchpads.aim.controls", minecraft.options.keyAttack.getTranslatedKeyMessage(), minecraft.options.keyUse.getTranslatedKeyMessage());
        float hintWidth = NeonGui.width(font, hint, TEXT_SIZE);
        float scale = TEXT_SIZE / 7;
        graphics.pose().pushMatrix();
        graphics.pose().translate(centerX - hintWidth / 2, graphics.guiHeight() - HINT_OFFSET);
        graphics.pose().scale(scale, scale);
        graphics.text(font, hint, 0, 0, 0xFFFFFFFF, true);
        graphics.pose().popMatrix();
    }

    private static void panel(GuiGraphicsExtractor graphics, Font font, int centerX, int y, ItemStack icon, Component text, String mark, int markColor, int border){
        float space = NeonGui.width(font, " ", TEXT_SIZE);
        float iconWidth = icon.isEmpty() ? 0 : ICON_SIZE + space;
        float textWidth = NeonGui.width(font, text, TEXT_SIZE);
        float markWidth = mark == null ? 0 : space + NeonGui.width(font, mark, TEXT_SIZE);
        int width = (int)Math.ceil(iconWidth + textWidth + markWidth) + 2 * PADDING_X;
        int height = LINE_HEIGHT + 2 * PADDING_Y;
        int x = centerX - width / 2;
        graphics.fill(x, y, x + width, y + height, PANEL_BACKGROUND);
        graphics.outline(x, y, width, height, border);

        float cursor = x + PADDING_X;
        if(!icon.isEmpty()){
            graphics.pose().pushMatrix();
            graphics.pose().translate(cursor, y + PADDING_Y);
            graphics.pose().scale(0.5f, 0.5f);
            graphics.item(icon, 0, 0);
            graphics.pose().popMatrix();
            cursor += iconWidth;
        }
        float textY = NeonGui.middle(y, height, TEXT_SIZE);
        NeonGui.text(graphics, font, text, cursor, textY, TEXT_SIZE, NeonGui.INK);
        if(mark != null)
            NeonGui.text(graphics, font, mark, cursor + textWidth + space, textY, TEXT_SIZE, markColor);
    }

    private AimHud(){
    }
}
