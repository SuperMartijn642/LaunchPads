package com.supermartijn642.launchpads.block;

import com.supermartijn642.launchpads.LaunchPadsConfig;
import com.supermartijn642.launchpads.LaunchPadsSounds;
import com.supermartijn642.launchpads.LaunchPadsTags;
import com.supermartijn642.launchpads.LaunchPadsTriggers;
import com.supermartijn642.launchpads.flight.FlightEntity;
import com.supermartijn642.launchpads.flight.Flights;
import com.supermartijn642.launchpads.flight.Trajectory;
import com.supermartijn642.launchpads.pad.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.*;

final class LaunchPadLauncher {

    private static final int RETRY_TICKS = 10;
    private static final int COUNTDOWN_SOUND_INTERVAL = 10;
    private static final int EXPLAIN_TICKS = 20;
    private static final double ON_PAD_BELOW = 0.05, ON_PAD_ABOVE = 0.1;
    private static final double STEP_OFF_DISTANCE = 1;

    private final LaunchPadBlockEntity pad;
    private final Map<UUID,Long> cooldowns = new HashMap<>();
    private final Map<UUID,Long> countdownEnds = new HashMap<>();
    private long groupCountdownEnd = -1, pulseCountdownEnd = -1;
    private final Set<UUID> mustStepOff = new HashSet<>();
    private final Map<UUID,Integer> waitingPlayers = new HashMap<>();
    private final Set<Integer> sortedItemTargets = new HashSet<>();

    LaunchPadLauncher(LaunchPadBlockEntity pad){
        this.pad = pad;
    }

    void launchOnPulse(long time){
        int delay = this.delayTicks();
        if(delay > 0 && this.pulseCountdownEnd >= 0)
            return;
        List<Entity> eligible = this.eligibleEntities(this.entitiesOnPad(), time);
        if(eligible.isEmpty())
            return;
        if(delay > 0)
            this.pulseCountdownEnd = time + delay;
        else
            this.launchEligible(eligible, time);
    }

    void removeExpiredCooldowns(long time){
        this.cooldowns.values().removeIf(end -> end <= time);
    }

    void clearSortedItemTargets(){
        this.sortedItemTargets.clear();
    }

    void handleEntities(long time){
        List<Entity> onPad = this.entitiesOnPad();
        if(onPad.isEmpty() && this.isIdle())
            return;
        BlockPos padPos = this.pad.getBlockPos();
        Set<UUID> present = new HashSet<>();
        for(Entity entity : onPad){
            present.add(entity.getUUID());
            FlightEntity flightEntity = FlightEntity.of(entity);
            FlightEntity.Landing landing = flightEntity.launchpads$getLanding();
            // An entity that lands back on the pad that launched it must step off first
            if(landing != null && padPos.equals(landing.pad()) && padPos.equals(landing.landedOn()) && landing.maxDistance() < STEP_OFF_DISTANCE){
                this.mustStepOff.add(entity.getUUID());
                flightEntity.launchpads$setLanding(new FlightEntity.Landing(landing.pad(), null, landing.maxDistance(), landing.gameTime()));
            }
        }
        this.mustStepOff.retainAll(present);
        this.explainWaiting(onPad);

        if(!this.pad.isReady()){
            this.countdownEnds.clear();
            this.groupCountdownEnd = -1;
            this.pulseCountdownEnd = -1;
            this.updateCountdown(time);
            return;
        }

        List<Entity> eligible = this.eligibleEntities(onPad, time);
        int delay = this.delayTicks();
        if(this.pad.getData().effectivePower() == PowerMode.LAUNCH_ON_PULSE){
            this.countdownEnds.clear();
            this.groupCountdownEnd = -1;
            if(this.pulseCountdownEnd >= 0){
                if(eligible.isEmpty())
                    this.pulseCountdownEnd = -1;
                else if(time >= this.pulseCountdownEnd){
                    this.pulseCountdownEnd = -1;
                    this.launchEligible(eligible, time);
                }
            }
        }else if(this.launchesGroups()){
            this.countdownEnds.clear();
            this.pulseCountdownEnd = -1;
            if(eligible.isEmpty())
                this.groupCountdownEnd = -1;
            else{
                if(this.groupCountdownEnd < 0)
                    this.groupCountdownEnd = time + delay;
                if(time >= this.groupCountdownEnd){
                    this.groupCountdownEnd = -1;
                    this.launchEligible(eligible, time);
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

    private boolean isIdle(){
        return this.mustStepOff.isEmpty() && this.countdownEnds.isEmpty() && this.waitingPlayers.isEmpty()
            && this.groupCountdownEnd < 0 && this.pulseCountdownEnd < 0 && this.pad.getCountdownEnd() < 0;
    }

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
        if(end != this.pad.getCountdownEnd())
            this.pad.setCountdown(end < 0 ? -1 : end - this.delayTicks(), end);
        if(end > time && (end - time) % COUNTDOWN_SOUND_INTERVAL == 0)
            this.pad.playSound(LaunchPadsSounds.COUNTDOWN);
    }

    private int delayTicks(){
        return this.pad.getPadType().isAdvanced() ? this.pad.getData().launchDelay() * 10 : 0;
    }

    private boolean launchesGroups(){
        return this.pad.getPadType().isAdvanced() && this.pad.getData().groupLaunch();
    }

    private List<Entity> entitiesOnPad(){
        double top = this.pad.padTop();
        int x = this.pad.getBlockPos().getX(), z = this.pad.getBlockPos().getZ();
        AABB area = new AABB(x, top - ON_PAD_BELOW, z, x + 1, top + 1, z + 1);
        // Arrows below the top stick in the side, where they would only get stuck again
        return this.pad.getLevel().getEntities((Entity)null, area, entity -> !entity.isPassenger() && (entity.onGround() || Flights.isStuckArrow(entity) && entity.getY() >= top)
            && entity.getBlockX() == x && entity.getBlockZ() == z
            && entity.getY() >= top - ON_PAD_BELOW && entity.getY() <= top + ON_PAD_ABOVE);
    }

    private List<Entity> eligibleEntities(List<Entity> onPad, long time){
        return onPad.stream().filter(entity -> this.canLaunch(entity, time)).toList();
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
        if(landing != null && this.pad.getBlockPos().equals(landing.landedOn()) && time - landing.gameTime() < LaunchPadsConfig.chainDelayTicks.get())
            return false;
        return this.targetFor(entity) >= 0;
    }

    private boolean staysOnPad(Player player){
        return player.isShiftKeyDown() || player.isSpectator() || player.getAbilities().flying || this.pad.isViewer(player) || this.pad.isAimer(player);
    }

    private void explainWaiting(List<Entity> onPad){
        Set<UUID> waiting = new HashSet<>();
        for(Entity entity : onPad){
            if(!(entity instanceof ServerPlayer player) || this.staysOnPad(player) || this.mustStepOff.contains(player.getUUID()))
                continue;
            Component reason = LaunchPadMessages.waitReason(this.pad, this, player);
            if(reason == null)
                continue;
            waiting.add(player.getUUID());
            if(this.waitingPlayers.merge(player.getUUID(), 1, Integer::sum) == EXPLAIN_TICKS)
                player.displayClientMessage(reason, true);
        }
        this.waitingPlayers.keySet().retainAll(waiting);
    }

    int targetFor(Entity entity){
        PadData data = this.pad.getData();
        TargetMode mode = this.pad.getPadType().isAdvanced() ? data.targetMode() : TargetMode.MANUAL;
        return switch(mode){
            case MANUAL -> data.active().filters().allows(entity) ? data.activeTarget() : -1;
            case SORT_BY_FILTER -> this.firstAllowed(entity, 0);
            case ROUND_TRIP -> this.firstAllowed(entity, this.roundTripStart(entity));
            case RANDOM, CYCLE, PULSE_CYCLES, SIGNAL_STRENGTH_PICKS, PULSE_RANDOMIZES -> this.firstAllowed(entity, data.activeTarget());
        };
    }

    @Nullable
    BlockPos nextTarget(Entity entity){
        if(!this.pad.isReady() || entity instanceof Player player && this.staysOnPad(player))
            return null;
        int index = this.targetFor(entity);
        GlobalPos target = index < 0 ? null : this.pad.getData().target(index).pos();
        return target == null ? null : target.pos();
    }

    private int firstAllowed(Entity entity, int start){
        int count = this.pad.getPadType().targets();
        for(int i = 0; i < count; i++){
            int index = Math.floorMod(start + i, count);
            TargetSlot slot = this.pad.getData().target(index);
            if(slot.hasTarget() && slot.filters().allows(entity))
                return index;
        }
        return -1;
    }

    private int roundTripStart(Entity entity){
        PadData data = this.pad.getData();
        Player player = firstPlayer(entity);
        if(player == null)
            return data.activeTarget();
        Integer last = data.lastRoundTripTarget(player.getUUID());
        return last == null ? 0 : last + 1;
    }

    private List<Entity> selectGroup(List<Entity> eligible){
        Vec3 center = this.pad.launchPoint();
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
        if(!entity.isVehicle())
            return List.of(entity);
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

    private void launchEligible(List<Entity> eligible, long time){
        this.launchBatch(this.launchesGroups() ? this.selectGroup(eligible) : eligible, time);
    }

    private void launchBatch(List<Entity> entities, long time){
        Level level = this.pad.getLevel();
        boolean advanced = this.pad.getPadType().isAdvanced();
        PadData data = this.pad.getData();
        TargetMode mode = advanced ? data.targetMode() : TargetMode.MANUAL;
        List<Integer> randomOrder = null;
        if(mode == TargetMode.RANDOM){
            randomOrder = this.pad.filledTargets(0);
            Collections.shuffle(randomOrder, new Random(level.getRandom().nextLong()));
        }

        int firstTarget = -1, lastTarget = -1;
        boolean sortedItems = false;
        for(Entity entity : entities){
            int target = -1;
            for(int index : this.candidates(entity, mode, randomOrder)){
                if(data.target(index).filters().allows(entity) && this.canSendTo(entity, index)){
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

        if(sortedItems && this.sortedItemTargets.size() >= 2 && level instanceof ServerLevel serverLevel){
            Vec3 center = Vec3.atCenterOf(this.pad.getBlockPos());
            double range = LaunchPadsTriggers.SORTING_OFFICE_RANGE;
            for(ServerPlayer player : serverLevel.getPlayers(player -> player.distanceToSqr(center) <= range * range))
                LaunchPadsTriggers.SORTING_OFFICE.trigger(player);
        }

        this.pad.playSound(advanced ? LaunchPadsSounds.ADVANCED_LAUNCH : LaunchPadsSounds.LAUNCH);
        this.pad.playSound(advanced ? LaunchPadsSounds.ADVANCED_LAUNCH_AIR : LaunchPadsSounds.LAUNCH_AIR);
        level.blockEvent(this.pad.getBlockPos(), this.pad.getBlockState().getBlock(), LaunchPadBlockEntity.LAUNCH_EVENT, lastTarget);

        if(mode == TargetMode.CYCLE){
            List<Integer> next = this.pad.filledTargets(firstTarget + 1);
            if(!next.isEmpty())
                data = data.withActiveTarget(next.getFirst());
        }else if(mode == TargetMode.RANDOM || mode == TargetMode.SORT_BY_FILTER)
            data = data.withActiveTarget(lastTarget);
        this.pad.changeData(data);
    }

    private List<Integer> candidates(Entity entity, TargetMode mode, @Nullable List<Integer> randomOrder){
        int active = this.pad.getData().activeTarget();
        return switch(mode){
            case MANUAL -> List.of(active);
            case SORT_BY_FILTER -> {
                int own = this.firstAllowed(entity, 0);
                yield own < 0 ? List.of() : List.of(own);
            }
            case RANDOM -> randomOrder == null ? List.of() : randomOrder;
            case ROUND_TRIP -> this.pad.filledTargets(this.roundTripStart(entity));
            case CYCLE, PULSE_CYCLES, SIGNAL_STRENGTH_PICKS, PULSE_RANDOMIZES -> this.pad.filledTargets(active);
        };
    }

    private boolean canSendTo(Entity entity, int index){
        GlobalPos global = this.pad.getData().target(index).pos();
        TargetCheck check = this.pad.getCheck(index);
        if(global == null || !check.isUsable())
            return false;
        if(check.unloaded())
            return firstPlayer(entity) != null;
        double width = 0, height = 0;
        for(Entity part : parts(entity)){
            width = Math.max(width, part.getBbWidth());
            height = Math.max(height, part.getBoundingBox().maxY - entity.getY());
        }
        BlockPos target = global.pos();
        return TargetChecker.hasRoom(this.pad.getLevel(), target, LaunchPadBlockEntity.topOf(check, target), width, height);
    }

    private boolean launch(Entity entity, int index){
        TargetSlot slot = this.pad.getData().target(index);
        BlockPos target = slot.pos().pos();
        double top = LaunchPadBlockEntity.topOf(this.pad.getCheck(index), target);
        double apex = Trajectory.apexY(this.pad.padTop(), top, this.pad.arcHeight(slot));
        return Flights.launch(entity, this.pad.getBlockPos(), this.pad.getData().color(), new Vec3(target.getX() + 0.5, top, target.getZ() + 0.5), apex);
    }
}
