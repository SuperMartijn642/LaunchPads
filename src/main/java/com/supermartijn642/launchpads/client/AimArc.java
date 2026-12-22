package com.supermartijn642.launchpads.client;

import com.supermartijn642.launchpads.block.LaunchPadBlockEntity;
import com.supermartijn642.launchpads.client.screen.NeonGui;
import com.supermartijn642.launchpads.flight.Trajectory;
import com.supermartijn642.launchpads.pad.NeonColor;
import com.supermartijn642.launchpads.pad.TargetCheck;

import java.util.List;

/**
 * Draws the arc and landing marker of aim mode in the world, only for the aiming player. Red means that the path is blocked or
 * that the target can't be used.
 */
public final class AimArc {

    private static final float FAINT = 0.35f;

    public static void render(TrajectoryRenderer.Batch batch){
        AimMode.Aim aim = AimMode.aim();
        LaunchPadBlockEntity pad = AimMode.padEntity();
        if(aim == null || pad == null)
            return;
        NeonColor color = NeonColor.of(pad.getData().color());
        int core = color.core(), glow = color.glow();
        int bad = NeonGui.BAD & 0xffffff;
        Trajectory trajectory = aim.trajectory();
        TargetCheck check = aim.check();
        double duration = trajectory.duration();

        if(aim.outOfRange()){
            double limit = Math.clamp(aim.rangeTime(), 0, duration);
            batch.arc(trajectory, List.of(
                new TrajectoryRenderer.Span(0, limit, core, glow, 1, true),
                new TrajectoryRenderer.Span(limit, duration, bad, bad, 1, false)
            ));
        }else if(aim.hit().isPresent()){
            double hitTime = aim.hit().get().time();
            batch.arc(trajectory, List.of(
                new TrajectoryRenderer.Span(0, hitTime, bad, bad, 1, false),
                new TrajectoryRenderer.Span(hitTime, duration, core, glow, FAINT, false)
            ));
            batch.cross(trajectory.pointAt(hitTime), bad);
            batch.outline(aim.hit().get().pos(), bad);
        }else if(!check.isUsable())
            batch.arc(trajectory, List.of(new TrajectoryRenderer.Span(0, duration, bad, bad, 1, false)));
        else
            batch.arc(trajectory, List.of(new TrajectoryRenderer.Span(0, duration, core, glow, 1, true)));

        boolean crossed = aim.outOfRange() || check.status() == TargetCheck.Status.NO_ROOM || check.status() == TargetCheck.Status.NOTHING_TO_LAND_ON;
        if(crossed)
            batch.marker(aim.landingPoint(), bad, bad, true);
        else
            batch.marker(aim.landingPoint(), core, glow, false);
    }

    private AimArc(){
    }
}
