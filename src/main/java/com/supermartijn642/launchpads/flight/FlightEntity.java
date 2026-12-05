package com.supermartijn642.launchpads.flight;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

/**
 * Added to {@link Entity} by a mixin: the flight state of an entity.
 */
public interface FlightEntity {

    static FlightEntity of(Entity entity){
        return (FlightEntity)entity;
    }

    @Nullable LaunchFlight launchpads$getFlight();

    void launchpads$setFlight(@Nullable LaunchFlight flight);

    /**
     * No fall damage until the next ground contact. Saved with the entity.
     */
    boolean launchpads$hasSafeFlight();

    void launchpads$setSafeFlight(boolean safeFlight);

    /**
     * The end of the entity's last flight, for the chain delay and the step-off rule. Server only.
     */
    @Nullable Landing launchpads$getLanding();

    void launchpads$setLanding(@Nullable Landing landing);

    /**
     * @param pad         the pad that launched the entity
     * @param landedOn    the pad the entity landed on, if any
     * @param maxDistance how far the entity got from where it was launched
     * @param gameTime    when the flight ended
     */
    record Landing(@Nullable BlockPos pad, @Nullable BlockPos landedOn, double maxDistance, long gameTime) {
    }
}
