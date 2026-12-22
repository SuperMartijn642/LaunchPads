package com.supermartijn642.launchpads.client;

import com.supermartijn642.launchpads.LaunchPadsConfig;
import com.supermartijn642.launchpads.block.LaunchPadBlock;
import com.supermartijn642.launchpads.block.LaunchPadBlockEntity;
import com.supermartijn642.launchpads.client.screen.NeonGui;
import com.supermartijn642.launchpads.flight.Trajectory;
import com.supermartijn642.launchpads.pad.NeonColor;
import com.supermartijn642.launchpads.pad.PadData;
import com.supermartijn642.launchpads.pad.TargetCheck;
import com.supermartijn642.launchpads.pad.TargetMode;
import com.supermartijn642.launchpads.pad.TargetSlot;
import com.supermartijn642.launchpads.pad.TrajectoryMode;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * The trajectory display: draws the arcs of pads that have Show trajectory on, for players near any part of the arc.
 */
public final class TrajectoryDisplay {

    private static final Set<LaunchPadBlockEntity> PADS = Collections.newSetFromMap(new WeakHashMap<>());
    /**
     * How strongly the part of an arc after a block in the way is drawn.
     */
    private static final float FAINT = 0.35f;
    /**
     * When a pad shows all its targets, the arc of the active one is wide, with moving dashes, and the others are thin, faint and
     * still.
     */
    private static final float ACTIVE_WIDTH = 1.4f, OTHER_WIDTH = 0.6f, OTHER_ALPHA = 0.5f;
    private static final float ACTIVE_MARKER = 1.15f, OTHER_MARKER = 0.75f;

    /**
     * Remembers a pad loaded on the client, called every tick from the pad.
     */
    public static void track(LaunchPadBlockEntity pad){
        PADS.add(pad);
    }

    public static void clear(){
        PADS.clear();
    }

    public static void render(TrajectoryRenderer.Batch batch){
        Minecraft minecraft = Minecraft.getInstance();
        Player player = minecraft.player;
        if(minecraft.level == null || player == null)
            return;
        PADS.removeIf(pad -> pad.isRemoved() || pad.getLevel() != minecraft.level);
        LaunchPadsConfig.TrajectoryDisplay display = LaunchPadsConfig.trajectoryDisplay.get();
        if(display == LaunchPadsConfig.TrajectoryDisplay.NEVER || (display == LaunchPadsConfig.TrajectoryDisplay.HOLDING_PAD && !isHoldingPad(player)))
            return;
        double maxDistance = LaunchPadsConfig.trajectoryDistance.get();
        Vec3 eyes = player.getEyePosition();
        for(LaunchPadBlockEntity pad : PADS){
            PadData data = pad.getData();
            if(data.trajectory() == TrajectoryMode.OFF)
                continue;
            // Cheap check before sampling the arcs: no part of any arc is farther from the pad than its range plus the height
            double reach = pad.getPadType().range() + pad.getPadType().verticalRange() + pad.getPadType().maxArcHeight() + maxDistance;
            if(eyes.distanceToSqr(pad.launchPoint()) > reach * reach)
                continue;
            boolean all = data.trajectory() == TrajectoryMode.ALL && pad.getPadType().isAdvanced();
            for(int index = 0; index < pad.getPadType().targets(); index++){
                if(!all && index != data.activeTarget())
                    continue;
                if(AimMode.isAiming() && pad.getBlockPos().equals(AimMode.pad()) && index == AimMode.index())
                    continue;
                draw(batch, pad, index, all, eyes, maxDistance);
            }
        }
    }

    private static void draw(TrajectoryRenderer.Batch batch, LaunchPadBlockEntity pad, int index, boolean all, Vec3 eyes, double maxDistance){
        TargetCheck check = pad.getCheck(index);
        TargetCheck.Status status = check.status();
        if(status == TargetCheck.Status.NO_TARGET || status == TargetCheck.Status.OTHER_DIMENSION || status == TargetCheck.Status.OUT_OF_RANGE)
            return;
        TargetSlot slot = pad.getData().target(index);
        if(slot.pos().isEmpty() || slot.pos().get().dimension() != pad.getLevel().dimension())
            return;
        Trajectory trajectory = pad.trajectory(index);
        if(trajectory == null || TrajectoryRenderer.distanceTo(trajectory, eyes) > maxDistance)
            return;

        NeonColor color = NeonColor.of(pad.getData().color());
        // Sorting by filter uses all targets at once, so none of them is the active one
        boolean hasActive = all && pad.getData().targetMode() != TargetMode.SORT_BY_FILTER;
        boolean active = hasActive && index == pad.getData().activeTarget();
        boolean other = hasActive && !active;
        int core = all && !active ? shade(color, index) : color.core();
        int glow = all && !active ? NeonColor.blend(color.glow(), core, 0.3f) : color.glow();
        int bad = NeonGui.BAD & 0xffffff;
        float alpha = other ? OTHER_ALPHA : 1;
        float width = active ? ACTIVE_WIDTH : other ? OTHER_WIDTH : 1;
        float markerScale = active ? ACTIVE_MARKER : other ? OTHER_MARKER : 1;
        double duration = trajectory.duration();
        if(!check.isUsable()){
            batch.arc(trajectory, List.of(new TrajectoryRenderer.Span(0, duration, bad, bad, alpha, false)), width);
            batch.marker(trajectory.target(), bad, bad, true, alpha, markerScale, false);
        }else if(check.pathHit().isPresent()){
            BlockPos hit = check.pathHit().get();
            double hitTime = TrajectoryRenderer.hitTime(trajectory, hit);
            batch.arc(trajectory, List.of(
                new TrajectoryRenderer.Span(0, hitTime, bad, bad, alpha, false),
                new TrajectoryRenderer.Span(hitTime, duration, core, glow, FAINT * alpha, false)
            ), width);
            batch.cross(trajectory.pointAt(hitTime), bad);
            batch.marker(trajectory.target(), core, glow, false, alpha, markerScale, !other);
        }else{
            batch.arc(trajectory, List.of(new TrajectoryRenderer.Span(0, duration, core, glow, alpha, !other)), width);
            batch.marker(trajectory.target(), core, glow, false, alpha, markerScale, !other);
        }
    }

    /**
     * The colour of one of the Advanced Launch Pad's targets when it shows all of them: each in its own shade of the pad's colour,
     * except the active one, which has the pad's colour itself.
     */
    public static int shade(NeonColor color, int index){
        return switch(index){
            case 1 -> NeonColor.blend(color.core(), color.hot(), 0.55f);
            case 2 -> NeonColor.blend(color.core(), color.glow(), 0.6f);
            case 3 -> NeonColor.blend(color.core(), color.dim(), 0.45f);
            default -> color.core();
        };
    }

    private static boolean isHoldingPad(Player player){
        for(InteractionHand hand : InteractionHand.values()){
            ItemStack stack = player.getItemInHand(hand);
            if(stack.getItem() instanceof BlockItem item && item.getBlock() instanceof LaunchPadBlock)
                return true;
        }
        return false;
    }

    private TrajectoryDisplay(){
    }
}
