package com.supermartijn642.launchpads.mixin;

import com.supermartijn642.launchpads.flight.Flights;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.Consumer;

@Mixin(Level.class)
public class LevelMixin {

    /**
     * Not in {@link Entity#baseTick}, because falling blocks and primed TNT skip it.
     */
    @Inject(
        method = "guardEntityTick",
        at = @At("TAIL")
    )
    private void guardEntityTick(Consumer<Entity> tick, Entity entity, CallbackInfo ci){
        Flights.tick(entity);
    }
}
