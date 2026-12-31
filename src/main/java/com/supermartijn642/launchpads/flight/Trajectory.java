package com.supermartijn642.launchpads.flight;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

public record Trajectory(Vec3 start, Vec3 target, double apexY, double gravity, double velocityX, double velocityZ, double upSpeed, double duration) {

    public static final double DEFAULT_GRAVITY = 0.08;
    private static final double PATH_STEP = 0.5;
    private static final int MAX_PATH_SAMPLES = 2048;

    public static Trajectory create(Vec3 start, Vec3 target, double apexY, double gravity){
        double up = Math.max(apexY - start.y, 0);
        double down = Math.max(apexY - target.y, 0);
        double upSpeed = Math.sqrt(2 * gravity * up);
        double duration = Math.max(upSpeed / gravity + Math.sqrt(2 * down / gravity), 1);
        return new Trajectory(start, target, apexY, gravity, (target.x - start.x) / duration, (target.z - start.z) / duration, upSpeed, duration);
    }

    /**
     * Must be called before the flight starts, since a flying entity reports no gravity.
     */
    public static double gravityOf(Entity entity){
        double gravity = entity.getGravity();
        return gravity < 1e-5 ? DEFAULT_GRAVITY : gravity;
    }

    public static double apexY(double padTopY, double targetTopY, int arcHeight){
        return Math.max(padTopY, targetTopY) + arcHeight;
    }

    public Vec3 pointAt(double time){
        return new Vec3(this.start.x + this.velocityX * time, this.start.y + this.upSpeed * time - this.gravity * time * time / 2, this.start.z + this.velocityZ * time);
    }

    public int samples(){
        return this.samples(PATH_STEP, 1, MAX_PATH_SAMPLES);
    }

    public int samples(double step, int min, int max){
        return Math.clamp((int)Math.ceil(this.duration * Math.sqrt(this.maxSpeedSqr()) / step), min, max);
    }

    public double sampleTime(int index, int samples){
        return this.duration * index / samples;
    }

    /**
     * Half a tick of gravity less, so moving by it and then lowering it by the gravity stays on the arc.
     */
    public Vec3 launchVelocity(){
        return new Vec3(this.velocityX, this.upSpeed - this.gravity / 2, this.velocityZ);
    }

    public double maxSpeedSqr(){
        double vertical = Math.max(this.upSpeed, this.gravity * this.duration - this.upSpeed);
        return this.velocityX * this.velocityX + this.velocityZ * this.velocityZ + vertical * vertical;
    }

    public double horizontalDistance(){
        double dx = this.target.x - this.start.x, dz = this.target.z - this.start.z;
        return Math.sqrt(dx * dx + dz * dz);
    }
}
