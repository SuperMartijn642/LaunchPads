package com.supermartijn642.launchpads.flight;

import net.minecraft.world.entity.projectile.AbstractArrow;

public interface FlightArrow {

    static FlightArrow of(AbstractArrow arrow){
        return (FlightArrow)arrow;
    }

    boolean launchpads$isStuck();

    void launchpads$release();
}
