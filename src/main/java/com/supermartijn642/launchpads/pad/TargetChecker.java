package com.supermartijn642.launchpads.pad;

import com.supermartijn642.launchpads.flight.Trajectory;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/**
 * Checks whether a target can be used and what the path along the arc hits.
 */
public final class TargetChecker {

    /**
     * Width of the box that must fit above a target, and of the box moved along the arc.
     */
    public static final double BOX_WIDTH = 0.6;
    public static final double PATH_BOX_HEIGHT = 1.8;
    /**
     * Room needed above a target: 2 blocks, or 1 when only items can be sent there.
     */
    public static final double ROOM_HEIGHT = 2, ITEM_ROOM_HEIGHT = 1;
    /**
     * Distance between two boxes of the path check, in blocks along the arc.
     */
    private static final double PATH_STEP = 0.5;
    private static final int MAX_PATH_SAMPLES = 2048;
    private static final double LIFT = 0.01;

    /**
     * The height an entity lands at on top of the given block, or {@code null} when it can't be stood on.
     */
    public static @Nullable Double landingTop(BlockGetter level, BlockPos pos){
        BlockState state = level.getBlockState(pos);
        VoxelShape shape = state.getCollisionShape(level, pos, CollisionContext.empty());
        if(!shape.isEmpty())
            return pos.getY() + shape.max(Direction.Axis.Y);
        FluidState fluid = state.getFluidState();
        if(fluid.is(FluidTags.WATER))
            return pos.getY() + (double)fluid.getHeight(level, pos);
        return null;
    }

    /**
     * The point an entity flies to for the given target block.
     */
    public static @Nullable Vec3 landingPoint(BlockGetter level, BlockPos pos){
        Double top = landingTop(level, pos);
        return top == null ? null : new Vec3(pos.getX() + 0.5, top, pos.getZ() + 0.5);
    }

    public static double horizontalDistance(BlockPos pad, BlockPos target){
        double dx = target.getX() - pad.getX(), dz = target.getZ() - pad.getZ();
        return Math.sqrt(dx * dx + dz * dz);
    }

    /**
     * The checks that don't need the target's chunk: dimension and range.
     * @return the failed check, or {@code null} when both pass
     */
    public static @Nullable TargetCheck checkPlacement(Level level, BlockPos pad, PadType type, GlobalPos target){
        if(!target.dimension().equals(level.dimension()))
            return TargetCheck.of(TargetCheck.Status.OTHER_DIMENSION, 0, Double.NaN);
        double distance = horizontalDistance(pad, target.pos());
        if(distance > type.range() || Math.abs(target.pos().getY() - pad.getY()) > type.verticalRange())
            return TargetCheck.of(TargetCheck.Status.OUT_OF_RANGE, (int)Math.ceil(distance), Double.NaN);
        return null;
    }

    /**
     * Checks a target of a pad.
     * @param last the last result for this target, used when the target's chunk isn't loaded
     */
    public static TargetCheck check(Level level, BlockPos pad, PadType type, TargetSlot slot, @Nullable TargetCheck last){
        if(slot.pos().isEmpty())
            return TargetCheck.NO_TARGET;
        GlobalPos target = slot.pos().get();
        TargetCheck placement = checkPlacement(level, pad, type, target);
        if(placement != null)
            return placement;
        int distance = (int)Math.ceil(horizontalDistance(pad, target.pos()));
        if(!level.isLoaded(target.pos())){
            if(last == null || last.status() == TargetCheck.Status.NO_TARGET || last.status() == TargetCheck.Status.OTHER_DIMENSION || last.status() == TargetCheck.Status.OUT_OF_RANGE)
                return new TargetCheck(TargetCheck.Status.USABLE, distance, true, Optional.empty(), Blocks.AIR, Double.NaN);
            return last.withUnloaded(true);
        }
        Double top = landingTop(level, target.pos());
        if(top == null)
            return TargetCheck.of(TargetCheck.Status.NOTHING_TO_LAND_ON, distance, Double.NaN);
        if(hasLava(level, target.pos(), top))
            return TargetCheck.of(TargetCheck.Status.NOTHING_TO_LAND_ON, distance, top);
        double room = slot.filters().onlyItems() ? ITEM_ROOM_HEIGHT : ROOM_HEIGHT;
        if(!hasRoom(level, target.pos(), top, BOX_WIDTH, room))
            return TargetCheck.of(TargetCheck.Status.NO_ROOM, distance, top);
        return TargetCheck.of(TargetCheck.Status.USABLE, distance, top);
    }

    /**
     * Whether an entity landing on a target block would end up in lava: the block holds it, or it covers the block.
     */
    private static boolean hasLava(BlockGetter level, BlockPos target, double top){
        return level.getFluidState(target).is(FluidTags.LAVA)
            || level.getFluidState(BlockPos.containing(target.getX() + 0.5, top + LIFT, target.getZ() + 0.5)).is(FluidTags.LAVA);
    }

    /**
     * Whether a box of the given size fits on top of a target block.
     */
    public static boolean hasRoom(Level level, BlockPos target, double top, double width, double height){
        double x = target.getX() + 0.5, z = target.getZ() + 0.5;
        AABB box = new AABB(x - width / 2, top + LIFT, z - width / 2, x + width / 2, top + LIFT + height, z + width / 2);
        return level.noBlockCollision(null, box);
    }

    /**
     * A block the path hits and the flight time at which the box first touches it.
     */
    public record PathHit(BlockPos pos, double time) {
    }

    /**
     * Moves a player-sized box along the arc and finds the first block it hits. Parts in unloaded chunks are skipped.
     */
    public static Optional<BlockPos> findPathHit(Level level, Trajectory trajectory){
        return findFirstHit(level, trajectory).map(PathHit::pos);
    }

    /**
     * Like {@link #findPathHit(Level, Trajectory)}, with the time of the hit.
     */
    public static Optional<PathHit> findFirstHit(Level level, Trajectory trajectory){
        double speed = Math.sqrt(trajectory.maxSpeedSqr());
        int samples = (int)Math.min(Math.ceil(trajectory.duration() * speed / PATH_STEP), MAX_PATH_SAMPLES);
        samples = Math.max(samples, 1);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for(int i = 0; i <= samples; i++){
            double time = trajectory.duration() * i / samples;
            Vec3 point = trajectory.pointAt(time);
            AABB box = new AABB(point.x - BOX_WIDTH / 2, point.y + LIFT, point.z - BOX_WIDTH / 2, point.x + BOX_WIDTH / 2, point.y + LIFT + PATH_BOX_HEIGHT, point.z + BOX_WIDTH / 2);
            VoxelShape boxShape = Shapes.create(box);
            for(int x = (int)Math.floor(box.minX); x <= (int)Math.floor(box.maxX); x++){
                for(int y = (int)Math.floor(box.minY); y <= (int)Math.floor(box.maxY); y++){
                    for(int z = (int)Math.floor(box.minZ); z <= (int)Math.floor(box.maxZ); z++){
                        pos.set(x, y, z);
                        if(!level.isLoaded(pos))
                            continue;
                        BlockState state = level.getBlockState(pos);
                        if(state.isAir())
                            continue;
                        VoxelShape shape = state.getCollisionShape(level, pos, CollisionContext.empty());
                        if(!shape.isEmpty() && Shapes.joinIsNotEmpty(shape.move(x, y, z), boxShape, BooleanOp.AND))
                            return Optional.of(new PathHit(pos.immutable(), time));
                    }
                }
            }
        }
        return Optional.empty();
    }

    private TargetChecker(){
    }
}
