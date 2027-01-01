package com.supermartijn642.launchpads.test;

import com.supermartijn642.launchpads.LaunchPads;
import com.supermartijn642.launchpads.block.LaunchPadBlock;
import com.supermartijn642.launchpads.block.LaunchPadBlockEntity;
import com.supermartijn642.launchpads.flight.Flights;
import com.supermartijn642.launchpads.flight.LaunchFlight;
import com.supermartijn642.launchpads.pad.EntityKind;
import com.supermartijn642.launchpads.pad.KindFilters;
import com.supermartijn642.launchpads.pad.TargetMode;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Game tests for the launch velocity (an entity that doesn't steer lands on its target) and the Advanced pad's target modes.
 * Run with {@code gradlew runGameTest}.
 */
public class LaunchPadsGameTests {

    /**
     * How far from the top centre of the target an entity may land.
     */
    private static final double LANDING_TOLERANCE = 0.5;

    @GameTest(structure = "launchpads-test:arena", maxTicks = 300)
    public void cowLandsArc2(GameTestHelper helper){
        this.landingLanes(helper, EntityType.COW, 2);
    }

    @GameTest(structure = "launchpads-test:arena", maxTicks = 300)
    public void cowLandsArc8(GameTestHelper helper){
        this.landingLanes(helper, EntityType.COW, 8);
    }

    @GameTest(structure = "launchpads-test:arena", maxTicks = 300)
    public void cowLandsArc32(GameTestHelper helper){
        this.landingLanes(helper, EntityType.COW, 32);
    }

    @GameTest(structure = "launchpads-test:arena", maxTicks = 300)
    public void itemLandsArc2(GameTestHelper helper){
        this.landingLanes(helper, EntityType.ITEM, 2);
    }

    @GameTest(structure = "launchpads-test:arena", maxTicks = 300)
    public void itemLandsArc8(GameTestHelper helper){
        this.landingLanes(helper, EntityType.ITEM, 8);
    }

    @GameTest(structure = "launchpads-test:arena", maxTicks = 300)
    public void itemLandsArc32(GameTestHelper helper){
        this.landingLanes(helper, EntityType.ITEM, 32);
    }

    /**
     * A minecart's own off-rail speed cap (0.4 blocks per tick) must not slow the launch.
     */
    @GameTest(structure = "launchpads-test:arena", maxTicks = 300)
    public void minecartLandsArc8(GameTestHelper helper){
        this.landingLanes(helper, EntityType.MINECART, 8);
    }

    @GameTest(structure = "launchpads-test:arena", maxTicks = 300)
    public void boatLandsArc8(GameTestHelper helper){
        this.landingLanes(helper, EntityType.OAK_BOAT, 8);
    }

    /**
     * An arrow stuck in a pad is pulled out, and sticks in its target.
     */
    @GameTest(structure = "launchpads-test:arena", maxTicks = 300)
    public void arrowLandsArc2(GameTestHelper helper){
        this.landingLanes(helper, EntityType.ARROW, 2);
    }

    @GameTest(structure = "launchpads-test:arena", maxTicks = 300)
    public void arrowLandsArc32(GameTestHelper helper){
        this.landingLanes(helper, EntityType.ARROW, 32);
    }

    @GameTest(structure = "launchpads-test:arena", maxTicks = 300)
    public void spectralArrowLandsArc8(GameTestHelper helper){
        this.landingLanes(helper, EntityType.SPECTRAL_ARROW, 8);
    }

    @GameTest(structure = "launchpads-test:arena", maxTicks = 300)
    public void tridentLandsArc8(GameTestHelper helper){
        this.landingLanes(helper, EntityType.TRIDENT, 8);
    }

    @GameTest(structure = "launchpads-test:long", maxTicks = 400)
    public void advancedLandsAt96Arc2(GameTestHelper helper){
        this.longLanes(helper, 2);
    }

    @GameTest(structure = "launchpads-test:long", maxTicks = 400)
    public void advancedLandsAt96Arc64(GameTestHelper helper){
        this.longLanes(helper, 64);
    }

    /**
     * Nine lanes on a Launch Pad: 4, 16 and 32 blocks across, each 16 down, level and 16 up.
     */
    private void landingLanes(GameTestHelper helper, EntityType<?> type, int arc){
        int[] distances = {4, 16, 32};
        int[] heights = {-16, 0, 16};
        List<Lane> lanes = new ArrayList<>();
        int z = 1;
        for(int distance : distances){
            for(int height : heights){
                lanes.add(this.lane(helper, LaunchPads.launch_pad, new BlockPos(1, 17, z), new BlockPos(1 + distance, 17 + height, z), arc, type));
                z += 3;
            }
        }
        this.awaitLandings(helper, lanes);
    }

    /**
     * A cow, an item and an arrow on Advanced Launch Pads, 96 blocks across.
     */
    private void longLanes(GameTestHelper helper, int arc){
        List<Lane> lanes = new ArrayList<>();
        lanes.add(this.lane(helper, LaunchPads.advanced_launch_pad, new BlockPos(1, 2, 1), new BlockPos(97, 2, 1), arc, EntityType.COW));
        lanes.add(this.lane(helper, LaunchPads.advanced_launch_pad, new BlockPos(1, 2, 4), new BlockPos(97, 2, 4), arc, EntityType.ITEM));
        lanes.add(this.lane(helper, LaunchPads.advanced_launch_pad, new BlockPos(1, 2, 7), new BlockPos(97, 2, 7), arc, EntityType.ARROW));
        this.awaitLandings(helper, lanes);
    }

    private Lane lane(GameTestHelper helper, LaunchPadBlock block, BlockPos padPos, BlockPos targetPos, int arc, EntityType<?> type){
        LaunchPadBlockEntity pad = TestPads.placePad(helper, block, padPos, arc, targetPos);
        EntityKind kind = type == EntityType.ITEM ? EntityKind.ITEMS : type == EntityType.COW ? EntityKind.ANIMALS : EntityKind.OTHER;
        pad.setFilters(0, KindFilters.DEFAULT.withKind(EntityKind.PLAYERS, false).withKind(kind, true));
        Entity entity = type == EntityType.ITEM ? this.dropItem(helper, Items.STONE, padPos) : helper.spawn(type, Vec3.atBottomCenterOf(padPos).add(0, 0.5, 0));
        Vec3 target = Vec3.atBottomCenterOf(helper.absolutePos(targetPos).above());
        return new Lane(entity, target, "%s from %s to %s, arc %s".formatted(type.toShortString(), padPos.toShortString(), targetPos.toShortString(), arc));
    }

    private void awaitLandings(GameTestHelper helper, List<Lane> lanes){
        helper.onEachTick(() -> {
            boolean done = true;
            for(Lane lane : lanes){
                lane.tick(helper);
                done &= lane.landed;
            }
            if(done)
                helper.succeed();
        });
    }

    private static class Lane {

        final Entity entity;
        final Vec3 target;
        final String description;
        boolean launched, landed;

        Lane(Entity entity, Vec3 target, String description){
            this.entity = entity;
            this.target = target;
            this.description = description;
        }

        void tick(GameTestHelper helper){
            if(this.landed)
                return;
            if(this.entity.isRemoved())
                helper.fail(Component.literal("Entity was removed: " + this.description));
            boolean flying = Flights.isFlying(this.entity);
            if(flying){
                this.launched = true;
                return;
            }
            if(!this.launched)
                return;
            this.landed = true;
            Vec3 position = this.entity.position();
            double horizontal = Math.sqrt(Math.pow(position.x - this.target.x, 2) + Math.pow(position.z - this.target.z, 2));
            double vertical = Math.abs(position.y - this.target.y);
            if(horizontal > LANDING_TOLERANCE || vertical > LANDING_TOLERANCE)
                helper.fail(Component.literal("Landed %.2f across and %.2f up or down from the target: %s".formatted(horizontal, vertical, this.description)));
        }
    }

    /**
     * Cycle goes through the saved targets in order and skips one that has nothing to land on.
     */
    @GameTest(structure = "launchpads-test:modes", maxTicks = 400)
    public void cycleSkipsUnusable(GameTestHelper helper){
        Scheduler scheduler = new Scheduler(helper);
        LaunchPadBlockEntity pad = this.modesPad(helper, TargetMode.CYCLE, 3);
        helper.setBlock(targetPos(1), Blocks.AIR);
        scheduler.after(45, () -> this.launchSequence(helper, scheduler, pad, List.of(Items.STONE, Items.STONE, Items.STONE), List.of(0, 2, 0)));
    }

    /**
     * Random only picks saved targets that can be used.
     */
    @GameTest(structure = "launchpads-test:modes", maxTicks = 600)
    public void randomPicksUsable(GameTestHelper helper){
        Scheduler scheduler = new Scheduler(helper);
        LaunchPadBlockEntity pad = this.modesPad(helper, TargetMode.RANDOM, 4);
        helper.setBlock(targetPos(3), Blocks.AIR);
        scheduler.after(45, () -> {
            List<Item> items = List.of(Items.STONE, Items.STONE, Items.STONE, Items.STONE, Items.STONE, Items.STONE);
            this.launchSequence(helper, scheduler, pad, items, null, targets -> {
                for(int target : targets){
                    if(target == 3)
                        helper.fail(Component.literal("Random launched to a target with nothing to land on"));
                }
                helper.succeed();
            });
        });
    }

    /**
     * Sort by filter sends each item to the first target whose filters take it, and doesn't launch items no target takes.
     */
    @GameTest(structure = "launchpads-test:modes", maxTicks = 400)
    public void sortByFilter(GameTestHelper helper){
        Scheduler scheduler = new Scheduler(helper);
        LaunchPadBlockEntity pad = this.modesPad(helper, TargetMode.SORT_BY_FILTER, 2);
        this.filterStoneAndDirt(pad);
        scheduler.after(5, () -> this.launchSequence(helper, scheduler, pad, List.of(Items.DIRT, Items.STONE), List.of(1, 0), targets -> this.expectWaiting(helper, scheduler, Items.GOLD_INGOT, "An item no filter takes was launched")));
    }

    /**
     * Random only picks targets whose filters take the item, and doesn't launch items no target takes.
     */
    @GameTest(structure = "launchpads-test:modes", maxTicks = 600)
    public void randomUsesFilters(GameTestHelper helper){
        Scheduler scheduler = new Scheduler(helper);
        LaunchPadBlockEntity pad = this.modesPad(helper, TargetMode.RANDOM, 2);
        this.filterStoneAndDirt(pad);
        List<Item> items = List.of(Items.DIRT, Items.STONE, Items.STONE, Items.DIRT, Items.DIRT, Items.STONE);
        scheduler.after(5, () -> this.launchSequence(helper, scheduler, pad, items, List.of(1, 0, 0, 1, 1, 0), targets -> this.expectWaiting(helper, scheduler, Items.GOLD_INGOT, "An item no filter takes was launched")));
    }

    /**
     * Round trip skips targets whose filters don't take the entity.
     */
    @GameTest(structure = "launchpads-test:modes", maxTicks = 400)
    public void roundTripUsesFilters(GameTestHelper helper){
        Scheduler scheduler = new Scheduler(helper);
        LaunchPadBlockEntity pad = this.modesPad(helper, TargetMode.ROUND_TRIP, 2);
        this.filterStoneAndDirt(pad);
        pad.setFilters(1, pad.getData().target(1).filters().withKind(EntityKind.PLAYERS, true));
        scheduler.after(5, () -> this.launchSequence(helper, scheduler, pad, List.of(Items.DIRT, Items.STONE), List.of(1, 0), targets -> {
            // A mock player isn't in the level, so the pad can't launch it
            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            helper.assertValueEqual(pad.nextTarget(player), helper.absolutePos(targetPos(1)), Component.literal("next target of a player the first target doesn't take"));
            helper.succeed();
        }));
    }

    /**
     * Cycle skips targets whose filters don't take the item, and doesn't launch items no target takes.
     */
    @GameTest(structure = "launchpads-test:modes", maxTicks = 400)
    public void cycleUsesFilters(GameTestHelper helper){
        Scheduler scheduler = new Scheduler(helper);
        LaunchPadBlockEntity pad = this.modesPad(helper, TargetMode.CYCLE, 2);
        this.filterStoneAndDirt(pad);
        List<Item> items = List.of(Items.DIRT, Items.STONE, Items.STONE, Items.DIRT);
        scheduler.after(5, () -> this.launchSequence(helper, scheduler, pad, items, List.of(1, 0, 0, 1), targets -> this.expectWaiting(helper, scheduler, Items.GOLD_INGOT, "An item no filter takes was launched")));
    }

    /**
     * Signal strength launches to another target when the picked one doesn't take the item, and keeps the picked one active.
     */
    @GameTest(structure = "launchpads-test:modes", maxTicks = 400)
    public void signalStrengthUsesFilters(GameTestHelper helper){
        Scheduler scheduler = new Scheduler(helper);
        LaunchPadBlockEntity pad = this.modesPad(helper, TargetMode.SIGNAL_STRENGTH_PICKS, 2);
        this.filterStoneAndDirt(pad);
        scheduler.after(5, () -> this.launchSequence(helper, scheduler, pad, List.of(Items.DIRT), List.of(1), targets -> {
            helper.assertValueEqual(pad.getData().activeTarget(), 0, Component.literal("active target after launching to the second target"));
            this.expectWaiting(helper, scheduler, Items.GOLD_INGOT, "An item no filter takes was launched");
        }));
    }

    /**
     * In Manual only the filters of the active target count, also when another target takes the item.
     */
    @GameTest(structure = "launchpads-test:modes", maxTicks = 400)
    public void manualUsesActiveFilters(GameTestHelper helper){
        Scheduler scheduler = new Scheduler(helper);
        LaunchPadBlockEntity pad = this.modesPad(helper, TargetMode.MANUAL, 2);
        this.filterStoneAndDirt(pad);
        scheduler.after(5, () -> this.launchSequence(helper, scheduler, pad, List.of(Items.STONE), List.of(0), targets -> this.expectWaiting(helper, scheduler, Items.DIRT, "An item the active target doesn't take was launched")));
    }

    /**
     * Signal strength picks maps 1-15 over the saved targets.
     */
    @GameTest(structure = "launchpads-test:modes", maxTicks = 100)
    public void signalStrengthPicks(GameTestHelper helper){
        Scheduler scheduler = new Scheduler(helper);
        LaunchPadBlockEntity pad = this.modesPad(helper, TargetMode.SIGNAL_STRENGTH_PICKS, 3);
        int[][] steps = {{1, 0}, {5, 0}, {6, 1}, {10, 1}, {11, 2}, {15, 2}};
        scheduler.after(5, () -> this.signalSteps(helper, scheduler, pad, steps, 0));
    }

    private void signalSteps(GameTestHelper helper, Scheduler scheduler, LaunchPadBlockEntity pad, int[][] steps, int index){
        if(index == steps.length){
            helper.succeed();
            return;
        }
        pad.onSignal(steps[index][0]);
        scheduler.after(2, () -> {
            helper.assertValueEqual(pad.getData().activeTarget(), steps[index][1], Component.literal("active target at signal " + steps[index][0]));
            this.signalSteps(helper, scheduler, pad, steps, index + 1);
        });
    }

    /**
     * Pulse cycles picks the next usable target on each pulse.
     */
    @GameTest(structure = "launchpads-test:modes", maxTicks = 100)
    public void pulseCycles(GameTestHelper helper){
        Scheduler scheduler = new Scheduler(helper);
        LaunchPadBlockEntity pad = this.modesPad(helper, TargetMode.PULSE_CYCLES, 3);
        helper.setBlock(targetPos(1), Blocks.AIR);
        scheduler.after(45, () -> pad.onSignal(15));
        scheduler.after(47, () -> {
            helper.assertValueEqual(pad.getData().activeTarget(), 2, Component.literal("active target after the first pulse"));
            pad.onSignal(0);
        });
        scheduler.after(49, () -> pad.onSignal(15));
        scheduler.after(51, () -> {
            helper.assertValueEqual(pad.getData().activeTarget(), 0, Component.literal("active target after the second pulse"));
            helper.succeed();
        });
    }

    /**
     * In Manual a pad whose active target can't be used isn't ready and doesn't launch.
     */
    @GameTest(structure = "launchpads-test:modes", maxTicks = 100)
    public void manualUnusableDoesNotLaunch(GameTestHelper helper){
        Scheduler scheduler = new Scheduler(helper);
        LaunchPadBlockEntity pad = this.modesPad(helper, TargetMode.MANUAL, 2);
        helper.setBlock(targetPos(0), Blocks.AIR);
        scheduler.after(45, () -> {
            helper.assertTrue(!pad.isReady(), Component.literal("The pad is ready with an unusable active target"));
            Entity item = this.dropItem(helper, Items.STONE, PAD);
            scheduler.after(20, () -> {
                helper.assertTrue(!Flights.isFlying(item) && item.getBlockX() == helper.absolutePos(PAD).getX(), Component.literal("The pad launched to an unusable target"));
                helper.succeed();
            });
        });
    }

    private static final BlockPos PAD = new BlockPos(5, 1, 5);

    /**
     * The four targets of the modes structure, 4 blocks from the pad in each direction.
     */
    private static BlockPos targetPos(int index){
        return switch(index){
            case 0 -> new BlockPos(9, 1, 5);
            case 1 -> new BlockPos(5, 1, 9);
            case 2 -> new BlockPos(1, 1, 5);
            default -> new BlockPos(5, 1, 1);
        };
    }

    private LaunchPadBlockEntity modesPad(GameTestHelper helper, TargetMode mode, int targets){
        BlockPos[] positions = new BlockPos[targets];
        for(int i = 0; i < targets; i++)
            positions[i] = targetPos(i);
        LaunchPadBlockEntity pad = TestPads.placePad(helper, LaunchPads.advanced_launch_pad, PAD, 2, positions);
        for(int i = 0; i < targets; i++)
            pad.setFilters(i, KindFilters.DEFAULT.withKind(EntityKind.PLAYERS, false).withKind(EntityKind.ITEMS, true));
        pad.setTargetMode(mode);
        return pad;
    }

    private void filterStoneAndDirt(LaunchPadBlockEntity pad){
        KindFilters items = pad.getData().target(0).filters();
        pad.setFilters(0, items.withItems(items.items().withAdded(new ItemStack(Items.STONE))));
        pad.setFilters(1, items.withItems(items.items().withAdded(new ItemStack(Items.DIRT))));
    }

    private void expectWaiting(GameTestHelper helper, Scheduler scheduler, Item item, String message){
        Entity entity = this.dropItem(helper, item, PAD);
        scheduler.after(40, () -> {
            helper.assertTrue(!Flights.isFlying(entity) && entity.getBlockX() == helper.absolutePos(PAD).getX() && entity.getBlockZ() == helper.absolutePos(PAD).getZ(), Component.literal(message));
            helper.succeed();
        });
    }

    private void launchSequence(GameTestHelper helper, Scheduler scheduler, LaunchPadBlockEntity pad, List<Item> items, List<Integer> expected){
        this.launchSequence(helper, scheduler, pad, items, expected, targets -> helper.succeed());
    }

    /**
     * Drops the items on the pad one at a time, each after the previous one was launched, and collects the index of the
     * target each one was launched to.
     */
    private void launchSequence(GameTestHelper helper, Scheduler scheduler, LaunchPadBlockEntity pad, List<Item> items, List<Integer> expected, Consumer<List<Integer>> done){
        List<Integer> targets = new ArrayList<>();
        this.launchNext(helper, scheduler, pad, items, expected, targets, done);
    }

    private void launchNext(GameTestHelper helper, Scheduler scheduler, LaunchPadBlockEntity pad, List<Item> items, List<Integer> expected, List<Integer> targets, Consumer<List<Integer>> done){
        if(targets.size() == items.size()){
            done.accept(targets);
            return;
        }
        Entity item = this.dropItem(helper, items.get(targets.size()), PAD);
        scheduler.until(() -> {
            LaunchFlight flight = Flights.get(item);
            if(flight == null)
                return false;
            int target = this.targetIndex(helper, pad, flight.trajectory.target());
            int index = targets.size();
            if(expected != null && target != expected.get(index))
                helper.fail(Component.literal("Item %s went to target %s instead of %s (%s)".formatted(index + 1, target + 1, expected.get(index) + 1, items.get(index))));
            targets.add(target);
            // Let the item leave the pad before the next one
            scheduler.after(3, () -> this.launchNext(helper, scheduler, pad, items, expected, targets, done));
            return true;
        });
    }

    private int targetIndex(GameTestHelper helper, LaunchPadBlockEntity pad, Vec3 target){
        BlockPos block = BlockPos.containing(target.x, target.y - 0.5, target.z);
        for(int i = 0; i < pad.getPadType().targets(); i++){
            if(helper.absolutePos(targetPos(i)).equals(block))
                return i;
        }
        helper.fail(Component.literal("Launched to an unknown target " + block.toShortString()));
        return -1;
    }

    private Entity dropItem(GameTestHelper helper, Item item, BlockPos pad){
        Entity entity = helper.spawnItem(item, Vec3.atBottomCenterOf(pad).add(0, 0.5, 0));
        entity.setDeltaMovement(Vec3.ZERO);
        return entity;
    }
}
