package com.supermartijn642.launchpads.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.supermartijn642.launchpads.flight.Flights;
import com.supermartijn642.launchpads.flight.LaunchFlight;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The server only knows the entity's own movement, so it would think a flying player or vehicle moves too quickly.
 */
@Mixin(ServerGamePacketListenerImpl.class)
public class ServerGamePacketListenerImplMixin {

    /**
     * The server scales a player's limit by the number of packets it got since the last tick, but not a vehicle's.
     */
    @Unique
    private static final int VEHICLE_TICKS = 10;

    @Shadow
    public ServerPlayer player;

    @ModifyExpressionValue(
        method = "handlePlayerPositionChange",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/phys/Vec3;lengthSqr()D")
    )
    private double playerExpectedDistance(double expected){
        return expected + allowance(this.player, 1);
    }

    @ModifyExpressionValue(
        method = "handleMoveVehicle",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/phys/Vec3;lengthSqr()D")
    )
    private double vehicleExpectedDistance(double expected){
        return expected + allowance(this.player.getRootVehicle(), VEHICLE_TICKS);
    }

    @Unique
    private static double allowance(Entity entity, int ticks){
        LaunchFlight flight = Flights.get(entity);
        return flight == null ? 0 : flight.distanceAllowanceSqr(ticks);
    }
}
