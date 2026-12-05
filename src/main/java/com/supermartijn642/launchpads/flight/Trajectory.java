package com.supermartijn642.launchpads.flight;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * A launch arc: a parabola without air drag from a start position to a target point, with its highest point at {@code apexY}.
 * The preview, the path check, the trajectory display and the flight all use this one formula.
 */
public record Trajectory(Vec3 start, Vec3 target, double apexY, double gravity, double velocityX, double velocityZ, double upSpeed, double duration) {

    /**
     * Gravity for entities without their own, and the gravity the screens show (a player's).
     */
    public static final double DEFAULT_GRAVITY = 0.08;

    public static Trajectory create(Vec3 start, Vec3 target, double apexY, double gravity){
        double up = Math.max(apexY - start.y, 0);
        double down = Math.max(apexY - target.y, 0);
        double upSpeed = Math.sqrt(2 * gravity * up);
        double duration = Math.max(upSpeed / gravity + Math.sqrt(2 * down / gravity), 1);
        return new Trajectory(start, target, apexY, gravity, (target.x - start.x) / duration, (target.z - start.z) / duration, upSpeed, duration);
    }

    /**
     * The gravity an entity flies with: its own, or {@link #DEFAULT_GRAVITY} if it has none. Must be called before its flight
     * starts, since a flying entity reports no gravity.
     */
    public static double gravityOf(Entity entity){
        double gravity = entity.getGravity();
        return gravity < 1e-5 ? DEFAULT_GRAVITY : gravity;
    }

    /**
     * The apex height for a pad top and a target top.
     */
    public static double apexY(double padTopY, double targetTopY, int arcHeight){
        return Math.max(padTopY, targetTopY) + arcHeight;
    }

    public Vec3 pointAt(double time){
        return new Vec3(this.start.x + this.velocityX * time, this.start.y + this.upSpeed * time - this.gravity * time * time / 2, this.start.z + this.velocityZ * time);
    }

    /**
     * The velocity of the first tick. Moving by the velocity and then lowering it by the gravity puts the entity on the arc
     * after every tick.
     */
    public Vec3 launchVelocity(){
        return new Vec3(this.velocityX, this.upSpeed - this.gravity / 2, this.velocityZ);
    }

    /**
     * The highest speed squared along the arc, at the start or at the end.
     */
    public double maxSpeedSqr(){
        double vertical = Math.max(this.upSpeed, this.gravity * this.duration - this.upSpeed);
        return this.velocityX * this.velocityX + this.velocityZ * this.velocityZ + vertical * vertical;
    }

    public double horizontalDistance(){
        double dx = this.target.x - this.start.x, dz = this.target.z - this.start.z;
        return Math.sqrt(dx * dx + dz * dz);
    }
}
