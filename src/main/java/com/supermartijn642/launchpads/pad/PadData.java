package com.supermartijn642.launchpads.pad;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.DyeColor;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Everything a pad keeps when it is broken: colour, settings, targets and Round trip memory. Stored in the block entity and
 * in the item as the {@code launchpads:pad_data} component.
 */
public record PadData(DyeColor color, PowerMode power, TrajectoryMode trajectory, List<TargetSlot> targets, int activeTarget,
                      TargetMode targetMode, boolean groupLaunch, int launchDelay, List<RoundTripEntry> roundTrip) {

    /**
     * Launch delay in half seconds: 0 is off, 6 is 3 seconds.
     */
    public static final int MAX_LAUNCH_DELAY = 6;
    public static final int MAX_ROUND_TRIP_PLAYERS = 64;

    public record RoundTripEntry(UUID player, int target) {
        public static final Codec<RoundTripEntry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            UUIDUtil.CODEC.fieldOf("player").forGetter(RoundTripEntry::player),
            Codec.intRange(0, 3).fieldOf("target").forGetter(RoundTripEntry::target)
        ).apply(instance, RoundTripEntry::new));
        public static final StreamCodec<ByteBuf,RoundTripEntry> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, RoundTripEntry::player,
            ByteBufCodecs.VAR_INT, RoundTripEntry::target,
            RoundTripEntry::new
        );
    }

    public static final Codec<PadData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
        DyeColor.CODEC.optionalFieldOf("color", NeonColor.DEFAULT).forGetter(PadData::color),
        PowerMode.CODEC.optionalFieldOf("power", PowerMode.DEFAULT).forGetter(PadData::power),
        TrajectoryMode.CODEC.optionalFieldOf("trajectory", TrajectoryMode.OFF).forGetter(PadData::trajectory),
        TargetSlot.CODEC.listOf(0, 4).optionalFieldOf("targets", List.of()).forGetter(PadData::targets),
        Codec.intRange(0, 3).optionalFieldOf("active_target", 0).forGetter(PadData::activeTarget),
        TargetMode.CODEC.optionalFieldOf("target_mode", TargetMode.MANUAL).forGetter(PadData::targetMode),
        Codec.BOOL.optionalFieldOf("group_launch", false).forGetter(PadData::groupLaunch),
        Codec.intRange(0, MAX_LAUNCH_DELAY).optionalFieldOf("launch_delay", 0).forGetter(PadData::launchDelay),
        RoundTripEntry.CODEC.listOf().optionalFieldOf("round_trip", List.of()).forGetter(PadData::roundTrip)
    ).apply(instance, PadData::new));
    private static final StreamCodec<RegistryFriendlyByteBuf,List<TargetSlot>> TARGETS_STREAM_CODEC = TargetSlot.STREAM_CODEC.apply(ByteBufCodecs.list(4));
    private static final StreamCodec<ByteBuf,List<RoundTripEntry>> ROUND_TRIP_STREAM_CODEC = RoundTripEntry.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_ROUND_TRIP_PLAYERS));
    // Written out, this version's composite codecs stop before nine fields
    public static final StreamCodec<RegistryFriendlyByteBuf,PadData> STREAM_CODEC = StreamCodec.of(
        (buffer, data) -> {
            DyeColor.STREAM_CODEC.encode(buffer, data.color);
            PowerMode.STREAM_CODEC.encode(buffer, data.power);
            TrajectoryMode.STREAM_CODEC.encode(buffer, data.trajectory);
            TARGETS_STREAM_CODEC.encode(buffer, data.targets);
            ByteBufCodecs.VAR_INT.encode(buffer, data.activeTarget);
            TargetMode.STREAM_CODEC.encode(buffer, data.targetMode);
            ByteBufCodecs.BOOL.encode(buffer, data.groupLaunch);
            ByteBufCodecs.VAR_INT.encode(buffer, data.launchDelay);
            ROUND_TRIP_STREAM_CODEC.encode(buffer, data.roundTrip);
        },
        buffer -> new PadData(
            DyeColor.STREAM_CODEC.decode(buffer),
            PowerMode.STREAM_CODEC.decode(buffer),
            TrajectoryMode.STREAM_CODEC.decode(buffer),
            TARGETS_STREAM_CODEC.decode(buffer),
            ByteBufCodecs.VAR_INT.decode(buffer),
            TargetMode.STREAM_CODEC.decode(buffer),
            ByteBufCodecs.BOOL.decode(buffer),
            ByteBufCodecs.VAR_INT.decode(buffer),
            ROUND_TRIP_STREAM_CODEC.decode(buffer)
        )
    );

    public PadData {
        targets = List.copyOf(targets);
        roundTrip = List.copyOf(roundTrip.size() > MAX_ROUND_TRIP_PLAYERS ? roundTrip.subList(roundTrip.size() - MAX_ROUND_TRIP_PLAYERS, roundTrip.size()) : roundTrip);
        launchDelay = Math.clamp(launchDelay, 0, MAX_LAUNCH_DELAY);
    }

    public static PadData defaultFor(PadType type){
        return new PadData(NeonColor.DEFAULT, PowerMode.DEFAULT, TrajectoryMode.OFF, Collections.nCopies(type.targets(), TargetSlot.EMPTY), 0, TargetMode.MANUAL, false, 0, List.of());
    }

    /**
     * Makes the data fit the pad type: the right number of targets, and no Advanced settings on a Launch Pad.
     */
    public PadData normalized(PadType type){
        List<TargetSlot> targets = new ArrayList<>(this.targets);
        while(targets.size() < type.targets())
            targets.add(TargetSlot.EMPTY);
        while(targets.size() > type.targets())
            targets.removeLast();
        int active = Math.clamp(this.activeTarget, 0, type.targets() - 1);
        if(type.isAdvanced())
            return new PadData(this.color, this.power, this.trajectory, targets, active, this.targetMode, this.groupLaunch, this.launchDelay, this.roundTrip);
        TrajectoryMode trajectory = this.trajectory == TrajectoryMode.OFF ? TrajectoryMode.OFF : TrajectoryMode.ACTIVE;
        return new PadData(this.color, this.power, trajectory, targets, 0, TargetMode.MANUAL, false, 0, List.of());
    }

    /**
     * The power mode that applies: the redstone target modes use the signal themselves, so the pad is then always on.
     */
    public PowerMode effectivePower(){
        return this.targetMode.usesRedstone() ? PowerMode.ALWAYS_ON : this.power;
    }

    public TargetSlot target(int index){
        return this.targets.get(index);
    }

    public TargetSlot active(){
        return this.targets.get(this.activeTarget);
    }

    public int filledTargets(){
        return (int)this.targets.stream().filter(TargetSlot::hasTarget).count();
    }

    public PadData withColor(DyeColor color){
        return new PadData(color, this.power, this.trajectory, this.targets, this.activeTarget, this.targetMode, this.groupLaunch, this.launchDelay, this.roundTrip);
    }

    public PadData withPower(PowerMode power){
        return new PadData(this.color, power, this.trajectory, this.targets, this.activeTarget, this.targetMode, this.groupLaunch, this.launchDelay, this.roundTrip);
    }

    public PadData withTrajectory(TrajectoryMode trajectory){
        return new PadData(this.color, this.power, trajectory, this.targets, this.activeTarget, this.targetMode, this.groupLaunch, this.launchDelay, this.roundTrip);
    }

    public PadData withTarget(int index, TargetSlot target){
        List<TargetSlot> targets = new ArrayList<>(this.targets);
        targets.set(index, target);
        return new PadData(this.color, this.power, this.trajectory, targets, this.activeTarget, this.targetMode, this.groupLaunch, this.launchDelay, this.roundTrip);
    }

    public PadData withActiveTarget(int activeTarget){
        return new PadData(this.color, this.power, this.trajectory, this.targets, activeTarget, this.targetMode, this.groupLaunch, this.launchDelay, this.roundTrip);
    }

    public PadData withTargetMode(TargetMode targetMode){
        return new PadData(this.color, this.power, this.trajectory, this.targets, this.activeTarget, targetMode, this.groupLaunch, this.launchDelay, this.roundTrip);
    }

    /**
     * Switching Group launch on sets the launch delay to 1 second when it was off.
     */
    public PadData withGroupLaunch(boolean groupLaunch){
        int delay = groupLaunch && this.launchDelay == 0 ? 2 : this.launchDelay;
        return new PadData(this.color, this.power, this.trajectory, this.targets, this.activeTarget, this.targetMode, groupLaunch, delay, this.roundTrip);
    }

    public PadData withLaunchDelay(int launchDelay){
        return new PadData(this.color, this.power, this.trajectory, this.targets, this.activeTarget, this.targetMode, this.groupLaunch, launchDelay, this.roundTrip);
    }

    public Optional<Integer> lastRoundTripTarget(UUID player){
        return this.roundTrip.stream().filter(entry -> entry.player().equals(player)).map(RoundTripEntry::target).findFirst();
    }

    /**
     * Remembers the target a player used last; the most recent players are kept at the end, the oldest dropped first.
     */
    public PadData withRoundTrip(UUID player, int target){
        List<RoundTripEntry> roundTrip = new ArrayList<>(this.roundTrip);
        roundTrip.removeIf(entry -> entry.player().equals(player));
        roundTrip.add(new RoundTripEntry(player, target));
        return new PadData(this.color, this.power, this.trajectory, this.targets, this.activeTarget, this.targetMode, this.groupLaunch, this.launchDelay, roundTrip);
    }
}
