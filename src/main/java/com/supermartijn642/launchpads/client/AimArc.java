package com.supermartijn642.launchpads.client;

import com.supermartijn642.launchpads.block.LaunchPadBlockEntity;
import com.supermartijn642.launchpads.client.screen.NeonGui;
import com.supermartijn642.launchpads.flight.Trajectory;
import com.supermartijn642.launchpads.pad.NeonColor;
import com.supermartijn642.launchpads.pad.TargetCheck;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.phys.Vec3;

/**
 * Draws the arc and landing marker of aim mode in the world, only for the aiming player. Red means that the path is blocked or
 * that the target can't be used.
 */
public final class AimArc {

    private static final float LINE_WIDTH = 3, MARKER_WIDTH = 2.5f;
    private static final float MARKER_RADIUS = 0.4f;
    private static final float FAINT = 0.35f;
    private static final double STEP = 0.4;
    private static final int MIN_SAMPLES = 16, MAX_SAMPLES = 512;

    public static void render(){
        AimMode.Aim aim = AimMode.aim();
        LaunchPadBlockEntity pad = AimMode.padEntity();
        if(aim == null || pad == null)
            return;
        NeonColor color = NeonColor.of(pad.getData().color());
        int core = NeonGui.core(color);
        Trajectory trajectory = aim.trajectory();
        TargetCheck check = aim.check();
        double hitTime = aim.hit().map(hit -> hit.time()).orElse(Double.NaN);

        double duration = trajectory.duration();
        double speed = Math.sqrt(trajectory.maxSpeedSqr());
        int samples = Math.clamp((int)Math.ceil(duration * speed / STEP), MIN_SAMPLES, MAX_SAMPLES);
        Vec3 previous = trajectory.pointAt(0);
        for(int i = 1; i <= samples; i++){
            double time = duration * i / samples;
            Vec3 point = trajectory.pointAt(time);
            double middle = time - duration / samples / 2;
            int lineColor;
            if(aim.outOfRange() && middle > aim.rangeTime())
                lineColor = NeonGui.BAD;
            else if(!Double.isNaN(hitTime))
                lineColor = middle < hitTime ? NeonGui.BAD : NeonGui.fade(core, FAINT);
            else
                lineColor = core;
            Gizmos.line(previous, point, lineColor, LINE_WIDTH);
            previous = point;
        }

        // The block in the way
        aim.hit().ifPresent(hit -> {
            Gizmos.cuboid(hit.pos(), 0.002f, GizmoStyle.stroke(NeonGui.BAD, MARKER_WIDTH));
            Vec3 at = trajectory.pointAt(hit.time());
            cross(at, NeonGui.BAD);
        });

        // The target marker
        Vec3 landing = aim.landingPoint().add(0, 0.02, 0);
        boolean bad = check.status() == TargetCheck.Status.NO_ROOM || check.status() == TargetCheck.Status.NOTHING_TO_LAND_ON || aim.outOfRange();
        int markerColor = bad ? NeonGui.BAD : core;
        Gizmos.circle(landing, MARKER_RADIUS, GizmoStyle.stroke(markerColor, MARKER_WIDTH));
        Gizmos.circle(landing, MARKER_RADIUS * 0.6f, GizmoStyle.stroke(NeonGui.fade(markerColor, 0.6f), MARKER_WIDTH * 0.6f));
        if(bad)
            cross(landing, NeonGui.BAD);
    }

    /**
     * A flat cross lying on the ground at the given point.
     */
    private static void cross(Vec3 at, int color){
        double size = MARKER_RADIUS * 0.7;
        Gizmos.line(at.add(-size, 0, -size), at.add(size, 0, size), color, MARKER_WIDTH);
        Gizmos.line(at.add(-size, 0, size), at.add(size, 0, -size), color, MARKER_WIDTH);
    }

    private AimArc(){
    }
}
