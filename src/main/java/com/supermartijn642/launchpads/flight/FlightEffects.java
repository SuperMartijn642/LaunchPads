package com.supermartijn642.launchpads.flight;

import com.supermartijn642.launchpads.LaunchPadsSounds;
import com.supermartijn642.launchpads.pad.NeonColor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * The sounds and particles of a landing, sent from the server.
 */
public final class FlightEffects {

    private static final int RING_PARTICLES = 12;

    public static void landing(ServerLevel level, Entity entity, DyeColor color){
        double x = entity.getX(), y = entity.getY(), z = entity.getZ();
        level.playSound(null, x, y, z, LaunchPadsSounds.LANDING, entity.getSoundSource(), 1, 1);
        level.playSound(null, x, y, z, LaunchPadsSounds.LANDING_AIR, entity.getSoundSource(), 1, 1);

        double radius = Math.max(entity.getBbWidth() / 2, 0.3);
        for(int i = 0; i < RING_PARTICLES; i++){
            double angle = Math.PI * 2 * i / RING_PARTICLES;
            double dx = Math.cos(angle), dz = Math.sin(angle);
            level.sendParticles(ParticleTypes.SMALL_GUST, x + dx * radius, y + 0.1, z + dz * radius, 0, dx, 0, dz, 0.15);
        }
        level.sendParticles(new DustParticleOptions(Vec3.fromRGB24(NeonColor.of(color).core()).toVector3f(), 1), x, y + 0.2, z, 6, radius, 0.1, radius, 0.05);
        BlockPos below = entity.mainSupportingBlockPos.orElse(entity.blockPosition().below());
        BlockState state = level.getBlockState(below);
        if(!state.isAir())
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), x, y + 0.05, z, 12, radius, 0.05, radius, 0.15);
    }
}
