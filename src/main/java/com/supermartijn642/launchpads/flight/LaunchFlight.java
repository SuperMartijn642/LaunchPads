package com.supermartijn642.launchpads.flight;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

public class LaunchFlight {

    public final int id;
    public final Trajectory trajectory;
    public final @Nullable BlockPos pad;
    public final DyeColor color;
    private final int startTick;
    private double velocityX, velocityY, velocityZ;
    private int lastMoveTick;
    private int moves;
    private double moveFraction;
    private @Nullable Vec3 moveStart, moveIntended;
    private double maxDistanceSqr;
    /**
     * Until the client knows about the launch, the positions it sends are from before it.
     */
    public boolean confirmed;
    public boolean leftGround;
    public @Nullable Supplier<Vec3> walkDirection;
    private @Nullable Vec3 arrivalVelocity;

    public LaunchFlight(int id, Trajectory trajectory, @Nullable BlockPos pad, DyeColor color, int startTick){
        this.id = id;
        this.trajectory = trajectory;
        this.pad = pad;
        this.color = color;
        this.startTick = startTick;
        Vec3 velocity = trajectory.launchVelocity();
        this.velocityX = velocity.x;
        this.velocityY = velocity.y;
        this.velocityZ = velocity.z;
        this.lastMoveTick = startTick - 1;
    }

    public Vec3 velocity(){
        return new Vec3(this.velocityX, this.velocityY, this.velocityZ);
    }

    public int age(Entity entity){
        return entity.tickCount - this.startTick;
    }

    public Vec3 startMove(int tick, Vec3 position, Vec3 delta){
        if(tick == this.lastMoveTick)
            return delta;
        this.lastMoveTick = tick;
        this.moveStart = position;
        // A whole tick for the last move would carry the entity past the target
        double remaining = this.trajectory.duration() - this.moves;
        this.moveFraction = remaining > 0 && remaining < 1 ? remaining : 1;
        this.moves++;
        if(this.moveFraction < 1){
            // The velocity is the average over a whole tick: start from the speed at the start of the tick instead
            double gravity = this.trajectory.gravity();
            double fraction = this.moveFraction;
            double moveY = (this.velocityY + gravity / 2) * fraction - gravity * fraction * fraction / 2;
            this.moveIntended = delta.add(this.velocityX * fraction, moveY, this.velocityZ * fraction);
        }else
            this.moveIntended = delta.add(this.velocityX, this.velocityY, this.velocityZ);
        return this.moveIntended;
    }

    public void finishMove(Vec3 position){
        if(this.moveStart == null)
            return;
        Vec3 actual = position.subtract(this.moveStart);
        if(blocked(this.moveIntended.x, actual.x))
            this.velocityX = 0;
        if(blocked(this.moveIntended.y, actual.y))
            this.velocityY = 0;
        if(blocked(this.moveIntended.z, actual.z))
            this.velocityZ = 0;
        this.velocityY -= this.trajectory.gravity() * this.moveFraction;
        if(this.moves >= this.trajectory.duration()){
            this.arrivalVelocity = this.arrivalVelocity == null ? new Vec3(this.velocityX, 0, this.velocityZ) : Vec3.ZERO;
            this.velocityX = 0;
            this.velocityZ = 0;
        }
        this.moveStart = null;
        this.moveIntended = null;
    }

    public boolean hasJustArrived(){
        return this.arrivalVelocity != null && this.arrivalVelocity != Vec3.ZERO;
    }

    public Vec3 landingVelocity(){
        return this.arrivalVelocity == null ? new Vec3(this.velocityX, 0, this.velocityZ) : this.arrivalVelocity;
    }

    /**
     * Keeps up with the side that moves the entity, so a vehicle flies on at the right speed when the server or another passenger's client takes over because its driver left.
     */
    public void advance(int tick){
        if(tick == this.lastMoveTick)
            return;
        this.lastMoveTick = tick;
        this.skip(1);
    }

    public void skip(int moves){
        this.moves += moves;
        this.velocityY -= this.trajectory.gravity() * moves;
        if(this.moves >= this.trajectory.duration()){
            this.velocityX = 0;
            this.velocityZ = 0;
        }
    }

    public int moves(){
        return this.moves;
    }

    private static boolean blocked(double intended, double actual){
        return Math.abs(intended) > 1e-7 && Math.abs(intended - actual) > 1e-5;
    }

    public void updateDistance(Vec3 position){
        this.maxDistanceSqr = Math.max(this.maxDistanceSqr, position.distanceToSqr(this.trajectory.start()));
    }

    public double maxDistance(){
        return Math.sqrt(this.maxDistanceSqr);
    }

    public double distanceAllowanceSqr(int ticks){
        double distance = Math.sqrt(this.trajectory.maxSpeedSqr()) * ticks + 1;
        return distance * distance;
    }
}
