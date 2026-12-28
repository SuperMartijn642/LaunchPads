package com.supermartijn642.launchpads.block;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DynamicOps;
import com.supermartijn642.core.block.BaseBlockEntity;
import com.supermartijn642.core.block.TickableBlockEntity;
import com.supermartijn642.launchpads.LaunchPads;
import com.supermartijn642.launchpads.LaunchPadsComponents;
import com.supermartijn642.launchpads.LaunchPadsConfig;
import com.supermartijn642.launchpads.LaunchPadsSounds;
import com.supermartijn642.launchpads.LaunchPadsTags;
import com.supermartijn642.launchpads.LaunchPadsTriggers;
import com.supermartijn642.launchpads.client.PadClientState;
import com.supermartijn642.launchpads.client.PadEffects;
import com.supermartijn642.launchpads.flight.FlightEntity;
import com.supermartijn642.launchpads.flight.Flights;
import com.supermartijn642.launchpads.flight.Trajectory;
import com.supermartijn642.launchpads.packets.PacketOpenPadScreen;
import com.supermartijn642.launchpads.pad.EntityKind;
import com.supermartijn642.launchpads.pad.KindFilters;
import com.supermartijn642.launchpads.pad.NeonColor;
import com.supermartijn642.launchpads.pad.PadData;
import com.supermartijn642.launchpads.pad.PadType;
import com.supermartijn642.launchpads.pad.PowerMode;
import com.supermartijn642.launchpads.pad.TargetCheck;
import com.supermartijn642.launchpads.pad.TargetChecker;
import com.supermartijn642.launchpads.pad.TargetMode;
import com.supermartijn642.launchpads.pad.TargetSlot;
import com.supermartijn642.launchpads.pad.TrajectoryMode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * A pad's data and everything it does: checking its targets, its redstone behaviour and launching what stands on it.
 */
public class LaunchPadBlockEntity extends BaseBlockEntity implements TickableBlockEntity {

    /**
     * Block event sent to clients when the pad launches, with the index of the last target used.
     */
    public static final int LAUNCH_EVENT = 1;
    private static final Codec<List<TargetCheck>> CHECKS_CODEC = TargetCheck.CODEC.listOf();
    private static final int CHECK_INTERVAL = 20, PATH_CHECK_INTERVAL = 40, IDLE_PATH_CHECK_INTERVAL = 120, CLEANUP_INTERVAL = 20;
    /**
     * Ticks before trying again to launch an entity no target had room for.
     */
    private static final int RETRY_TICKS = 10;
    private static final int COUNTDOWN_SOUND_INTERVAL = 10;
    /**
     * Ticks a player stands on the pad before it says why it doesn't launch them.
     */
    private static final int EXPLAIN_TICKS = 20;
    /**
     * How far below and above the pad's top an entity's feet may be to count as standing on it.
     */
    private static final double ON_PAD_BELOW = 0.05, ON_PAD_ABOVE = 0.1;
    /**
     * An entity that lands back on the pad that launched it without getting this far away must step off first.
     */
    private static final double STEP_OFF_DISTANCE = 1;
    /**
     * How far a player with the pad's screen open may be from it.
     */
    public static final double VIEWER_RANGE = 16;
    /**
     * How far from the pad aim mode keeps working, at least.
     */
    public static final double AIM_RANGE = 128;

    private final PadType type;
    private PadData data;
    private final TargetCheck[] checks;
    private boolean toggledOn = true;
    private boolean on, ready;
    private long countdownStart = -1, countdownEnd = -1;

    // Server only, not saved
    private boolean initialized, stateComputed;
    private int signal;
    private boolean checksDirty = true, pathDirty = true;
    private boolean pendingPulse, pendingSignalPick;
    private final Map<UUID,Long> cooldowns = new HashMap<>();
    private final Map<UUID,Long> countdownEnds = new HashMap<>();
    private long groupCountdownEnd = -1, pulseCountdownEnd = -1;
    private final Set<UUID> mustStepOff = new HashSet<>();
    private final Map<UUID,Integer> waitingPlayers = new HashMap<>();
    private final Set<UUID> viewers = new HashSet<>(), aimers = new HashSet<>();
    private final Set<Integer> sortedItemTargets = new HashSet<>();

    private final PadClientState clientState = new PadClientState();

    /**
     * The registries of the last save or load, for before the pad is in a level.
     */
    private HolderLookup.Provider registries;

    public LaunchPadBlockEntity(BlockPos pos, BlockState state){
        super(LaunchPads.launch_pad_tile, pos, state);
        this.type = ((LaunchPadBlock)state.getBlock()).getType();
        this.data = PadData.defaultFor(this.type);
        this.checks = new TargetCheck[this.type.targets()];
        java.util.Arrays.fill(this.checks, TargetCheck.NO_TARGET);
    }

    public PadType getPadType(){
        return this.type;
    }

    public PadData getData(){
        return this.data;
    }

    public TargetCheck getCheck(int index){
        return this.checks[index];
    }

    /**
     * Whether the pad is on and has a usable target. Also shown by the comparator output.
     */
    public boolean isReady(){
        return this.ready;
    }

    public boolean isOn(){
        return this.on;
    }

    /**
     * Game time the shown countdown started, or -1 when there is none.
     */
    public long getCountdownStart(){
        return this.countdownStart;
    }

    /**
     * Game time the shown countdown ends, or -1 when there is none.
     */
    public long getCountdownEnd(){
        return this.countdownEnd;
    }

    public PadClientState getClientState(){
        return this.clientState;
    }

    public double padTop(){
        return this.worldPosition.getY() + this.type.topOffset();
    }

    public Vec3 launchPoint(){
        return new Vec3(this.worldPosition.getX() + 0.5, this.padTop(), this.worldPosition.getZ() + 0.5);
    }

    /**
     * The arc height a target uses: its own, capped by the pad's maximum.
     */
    public int arcHeight(TargetSlot slot){
        return Math.min(slot.arcHeight(), this.type.maxArcHeight());
    }

    /**
     * The arc to a target, or {@code null} when it has no position.
     */
    public @Nullable Trajectory trajectory(int index){
        return this.trajectory(index, this.checks[index]);
    }

    private @Nullable Trajectory trajectory(int index, TargetCheck check){
        TargetSlot slot = this.data.target(index);
        if(slot.pos().isEmpty())
            return null;
        BlockPos target = slot.pos().get().pos();
        double top = topOf(check, target);
        Vec3 start = this.launchPoint();
        double apex = Trajectory.apexY(start.y, top, this.arcHeight(slot));
        return Trajectory.create(start, new Vec3(target.getX() + 0.5, top, target.getZ() + 0.5), apex, Trajectory.DEFAULT_GRAVITY);
    }

    /**
     * The landing height of a target, or the top of a full block when its chunk was never loaded.
     */
    private static double topOf(TargetCheck check, BlockPos target){
        return check.hasTop() ? check.top() : target.getY() + 1;
    }

    @Override
    public void update(){
        if(this.level == null)
            return;
        if(this.level.isClientSide()){
            PadEffects.tick(this);
            return;
        }

        long time = this.level.getGameTime();
        if(!this.initialized){
            this.initialized = true;
            this.signal = this.level.getBestNeighborSignal(this.worldPosition);
            this.checksDirty = true;
            this.pathDirty = true;
        }
        int offset = Math.floorMod(this.worldPosition.hashCode(), IDLE_PATH_CHECK_INTERVAL);
        boolean pathShown = !this.viewers.isEmpty() || this.data.trajectory() != TrajectoryMode.OFF;
        this.updateChecks((time + offset) % CHECK_INTERVAL == 0, (time + offset) % (pathShown ? PATH_CHECK_INTERVAL : IDLE_PATH_CHECK_INTERVAL) == 0);
        this.updateState();
        this.syncBlockState();
        this.handleRedstone(time);
        if((time + offset) % CLEANUP_INTERVAL == 0)
            this.cleanUp(time);
        this.handleEntities(time);
    }

    private void updateChecks(boolean checkTime, boolean pathTime){
        if(!this.checksDirty && !this.pathDirty && !checkTime && !pathTime)
            return;
        boolean path = this.pathDirty || pathTime;
        this.checksDirty = false;
        this.pathDirty = false;

        boolean changed = false;
        for(int i = 0; i < this.checks.length; i++){
            TargetCheck last = this.checks[i];
            TargetCheck check = TargetChecker.check(this.level, this.worldPosition, this.type, this.data.target(i), last);
            if(check.isUsable()){
                if(path){
                    Trajectory trajectory = this.trajectory(i, check);
                    Optional<BlockPos> hit = trajectory == null ? Optional.empty() : TargetChecker.findPathHit(this.level, trajectory);
                    check = check.withPathHit(hit, hit.map(pos -> this.level.getBlockState(pos).getBlock()).orElse(Blocks.AIR));
                }else if(last.isUsable())
                    check = check.withPathHit(last.pathHit(), last.pathHitBlock());
            }
            if(!check.equals(last)){
                this.checks[i] = check;
                changed = true;
            }
        }
        if(changed)
            this.dataChanged();
    }

    private void updateState(){
        boolean on = switch(this.data.effectivePower()){
            case ALWAYS_ON, LAUNCH_ON_PULSE -> true;
            case OFF_WHILE_POWERED -> this.signal == 0;
            case OFF_WHILE_UNPOWERED -> this.signal > 0;
            case TOGGLE_ON_PULSE -> this.toggledOn;
        };
        boolean ready = on && !this.isWaterlogged() && this.hasUsableTarget();
        if(this.stateComputed && on == this.on && ready == this.ready)
            return;
        boolean first = !this.stateComputed, wasReady = this.ready;
        this.stateComputed = true;
        this.on = on;
        this.ready = ready;
        this.dataChanged();
        if(first || ready != wasReady)
            this.level.updateNeighbourForOutputSignal(this.worldPosition, this.getBlockState().getBlock());
        if(!first && ready != wasReady)
            this.playSound(ready ? LaunchPadsSounds.TURN_ON : LaunchPadsSounds.TURN_OFF);
    }

    /**
     * Keeps the block state's colour and lit neon (which pick the block model) in line with the pad.
     */
    private void syncBlockState(){
        BlockState state = this.getBlockState();
        if(!state.hasProperty(LaunchPadBlock.COLOR))
            return;
        if(state.getValue(LaunchPadBlock.COLOR) != this.data.color() || state.getValue(LaunchPadBlock.LIT) != this.ready)
            this.level.setBlock(this.worldPosition, state.setValue(LaunchPadBlock.COLOR, this.data.color()).setValue(LaunchPadBlock.LIT, this.ready), Block.UPDATE_CLIENTS);
    }

    /**
     * Entities in water can't be launched, so a waterlogged pad does nothing.
     */
    private boolean isWaterlogged(){
        BlockState state = this.getBlockState();
        return state.hasProperty(LaunchPadBlock.WATERLOGGED) && state.getValue(LaunchPadBlock.WATERLOGGED);
    }

    /**
     * The pad is ready when the active target is usable, or for the Advanced pad outside Manual, when any target is.
     */
    private boolean hasUsableTarget(){
        if(!this.type.isAdvanced() || this.data.targetMode() == TargetMode.MANUAL)
            return this.checks[this.data.activeTarget()].isUsable();
        for(int i = 0; i < this.checks.length; i++){
            if(this.data.target(i).hasTarget() && this.checks[i].isUsable())
                return true;
        }
        return false;
    }

    /**
     * Called when the redstone signal around the pad changes.
     */
    public void onSignal(int signal){
        if(!this.initialized)
            return;
        if(signal > 0 && this.signal == 0)
            this.pendingPulse = true;
        if(signal != this.signal){
            this.signal = signal;
            this.pendingSignalPick = true;
        }
    }

    private void handleRedstone(long time){
        boolean pulse = this.pendingPulse, pick = this.pendingSignalPick;
        this.pendingPulse = false;
        this.pendingSignalPick = false;
        TargetMode mode = this.type.isAdvanced() ? this.data.targetMode() : TargetMode.MANUAL;

        if(pulse){
            if(mode == TargetMode.PULSE_CYCLES){
                int next = this.nextUsable(this.data.activeTarget() + 1);
                if(next >= 0)
                    this.switchActiveTarget(next);
            }else if(mode == TargetMode.PULSE_RANDOMIZES){
                List<Integer> others = new ArrayList<>();
                for(int i = 0; i < this.checks.length; i++){
                    if(i != this.data.activeTarget() && this.data.target(i).hasTarget() && this.checks[i].isUsable())
                        others.add(i);
                }
                if(!others.isEmpty())
                    this.switchActiveTarget(others.get(this.level.getRandom().nextInt(others.size())));
            }else if(this.data.effectivePower() == PowerMode.TOGGLE_ON_PULSE){
                this.toggledOn = !this.toggledOn;
                this.setChanged();
                this.updateState();
            }else if(this.data.effectivePower() == PowerMode.LAUNCH_ON_PULSE && this.ready){
                int delay = this.delayTicks();
                if(delay > 0){
                    if(this.pulseCountdownEnd < 0 && !this.eligibleEntities(time).isEmpty())
                        this.pulseCountdownEnd = time + delay;
                }else
                    this.launchOnPulse(time);
            }
        }

        if(pick && mode == TargetMode.SIGNAL_STRENGTH_PICKS && this.signal > 0){
            List<Integer> filled = this.filledTargets(0);
            if(!filled.isEmpty())
                this.switchActiveTarget(filled.get(Math.min(this.signal * filled.size() / 16, filled.size() - 1)));
        }
    }

    private void launchOnPulse(long time){
        List<Entity> eligible = this.eligibleEntities(time);
        if(eligible.isEmpty())
            return;
        this.launchBatch(this.data.groupLaunch() && this.type.isAdvanced() ? this.selectGroup(eligible) : eligible, time);
    }

    private void cleanUp(long time){
        MinecraftServer server = this.level.getServer();
        if(server == null)
            return;
        Vec3 center = Vec3.atCenterOf(this.worldPosition);
        this.viewers.removeIf(id -> {
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            return player == null || player.level() != this.level || player.distanceToSqr(center) > VIEWER_RANGE * VIEWER_RANGE;
        });
        this.aimers.removeIf(id -> {
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            return player == null || player.level() != this.level;
        });
        this.cooldowns.values().removeIf(end -> end <= time);
    }

    private void handleEntities(long time){
        List<Entity> onPad = this.entitiesOnPad();
        if(onPad.isEmpty() && this.isIdle())
            return;
        Set<UUID> present = new HashSet<>();
        for(Entity entity : onPad){
            present.add(entity.getUUID());
            FlightEntity flightEntity = FlightEntity.of(entity);
            FlightEntity.Landing landing = flightEntity.launchpads$getLanding();
            if(landing != null && this.worldPosition.equals(landing.pad()) && this.worldPosition.equals(landing.landedOn()) && landing.maxDistance() < STEP_OFF_DISTANCE){
                this.mustStepOff.add(entity.getUUID());
                flightEntity.launchpads$setLanding(new FlightEntity.Landing(landing.pad(), null, landing.maxDistance(), landing.gameTime()));
            }
        }
        this.mustStepOff.retainAll(present);
        this.explainWaiting(onPad);

        if(!this.ready){
            this.countdownEnds.clear();
            this.groupCountdownEnd = -1;
            this.pulseCountdownEnd = -1;
            this.updateCountdown(time);
            return;
        }

        List<Entity> eligible = onPad.stream().filter(entity -> this.canLaunch(entity, time)).toList();
        int delay = this.delayTicks();
        if(this.data.effectivePower() == PowerMode.LAUNCH_ON_PULSE){
            this.countdownEnds.clear();
            this.groupCountdownEnd = -1;
            if(this.pulseCountdownEnd >= 0){
                if(eligible.isEmpty())
                    this.pulseCountdownEnd = -1;
                else if(time >= this.pulseCountdownEnd){
                    this.pulseCountdownEnd = -1;
                    this.launchBatch(this.data.groupLaunch() && this.type.isAdvanced() ? this.selectGroup(eligible) : eligible, time);
                }
            }
        }else if(this.type.isAdvanced() && this.data.groupLaunch()){
            this.countdownEnds.clear();
            this.pulseCountdownEnd = -1;
            if(eligible.isEmpty())
                this.groupCountdownEnd = -1;
            else{
                if(this.groupCountdownEnd < 0)
                    this.groupCountdownEnd = time + delay;
                if(time >= this.groupCountdownEnd){
                    this.groupCountdownEnd = -1;
                    this.launchBatch(this.selectGroup(eligible), time);
                }
            }
        }else{
            this.groupCountdownEnd = -1;
            this.pulseCountdownEnd = -1;
            Set<UUID> ids = new HashSet<>();
            List<Entity> due = new ArrayList<>();
            for(Entity entity : eligible){
                ids.add(entity.getUUID());
                long end = this.countdownEnds.computeIfAbsent(entity.getUUID(), id -> time + delay);
                if(time >= end)
                    due.add(entity);
            }
            this.countdownEnds.keySet().retainAll(ids);
            for(Entity entity : due)
                this.countdownEnds.remove(entity.getUUID());
            if(!due.isEmpty())
                this.launchBatch(due, time);
        }
        this.updateCountdown(time);
    }

    /**
     * Whether nothing is left to clean up from entities that were on the pad.
     */
    private boolean isIdle(){
        return this.mustStepOff.isEmpty() && this.countdownEnds.isEmpty() && this.waitingPlayers.isEmpty()
            && this.groupCountdownEnd < 0 && this.pulseCountdownEnd < 0 && this.countdownEnd < 0;
    }

    /**
     * Syncs the earliest running countdown to clients and plays its ticks.
     */
    private void updateCountdown(long time){
        long end = -1;
        if(this.pulseCountdownEnd >= 0)
            end = this.pulseCountdownEnd;
        else if(this.groupCountdownEnd >= 0)
            end = this.groupCountdownEnd;
        else{
            for(long value : this.countdownEnds.values()){
                if(value > time && (end < 0 || value < end))
                    end = value;
            }
        }
        if(end <= time)
            end = -1;
        if(end != this.countdownEnd){
            this.countdownEnd = end;
            this.countdownStart = end < 0 ? -1 : end - this.delayTicks();
            this.dataChanged();
        }
        if(end > time && (end - time) % COUNTDOWN_SOUND_INTERVAL == 0)
            this.playSound(LaunchPadsSounds.COUNTDOWN);
    }

    private int delayTicks(){
        return this.type.isAdvanced() ? this.data.launchDelay() * 10 : 0;
    }

    /**
     * The entities standing on the pad's top and the arrows sticking in it, without passengers.
     */
    private List<Entity> entitiesOnPad(){
        double top = this.padTop();
        int x = this.worldPosition.getX(), z = this.worldPosition.getZ();
        AABB area = new AABB(x, top - ON_PAD_BELOW, z, x + 1, top + 1, z + 1);
        // Arrows below the top stick in the side, where they would only get stuck again
        return this.level.getEntities((Entity)null, area, entity -> !entity.isPassenger() && (entity.onGround() || Flights.isStuckArrow(entity) && entity.getY() >= top)
            && entity.getBlockX() == x && entity.getBlockZ() == z
            && entity.getY() >= top - ON_PAD_BELOW && entity.getY() <= top + ON_PAD_ABOVE);
    }

    private List<Entity> eligibleEntities(long time){
        return this.entitiesOnPad().stream().filter(entity -> this.canLaunch(entity, time)).toList();
    }

    private boolean canLaunch(Entity entity, long time){
        if(!entity.isAlive() || entity.isInLiquid() || Flights.isFlying(entity))
            return false;
        for(Entity part : parts(entity)){
            if(part.getType().is(LaunchPadsTags.NEVER_LAUNCHED) || part instanceof Player player && this.staysOnPad(player))
                return false;
        }
        UUID id = entity.getUUID();
        if(this.mustStepOff.contains(id))
            return false;
        Long cooldown = this.cooldowns.get(id);
        if(cooldown != null && time < cooldown)
            return false;
        FlightEntity.Landing landing = FlightEntity.of(entity).launchpads$getLanding();
        if(landing != null && this.worldPosition.equals(landing.landedOn()) && time - landing.gameTime() < LaunchPadsConfig.chainDelayTicks.get())
            return false;
        return this.targetFor(entity) >= 0;
    }

    /**
     * Whether a player is on the pad for something else than being launched: sneaking, flying, using its screen or aiming it.
     */
    private boolean staysOnPad(Player player){
        return player.isShiftKeyDown() || player.isSpectator() || player.getAbilities().flying || this.viewers.contains(player.getUUID()) || this.aimers.contains(player.getUUID());
    }

    /**
     * Tells players who wait on the pad for a launch that won't come why.
     */
    private void explainWaiting(List<Entity> onPad){
        Set<UUID> waiting = new HashSet<>();
        for(Entity entity : onPad){
            if(!(entity instanceof ServerPlayer player) || this.staysOnPad(player) || this.mustStepOff.contains(player.getUUID()))
                continue;
            Component reason = this.waitReason(player);
            if(reason == null)
                continue;
            waiting.add(player.getUUID());
            if(this.waitingPlayers.merge(player.getUUID(), 1, Integer::sum) == EXPLAIN_TICKS)
                player.displayClientMessage(reason, true);
        }
        this.waitingPlayers.keySet().retainAll(waiting);
    }

    private @Nullable Component waitReason(Player player){
        if(!this.on)
            return Component.translatable("launchpads.wait.off");
        if(this.isWaterlogged() || player.isInLiquid())
            return Component.translatable("launchpads.wait.liquid");
        if(!this.ready)
            return this.checks[this.data.activeTarget()].statusText(this.type);
        return this.targetFor(player) >= 0 ? null : Component.translatable("launchpads.wait.filtered");
    }

    /**
     * The target the pad's filters give an entity, or -1.
     */
    private int targetFor(Entity entity){
        if(this.type.isAdvanced() && this.data.targetMode() == TargetMode.SORT_BY_FILTER)
            return this.sortTarget(entity);
        return this.data.active().filters().allows(entity) ? this.data.activeTarget() : -1;
    }

    /**
     * Where the pad would launch an entity standing on it, or null when it wouldn't.
     */
    public @Nullable BlockPos nextTarget(Entity entity){
        if(!this.ready || entity instanceof Player player && this.staysOnPad(player))
            return null;
        int index = this.targetFor(entity);
        return index < 0 ? null : this.data.target(index).pos().map(GlobalPos::pos).orElse(null);
    }

    /**
     * The first saved target whose filters take the entity, or -1.
     */
    private int sortTarget(Entity entity){
        for(int i = 0; i < this.checks.length; i++){
            TargetSlot slot = this.data.target(i);
            if(slot.hasTarget() && slot.filters().allows(entity))
                return i;
        }
        return -1;
    }

    /**
     * The entities of one group launch: nearest to the centre first, within the entity and player limits.
     */
    private List<Entity> selectGroup(List<Entity> eligible){
        Vec3 center = this.launchPoint();
        List<Entity> sorted = new ArrayList<>(eligible);
        sorted.sort(Comparator.comparingDouble(entity -> {
            double dx = entity.getX() - center.x, dz = entity.getZ() - center.z;
            return dx * dx + dz * dz;
        }));
        int maxEntities = LaunchPadsConfig.groupLaunchMaxEntities.get(), maxPlayers = LaunchPadsConfig.groupLaunchMaxPlayers.get();
        int entities = 0, players = 0;
        List<Entity> group = new ArrayList<>();
        for(Entity entity : sorted){
            int count = 0, playerCount = 0;
            for(Entity part : parts(entity)){
                count++;
                if(part instanceof Player)
                    playerCount++;
            }
            if(entities + count > maxEntities || players + playerCount > maxPlayers)
                continue;
            group.add(entity);
            entities += count;
            players += playerCount;
        }
        return group;
    }

    private static List<Entity> parts(Entity entity){
        List<Entity> parts = new ArrayList<>();
        parts.add(entity);
        for(Entity passenger : entity.getIndirectPassengers())
            parts.add(passenger);
        return parts;
    }

    private static @Nullable Player firstPlayer(Entity entity){
        for(Entity part : parts(entity)){
            if(part instanceof Player player)
                return player;
        }
        return null;
    }

    private void launchBatch(List<Entity> entities, long time){
        TargetMode mode = this.type.isAdvanced() ? this.data.targetMode() : TargetMode.MANUAL;
        List<Integer> randomOrder = null;
        if(mode == TargetMode.RANDOM){
            randomOrder = new ArrayList<>(this.filledTargets(0));
            Collections.shuffle(randomOrder, new java.util.Random(this.level.getRandom().nextLong()));
        }

        PadData data = this.data;
        int firstTarget = -1, lastTarget = -1;
        boolean sortedItems = false;
        for(Entity entity : entities){
            int target = -1;
            for(int index : this.candidates(entity, mode, randomOrder)){
                if(this.canSendTo(entity, index)){
                    target = index;
                    break;
                }
            }
            if(target < 0 || !this.launch(entity, target)){
                this.cooldowns.put(entity.getUUID(), time + RETRY_TICKS);
                continue;
            }
            if(firstTarget < 0)
                firstTarget = target;
            lastTarget = target;
            this.cooldowns.put(entity.getUUID(), time + LaunchPadsConfig.cooldownTicks.get());
            for(Entity part : parts(entity)){
                if(part instanceof ServerPlayer player)
                    LaunchPadsTriggers.LIFTOFF.trigger(player);
            }
            if(mode == TargetMode.ROUND_TRIP){
                Player player = firstPlayer(entity);
                if(player != null)
                    data = data.withRoundTrip(player.getUUID(), target);
            }
            if(mode == TargetMode.SORT_BY_FILTER && EntityKind.of(entity) == EntityKind.ITEMS){
                this.sortedItemTargets.add(target);
                sortedItems = true;
            }
        }
        if(lastTarget < 0)
            return;

        if(sortedItems && this.sortedItemTargets.size() >= 2 && this.level instanceof ServerLevel serverLevel){
            Vec3 center = Vec3.atCenterOf(this.worldPosition);
            double range = LaunchPadsTriggers.SORTING_OFFICE_RANGE;
            for(ServerPlayer player : serverLevel.getPlayers(player -> player.distanceToSqr(center) <= range * range))
                LaunchPadsTriggers.SORTING_OFFICE.trigger(player);
        }

        this.playSound(this.type.isAdvanced() ? LaunchPadsSounds.ADVANCED_LAUNCH : LaunchPadsSounds.LAUNCH);
        this.playSound(this.type.isAdvanced() ? LaunchPadsSounds.ADVANCED_LAUNCH_AIR : LaunchPadsSounds.LAUNCH_AIR);
        this.level.blockEvent(this.worldPosition, this.getBlockState().getBlock(), LAUNCH_EVENT, lastTarget);

        if(mode == TargetMode.CYCLE){
            List<Integer> next = this.filledTargets(firstTarget + 1);
            if(!next.isEmpty())
                data = data.withActiveTarget(next.getFirst());
        }else if(mode == TargetMode.RANDOM || mode == TargetMode.SORT_BY_FILTER)
            data = data.withActiveTarget(lastTarget);
        this.changeData(data);
    }

    /**
     * The targets to try for an entity, in order.
     */
    private List<Integer> candidates(Entity entity, TargetMode mode, @Nullable List<Integer> randomOrder){
        int active = this.data.activeTarget();
        return switch(mode){
            case MANUAL -> List.of(active);
            case SORT_BY_FILTER -> {
                int own = this.sortTarget(entity);
                yield own < 0 ? List.of() : List.of(own);
            }
            case RANDOM -> randomOrder == null ? List.of() : randomOrder;
            case ROUND_TRIP -> {
                Player player = firstPlayer(entity);
                if(player == null)
                    yield this.filledTargets(active);
                yield this.filledTargets(this.data.lastRoundTripTarget(player.getUUID()).map(last -> last + 1).orElse(0));
            }
            case CYCLE, PULSE_CYCLES, SIGNAL_STRENGTH_PICKS, PULSE_RANDOMIZES -> this.filledTargets(active);
        };
    }

    /**
     * The indices of the saved targets, starting at {@code start} and wrapping around.
     */
    private List<Integer> filledTargets(int start){
        List<Integer> filled = new ArrayList<>();
        int count = this.type.targets();
        for(int i = 0; i < count; i++){
            int index = Math.floorMod(start + i, count);
            if(this.data.target(index).hasTarget())
                filled.add(index);
        }
        return filled;
    }

    /**
     * The first usable saved target from {@code start} on, wrapping around, or -1.
     */
    private int nextUsable(int start){
        for(int index : this.filledTargets(start)){
            if(this.checks[index].isUsable())
                return index;
        }
        return -1;
    }

    private boolean canSendTo(Entity entity, int index){
        TargetSlot slot = this.data.target(index);
        TargetCheck check = this.checks[index];
        if(slot.pos().isEmpty() || !check.isUsable())
            return false;
        if(check.unloaded())
            return firstPlayer(entity) != null;
        double width = 0, height = 0;
        for(Entity part : parts(entity)){
            width = Math.max(width, part.getBbWidth());
            height = Math.max(height, part.getBoundingBox().maxY - entity.getY());
        }
        BlockPos target = slot.pos().get().pos();
        return TargetChecker.hasRoom(this.level, target, topOf(check, target), width, height);
    }

    private boolean launch(Entity entity, int index){
        TargetSlot slot = this.data.target(index);
        BlockPos target = slot.pos().orElseThrow().pos();
        double top = topOf(this.checks[index], target);
        double apex = Trajectory.apexY(this.padTop(), top, this.arcHeight(slot));
        return Flights.launch(entity, this.worldPosition, this.data.color(), new Vec3(target.getX() + 0.5, top, target.getZ() + 0.5), apex);
    }

    private void switchActiveTarget(int index){
        if(index == this.data.activeTarget())
            return;
        this.changeData(this.data.withActiveTarget(index));
        this.playSound(LaunchPadsSounds.TARGET_SWITCH);
    }

    private void playSound(SoundEvent sound){
        this.level.playSound(null, this.worldPosition, sound, SoundSource.BLOCKS, 1, 1);
    }

    private void changeData(PadData data){
        data = data.normalized(this.type);
        if(data.equals(this.data))
            return;
        if(!data.targets().equals(this.data.targets())){
            this.checksDirty = true;
            this.pathDirty = true;
            this.pendingSignalPick = true;
        }
        if(data.targetMode() != this.data.targetMode()){
            this.sortedItemTargets.clear();
            this.pendingSignalPick = true;
        }
        this.data = data;
        this.dataChanged();
    }

    public void dye(DyeColor color, Player player, ItemStack stack){
        if(color == this.data.color())
            return;
        this.changeData(this.data.withColor(color));
        if(!player.getAbilities().instabuild)
            stack.shrink(1);
        this.playSound(LaunchPadsSounds.DYE);
        this.playSound(LaunchPadsSounds.DYE_AIR);
        if(this.level instanceof ServerLevel serverLevel)
            serverLevel.sendParticles(new DustParticleOptions(Vec3.fromRGB24(NeonColor.of(color).core()).toVector3f(), 1), this.worldPosition.getX() + 0.5, this.padTop() + 0.1, this.worldPosition.getZ() + 0.5, 6, 0.3, 0.05, 0.3, 0);
    }

    /**
     * Sneak + right-click on the Advanced pad: steps to the next saved target, usable or not.
     */
    public void switchToNextTarget(Player player){
        List<Integer> filled = this.filledTargets(this.data.activeTarget() + 1);
        if(filled.isEmpty()){
            player.displayClientMessage(TargetCheck.NO_TARGET.statusText(this.type), true);
            return;
        }
        int next = filled.getFirst();
        if(next == this.data.activeTarget()){
            player.displayClientMessage(Component.translatable("launchpads.action.only_target", this.coloredName(next))
                .append(" · ").append(this.checks[next].statusText(this.type)), true);
            return;
        }
        this.switchActiveTarget(next);
        player.displayClientMessage(Component.translatable("launchpads.action.switched", LaunchPadBlock.gold(next + 1), this.coloredName(next))
            .append(" · ").append(this.checks[next].statusText(this.type)), true);
    }

    /**
     * The name of a target in the pad's colour.
     */
    public Component coloredName(int index){
        return this.data.target(index).displayName().copy().withColor(NeonColor.of(this.data.color()).core());
    }

    /**
     * Sneak + right-click on the Launch Pad: shows the target in the action bar. Client side.
     */
    public static void showTarget(LaunchPadBlockEntity entity, Player player){
        int index = entity.data.activeTarget();
        TargetSlot slot = entity.data.target(index);
        Component status = entity.checks[index].statusText(entity.type);
        if(slot.pos().isEmpty())
            player.displayClientMessage(status, true);
        else{
            BlockPos pos = slot.pos().get().pos();
            Component coordinates = LaunchPadBlock.gold(Component.translatable("launchpads.coordinates", pos.getX(), pos.getY(), pos.getZ()));
            player.displayClientMessage(Component.translatable("launchpads.action.target", entity.coloredName(index), coordinates, status), true);
        }
        BlockPos pos = entity.worldPosition;
        entity.level.playLocalSound(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, LaunchPadsSounds.SHOW_TARGET, SoundSource.BLOCKS, 1, 1, false);
    }

    public void openScreen(Player player){
        if(!(player instanceof ServerPlayer serverPlayer))
            return;
        this.viewers.add(player.getUUID());
        this.pathDirty = true;
        LaunchPads.CHANNEL.sendToPlayer(serverPlayer, new PacketOpenPadScreen(this.worldPosition));
    }

    public void closeScreen(Player player){
        this.viewers.remove(player.getUUID());
    }

    public boolean isViewer(Player player){
        return this.viewers.contains(player.getUUID());
    }

    public boolean isAimer(Player player){
        return this.aimers.contains(player.getUUID());
    }

    public void startAiming(Player player){
        this.aimers.add(player.getUUID());
    }

    public void stopAiming(Player player){
        this.aimers.remove(player.getUUID());
    }

    public void setPower(PowerMode power){
        if(power != this.data.power())
            this.toggledOn = true;
        this.changeData(this.data.withPower(power));
    }

    public void setTrajectory(TrajectoryMode trajectory){
        this.changeData(this.data.withTrajectory(trajectory));
    }

    public void setTargetMode(TargetMode targetMode){
        this.changeData(this.data.withTargetMode(targetMode));
    }

    public void setGroupLaunch(boolean groupLaunch){
        this.changeData(this.data.withGroupLaunch(groupLaunch));
    }

    public void setLaunchDelay(int launchDelay){
        this.changeData(this.data.withLaunchDelay(launchDelay));
    }

    public void setActiveTarget(int index){
        if(index >= 0 && index < this.type.targets())
            this.changeData(this.data.withActiveTarget(index));
    }

    public void setTargetName(int index, String name){
        if(index >= 0 && index < this.type.targets() && this.data.target(index).hasTarget())
            this.changeData(this.data.withTarget(index, this.data.target(index).withName(name)));
    }

    public void setArcHeight(int index, int arcHeight){
        if(index >= 0 && index < this.type.targets()){
            int clamped = Math.clamp(arcHeight, TargetSlot.MIN_ARC_HEIGHT, this.type.maxArcHeight());
            this.changeData(this.data.withTarget(index, this.data.target(index).withArcHeight(clamped)));
        }
    }

    public void setFilters(int index, KindFilters filters){
        if(index >= 0 && index < this.type.targets())
            this.changeData(this.data.withTarget(index, this.data.target(index).withFilters(filters)));
    }

    /**
     * How far from the pad a player can aim it.
     */
    public double aimRange(){
        return Math.max(AIM_RANGE, this.type.range());
    }

    /**
     * Sets a target from aim mode, if it can be set.
     * @return the failed check, or {@code null} when the target was set
     */
    public @Nullable TargetCheck setTarget(int index, BlockPos pos, int arcHeight){
        if(index < 0 || index >= this.type.targets())
            return TargetCheck.NO_TARGET;
        GlobalPos target = GlobalPos.of(this.level.dimension(), pos);
        TargetCheck failed = TargetChecker.checkPlacement(this.level, this.worldPosition, this.type, target);
        if(failed != null)
            return failed;
        // A player who aims at a block has it loaded: don't load chunks for anyone else
        if(!this.level.isLoaded(pos))
            return TargetCheck.of(TargetCheck.Status.OUT_OF_RANGE, (int)Math.ceil(TargetChecker.horizontalDistance(this.worldPosition, pos)), Double.NaN);
        TargetSlot slot = this.data.target(index).withTarget(target, this.level.getBlockState(pos).getBlock());
        slot = slot.withArcHeight(Math.clamp(arcHeight, TargetSlot.MIN_ARC_HEIGHT, this.type.maxArcHeight()));
        TargetCheck check = TargetChecker.check(this.level, this.worldPosition, this.type, slot, null);
        if(check.status() == TargetCheck.Status.NOTHING_TO_LAND_ON || check.status() == TargetCheck.Status.NO_ROOM)
            return check;
        PadData data = this.data.withTarget(index, slot);
        if(!data.active().hasTarget())
            data = data.withActiveTarget(index);
        this.changeData(data);
        this.playSound(LaunchPadsSounds.CHEVRONS_TURN);
        return null;
    }

    public void clearTarget(int index){
        if(index < 0 || index >= this.type.targets())
            return;
        // In Manual the player picks the active target, the other modes go on with the next one
        int next = index;
        if(this.data.targetMode() != TargetMode.MANUAL && index == this.data.activeTarget()){
            for(int filled : this.filledTargets(index + 1)){
                next = filled;
                break;
            }
        }
        PadData data = this.data.withTarget(index, this.data.target(index).withoutTarget());
        this.changeData(next == index ? data : data.withActiveTarget(next));
    }

    @Override
    public boolean triggerEvent(int id, int param){
        if(id != LAUNCH_EVENT)
            return super.triggerEvent(id, param);
        if(this.level != null && this.level.isClientSide())
            PadEffects.launch(this, param);
        return true;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries){
        this.registries = registries;
        super.saveAdditional(tag, registries);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries){
        this.registries = registries;
        super.loadAdditional(tag, registries);
    }

    @Override
    protected CompoundTag writeData(){
        CompoundTag tag = new CompoundTag();
        this.store(tag, "pad", PadData.CODEC, this.data);
        this.store(tag, "checks", CHECKS_CODEC, List.of(this.checks));
        tag.putBoolean("toggled_on", this.toggledOn);
        return tag;
    }

    @Override
    protected CompoundTag writeClientData(){
        CompoundTag tag = this.writeData();
        tag.putBoolean("on", this.on);
        tag.putBoolean("ready", this.ready);
        tag.putLong("countdown_start", this.countdownStart);
        tag.putLong("countdown_end", this.countdownEnd);
        return tag;
    }

    @Override
    protected void readData(CompoundTag tag){
        this.data = this.read(tag, "pad", PadData.CODEC).orElse(PadData.defaultFor(this.type)).normalized(this.type);
        List<TargetCheck> checks = this.read(tag, "checks", CHECKS_CODEC).orElse(List.of());
        for(int i = 0; i < this.checks.length; i++)
            this.checks[i] = i < checks.size() ? checks.get(i) : TargetCheck.NO_TARGET;
        this.toggledOn = readBoolean(tag, "toggled_on", true);
        this.on = readBoolean(tag, "on", this.on);
        this.ready = readBoolean(tag, "ready", this.ready);
        this.countdownStart = readLong(tag, "countdown_start", -1);
        this.countdownEnd = readLong(tag, "countdown_end", -1);
        this.checksDirty = true;
        this.pathDirty = true;
    }

    /**
     * Keeps what can be encoded of a value, like reading keeps what can be decoded.
     */
    private <T> void store(CompoundTag tag, String key, Codec<T> codec, T value){
        codec.encodeStart(this.ops(), value)
            .resultOrPartial(error -> LaunchPads.LOGGER.error("Failed to encode field ({}={}): {}", key, value, error))
            .ifPresent(encoded -> tag.put(key, encoded));
    }

    /**
     * A value from the tag, or nothing when it's missing or can't be decoded.
     */
    private <T> Optional<T> read(CompoundTag tag, String key, Codec<T> codec){
        Tag value = tag.get(key);
        return value == null ? Optional.empty() : codec.parse(this.ops(), value)
            .resultOrPartial(error -> LaunchPads.LOGGER.error("Failed to read field ({}={}): {}", key, value, error));
    }

    private static boolean readBoolean(CompoundTag tag, String key, boolean fallback){
        return tag.contains(key, Tag.TAG_ANY_NUMERIC) ? tag.getBoolean(key) : fallback;
    }

    private static long readLong(CompoundTag tag, String key, long fallback){
        return tag.contains(key, Tag.TAG_ANY_NUMERIC) ? tag.getLong(key) : fallback;
    }

    /**
     * The items in item filters need the registries, which Core Lib's read and write methods don't get.
     */
    private DynamicOps<Tag> ops(){
        HolderLookup.Provider registries = this.level == null ? this.registries : this.level.registryAccess();
        return registries.createSerializationContext(NbtOps.INSTANCE);
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput components){
        super.applyImplicitComponents(components);
        PadData data = components.get(LaunchPadsComponents.PAD_DATA);
        if(data != null){
            this.data = data.normalized(this.type);
            this.checksDirty = true;
            this.pathDirty = true;
            this.pendingSignalPick = true;
        }
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components){
        super.collectImplicitComponents(components);
        if(!this.data.equals(PadData.defaultFor(this.type)))
            components.set(LaunchPadsComponents.PAD_DATA, this.data);
    }
}
