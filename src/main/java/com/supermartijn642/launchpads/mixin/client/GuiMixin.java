package com.supermartijn642.launchpads.mixin.client;

import com.supermartijn642.launchpads.client.AimHud;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The aim HUD is drawn right after the crosshair: Forge for 1.21.6 and 1.21.7 can't add a layer there.
 */
@Mixin(Gui.class)
public class GuiMixin {

    /**
     * Every return: the aim HUD is drawn as well when there's no crosshair.
     */
    @Inject(
        method = "renderCrosshair",
        at = @At("RETURN")
    )
    private void renderAimHud(GuiGraphics graphics, DeltaTracker deltaTracker, CallbackInfo ci){
        AimHud.render(graphics, deltaTracker);
    }
}
