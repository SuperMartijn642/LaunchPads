package com.supermartijn642.launchpads.client;

import com.supermartijn642.core.ClientUtils;
import com.supermartijn642.core.TextComponents;
import com.supermartijn642.launchpads.LaunchPads;
import com.supermartijn642.launchpads.LaunchPadsSounds;
import com.supermartijn642.launchpads.block.LaunchPadBlockEntity;
import com.supermartijn642.launchpads.flight.Trajectory;
import com.supermartijn642.launchpads.packets.PacketReopenPadScreen;
import com.supermartijn642.launchpads.packets.PacketSetTarget;
import com.supermartijn642.launchpads.packets.PacketStartAiming;
import com.supermartijn642.launchpads.packets.PacketStopAiming;
import com.supermartijn642.launchpads.pad.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.jetbrains.annotations.Nullable;

public class AimMode {

    private static final int IDLE_TIMEOUT = 30 * 20;
    private static final int MAX_STEP_DOWN = 2;

    static final int FLASH_BLINK_TICKS = 12, FLASH_BLINKS = 3, FLASH_FADE_TICKS = 16;

    private static @Nullable Flash flash;
    private static @Nullable BlockPos pad;
    private static @Nullable ClientLevel level;
    private static @Nullable LocalPlayer aimingPlayer;
    private static int session;
    private static int index;
    private static int arcHeight;
    private static int idleTicks;
    private static int aimTicks;
    private static @Nullable Vec3 lastPosition;
    private static float lastYaw, lastPitch;
    private static @Nullable Aim aim;
    private static boolean suppressAttack, suppressUse;

    public static void start(LaunchPadBlockEntity padEntity, int targetIndex){
        if(flash != null)
            flash.skipReopen();
        flash = null;
        Minecraft minecraft = ClientUtils.getMinecraft();
        pad = padEntity.getBlockPos();
        level = minecraft.level;
        aimingPlayer = minecraft.player;
        session++;
        index = targetIndex;
        arcHeight = Math.clamp(padEntity.arcHeight(padEntity.getData().target(targetIndex)), TargetSlot.MIN_ARC_HEIGHT, padEntity.getPadType().maxArcHeight());
        idleTicks = 0;
        aimTicks = 0;
        lastPosition = null;
        aim = null;
        suppressAttack = minecraft.options.keyAttack.isDown();
        suppressUse = minecraft.options.keyUse.isDown();
        // Before closing the screen, so the server knows the player is still busy with the pad
        LaunchPads.CHANNEL.sendToServer(new PacketStartAiming(pad, index));
        Screen screen = minecraft.gui.screen();
        if(screen != null)
            screen.onClose();
        minecraft.getSoundManager().play(new ChargeSound());
    }

    public static void stop(){
        if(pad == null)
            return;
        LaunchPads.CHANNEL.sendToServer(new PacketStopAiming(pad));
        end();
    }

    public static void cancel(){
        if(pad == null)
            return;
        playSound(LaunchPadsSounds.AIM_CANCEL);
        stop();
    }

    private static void end(){
        pad = null;
        level = null;
        aimingPlayer = null;
        aim = null;
    }

    public static void reset(){
        end();
        flash = null;
        suppressAttack = false;
        suppressUse = false;
    }

    public static @Nullable Flash flash(){
        return flash;
    }

    public static boolean isAiming(){
        return pad != null;
    }

    public static @Nullable BlockPos pad(){
        return pad;
    }

    public static int index(){
        return index;
    }

    public static int arcHeight(){
        return arcHeight;
    }

    public static int aimTicks(){
        return aimTicks;
    }

    public static @Nullable Aim aim(){
        return aim;
    }

    public static @Nullable LaunchPadBlockEntity padEntity(){
        if(pad == null || level == null)
            return null;
        BlockEntity entity = level.getBlockEntity(pad);
        return entity instanceof LaunchPadBlockEntity launchPad ? launchPad : null;
    }

    public static boolean onAttack(){
        if(pad != null){
            suppressAttack = true;
            cancel();
            return true;
        }
        if(flash != null)
            flash.skipReopen();
        return false;
    }

    public static boolean onUse(){
        // Still held from an earlier click, like the one that set the target
        if(suppressUse && ClientUtils.getMinecraft().options.keyUse.isDown())
            return true;
        if(pad == null){
            if(flash != null)
                flash.skipReopen();
            return false;
        }
        idleTicks = 0;
        suppressUse = true;
        Aim current = aim;
        LaunchPadBlockEntity entity = padEntity();
        if(current == null || entity == null || !current.canSet()){
            playSound(LaunchPadsSounds.AIM_REJECT);
            return true;
        }
        LaunchPads.CHANNEL.sendToServer(new PacketSetTarget(pad, index, current.target(), arcHeight));
        playSound(LaunchPadsSounds.AIM_SET);
        playSound(LaunchPadsSounds.AIM_SET_AIR);
        flash = new Flash(pad, level, NeonColor.of(entity.getData().color()), current);
        end();
        return true;
    }

    public static boolean blocksAttack(){
        return pad != null || suppressAttack;
    }

    public static void onScroll(int wheel){
        LaunchPadBlockEntity entity = padEntity();
        if(entity == null)
            return;
        idleTicks = 0;
        int max = entity.getPadType().maxArcHeight();
        int next = Math.clamp(arcHeight + wheel, TargetSlot.MIN_ARC_HEIGHT, max);
        if(next != arcHeight){
            arcHeight = next;
            aim = findAim(entity);
        }
    }

    public static void tick(){
        Minecraft minecraft = ClientUtils.getMinecraft();
        if(suppressAttack && !minecraft.options.keyAttack.isDown())
            suppressAttack = false;
        if(suppressUse && !minecraft.options.keyUse.isDown())
            suppressUse = false;
        tickFlash(minecraft);
        if(pad == null)
            return;

        LocalPlayer player = minecraft.player;
        // Without the level there's no pad to stop aiming for, and possibly no connection to send the packet over
        if(player == null || minecraft.level != level){
            end();
            return;
        }
        LaunchPadBlockEntity entity = padEntity();
        if(entity == null){
            stop();
            return;
        }
        // An immediate respawn can replace the player between two ticks
        if(player.isDeadOrDying() || player != aimingPlayer){
            cancel();
            return;
        }
        if(player.position().distanceTo(Vec3.atCenterOf(pad)) > entity.aimRange()){
            cancel();
            player.sendOverlayMessage(TextComponents.translation("launchpads.aim.stopped.distance").get());
            return;
        }

        // Idle timeout
        Vec3 position = player.position();
        if(lastPosition == null || !position.equals(lastPosition) || player.getYRot() != lastYaw || player.getXRot() != lastPitch || anyKeyDown(minecraft))
            idleTicks = 0;
        else
            idleTicks++;
        lastPosition = position;
        lastYaw = player.getYRot();
        lastPitch = player.getXRot();
        if(idleTicks >= IDLE_TIMEOUT){
            cancel();
            player.sendOverlayMessage(TextComponents.translation("launchpads.aim.stopped.idle").get());
            return;
        }

        aimTicks++;
        aim = findAim(entity);
    }

    private static void tickFlash(Minecraft minecraft){
        if(flash == null)
            return;
        if(minecraft.level != flash.level){
            flash = null;
            return;
        }
        if(minecraft.gui.screen() != null)
            flash.skipReopen();
        if(++flash.age < FLASH_BLINK_TICKS + FLASH_FADE_TICKS)
            return;
        // The server only opens it for players still close to the pad
        if(flash.reopen)
            LaunchPads.CHANNEL.sendToServer(new PacketReopenPadScreen(flash.pad));
        flash = null;
    }

    private static boolean anyKeyDown(Minecraft minecraft){
        return minecraft.options.keyAttack.isDown() || minecraft.options.keyUse.isDown() || minecraft.options.keyJump.isDown() || minecraft.options.keyShift.isDown();
    }

    private static @Nullable Aim findAim(LaunchPadBlockEntity entity){
        Player player = ClientUtils.getPlayer();
        if(player == null || level == null)
            return null;
        PadType type = entity.getPadType();
        BlockPos padPos = entity.getBlockPos();

        // The look ray reaches every block in the pad's range
        Vec3 eye = player.getEyePosition();
        double reach = eye.distanceTo(Vec3.atCenterOf(padPos)) + Math.sqrt((double)type.range() * type.range() + (double)type.verticalRange() * type.verticalRange()) + 1;
        Vec3 end = eye.add(player.getViewVector(1).scale(reach));
        BlockHitResult hitResult = level.clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.ANY, player));
        if(hitResult.getType() != HitResult.Type.BLOCK)
            return null;
        BlockPos target = stepDown(hitResult.getBlockPos());
        Block block = level.getBlockState(target).getBlock();

        // Check it as the slot would be with this target
        GlobalPos global = GlobalPos.of(level.dimension(), target);
        TargetSlot slot = entity.getData().target(index).withTarget(global, block).withArcHeight(arcHeight);
        TargetCheck placement = TargetChecker.checkPlacement(level, padPos, type, global);
        TargetCheck check = placement != null ? placement : TargetChecker.check(level, padPos, type, slot, null);

        Double landing = TargetChecker.landingTop(level, target);
        double top = check.hasTop() ? check.top() : landing != null ? landing : target.getY() + 1;
        Vec3 start = entity.launchPoint();
        Trajectory trajectory = Trajectory.create(start, new Vec3(target.getX() + 0.5, top, target.getZ() + 0.5), Trajectory.apexY(start.y, top, arcHeight), Trajectory.DEFAULT_GRAVITY);

        TargetChecker.PathHit hit = null;
        if(check.isUsable()){
            hit = TargetChecker.findFirstHit(level, trajectory);
            if(hit != null)
                check = check.withPathHit(hit.pos(), level.getBlockState(hit.pos()).getBlock());
        }

        boolean outOfRange = check.status() == TargetCheck.Status.OUT_OF_RANGE;
        double rangeTime = trajectory.duration();
        if(outOfRange){
            if(Math.abs(target.getY() - padPos.getY()) > type.verticalRange())
                rangeTime = 0;
            else{
                double distance = TargetChecker.horizontalDistance(padPos, target);
                rangeTime = trajectory.duration() * Math.clamp(type.range() / Math.max(distance, 1e-3), 0, 1);
            }
        }
        return new Aim(target, block, check, trajectory, hit, outOfRange, rangeTime);
    }

    /**
     * Water stays a target, and so does lava, so the player sees it can't be landed on.
     */
    private static BlockPos stepDown(BlockPos pos){
        if(level == null)
            return pos;
        BlockPos current = pos;
        for(int i = 0; i < MAX_STEP_DOWN; i++){
            BlockState state = level.getBlockState(current);
            if(state.isAir() || !state.getFluidState().isEmpty() || !state.getCollisionShape(level, current, CollisionContext.empty()).isEmpty())
                return current;
            current = current.below();
        }
        return level.getBlockState(current).isAir() ? pos : current;
    }

    private static void playSound(SoundEvent sound){
        ClientUtils.getMinecraft().getSoundManager().play(SimpleSoundInstance.forUI(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(sound), 1, 1));
    }

    public record Aim(BlockPos target, Block block, TargetCheck check, Trajectory trajectory, TargetChecker.@Nullable PathHit hit, boolean outOfRange, double rangeTime) {

        public boolean canSet(){
            return this.check.isUsable();
        }

        public Vec3 landingPoint(){
            return this.trajectory.pointAt(this.trajectory.duration());
        }
    }

    public static final class Flash {

        private final BlockPos pad;
        private final ClientLevel level;
        private final NeonColor color;
        private final Aim aim;
        private int age;
        private boolean reopen = true;

        private Flash(BlockPos pad, ClientLevel level, NeonColor color, Aim aim){
            this.pad = pad;
            this.level = level;
            this.color = color;
            this.aim = aim;
        }

        public NeonColor color(){
            return this.color;
        }

        public Aim aim(){
            return this.aim;
        }

        public int age(){
            return this.age;
        }

        private void skipReopen(){
            if(this.reopen)
                LaunchPads.CHANNEL.sendToServer(new PacketStopAiming(this.pad));
            this.reopen = false;
        }
    }

    private static class ChargeSound extends AbstractTickableSoundInstance {

        private static final int RISE_TICKS = 3 * 20;
        private static final float END_PITCH = 1.8f / 1.4f;

        private final int session;

        ChargeSound(){
            super(LaunchPadsSounds.AIM_CHARGE, SoundSource.MASTER, SoundInstance.createUnseededRandom());
            this.session = AimMode.session;
            this.looping = true;
            this.delay = 0;
            this.relative = true;
            this.attenuation = SoundInstance.Attenuation.NONE;
        }

        @Override
        public void tick(){
            if(AimMode.pad == null || AimMode.session != this.session){
                this.stop();
                return;
            }
            this.pitch = Mth.lerp(Math.min(AimMode.aimTicks / (float)RISE_TICKS, 1), 1, END_PITCH);
        }
    }
}
