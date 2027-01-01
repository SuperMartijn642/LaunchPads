package com.supermartijn642.launchpads.test;

import com.mojang.serialization.DynamicOps;
import com.supermartijn642.core.CoreSide;
import com.supermartijn642.core.network.PacketContext;
import com.supermartijn642.launchpads.LaunchPads;
import com.supermartijn642.launchpads.LaunchPadsComponents;
import com.supermartijn642.launchpads.LaunchPadsConfig;
import com.supermartijn642.launchpads.LaunchPadsTags;
import com.supermartijn642.launchpads.block.LaunchPadBlock;
import com.supermartijn642.launchpads.block.LaunchPadBlockEntity;
import com.supermartijn642.launchpads.flight.Flights;
import com.supermartijn642.launchpads.packets.PacketSetPowerMode;
import com.supermartijn642.launchpads.packets.PacketSetTarget;
import com.supermartijn642.launchpads.pad.*;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.server.ServerLifecycleHooks;
import net.minecraftforge.server.permission.PermissionAPI;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Game tests for which entities a pad launches (kind toggles, filter lists, the never-launched tag, liquids), group launch,
 * chain delay, stopping after landing, teleporting during a flight, the power modes and the comparator, and a broken pad keeping its settings.
 * Run with {@code gradlew runGameTestServer}.
 */
public class LaunchPadsBehaviourTests {

    private static final BlockPos PAD = new BlockPos(5, 1, 5);
    private static final BlockPos TARGET = new BlockPos(9, 1, 5);
    private static final BlockPos POWER = new BlockPos(4, 1, 5);
    /**
     * How many ticks an entity on a pad gets to be launched.
     */
    private static final int LAUNCH_WINDOW = 30;
    private static final KindFilters NO_KINDS = KindFilters.DEFAULT.withKind(EntityKind.PLAYERS, false);

    @GameTest(structure = "launchpads-test:modes", maxTicks = 200)
    public void animalsToggle(GameTestHelper helper){
        this.kindToggle(helper, EntityKind.ANIMALS, pos -> helper.spawnWithNoFreeWill(EntityType.COW, pos));
    }

    @GameTest(structure = "launchpads-test:modes", maxTicks = 200)
    public void monstersToggle(GameTestHelper helper){
        this.kindToggle(helper, EntityKind.MONSTERS, pos -> helper.spawnWithNoFreeWill(EntityType.ZOMBIE, pos));
    }

    @GameTest(structure = "launchpads-test:modes", maxTicks = 200)
    public void itemsToggle(GameTestHelper helper){
        this.kindToggle(helper, EntityKind.ITEMS, pos -> this.dropItem(helper, Items.STONE, pos));
    }

    @GameTest(structure = "launchpads-test:modes", maxTicks = 200)
    public void experienceToggle(GameTestHelper helper){
        this.kindToggle(helper, EntityKind.ITEMS, pos -> this.spawnOrb(helper, pos));
    }

    @GameTest(structure = "launchpads-test:modes", maxTicks = 200)
    public void otherToggle(GameTestHelper helper){
        this.kindToggle(helper, EntityKind.OTHER, pos -> helper.spawn(EntityType.MINECART, pos));
    }

    @GameTest(structure = "launchpads-test:modes", maxTicks = 200)
    public void arrowsToggle(GameTestHelper helper){
        this.kindToggle(helper, EntityKind.OTHER, pos -> helper.spawn(EntityType.ARROW, pos));
    }

    /**
     * With every kind but this one on, the entity stays on the pad; with only this kind on, it's launched.
     */
    private void kindToggle(GameTestHelper helper, EntityKind kind, Function<Vec3,Entity> spawn){
        Scheduler scheduler = new Scheduler(helper);
        LaunchPadBlockEntity pad = TestPads.placePad(helper, LaunchPads.launch_pad, PAD, 2, TARGET);
        KindFilters allButThis = NO_KINDS;
        for(EntityKind other : EntityKind.values()){
            if(other != kind && other != EntityKind.PLAYERS)
                allButThis = allButThis.withKind(other, true);
        }
        pad.setFilters(0, allButThis);
        String name = kind.getSerializedName();
        this.expect(helper, scheduler, spawn.apply(onPad(PAD)), false, "With " + name + " off, the entity", () -> {
            pad.setFilters(0, NO_KINDS.withKind(kind, true));
            this.expect(helper, scheduler, spawn.apply(onPad(PAD)), true, "With " + name + " on, the entity", helper::succeed);
        });
    }

    /**
     * An empty list launches every mob or item, whether it's an allow or a deny list; a list launches only what it allows.
     */
    @GameTest(structure = "launchpads-test:modes", maxTicks = 600)
    public void filterLists(GameTestHelper helper){
        Scheduler scheduler = new Scheduler(helper);
        LaunchPadBlockEntity pad = TestPads.placePad(helper, LaunchPads.launch_pad, PAD, 2, TARGET);
        KindFilters base = NO_KINDS.withKind(EntityKind.ANIMALS, true).withKind(EntityKind.ITEMS, true);
        Function<Vec3,Entity> cow = pos -> helper.spawnWithNoFreeWill(EntityType.COW, pos);
        Function<Vec3,Entity> stone = pos -> this.dropItem(helper, Items.STONE, pos);
        Function<Vec3,Entity> orb = pos -> this.spawnOrb(helper, pos);
        List<FilterStep> steps = List.of(
            new FilterStep("empty allow list, cow", base, cow, true),
            new FilterStep("empty deny list, cow", base.withAnimals(new MobFilter(true, List.of())), cow, true),
            new FilterStep("allow list [pig], cow", base.withAnimals(new MobFilter(false, List.of(id(EntityType.PIG)))), cow, false),
            new FilterStep("deny list [cow], cow", base.withAnimals(new MobFilter(true, List.of(id(EntityType.COW)))), cow, false),
            new FilterStep("allow list [cow], cow", base.withAnimals(new MobFilter(false, List.of(id(EntityType.COW)))), cow, true),
            new FilterStep("empty deny list, stone", base.withItems(ItemFilter.EMPTY.withDeny(true)), stone, true),
            new FilterStep("allow list [dirt], stone", base.withItems(ItemFilter.EMPTY.withAdded(new ItemStack(Items.DIRT))), stone, false),
            new FilterStep("deny list [stone], stone", base.withItems(ItemFilter.EMPTY.withAdded(new ItemStack(Items.STONE)).withDeny(true)), stone, false),
            new FilterStep("deny list [dirt], stone", base.withItems(ItemFilter.EMPTY.withAdded(new ItemStack(Items.DIRT)).withDeny(true)), stone, true),
            new FilterStep("allow list [dirt], XP orb", base.withItems(ItemFilter.EMPTY.withAdded(new ItemStack(Items.DIRT))), orb, false),
            new FilterStep("deny list [dirt], XP orb", base.withItems(ItemFilter.EMPTY.withAdded(new ItemStack(Items.DIRT)).withDeny(true)), orb, true)
        );
        this.filterSteps(helper, scheduler, pad, steps, 0);
    }

    private record FilterStep(String description, KindFilters filters, Function<Vec3,Entity> spawn, boolean launches) {
    }

    private void filterSteps(GameTestHelper helper, Scheduler scheduler, LaunchPadBlockEntity pad, List<FilterStep> steps, int index){
        if(index == steps.size()){
            helper.succeed();
            return;
        }
        FilterStep step = steps.get(index);
        pad.setFilters(0, step.filters());
        this.expect(helper, scheduler, step.spawn().apply(onPad(PAD)), step.launches(), step.description() + ":",
            () -> this.filterSteps(helper, scheduler, pad, steps, index + 1));
    }

    /**
     * Bosses, shulkers and decoration entities are in the never-launched tag, and an entity in water isn't launched.
     */
    @GameTest(structure = "launchpads-test:modes", maxTicks = 200)
    public void neverLaunched(GameTestHelper helper){
        for(EntityType<?> type : List.of(EntityType.ENDER_DRAGON, EntityType.WITHER, EntityType.SHULKER, EntityType.ITEM_FRAME,
            EntityType.GLOW_ITEM_FRAME, EntityType.PAINTING, EntityType.LEASH_KNOT, EntityType.END_CRYSTAL, EntityType.MARKER,
            EntityType.INTERACTION, EntityType.AREA_EFFECT_CLOUD, EntityType.BLOCK_DISPLAY, EntityType.ITEM_DISPLAY, EntityType.TEXT_DISPLAY))
            this.assertTrue(helper, type.builtInRegistryHolder().is(LaunchPadsTags.NEVER_LAUNCHED), id(type) + " isn't in the never_launched tag");
        for(EntityType<?> type : List.of(EntityType.COW, EntityType.ZOMBIE, EntityType.ITEM, EntityType.MINECART, EntityType.ARMOR_STAND))
            this.assertTrue(helper, !type.builtInRegistryHolder().is(LaunchPadsTags.NEVER_LAUNCHED), id(type) + " is in the never_launched tag");

        Scheduler scheduler = new Scheduler(helper);
        LaunchPadBlockEntity pad = TestPads.placePad(helper, LaunchPads.launch_pad, PAD, 2, TARGET);
        pad.setFilters(0, NO_KINDS.withKind(EntityKind.ANIMALS, true));
        helper.setBlock(PAD, helper.getBlockState(PAD).setValue(LaunchPadBlock.WATERLOGGED, true));
        Entity cow = helper.spawnWithNoFreeWill(EntityType.COW, onPad(PAD));
        this.expect(helper, scheduler, cow, false, "A cow in water", () -> {
            helper.setBlock(PAD, helper.getBlockState(PAD).setValue(LaunchPadBlock.WATERLOGGED, false));
            this.expect(helper, scheduler, helper.spawnWithNoFreeWill(EntityType.COW, onPad(PAD)), true, "A cow out of water", helper::succeed);
        });
    }

    /**
     * Group launch defaults the delay to 1 second, launches at most the configured number of entities together and launches
     * the rest after another countdown.
     */
    @GameTest(structure = "launchpads-test:modes", maxTicks = 300)
    public void groupLaunch(GameTestHelper helper){
        Scheduler scheduler = new Scheduler(helper);
        LaunchPadBlockEntity pad = TestPads.placePad(helper, LaunchPads.advanced_launch_pad, PAD, 2, TARGET);
        pad.setFilters(0, NO_KINDS.withKind(EntityKind.ITEMS, true));
        pad.setGroupLaunch(true);
        this.assertValueEqual(helper, pad.getData().launchDelay(), 2, "launch delay after turning on group launch");

        List<Item> types = List.of(Items.STONE, Items.DIRT, Items.COBBLESTONE, Items.SAND, Items.GRAVEL, Items.OAK_LOG, Items.OAK_PLANKS,
            Items.GLASS, Items.IRON_INGOT, Items.GOLD_INGOT, Items.DIAMOND, Items.EMERALD, Items.COAL, Items.REDSTONE, Items.LAPIS_LAZULI,
            Items.STICK, Items.BONE, Items.STRING, Items.FEATHER, Items.FLINT);
        List<Entity> items = new ArrayList<>();
        for(Item type : types)
            items.add(this.dropItem(helper, type, onPad(PAD)));
        int spawned = scheduler.now();
        Map<Entity,Integer> launched = new HashMap<>();
        scheduler.until(() -> {
            for(Entity item : items){
                if(!launched.containsKey(item) && Flights.isFlying(item))
                    launched.put(item, scheduler.now());
            }
            if(launched.size() < items.size())
                return false;
            Map<Integer,Integer> perTick = new HashMap<>();
            launched.values().forEach(tick -> perTick.merge(tick, 1, Integer::sum));
            int max = LaunchPadsConfig.groupLaunchMaxEntities.get();
            int first = launched.values().stream().min(Integer::compare).orElseThrow();
            this.assertTrue(helper, perTick.values().stream().allMatch(count -> count <= max), "More than %s items launched together: %s".formatted(max, perTick));
            this.assertValueEqual(helper, perTick.get(first), Math.min(max, items.size()), "items in the first group");
            this.assertTrue(helper, first - spawned >= 20, "The first group launched %s ticks after the items were dropped, before the 1 second delay".formatted(first - spawned));
            helper.succeed();
            return true;
        });
    }

    /**
     * An entity that lands on a pad isn't launched again for the chain delay, then is.
     */
    @GameTest(structure = "launchpads-test:modes", maxTicks = 200)
    public void chainDelay(GameTestHelper helper){
        Scheduler scheduler = new Scheduler(helper);
        BlockPos first = new BlockPos(1, 1, 5);
        LaunchPadBlockEntity padA = TestPads.placePad(helper, LaunchPads.launch_pad, first, 2, PAD);
        padA.setFilters(0, NO_KINDS.withKind(EntityKind.ITEMS, true));
        LaunchPadBlockEntity padB = TestPads.placePad(helper, LaunchPads.launch_pad, PAD, 2, TARGET);
        padB.setFilters(0, NO_KINDS.withKind(EntityKind.ITEMS, true));
        Entity item = this.dropItem(helper, Items.STONE, onPad(first));
        int[] phase = {0}, landed = {-1};
        scheduler.until(() -> {
            boolean flying = Flights.isFlying(item);
            if(phase[0] == 0 && flying)
                phase[0] = 1;
            else if(phase[0] == 1 && !flying){
                this.assertValueEqual(helper, item.blockPosition(), helper.absolutePos(PAD), "where the item landed from the first pad");
                landed[0] = scheduler.now();
                phase[0] = 2;
            }else if(phase[0] == 2 && flying){
                int gap = scheduler.now() - landed[0];
                long delay = LaunchPadsConfig.chainDelayTicks.get();
                this.assertTrue(helper, gap >= delay - 1 && gap <= delay + 5, "The second pad launched %s ticks after landing, the chain delay is %s".formatted(gap, delay));
                helper.succeed();
                return true;
            }
            return false;
        });
    }

    /**
     * A cow and an item stop where they land instead of sliding on.
     */
    @GameTest(structure = "launchpads-test:modes", maxTicks = 200)
    public void stopsAfterLanding(GameTestHelper helper){
        Scheduler scheduler = new Scheduler(helper);
        LaunchPadBlockEntity cowPad = TestPads.placePad(helper, LaunchPads.launch_pad, PAD, 2, TARGET);
        cowPad.setFilters(0, NO_KINDS.withKind(EntityKind.ANIMALS, true));
        BlockPos itemPadPos = new BlockPos(5, 1, 1), itemTarget = new BlockPos(9, 1, 1);
        LaunchPadBlockEntity itemPad = TestPads.placePad(helper, LaunchPads.launch_pad, itemPadPos, 2, itemTarget);
        itemPad.setFilters(0, NO_KINDS.withKind(EntityKind.ITEMS, true));
        Entity cow = helper.spawnWithNoFreeWill(EntityType.COW, onPad(PAD));
        Entity item = this.dropItem(helper, Items.STONE, onPad(itemPadPos));
        boolean[] done = new boolean[2];
        this.awaitStop(helper, scheduler, cow, "cow", () -> {
            done[0] = true;
            if(done[1])
                helper.succeed();
        });
        this.awaitStop(helper, scheduler, item, "item", () -> {
            done[1] = true;
            if(done[0])
                helper.succeed();
        });
    }

    private void awaitStop(GameTestHelper helper, Scheduler scheduler, Entity entity, String name, Runnable done){
        boolean[] launched = {false};
        scheduler.until(() -> {
            boolean flying = Flights.isFlying(entity);
            if(flying)
                launched[0] = true;
            if(!launched[0] || flying)
                return false;
            Vec3 landedAt = entity.position();
            scheduler.after(20, () -> {
                Vec3 now = entity.position();
                double moved = Math.sqrt(Math.pow(now.x - landedAt.x, 2) + Math.pow(now.z - landedAt.z, 2));
                this.assertTrue(helper, moved < 0.1, "The %s slid %.2f blocks after landing".formatted(name, moved));
                done.run();
            });
            return true;
        });
    }

    /**
     * A cow that's teleported to the ground while it falls doesn't take the fall damage of the arc.
     */
    @GameTest(structure = "launchpads-test:arena", maxTicks = 200)
    public void noFallDamageAfterTeleport(GameTestHelper helper){
        Scheduler scheduler = new Scheduler(helper);
        LaunchPadBlockEntity pad = TestPads.placePad(helper, LaunchPads.launch_pad, PAD, 8, TARGET);
        pad.setFilters(0, NO_KINDS.withKind(EntityKind.ANIMALS, true));
        Cow cow = helper.spawnWithNoFreeWill(EntityType.COW, onPad(PAD));
        scheduler.until(() -> {
            // A cow takes damage from falling more than 3 blocks
            if(!Flights.isFlying(cow) || cow.fallDistance <= 5)
                return false;
            Vec3 ground = Vec3.atBottomCenterOf(helper.absolutePos(TARGET).above());
            cow.teleportTo(ground.x, ground.y, ground.z);
            this.assertTrue(helper, !Flights.isFlying(cow), "The cow is still flying after teleporting");
            scheduler.after(10, () -> {
                this.assertTrue(helper, cow.onGround(), "The cow isn't on the ground after teleporting");
                this.assertValueEqual(helper, cow.getHealth(), cow.getMaxHealth(), "health after teleporting");
                helper.succeed();
            });
            return true;
        });
    }

    /**
     * A pet that teleports to its owner during a flight doesn't fly on from there.
     */
    @GameTest(structure = "launchpads-test:modes", maxTicks = 200)
    public void petTeleportEndsFlight(GameTestHelper helper){
        Scheduler scheduler = new Scheduler(helper);
        LaunchPadBlockEntity pad = TestPads.placePad(helper, LaunchPads.launch_pad, PAD, 2, TARGET);
        pad.setFilters(0, NO_KINDS.withKind(EntityKind.ANIMALS, true));
        for(BlockPos pos : BlockPos.betweenClosed(0, 0, 2, 4, 0, 8))
            helper.setBlock(pos, Blocks.STONE);
        Player owner = helper.makeMockPlayer(GameType.SURVIVAL);
        owner.setPos(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(2, 1, 5))));
        Wolf wolf = helper.spawnWithNoFreeWill(EntityType.WOLF, onPad(PAD));
        wolf.tame(owner);
        this.expect(helper, scheduler, wolf, true, "A tamed wolf", () -> scheduler.until(() -> {
            this.assertTrue(helper, Flights.isFlying(wolf), "The wolf landed before it could teleport");
            Vec3 before = wolf.position();
            wolf.tryToTeleportToOwner();
            if(wolf.position().equals(before))
                return false;
            this.assertTrue(helper, !Flights.isFlying(wolf), "The wolf is still flying after teleporting to its owner");
            helper.succeed();
            return true;
        }));
    }

    /**
     * Two of the same item that fly along the same arc stay separate until they land.
     */
    @GameTest(structure = "launchpads-test:modes", maxTicks = 200)
    public void flyingItemsDontMerge(GameTestHelper helper){
        Scheduler scheduler = new Scheduler(helper);
        helper.setBlock(TARGET, Blocks.STONE);
        Vec3 target = helper.absoluteVec(Vec3.atBottomCenterOf(TARGET.above()));
        ItemEntity first = this.dropItem(helper, Items.STONE, onPad(PAD));
        ItemEntity second = this.dropItem(helper, Items.STONE, onPad(PAD));
        // Moving items only try to merge on even ticks, with one offset there is an attempt every tick
        second.tickCount = first.tickCount + 1;
        for(ItemEntity item : List.of(first, second))
            this.assertTrue(helper, Flights.launch(item, null, DyeColor.WHITE, target, target.y + 2), "An item wasn't launched");
        scheduler.until(() -> {
            if(!Flights.isFlying(first) || !Flights.isFlying(second)){
                ItemEntity landed = Flights.isFlying(first) ? second : first;
                this.assertTrue(helper, landed.position().distanceTo(target) < 0.5, "An item landed at %s instead of %s".formatted(landed.position(), target));
                helper.succeed();
                return true;
            }
            for(ItemEntity item : List.of(first, second)){
                this.assertTrue(helper, item.isAlive(), "An item was merged into the other during the flight");
                this.assertValueEqual(helper, item.getItem().getCount(), 1, "count of a flying item");
            }
            return false;
        });
    }

    @GameTest(structure = "launchpads-test:modes", maxTicks = 100)
    public void offWhilePowered(GameTestHelper helper){
        this.powerSteps(helper, PowerMode.OFF_WHILE_POWERED, true, false, true);
    }

    @GameTest(structure = "launchpads-test:modes", maxTicks = 100)
    public void offWhileUnpowered(GameTestHelper helper){
        this.powerSteps(helper, PowerMode.OFF_WHILE_UNPOWERED, false, true, false);
    }

    /**
     * Checks the pad and its comparator output unpowered, powered and unpowered again.
     */
    private void powerSteps(GameTestHelper helper, PowerMode mode, boolean before, boolean powered, boolean after){
        Scheduler scheduler = new Scheduler(helper);
        LaunchPadBlockEntity pad = TestPads.placePad(helper, LaunchPads.launch_pad, PAD, 2, TARGET);
        pad.setPower(mode);
        scheduler.after(3, () -> {
            this.assertReady(helper, pad, before, "before powering");
            helper.setBlock(POWER, Blocks.REDSTONE_BLOCK);
        });
        scheduler.after(6, () -> {
            this.assertReady(helper, pad, powered, "while powered");
            helper.setBlock(POWER, Blocks.AIR);
        });
        scheduler.after(9, () -> {
            this.assertReady(helper, pad, after, "after powering");
            helper.succeed();
        });
    }

    /**
     * Each pulse turns the pad off or on.
     */
    @GameTest(structure = "launchpads-test:modes", maxTicks = 100)
    public void toggleOnPulse(GameTestHelper helper){
        Scheduler scheduler = new Scheduler(helper);
        LaunchPadBlockEntity pad = TestPads.placePad(helper, LaunchPads.launch_pad, PAD, 2, TARGET);
        pad.setPower(PowerMode.TOGGLE_ON_PULSE);
        scheduler.after(3, () -> {
            this.assertReady(helper, pad, true, "before the first pulse");
            helper.setBlock(POWER, Blocks.REDSTONE_BLOCK);
        });
        scheduler.after(5, () -> helper.setBlock(POWER, Blocks.AIR));
        scheduler.after(8, () -> {
            this.assertReady(helper, pad, false, "after the first pulse");
            helper.setBlock(POWER, Blocks.REDSTONE_BLOCK);
        });
        scheduler.after(10, () -> helper.setBlock(POWER, Blocks.AIR));
        scheduler.after(13, () -> {
            this.assertReady(helper, pad, true, "after the second pulse");
            helper.succeed();
        });
    }

    /**
     * An entity waits on the pad until a pulse.
     */
    @GameTest(structure = "launchpads-test:modes", maxTicks = 100)
    public void launchOnPulse(GameTestHelper helper){
        Scheduler scheduler = new Scheduler(helper);
        LaunchPadBlockEntity pad = TestPads.placePad(helper, LaunchPads.launch_pad, PAD, 2, TARGET);
        pad.setFilters(0, NO_KINDS.withKind(EntityKind.ITEMS, true));
        pad.setPower(PowerMode.LAUNCH_ON_PULSE);
        Entity item = this.dropItem(helper, Items.STONE, onPad(PAD));
        scheduler.after(LAUNCH_WINDOW, () -> {
            this.assertTrue(helper, !Flights.isFlying(item) && item.blockPosition().equals(helper.absolutePos(PAD)), "The item was launched without a pulse");
            helper.setBlock(POWER, Blocks.REDSTONE_BLOCK);
        });
        scheduler.after(LAUNCH_WINDOW + 3, () -> {
            this.assertTrue(helper, Flights.isFlying(item), "The item wasn't launched by the pulse");
            helper.succeed();
        });
    }

    /**
     * The comparator reads 15 while the pad is ready and 0 once its target is gone.
     */
    @GameTest(structure = "launchpads-test:modes", maxTicks = 100)
    public void comparatorFollowsTarget(GameTestHelper helper){
        Scheduler scheduler = new Scheduler(helper);
        LaunchPadBlockEntity pad = TestPads.placePad(helper, LaunchPads.launch_pad, PAD, 2, TARGET);
        scheduler.after(3, () -> {
            this.assertReady(helper, pad, true, "with its target");
            helper.setBlock(TARGET, Blocks.AIR);
        });
        // Targets are checked every 40 ticks
        scheduler.after(48, () -> {
            this.assertReady(helper, pad, false, "after its target was removed");
            helper.succeed();
        });
    }

    private void assertReady(GameTestHelper helper, LaunchPadBlockEntity pad, boolean ready, String when){
        this.assertValueEqual(helper, pad.isReady(), ready, "pad ready " + when);
        BlockPos pos = helper.absolutePos(PAD);
        int signal = helper.getLevel().getBlockState(pos).getAnalogOutputSignal(helper.getLevel(), pos);
        this.assertValueEqual(helper, signal, ready ? 15 : 0, "comparator output " + when);
    }

    /**
     * Lava is no place to land.
     */
    @GameTest(structure = "launchpads-test:modes", maxTicks = 100)
    public void lavaIsNoTarget(GameTestHelper helper){
        helper.setBlock(PAD, LaunchPads.launch_pad);
        LaunchPadBlockEntity pad = helper.getBlockEntity(PAD, LaunchPadBlockEntity.class);
        helper.setBlock(TARGET, Blocks.LAVA);
        TargetCheck check = pad.setTarget(0, helper.absolutePos(TARGET), 2);
        this.assertTrue(helper, check != null, "Lava was accepted as a target");
        this.assertTrue(helper, !pad.getData().target(0).hasTarget(), "A refused target was stored");
        helper.succeed();
    }

    /**
     * A waterlogged pad isn't ready and launches nothing, until the water is gone.
     */
    @GameTest(structure = "launchpads-test:modes", maxTicks = 200)
    public void waterloggedPadIsOff(GameTestHelper helper){
        Scheduler scheduler = new Scheduler(helper);
        LaunchPadBlockEntity pad = TestPads.placePad(helper, LaunchPads.launch_pad, PAD, 2, TARGET);
        pad.setFilters(0, NO_KINDS.withKind(EntityKind.ITEMS, true));
        BlockState dry = helper.getBlockState(PAD);
        helper.setBlock(PAD, dry.setValue(BlockStateProperties.WATERLOGGED, true));
        scheduler.after(5, () -> {
            this.assertReady(helper, pad, false, "while waterlogged");
            helper.setBlock(PAD, dry);
        });
        scheduler.after(10, () -> {
            this.assertReady(helper, pad, true, "after draining");
            this.expect(helper, scheduler, this.dropItem(helper, Items.STONE, onPad(PAD)), true, "On a drained pad, the item", helper::succeed);
        });
    }

    /**
     * The first target that's set becomes the active one. Clearing it moves on to the next target, except in Manual, where the
     * player picks the active target.
     */
    @GameTest(structure = "launchpads-test:modes", maxTicks = 100)
    public void activeTargetExists(GameTestHelper helper){
        BlockPos second = TARGET.offset(0, 0, 2);
        helper.setBlock(TARGET, Blocks.STONE);
        helper.setBlock(second, Blocks.STONE);
        helper.setBlock(PAD, LaunchPads.advanced_launch_pad);
        LaunchPadBlockEntity pad = helper.getBlockEntity(PAD, LaunchPadBlockEntity.class);
        this.assertTrue(helper, pad.setTarget(2, helper.absolutePos(TARGET), 2) == null, "Could not set target 3");
        this.assertValueEqual(helper, pad.getData().activeTarget(), 2, "active target after setting only target 3");
        this.assertTrue(helper, pad.setTarget(1, helper.absolutePos(second), 2) == null, "Could not set target 2");
        this.assertValueEqual(helper, pad.getData().activeTarget(), 2, "active target after setting a second one");
        pad.clearTarget(2);
        this.assertValueEqual(helper, pad.getData().activeTarget(), 2, "active target after clearing target 3 in Manual");
        this.assertTrue(helper, pad.setTarget(2, helper.absolutePos(TARGET), 2) == null, "Could not set target 3 again");
        pad.setTargetMode(TargetMode.CYCLE);
        pad.clearTarget(2);
        this.assertValueEqual(helper, pad.getData().activeTarget(), 1, "active target after clearing target 3 in Cycle");
        helper.succeed();
    }

    /**
     * Only players with the pad's screen open may change it.
     */
    @GameTest(structure = "launchpads-test:modes", maxTicks = 100)
    public void onlyViewersChangeSettings(GameTestHelper helper){
        LaunchPadBlockEntity pad = TestPads.placePad(helper, LaunchPads.launch_pad, PAD, 2, TARGET);
        BlockPos pos = helper.absolutePos(PAD);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        // Packets from players too far from the pad are always refused
        player.setPos(Vec3.atBottomCenterOf(pos));
        PacketContext context = serverContext(helper, player);
        PadData before = pad.getData();
        PacketSetTarget setTarget = new PacketSetTarget(pos, 0, helper.absolutePos(TARGET), 8);
        new PacketSetPowerMode(pos, before.power().next()).handle(context);
        this.assertValueEqual(helper, pad.getData(), before, "settings after a player who never opened the pad set the power mode");
        setTarget.handle(context);
        this.assertValueEqual(helper, pad.getData(), before, "settings after a player who never opened the pad set a target");

        pad.startAiming(player);
        setTarget.handle(context);
        this.assertValueEqual(helper, pad.getData().target(0).arcHeight(), 8, "arc height after a player who is aiming set a target");
        helper.succeed();
    }

    /**
     * The context of a packet the player sent to the server. Core Lib can only create one from a received payload, so
     * everything the packets ask for is overridden.
     */
    private static PacketContext serverContext(GameTestHelper helper, Player player){
        return new PacketContext(null) {
            @Override
            public CoreSide getHandlingSide(){
                return CoreSide.SERVER;
            }

            @Override
            public Player getPlayer(){
                return player;
            }

            @Override
            public Level getWorld(){
                return helper.getLevel();
            }
        };
    }

    /**
     * Pads forget players who die with the screen open or while aiming, also when they respawn immediately.
     */
    @GameTest(structure = "launchpads-test:modes", maxTicks = 100)
    public void deadPlayersAreForgotten(GameTestHelper helper){
        Scheduler scheduler = new Scheduler(helper);
        LaunchPadBlockEntity pad = TestPads.placePad(helper, LaunchPads.launch_pad, PAD, 2, TARGET);
        // Adding a server player asks for a permission, and Forge's game test server never sets up the permission API
        if(PermissionAPI.getActivePermissionHandler() == null)
            ServerLifecycleHooks.handleServerStarting(helper.getLevel().getServer());
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setPos(Vec3.atBottomCenterOf(helper.absolutePos(PAD.north(2))));
        pad.openScreen(player);
        pad.startAiming(player);
        // Players are cleaned up every 20 ticks
        scheduler.after(25, () -> {
            this.assertTrue(helper, pad.isViewer(player), "A living player isn't a viewer anymore");
            this.assertTrue(helper, pad.isAimer(player), "A living player isn't an aimer anymore");
            player.setHealth(0);
        });
        scheduler.after(50, () -> {
            this.assertTrue(helper, !pad.isViewer(player), "A dead player is still a viewer");
            this.assertTrue(helper, !pad.isAimer(player), "A dead player is still an aimer");

            player.setHealth(player.getMaxHealth());
            pad.openScreen(player);
            pad.startAiming(player);
            player.setHealth(0);
            PlayerList players = helper.getLevel().getServer().getPlayerList();
            ServerPlayer respawned = players.respawn(player, false, Entity.RemovalReason.KILLED);
            players.remove(respawned);
            this.assertTrue(helper, !pad.isViewer(respawned), "A respawned player is still a viewer");
            this.assertTrue(helper, !pad.isAimer(respawned), "A respawned player is still an aimer");
            helper.succeed();
        });
    }

    /**
     * Items a client sends for a filter always count once, and ones that can't be saved are refused.
     */
    @GameTest(structure = "launchpads-test:modes", maxTicks = 100)
    public void filterItemsAreChecked(GameTestHelper helper){
        List<FilterItem> slots = List.of(new FilterItem(ItemStackTemplate.fromNonEmptyStack(new ItemStack(Items.DIRT, 5000))));
        KindFilters filters = NO_KINDS.withItems(new ItemFilter(false, false, false, slots));
        this.assertValueEqual(helper, filters.items().slots().getFirst().template().count(), 1, "count of an item in a filter");
        this.assertTrue(helper, filters.canBeSaved(helper.getLevel().registryAccess()), "A filter with a corrected count can't be saved");

        ItemStack box = new ItemStack(Items.SHULKER_BOX);
        box.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(new ItemStack(Items.DIRT, 5000))));
        KindFilters invalid = NO_KINDS.withItems(ItemFilter.EMPTY.withAdded(box));
        this.assertTrue(helper, !invalid.canBeSaved(helper.getLevel().registryAccess()), "A filter with an invalid item counts as valid");
        helper.succeed();
    }

    /**
     * Items that can't be read, as their mod or the mod of one of their components was removed, stay in their slot when the
     * filter is loaded, saved, changed and sent.
     */
    @GameTest(structure = "launchpads-test:modes", maxTicks = 100)
    public void missingFilterItemsAreKept(GameTestHelper helper){
        ListTag items = new ListTag();
        items.add(slotTag(0, "minecraft:dirt", false));
        items.add(slotTag(4, "removedmod:gadget", true));
        items.add(slotTag(7, "minecraft:stone", true));
        CompoundTag tag = new CompoundTag();
        tag.put("items", items);
        RegistryAccess registries = helper.getLevel().registryAccess();
        DynamicOps<Tag> ops = registries.createSerializationContext(NbtOps.INSTANCE);
        ItemFilter filter = ItemFilter.CODEC.parse(ops, tag).getOrThrow();
        this.assertValueEqual(helper, filter.count(), 3, "items in the filter");
        this.assertTrue(helper, !filter.slots().get(0).isMissing(), "An existing item is missing");
        for(int slot : new int[]{4, 7})
            this.assertTrue(helper, filter.slots().get(slot).isMissing(), "The item in slot " + slot + " isn't missing");
        this.assertValueEqual(helper, filter.slots().get(4).missingId(), "removedmod:gadget", "id of an unknown item");
        this.assertValueEqual(helper, filter.slots().get(7).missingId(), "minecraft:stone", "id of an item with an unknown component");
        this.assertValueEqual(helper, ItemFilter.CODEC.encodeStart(ops, filter).getOrThrow(), tag, "saved filter");

        ItemFilter changed = filter.withSlot(0, null).withMatchTags(true);
        this.assertValueEqual(helper, changed.slots().get(4), filter.slots().get(4), "unknown item after changing the filter");
        for(ItemFilter sent : List.of(filter, changed)){
            RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries);
            ItemFilter.STREAM_CODEC.encode(buffer, sent);
            this.assertValueEqual(helper, ItemFilter.STREAM_CODEC.decode(buffer), sent, "filter after sending it");
        }

        ItemStack stone = new ItemStack(Items.STONE);
        this.assertTrue(helper, !changed.allows(stone) && !changed.allowsExperience(), "An allow list with only missing items launches items");
        ItemFilter deny = changed.withDeny(true);
        this.assertTrue(helper, deny.allows(stone) && deny.allowsExperience(), "A deny list with only missing items doesn't launch every item");
        helper.succeed();
    }

    private static CompoundTag slotTag(int slot, String id, boolean unknownComponent){
        CompoundTag item = new CompoundTag();
        item.putString("id", id);
        if(unknownComponent){
            CompoundTag components = new CompoundTag();
            components.putInt("removedmod:charge", 5);
            item.put("components", components);
        }
        CompoundTag tag = new CompoundTag();
        tag.putInt("slot", slot);
        tag.put("item", item);
        return tag;
    }

    /**
     * Setting a target outside the loaded chunks fails without loading them.
     */
    @GameTest(structure = "launchpads-test:modes", maxTicks = 100)
    public void unloadedTargetIsRefused(GameTestHelper helper){
        helper.setBlock(PAD, LaunchPads.advanced_launch_pad);
        LaunchPadBlockEntity pad = helper.getBlockEntity(PAD, LaunchPadBlockEntity.class);
        // The test's own chunks are loaded, those further away may not be
        for(Direction direction : Direction.Plane.HORIZONTAL){
            BlockPos far = helper.absolutePos(PAD).relative(direction, 90);
            if(helper.getLevel().isLoaded(far))
                continue;
            this.assertTrue(helper, pad.setTarget(0, far, 2) != null, "An unloaded target was accepted");
            this.assertTrue(helper, !helper.getLevel().isLoaded(far), "Setting a target loaded its chunk");
        }
        helper.succeed();
    }

    /**
     * A comparator behind a block next to the pad turns off when the pad is broken.
     */
    @GameTest(structure = "launchpads-test:modes", maxTicks = 100)
    public void comparatorTurnsOffWhenBroken(GameTestHelper helper){
        Scheduler scheduler = new Scheduler(helper);
        BlockPos wall = PAD.north(), comparator = PAD.north(2);
        helper.setBlock(comparator.below(), Blocks.STONE);
        helper.setBlock(wall, Blocks.STONE);
        // A comparator faces the side it reads from
        helper.setBlock(comparator, Blocks.COMPARATOR.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH));
        TestPads.placePad(helper, LaunchPads.launch_pad, PAD, 2, TARGET);
        scheduler.after(10, () -> {
            this.assertTrue(helper, helper.getBlockState(comparator).getValue(BlockStateProperties.POWERED), "The comparator is off next to a ready pad");
            helper.setBlock(PAD, Blocks.AIR);
        });
        scheduler.after(20, () -> {
            this.assertTrue(helper, !helper.getBlockState(comparator).getValue(BlockStateProperties.POWERED), "The comparator is still on without the pad");
            helper.succeed();
        });
    }

    /**
     * A broken pad drops an item with its settings, and placing that item gives the same settings.
     */
    @GameTest(structure = "launchpads-test:modes", maxTicks = 100)
    public void brokenPadKeepsSettings(GameTestHelper helper){
        Scheduler scheduler = new Scheduler(helper);
        LaunchPadBlockEntity pad = TestPads.placePad(helper, LaunchPads.advanced_launch_pad, PAD, 2, TARGET);
        pad.setTargetName(0, "Home");
        pad.setFilters(0, NO_KINDS.withKind(EntityKind.ITEMS, true).withItems(ItemFilter.EMPTY.withAdded(new ItemStack(Items.DIRT))));
        pad.setPower(PowerMode.TOGGLE_ON_PULSE);
        pad.setTargetMode(TargetMode.CYCLE);
        pad.setLaunchDelay(3);
        PadData data = pad.getData();
        scheduler.after(3, () -> {
            this.assertValueEqual(helper, helper.getBlockEntity(PAD, LaunchPadBlockEntity.class).getData(), data, "settings before breaking");
            helper.getLevel().destroyBlock(helper.absolutePos(PAD), true);
            List<ItemEntity> drops = helper.getEntities(EntityType.ITEM, PAD, 2);
            this.assertValueEqual(helper, drops.size(), 1, "dropped items");
            ItemStack stack = drops.getFirst().getItem();
            this.assertTrue(helper, stack.get(LaunchPadsComponents.PAD_DATA) != null, "the dropped item has no settings: " + stack.getComponents());
            this.assertValueEqual(helper, stack.get(LaunchPadsComponents.PAD_DATA), data, "settings on the dropped item");
            drops.getFirst().discard();

            helper.setBlock(PAD.below(), Blocks.STONE);
            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            player.setItemInHand(InteractionHand.MAIN_HAND, stack);
            BlockPos below = helper.absolutePos(PAD.below());
            InteractionResult result = stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(below).add(0, 0.5, 0), Direction.UP, below, false)));
            this.assertTrue(helper, helper.getBlockState(PAD).is(LaunchPads.advanced_launch_pad), "placing the dropped pad gave %s, block %s".formatted(result, helper.getBlockState(PAD)));
            LaunchPadBlockEntity placed = helper.getBlockEntity(PAD, LaunchPadBlockEntity.class);
            this.assertValueEqual(helper, placed.getData(), data, "settings of the placed pad");
            helper.succeed();
        });
    }

    /**
     * Waits up to {@link #LAUNCH_WINDOW} ticks for the entity to be launched, then removes it if it wasn't and runs the next step.
     */
    private void expect(GameTestHelper helper, Scheduler scheduler, Entity entity, boolean launch, String what, Runnable next){
        int start = scheduler.now();
        scheduler.until(() -> {
            if(Flights.isFlying(entity)){
                if(!launch)
                    helper.fail(Component.literal(what + " was launched"));
                next.run();
                return true;
            }
            if(scheduler.now() - start < LAUNCH_WINDOW)
                return false;
            if(launch)
                helper.fail(Component.literal(what + " wasn't launched"));
            entity.discard();
            next.run();
            return true;
        });
    }

    /**
     * This version's assertions only take components.
     */
    private void assertTrue(GameTestHelper helper, boolean value, String message){
        helper.assertTrue(value, Component.literal(message));
    }

    private <N> void assertValueEqual(GameTestHelper helper, N value, N expected, String name){
        helper.assertValueEqual(value, expected, Component.literal(name));
    }

    private static Vec3 onPad(BlockPos pad){
        return Vec3.atBottomCenterOf(pad).add(0, 0.5, 0);
    }

    private static ResourceLocation id(EntityType<?> type){
        return BuiltInRegistries.ENTITY_TYPE.getKey(type);
    }

    private ItemEntity dropItem(GameTestHelper helper, Item item, Vec3 pos){
        ItemEntity entity = helper.spawnItem(item, pos);
        entity.setDeltaMovement(Vec3.ZERO);
        return entity;
    }

    private Entity spawnOrb(GameTestHelper helper, Vec3 pos){
        Vec3 absolute = helper.absoluteVec(pos);
        ExperienceOrb orb = new ExperienceOrb(helper.getLevel(), absolute.x, absolute.y, absolute.z, 3);
        orb.setDeltaMovement(Vec3.ZERO);
        helper.getLevel().addFreshEntity(orb);
        return orb;
    }
}
