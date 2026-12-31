package com.supermartijn642.launchpads.flight;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

public interface FlightEntity {

    static FlightEntity of(Entity entity){
        return (FlightEntity)entity;
    }

    @Nullable LaunchFlight launchpads$getFlight();

    void launchpads$setFlight(@Nullable LaunchFlight flight);

    boolean launchpads$hasSafeFlight();

    void launchpads$setSafeFlight(boolean safeFlight);

    @Nullable Landing launchpads$getLanding();

    void launchpads$setLanding(@Nullable Landing landing);

    record Landing(@Nullable BlockPos pad, @Nullable BlockPos landedOn, double maxDistance, long gameTime) {
    }
}
