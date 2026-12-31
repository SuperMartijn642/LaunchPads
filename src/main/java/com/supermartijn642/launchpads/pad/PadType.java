package com.supermartijn642.launchpads.pad;

import com.supermartijn642.launchpads.LaunchPads;
import com.supermartijn642.launchpads.LaunchPadsConfig;

import java.util.function.Supplier;

/**
 * The two pad tiers.
 */
public enum PadType {

    LAUNCH_PAD("launch_pad", 1, 5, LaunchPadsConfig.launchPadRange, LaunchPadsConfig.launchPadVerticalRange, LaunchPadsConfig.launchPadMaxArcHeight),
    ADVANCED_LAUNCH_PAD("advanced_launch_pad", 4, 6, LaunchPadsConfig.advancedLaunchPadRange, LaunchPadsConfig.advancedLaunchPadVerticalRange, LaunchPadsConfig.advancedLaunchPadMaxArcHeight);

    private final String identifier;
    private final int targets;
    private final int height;
    private final Supplier<Integer> range, verticalRange, maxArcHeight;

    PadType(String identifier, int targets, int height, Supplier<Integer> range, Supplier<Integer> verticalRange, Supplier<Integer> maxArcHeight){
        this.identifier = identifier;
        this.targets = targets;
        this.height = height;
        this.range = range;
        this.verticalRange = verticalRange;
        this.maxArcHeight = maxArcHeight;
    }

    public String identifier(){
        return this.identifier;
    }

    /**
     * Number of saved targets.
     */
    public int targets(){
        return this.targets;
    }

    /**
     * Height of the collision box in pixels.
     */
    public int height(){
        return this.height;
    }

    public double topOffset(){
        return this.height / 16d;
    }

    public int range(){
        return this.range.get();
    }

    public int verticalRange(){
        return this.verticalRange.get();
    }

    public int maxArcHeight(){
        return this.maxArcHeight.get();
    }

    public boolean isAdvanced(){
        return this == ADVANCED_LAUNCH_PAD;
    }

    public String sideTexture(){
        return this.isAdvanced() ? "adv_side" : "lp_side";
    }

    public String plateTexture(){
        return this.isAdvanced() ? "lp_twin_plate" : "lp_ring_plate";
    }

    public String translationKey(){
        return LaunchPads.getBlock(this).getDescriptionId();
    }
}
