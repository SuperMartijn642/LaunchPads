package com.supermartijn642.launchpads.flight;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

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
    private @Nullable Vec3 moveStart, moveIntended;
    private double maxDistanceSqr;
    /**
     * Whether the client of a client-moved entity has reported it off the ground since the launch. Until then, its ground
     * contact is the pad it stood on before the launch reached it.
     */
    public boolean leftGround;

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
     * get it once.
     * @return the movement to make
     */
    public Vec3 startMove(int tick, Vec3 position, Vec3 delta){
        if(tick == this.lastMoveTick)
            return delta;
        this.lastMoveTick = tick;
        this.moveStart = position;
        this.moveIntended = delta.add(this.velocityX, this.velocityY, this.velocityZ);
        return this.moveIntended;
    }

    /**
     * Ends the launch velocity on each axis where the move was blocked, then applies gravity.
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
        this.velocityY -= this.trajectory.gravity();
        this.moveStart = null;
        this.moveIntended = null;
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
     * Extra squared distance per tick the server allows a client to move during this flight.
     */
    public double speedAllowanceSqr(){
        double speed = Math.sqrt(this.trajectory.maxSpeedSqr()) + 1;
        return speed * speed;
    }
}
