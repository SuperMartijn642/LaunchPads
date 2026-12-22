package com.supermartijn642.launchpads.test.mixin;

import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(MouseHandler.class)
public interface MouseHandlerAccessor {

    @Accessor("xpos")
    double launchpadsTest$xpos();

    @Accessor("ypos")
    double launchpadsTest$ypos();
}
