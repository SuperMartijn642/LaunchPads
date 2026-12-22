package com.supermartijn642.launchpads.client;

/**
 * What a pad keeps on the client for its animations and sounds. Holds no client classes, so it can live in the block entity.
 */
public class PadClientState {

    /**
     * Game time of the last launch, for the piston animation and the settle sound.
     */
    public long launchTime = Long.MIN_VALUE;
    /**
     * Game time the plate started rising, earlier than the last launch when it was still up, see {@link LaunchPadRenderer#extension}.
     */
    public double raiseTime = Double.NEGATIVE_INFINITY;
    public boolean settled = true;
    /**
     * The target the chevrons point at: the active target, or the last one used after a launch.
     */
    public int shownTarget;
    public int lastActiveTarget = -1;
    public float chevronYaw, previousChevronYaw;
    public boolean chevronYawSet;
    /**
     * The hum sound instance while it plays.
     */
    public Object hum;
    /**
     * Game time from which the hum may start again, so a muted hum isn't restarted every tick.
     */
    public long nextHum;
}
