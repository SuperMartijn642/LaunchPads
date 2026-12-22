package com.supermartijn642.launchpads.client;

import com.supermartijn642.launchpads.LaunchPadsSounds;
import com.supermartijn642.launchpads.flight.Flights;
import com.supermartijn642.launchpads.flight.LaunchFlight;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

/**
 * The wind loop the flying player hears, louder the faster they go.
 */
public final class FlightSounds {

    private static final float MIN_VOLUME = 0.1f, MAX_VOLUME = 0.4f;

    public static void startWind(Entity entity){
        LaunchFlight flight = Flights.get(entity);
        if(flight != null)
            Minecraft.getInstance().getSoundManager().play(new WindSound(entity, flight));
    }

    private static class WindSound extends AbstractTickableSoundInstance {

        private final Entity entity;
        private final LaunchFlight flight;
        private final double maxSpeed;

        WindSound(Entity entity, LaunchFlight flight){
            super(LaunchPadsSounds.WIND, SoundSource.PLAYERS, SoundInstance.createUnseededRandom());
            this.entity = entity;
            this.flight = flight;
            this.maxSpeed = Math.max(Math.sqrt(flight.trajectory.maxSpeedSqr()), 0.1);
            this.looping = true;
            this.delay = 0;
            this.relative = false;
            this.updatePosition();
            this.updateVolume();
        }

        @Override
        public void tick(){
            if(this.entity.isRemoved() || Flights.get(this.entity) != this.flight){
                this.stop();
                return;
            }
            this.updatePosition();
            this.updateVolume();
        }

        private void updatePosition(){
            this.x = this.entity.getX();
            this.y = this.entity.getY();
            this.z = this.entity.getZ();
        }

        private void updateVolume(){
            double speed = this.flight.velocity().add(this.entity.getDeltaMovement()).length();
            this.volume = Mth.lerp((float)Math.clamp(speed / this.maxSpeed, 0, 1), MIN_VOLUME, MAX_VOLUME);
        }
    }
}
