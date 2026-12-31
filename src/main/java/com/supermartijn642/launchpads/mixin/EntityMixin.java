package com.supermartijn642.launchpads.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.supermartijn642.launchpads.flight.FlightEntity;
import com.supermartijn642.launchpads.flight.Flights;
import com.supermartijn642.launchpads.flight.LaunchFlight;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.RelativeMovement;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Set;

@Mixin(Entity.class)
public abstract class EntityMixin implements FlightEntity {

    @Unique
    private static final String SAFE_FLIGHT_KEY = "launchpads:safe_flight";

    @Unique
    private @Nullable LaunchFlight launchpads$flight;
    @Unique
    private boolean launchpads$safeFlight;
    @Unique
    private @Nullable Landing launchpads$landing;

    @Shadow
    public abstract Level level();

    @Override
    public @Nullable LaunchFlight launchpads$getFlight(){
        return this.launchpads$flight;
    }

    @Override
    public void launchpads$setFlight(@Nullable LaunchFlight flight){
        this.launchpads$flight = flight;
    }

    @Override
    public boolean launchpads$hasSafeFlight(){
        return this.launchpads$safeFlight;
    }

    @Override
    public void launchpads$setSafeFlight(boolean safeFlight){
        this.launchpads$safeFlight = safeFlight;
    }

    @Override
    public @Nullable Landing launchpads$getLanding(){
        return this.launchpads$landing;
    }

    @Override
    public void launchpads$setLanding(@Nullable Landing landing){
        this.launchpads$landing = landing;
    }

    @Inject(
        method = "getGravity",
        at = @At("HEAD"),
        cancellable = true
    )
    private void getGravity(CallbackInfoReturnable<Double> ci){
        if(this.launchpads$flight != null)
            ci.setReturnValue(0d);
    }

    @Inject(
        method = "move",
        at = @At("HEAD")
    )
    private void moveHead(MoverType type, Vec3 delta, CallbackInfo ci, @Local(argsOnly = true) LocalRef<Vec3> deltaRef){
        if(type == MoverType.SELF && this.launchpads$flight != null)
            deltaRef.set(Flights.beforeMove((Entity)(Object)this, delta));
    }

    @Inject(
        method = "move",
        at = @At("RETURN")
    )
    private void moveReturn(MoverType type, Vec3 delta, CallbackInfo ci){
        if(type == MoverType.SELF)
            Flights.afterMove((Entity)(Object)this);
    }

    @Inject(
        method = "rideTick",
        at = @At("TAIL")
    )
    private void rideTick(CallbackInfo ci){
        Flights.tick((Entity)(Object)this);
    }

    @Inject(
        method = "saveWithoutId",
        at = @At("TAIL")
    )
    private void saveWithoutId(CompoundTag tag, CallbackInfoReturnable<CompoundTag> ci){
        if(this.launchpads$safeFlight)
            tag.putBoolean(SAFE_FLIGHT_KEY, true);
    }

    @Inject(
        method = "load",
        at = @At("TAIL")
    )
    private void load(CompoundTag tag, CallbackInfo ci){
        this.launchpads$safeFlight = tag.getBoolean(SAFE_FLIGHT_KEY);
    }

    @Inject(
        method = "changeDimension",
        at = @At("HEAD")
    )
    private void changeDimension(DimensionTransition transition, CallbackInfoReturnable<Entity> ci){
        this.launchpads$endByTeleport();
    }

    @Inject(
        method = "teleportTo(Lnet/minecraft/server/level/ServerLevel;DDDLjava/util/Set;FF)Z",
        at = @At("HEAD")
    )
    private void teleportToLevel(ServerLevel level, double x, double y, double z, Set<RelativeMovement> relative, float yRot, float xRot, CallbackInfoReturnable<Boolean> ci){
        this.launchpads$endByTeleport();
    }

    @Inject(
        method = "teleportTo(DDD)V",
        at = @At("HEAD")
    )
    private void teleportTo(double x, double y, double z, CallbackInfo ci){
        this.launchpads$endByTeleport();
    }

    @Unique
    private void launchpads$endByTeleport(){
        if(this.launchpads$flight != null && !this.level().isClientSide())
            Flights.end((Entity)(Object)this, Flights.EndReason.TELEPORT);
    }
}
