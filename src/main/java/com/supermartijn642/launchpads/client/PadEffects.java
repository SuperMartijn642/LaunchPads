package com.supermartijn642.launchpads.client;

import com.supermartijn642.launchpads.LaunchPadsConfig;
import com.supermartijn642.launchpads.LaunchPadsSounds;
import com.supermartijn642.launchpads.block.LaunchPadBlockEntity;
import com.supermartijn642.launchpads.pad.NeonColor;
import com.supermartijn642.launchpads.pad.TargetSlot;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * A pad's client side effects: launch particles, the settle sound, ready sparks, the hum and the chevrons turning.
 */
public final class PadEffects {

    private static final int SETTLE_DELAY = 4;
    private static final int SPARK_CHANCE = 40;
    private static final double HUM_RANGE = 6;
    private static final int HUM_RETRY_TICKS = 20;
    private static final double RING_RADIUS = 6 / 16d;
    private static final float CHEVRON_EASING = 0.35f;

    public static void tick(LaunchPadBlockEntity pad){
        Level level = pad.getLevel();
        if(level == null)
            return;
        TrajectoryDisplay.track(pad);
        PadClientState state = pad.getClientState();
        int activeTarget = pad.getData().activeTarget();
        if(activeTarget != state.lastActiveTarget){
            state.lastActiveTarget = activeTarget;
            state.shownTarget = activeTarget;
        }
        if(!state.settled && level.getGameTime() >= state.launchTime + SETTLE_DELAY){
            state.settled = true;
            Player player = Minecraft.getInstance().player;
            if(player != null && player.distanceToSqr(Vec3.atCenterOf(pad.getBlockPos())) < LaunchPadsSounds.SETTLE_RANGE * LaunchPadsSounds.SETTLE_RANGE)
                playSound(pad, LaunchPadsSounds.SETTLE);
        }
        if(pad.isReady() && level.getRandom().nextInt(SPARK_CHANCE) == 0){
            double angle = level.getRandom().nextDouble() * Math.PI * 2;
            BlockPos pos = pad.getBlockPos();
            level.addParticle(ParticleTypes.ELECTRIC_SPARK, pos.getX() + 0.5 + Math.cos(angle) * RING_RADIUS, pad.padTop() + 0.05, pos.getZ() + 0.5 + Math.sin(angle) * RING_RADIUS, 0, 0.05, 0);
        }
        updateChevrons(pad, state);
        updateHum(pad, state);
    }

    public static void launch(LaunchPadBlockEntity pad, int target){
        Level level = pad.getLevel();
        PadClientState state = pad.getClientState();
        if(target >= 0 && target < pad.getPadType().targets())
            state.shownTarget = target;
        if(!LaunchPadsConfig.launchAnimations.get())
            return;
        // A plate that is still up rises from where it is
        long time = level.getGameTime();
        state.raiseTime = time - LaunchPadRenderer.RISE_TICKS * Mth.clamp(LaunchPadRenderer.extension(state, time), 0, 1);
        state.launchTime = time;
        state.settled = false;

        RandomSource random = level.getRandom();
        BlockPos pos = pad.getBlockPos();
        double x = pos.getX() + 0.5, y = pad.padTop() + 0.1, z = pos.getZ() + 0.5;
        boolean advanced = pad.getPadType().isAdvanced();
        double radius = advanced ? RING_RADIUS * 1.5 : RING_RADIUS;
        DustParticleOptions dust = new DustParticleOptions(Vec3.fromRGB24(NeonColor.of(pad.getData().color()).core()).toVector3f(), 1);
        for(int i = 0; i < 24; i++){
            double angle = Math.PI * 2 * i / 24;
            double dx = Math.cos(angle), dz = Math.sin(angle);
            level.addParticle(dust, x + dx * radius, y, z + dz * radius, dx, 0, dz);
        }
        level.addParticle(ParticleTypes.GUST, x, y + 0.2, z, 0, 0, 0);
        if(advanced){
            for(int i = 0; i < 8; i++){
                double angle = random.nextDouble() * Math.PI * 2;
                level.addParticle(ParticleTypes.END_ROD, x + Math.cos(angle) * radius, y, z + Math.sin(angle) * radius, 0, 0.2 + random.nextDouble() * 0.15, 0);
            }
        }
    }

    /**
     * The chevrons' yaw in degrees, 0 pointing north, interpolated for the frame.
     */
    public static float chevronYaw(LaunchPadBlockEntity pad, float partialTicks){
        PadClientState state = pad.getClientState();
        return state.previousChevronYaw + Mth.wrapDegrees(state.chevronYaw - state.previousChevronYaw) * partialTicks;
    }

    private static void updateChevrons(LaunchPadBlockEntity pad, PadClientState state){
        float target = 0;
        TargetSlot slot = pad.getData().target(Mth.clamp(state.shownTarget, 0, pad.getPadType().targets() - 1));
        if(slot.pos().isPresent() && slot.pos().get().dimension() == pad.getLevel().dimension()){
            BlockPos pos = slot.pos().get().pos();
            BlockPos padPos = pad.getBlockPos();
            if(pos.getX() != padPos.getX() || pos.getZ() != padPos.getZ())
                target = (float)Math.toDegrees(Math.atan2(pos.getX() - padPos.getX(), padPos.getZ() - pos.getZ()));
        }
        state.previousChevronYaw = state.chevronYaw;
        if(!state.chevronYawSet){
            state.chevronYaw = target;
            state.previousChevronYaw = target;
            state.chevronYawSet = true;
            return;
        }
        float difference = Mth.wrapDegrees(target - state.chevronYaw);
        state.chevronYaw = Math.abs(difference) < 0.5f ? target : state.chevronYaw + difference * CHEVRON_EASING;
    }

    private static void updateHum(LaunchPadBlockEntity pad, PadClientState state){
        long time = pad.getLevel().getGameTime();
        if(time < state.nextHum && state.nextHum - time <= HUM_RETRY_TICKS)
            return;
        // The sound engine drops sounds without telling them, for example when the resource packs or the sound device change
        SoundManager sounds = Minecraft.getInstance().getSoundManager();
        if(state.hum instanceof HumSound hum && !hum.isStopped() && sounds.isActive(hum))
            return;
        state.hum = null;
        Player player = Minecraft.getInstance().player;
        if(!pad.isReady() || player == null || player.distanceToSqr(Vec3.atCenterOf(pad.getBlockPos())) >= HUM_RANGE * HUM_RANGE)
            return;
        HumSound hum = new HumSound(pad);
        state.hum = hum;
        state.nextHum = time + HUM_RETRY_TICKS;
        sounds.play(hum);
    }

    private static void playSound(LaunchPadBlockEntity pad, SoundEvent sound){
        BlockPos pos = pad.getBlockPos();
        pad.getLevel().playLocalSound(pos.getX() + 0.5, pad.padTop(), pos.getZ() + 0.5, sound, SoundSource.BLOCKS, 1, 1, false);
    }

    private static class HumSound extends AbstractTickableSoundInstance {

        private final LaunchPadBlockEntity pad;

        HumSound(LaunchPadBlockEntity pad){
            super(LaunchPadsSounds.HUM, SoundSource.BLOCKS, SoundInstance.createUnseededRandom());
            this.pad = pad;
            this.looping = true;
            this.delay = 0;
            this.relative = false;
            this.attenuation = Attenuation.NONE;
            this.x = pad.getBlockPos().getX() + 0.5;
            this.y = pad.padTop();
            this.z = pad.getBlockPos().getZ() + 0.5;
            this.updateVolume();
        }

        @Override
        public void tick(){
            if(this.pad.isRemoved() || !this.pad.isReady() || this.pad.getLevel() != Minecraft.getInstance().level){
                this.stop();
                return;
            }
            this.updateVolume();
            if(this.volume <= 0)
                this.stop();
        }

        private void updateVolume(){
            Player player = Minecraft.getInstance().player;
            double distance = player == null ? HUM_RANGE : Math.sqrt(player.distanceToSqr(this.x, this.y, this.z));
            this.volume = (float)Math.max(0, 1 - distance / HUM_RANGE);
        }
    }
}
