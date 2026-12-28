package com.supermartijn642.launchpads.flight;

import net.minecraft.world.entity.projectile.arrow.AbstractArrow;

/**
 * Added to {@link AbstractArrow} by a mixin: arrows and tridents, the projectiles that stay in the block they hit.
 */
public interface FlightArrow {

    static FlightArrow of(AbstractArrow arrow){
        return (FlightArrow)arrow;
    }

    /**
     * Whether the arrow sticks in a block. A trident on its way back to its owner doesn't.
     */
    boolean launchpads$isStuck();

    /**
     * Pulls the arrow out of the block it sticks in.
     */
    void launchpads$release();
}
