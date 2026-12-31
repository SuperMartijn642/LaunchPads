package com.supermartijn642.launchpads.block;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DynamicOps;
import com.supermartijn642.core.block.BaseBlockEntity;
import com.supermartijn642.core.block.TickableBlockEntity;
import com.supermartijn642.launchpads.LaunchPads;
import com.supermartijn642.launchpads.LaunchPadsComponents;
import com.supermartijn642.launchpads.LaunchPadsSounds;
import com.supermartijn642.launchpads.client.PadClientState;
import com.supermartijn642.launchpads.client.PadEffects;
import com.supermartijn642.launchpads.flight.Trajectory;
import com.supermartijn642.launchpads.packets.PacketOpenPadScreen;
import com.supermartijn642.launchpads.pad.*;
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
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.*;

public class LaunchPadBlockEntity extends BaseBlockEntity implements TickableBlockEntity {

    public static final int LAUNCH_EVENT = 1;
    private static final Codec<List<TargetCheck>> CHECKS_CODEC = TargetCheck.CODEC.listOf();
    private static final int CHECK_INTERVAL = 20, PATH_CHECK_INTERVAL = 40, IDLE_PATH_CHECK_INTERVAL = 120, CLEANUP_INTERVAL = 20;
    public static final double VIEWER_RANGE = 16;
    public static final double AIM_RANGE = 128;

    private final PadType type;
    private PadData data;
    private final TargetCheck[] checks;
    private boolean toggledOn = true;
    private boolean on, ready;
    private long countdownStart = -1, countdownEnd = -1;

    private boolean initialized, stateComputed;
    private int signal;
    private boolean checksDirty = true, pathDirty = true;
    private boolean pendingPulse, pendingSignalPick;
    private final Set<UUID> viewers = new HashSet<>(), aimers = new HashSet<>();
    private final LaunchPadLauncher launcher;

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
        Arrays.fill(this.checks, TargetCheck.NO_TARGET);
        this.launcher = new LaunchPadLauncher(this);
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

    public boolean isReady(){
        return this.ready;
    }

    public boolean isOn(){
        return this.on;
    }

    public long getCountdownStart(){
        return this.countdownStart;
    }

    public long getCountdownEnd(){
        return this.countdownEnd;
    }

    void setCountdown(long start, long end){
        this.countdownStart = start;
        this.countdownEnd = end;
        this.dataChanged();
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

    public int arcHeight(TargetSlot slot){
        return Math.min(slot.arcHeight(), this.type.maxArcHeight());
    }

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

    static double topOf(TargetCheck check, BlockPos target){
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
        this.launcher.handleEntities(time);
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
    boolean isWaterlogged(){
        BlockState state = this.getBlockState();
        return state.hasProperty(LaunchPadBlock.WATERLOGGED) && state.getValue(LaunchPadBlock.WATERLOGGED);
    }

    private boolean hasUsableTarget(){
        if(!this.type.isAdvanced() || this.data.targetMode() == TargetMode.MANUAL)
            return this.checks[this.data.activeTarget()].isUsable();
        for(int i = 0; i < this.checks.length; i++){
            if(this.data.target(i).hasTarget() && this.checks[i].isUsable())
                return true;
        }
        return false;
    }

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
            }else if(this.data.effectivePower() == PowerMode.LAUNCH_ON_PULSE && this.ready)
                this.launcher.launchOnPulse(time);
        }

        if(pick && mode == TargetMode.SIGNAL_STRENGTH_PICKS && this.signal > 0){
            List<Integer> filled = this.filledTargets(0);
            if(!filled.isEmpty())
                this.switchActiveTarget(filled.get(Math.min(this.signal * filled.size() / 16, filled.size() - 1)));
        }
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
        this.launcher.removeExpiredCooldowns(time);
    }

    public @Nullable BlockPos nextTarget(Entity entity){
        return this.launcher.nextTarget(entity);
    }

    List<Integer> filledTargets(int start){
        List<Integer> filled = new ArrayList<>();
        int count = this.type.targets();
        for(int i = 0; i < count; i++){
            int index = Math.floorMod(start + i, count);
            if(this.data.target(index).hasTarget())
                filled.add(index);
        }
        return filled;
    }

    private int nextUsable(int start){
        for(int index : this.filledTargets(start)){
            if(this.checks[index].isUsable())
                return index;
        }
        return -1;
    }

    private void switchActiveTarget(int index){
        if(index == this.data.activeTarget())
            return;
        this.changeData(this.data.withActiveTarget(index));
        this.playSound(LaunchPadsSounds.TARGET_SWITCH);
    }

    void playSound(SoundEvent sound){
        this.level.playSound(null, this.worldPosition, sound, SoundSource.BLOCKS, 1, 1);
    }

    void changeData(PadData data){
        data = data.normalized(this.type);
        if(data.equals(this.data))
            return;
        if(!data.targets().equals(this.data.targets())){
            this.checksDirty = true;
            this.pathDirty = true;
            this.pendingSignalPick = true;
        }
        if(data.targetMode() != this.data.targetMode()){
            this.launcher.clearSortedItemTargets();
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

    public void switchToNextTarget(Player player){
        List<Integer> filled = this.filledTargets(this.data.activeTarget() + 1);
        if(filled.isEmpty()){
            player.displayClientMessage(TargetCheck.NO_TARGET.statusText(this.type), true);
            return;
        }
        int next = filled.getFirst();
        if(next == this.data.activeTarget()){
            player.displayClientMessage(LaunchPadMessages.onlyTarget(this, next), true);
            return;
        }
        this.switchActiveTarget(next);
        player.displayClientMessage(LaunchPadMessages.switched(this, next), true);
    }

    public Component coloredName(int index){
        return this.data.target(index).displayName().copy().withColor(NeonColor.of(this.data.color()).core());
    }

    public static void showTarget(LaunchPadBlockEntity entity, Player player){
        player.displayClientMessage(LaunchPadMessages.target(entity, entity.data.activeTarget()), true);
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

    private boolean isValidTarget(int index){
        return index >= 0 && index < this.type.targets();
    }

    public void setActiveTarget(int index){
        if(this.isValidTarget(index))
            this.changeData(this.data.withActiveTarget(index));
    }

    public void setTargetName(int index, String name){
        if(this.isValidTarget(index) && this.data.target(index).hasTarget())
            this.changeData(this.data.withTarget(index, this.data.target(index).withName(name)));
    }

    public void setArcHeight(int index, int arcHeight){
        if(this.isValidTarget(index)){
            int clamped = Math.clamp(arcHeight, TargetSlot.MIN_ARC_HEIGHT, this.type.maxArcHeight());
            this.changeData(this.data.withTarget(index, this.data.target(index).withArcHeight(clamped)));
        }
    }

    public void setFilters(int index, KindFilters filters){
        if(this.isValidTarget(index))
            this.changeData(this.data.withTarget(index, this.data.target(index).withFilters(filters)));
    }

    public double aimRange(){
        return Math.max(AIM_RANGE, this.type.range());
    }

    public @Nullable TargetCheck setTarget(int index, BlockPos pos, int arcHeight){
        if(!this.isValidTarget(index))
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
        if(!this.isValidTarget(index))
            return;
        // In Manual the player picks the active target, the other modes go on with the next one
        int next = index;
        if(this.data.targetMode() != TargetMode.MANUAL && index == this.data.activeTarget()){
            List<Integer> filled = this.filledTargets(index + 1);
            if(!filled.isEmpty())
                next = filled.getFirst();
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

    private <T> void store(CompoundTag tag, String key, Codec<T> codec, T value){
        codec.encodeStart(this.ops(), value)
            .resultOrPartial(error -> LaunchPads.LOGGER.error("Failed to encode field ({}={}): {}", key, value, error))
            .ifPresent(encoded -> tag.put(key, encoded));
    }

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
