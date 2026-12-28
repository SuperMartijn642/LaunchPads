package com.supermartijn642.launchpads.test.mixin;

import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * Lets client game tests give mouse input to the game.
 */
@Mixin(MouseHandler.class)
public interface MouseHandlerAccessor {

    @Invoker("onPress")
    void launchpadsTest$onPress(long window, int button, int action, int modifiers);

    @Invoker("onMove")
    void launchpadsTest$onMove(long window, double x, double y);

    @Invoker("onScroll")
    void launchpadsTest$onScroll(long window, double x, double y);
}
