package com.supermartijn642.launchpads.client;

public class PadClientState {

    public long launchTime = Long.MIN_VALUE;
    public double raiseTime = Double.NEGATIVE_INFINITY;
    public boolean settled = true;
    public int shownTarget;
    public int lastActiveTarget = -1;
    public float chevronYaw, previousChevronYaw;
    public boolean chevronYawSet;
    /**
     * Not typed as a sound, so the block entity can hold this class on servers.
     */
    public Object hum;
    public long nextHum;
}
