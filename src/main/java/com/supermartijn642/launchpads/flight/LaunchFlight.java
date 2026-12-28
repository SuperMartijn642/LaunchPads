package com.supermartijn642.launchpads.flight;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

/**
 * The launch velocity of an entity in flight. It is kept apart from the entity's own movement, has no drag and is lowered by
 * the flight's gravity after every move. Not saved: after a reload the entity just falls, with safe flight.
 */
public class LaunchFlight {

    public final int id;
    public final Trajectory trajectory;
    /**
     * The pad that launched the entity, only known on the server.
     */
    public final @Nullable BlockPos pad;
    /**
     * The launching pad's colour, for the trail.
     */
    public final DyeColor color;
    private final int startTick;
    private double velocityX, velocityY, velocityZ;
    private int lastMoveTick;
    /**
     * Moves made with the launch velocity, i.e. the flight time so far in ticks.
     */
    private int moves;
    /**
     * The part of a tick the current move covers: less than 1 for the last move before the target point.
     */
    private double moveFraction;
    private @Nullable Vec3 moveStart, moveIntended;
    private double maxDistanceSqr;
    /**
     * Whether the client that moves the entity knows about the launch. Until then, the positions it sends are from before the
     * launch.
     */
    public boolean confirmed;
    /**
     * Whether the client of a client-moved entity has reported it off the ground since it confirmed the launch.
     */
    public boolean leftGround;
    /**
     * The horizontal direction the local player's held movement keys point in, of length 1, or zero without held keys. Only set
     * on that player's client.
     */
    public @Nullable Supplier<Vec3> walkDirection;
    /**
     * The sideways launch velocity with which the entity reached the target point.
     */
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

    public double gravity(){
        return this.trajectory.gravity();
    }

    /**
     * Ticks since the launch.
     */
    public int age(Entity entity){
        return entity.tickCount - this.startTick;
    }

    /**
     * Adds the launch velocity to an entity's own movement, once per tick; entities that move more than once per tick only
     * get it once. The arc rarely takes a whole number of ticks, so the last move before the target point only covers the part
     * of the tick that's left: a whole tick would carry the entity up to a tick's sideways speed past the target.
     * @return the movement to make
     */
    public Vec3 startMove(int tick, Vec3 position, Vec3 delta){
        if(tick == this.lastMoveTick)
            return delta;
        this.lastMoveTick = tick;
        this.moveStart = position;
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

    /**
     * Ends the launch velocity on each axis where the move was blocked, then applies gravity. Past the target point the
     * launch has no sideways speed left: the entity drops straight down onto the target, or past it if the block is gone.
     */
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

    /**
     * Whether the last move brought the entity to the target point.
     */
    public boolean hasJustArrived(){
        return this.arrivalVelocity != null && this.arrivalVelocity != Vec3.ZERO;
    }

    /**
     * The sideways launch velocity of the last move, also when that move reached the target point.
     */
    public Vec3 landingVelocity(){
        return this.arrivalVelocity == null ? new Vec3(this.velocityX, 0, this.velocityZ) : this.arrivalVelocity;
    }

    /**
     * Follows the arc for a tick in which a client moved the entity, so a vehicle flies on at the right speed when the server
     * takes over because its rider left.
     */
    public void advance(int tick){
        if(tick == this.lastMoveTick)
            return;
        this.lastMoveTick = tick;
        this.skip(1);
    }

    /**
     * Follows the arc for the given number of ticks without moving the entity.
     */
    public void skip(int moves){
        this.moves += moves;
        this.velocityY -= this.trajectory.gravity() * moves;
        if(this.moves >= this.trajectory.duration()){
            this.velocityX = 0;
            this.velocityZ = 0;
        }
    }

    /**
     * The flight time so far in ticks.
     */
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

    /**
     * Extra squared distance the server allows a client to move in the given number of ticks during this flight.
     */
    public double distanceAllowanceSqr(int ticks){
        double distance = Math.sqrt(this.trajectory.maxSpeedSqr()) * ticks + 1;
        return distance * distance;
    }
}
