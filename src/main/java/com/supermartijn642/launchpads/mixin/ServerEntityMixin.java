package com.supermartijn642.launchpads.mixin;

import com.supermartijn642.launchpads.flight.Flights;
import net.minecraft.server.level.ServerEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerEntity.class)
public class ServerEntityMixin {

    @Final
    @Shadow
    private Entity entity;

    /**
     * Without the flight, the entity would seem to fall for players who come into range.
     */
    @Inject(
        method = "addPairing",
        at = @At("RETURN")
    )
    private void addPairing(ServerPlayer player, CallbackInfo ci){
        Flights.onStartTracking(this.entity, player);
    }
}
