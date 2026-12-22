package com.supermartijn642.launchpads.test.mixin;

import net.minecraft.client.KeyboardHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * Lets client game tests give key presses to the game.
 */
@Mixin(KeyboardHandler.class)
public interface KeyboardHandlerAccessor {

    @Invoker("keyPress")
    void launchpadsTest$keyPress(long window, int key, int scancode, int action, int modifiers);
}
