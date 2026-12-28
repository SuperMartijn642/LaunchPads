package com.supermartijn642.launchpads.test.mixin;

import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * Lets client game tests give mouse input to the game.
 */
@Mixin(MouseHandler.class)
public interface MouseHandlerAccessor {

    @Invoker("onButton")
    void launchpadsTest$onButton(long window, MouseButtonInfo button, int action);

    @Invoker("onMove")
    void launchpadsTest$onMove(long window, double x, double y);

    @Invoker("onScroll")
    void launchpadsTest$onScroll(long window, double x, double y);
}
