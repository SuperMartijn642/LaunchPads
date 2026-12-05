package com.supermartijn642.launchpads.mixin;

import com.supermartijn642.launchpads.flight.Flights;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.portal.TeleportTransition;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Teleports end a flight. Server players override the entity teleport methods without calling them. Corrections of a
 * player's position by the server don't count.
 */
@Mixin(ServerPlayer.class)
public class ServerPlayerMixin {

    @Inject(method = "teleport(Lnet/minecraft/world/level/portal/TeleportTransition;)Lnet/minecraft/server/level/ServerPlayer;", at = @At("HEAD"))
    private void teleport(TeleportTransition transition, CallbackInfoReturnable<ServerPlayer> ci){
        Flights.end((ServerPlayer)(Object)this, Flights.EndReason.TELEPORT);
    }

    @Inject(method = "teleportTo(DDD)V", at = @At("HEAD"))
    private void teleportTo(double x, double y, double z, CallbackInfo ci){
        Flights.end((ServerPlayer)(Object)this, Flights.EndReason.TELEPORT);
    }

    @Inject(method = "teleportRelative", at = @At("HEAD"))
    private void teleportRelative(double dx, double dy, double dz, CallbackInfo ci){
        Flights.end((ServerPlayer)(Object)this, Flights.EndReason.TELEPORT);
    }
}
