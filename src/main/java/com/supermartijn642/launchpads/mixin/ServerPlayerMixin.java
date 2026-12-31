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
 * {@link ServerPlayer} overrides the entity teleport methods without calling them.
 */
@Mixin(ServerPlayer.class)
public class ServerPlayerMixin {

    /**
     * In this version only server players check fall damage for a position sent by their client like this, vehicles are handled
     * in {@link ServerGamePacketListenerImplMixin}.
     */
    @Inject(
        method = "doCheckFallDamage",
        at = @At("RETURN")
    )
    private void doCheckFallDamage(double xa, double ya, double za, boolean onGround, CallbackInfo ci){
        Flights.afterClientMove((ServerPlayer)(Object)this, onGround);
    }

    @Inject(
        method = "teleport(Lnet/minecraft/world/level/portal/TeleportTransition;)Lnet/minecraft/server/level/ServerPlayer;",
        at = @At("HEAD")
    )
    private void teleport(TeleportTransition transition, CallbackInfoReturnable<ServerPlayer> ci){
        Flights.end((ServerPlayer)(Object)this, Flights.EndReason.TELEPORT);
    }

    @Inject(
        method = "teleportTo(DDD)V",
        at = @At("HEAD")
    )
    private void teleportTo(double x, double y, double z, CallbackInfo ci){
        Flights.end((ServerPlayer)(Object)this, Flights.EndReason.TELEPORT);
    }

    @Inject(
        method = "teleportRelative",
        at = @At("HEAD")
    )
    private void teleportRelative(double dx, double dy, double dz, CallbackInfo ci){
        Flights.end((ServerPlayer)(Object)this, Flights.EndReason.TELEPORT);
    }
}
