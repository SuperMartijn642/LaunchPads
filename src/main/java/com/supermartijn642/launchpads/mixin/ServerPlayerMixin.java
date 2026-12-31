package com.supermartijn642.launchpads.mixin;

import com.supermartijn642.launchpads.flight.Flights;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.RelativeMovement;
import net.minecraft.world.level.portal.DimensionTransition;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Set;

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
        method = "changeDimension",
        at = @At("HEAD")
    )
    private void changeDimension(DimensionTransition transition, CallbackInfoReturnable<Entity> ci){
        Flights.end((ServerPlayer)(Object)this, Flights.EndReason.TELEPORT);
    }

    @Inject(
        method = "teleportTo(Lnet/minecraft/server/level/ServerLevel;DDDLjava/util/Set;FF)Z",
        at = @At("HEAD")
    )
    private void teleportToLevel(ServerLevel level, double x, double y, double z, Set<RelativeMovement> relative, float yRot, float xRot, CallbackInfoReturnable<Boolean> ci){
        Flights.end((ServerPlayer)(Object)this, Flights.EndReason.TELEPORT);
    }

    @Inject(
        method = "teleportTo(Lnet/minecraft/server/level/ServerLevel;DDDFF)V",
        at = @At("HEAD")
    )
    private void teleportToLevel(ServerLevel level, double x, double y, double z, float yRot, float xRot, CallbackInfo ci){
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
