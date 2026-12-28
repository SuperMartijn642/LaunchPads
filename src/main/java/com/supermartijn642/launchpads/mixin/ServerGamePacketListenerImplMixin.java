package com.supermartijn642.launchpads.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.supermartijn642.launchpads.flight.Flights;
import com.supermartijn642.launchpads.flight.LaunchFlight;
import net.minecraft.network.protocol.game.ServerboundMoveVehiclePacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The server only knows the entity's own movement, so it would think a flying player or vehicle moves too quickly. Allows the
 * flight's speed on top.
 */
@Mixin(ServerGamePacketListenerImpl.class)
public class ServerGamePacketListenerImplMixin {

    /**
     * How many ticks of a vehicle's flight may arrive at once. The server scales a player's limit by the number of packets it
     * got since the last tick, but not a vehicle's.
     */
    private static final int VEHICLE_TICKS = 10;

    @Shadow
    public ServerPlayer player;

    /**
     * The game time until which the player isn't corrected for having moved wrongly.
     */
    @Unique
    private long launchpads$graceEnd;

    @ModifyExpressionValue(method = "handleMovePlayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/phys/Vec3;lengthSqr()D"))
    private double playerExpectedDistance(double expected){
        return expected + allowance(this.player, 1);
    }

    /**
     * A flying player isn't checked for having moved wrongly, nor for two ticks after the flight. Newer versions do this with the
     * player's grace time, which this version's check doesn't look at. The first call is the one of the moved-too-quickly check.
     */
    @ModifyExpressionValue(method = "handleMovePlayer", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;isChangingDimension()Z", ordinal = 1))
    private boolean playerInFlightGrace(boolean changingDimension){
        long time = this.player.level().getGameTime();
        if(Flights.isFlying(this.player))
            this.launchpads$graceEnd = time + 2;
        return changingDimension || time < this.launchpads$graceEnd;
    }

    @ModifyExpressionValue(method = "handleMoveVehicle", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/phys/Vec3;lengthSqr()D"))
    private double vehicleExpectedDistance(double expected){
        return expected + allowance(this.player.getRootVehicle(), VEHICLE_TICKS);
    }

    /**
     * The server has moved a player's vehicle to the position sent by the client. In this version the packet doesn't say whether
     * the vehicle is on the ground, the server's own movement of it does.
     */
    @Inject(method = "handleMoveVehicle", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;checkMovementStatistics(DDD)V"))
    private void vehicleMoved(ServerboundMoveVehiclePacket packet, CallbackInfo ci){
        Entity vehicle = this.player.getRootVehicle();
        Flights.afterClientMove(vehicle, vehicle.onGround());
    }

    private static double allowance(Entity entity, int ticks){
        LaunchFlight flight = Flights.get(entity);
        return flight == null ? 0 : flight.distanceAllowanceSqr(ticks);
    }
}
