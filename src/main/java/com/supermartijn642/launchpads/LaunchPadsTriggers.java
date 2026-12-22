package com.supermartijn642.launchpads;

import com.supermartijn642.core.registry.RegistrationHandler;
import net.minecraft.advancements.critereon.PlayerTrigger;

/**
 * Advancement triggers.
 */
public final class LaunchPadsTriggers {

    /**
     * Launched by a pad.
     */
    public static final PlayerTrigger LIFTOFF = new PlayerTrigger();
    /**
     * Landed on the target block after a flight of at least {@link #PINPOINT_DISTANCE} blocks across.
     */
    public static final PlayerTrigger PINPOINT = new PlayerTrigger();
    /**
     * Near an Advanced Launch Pad in Sort by filter that sent items to two different targets.
     */
    public static final PlayerTrigger SORTING_OFFICE = new PlayerTrigger();

    public static final double PINPOINT_DISTANCE = 64;
    public static final double SORTING_OFFICE_RANGE = 16;

    static void register(RegistrationHandler handler){
        handler.registerTriggerType("liftoff", LIFTOFF);
        handler.registerTriggerType("pinpoint", PINPOINT);
        handler.registerTriggerType("sorting_office", SORTING_OFFICE);
    }

    private LaunchPadsTriggers(){
    }
}
