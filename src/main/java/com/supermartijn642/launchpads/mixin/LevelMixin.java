package com.supermartijn642.launchpads.mixin;

import com.supermartijn642.launchpads.flight.Flights;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.Consumer;

/**
 * Checks flights after each entity tick. Here rather than in {@link Entity#baseTick}, which falling blocks and primed TNT skip;
 * passengers are checked from {@link Entity#rideTick}.
 */
@Mixin(Level.class)
public class LevelMixin {

    @Inject(method = "guardEntityTick", at = @At("TAIL"))
    private void guardEntityTick(Consumer<Entity> tick, Entity entity, CallbackInfo ci){
        Flights.tick(entity);
    }
}
