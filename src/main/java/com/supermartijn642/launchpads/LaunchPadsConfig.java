package com.supermartijn642.launchpads;

import com.supermartijn642.configlib.api.ConfigBuilders;
import com.supermartijn642.configlib.api.IConfigBuilder;

import java.util.function.Supplier;

public class LaunchPadsConfig {

    public static final Supplier<Integer> launchPadRange;
    public static final Supplier<Integer> launchPadVerticalRange;
    public static final Supplier<Integer> launchPadMaxArcHeight;
    public static final Supplier<Integer> advancedLaunchPadRange;
    public static final Supplier<Integer> advancedLaunchPadVerticalRange;
    public static final Supplier<Integer> advancedLaunchPadMaxArcHeight;
    public static final Supplier<Integer> cooldownTicks;
    public static final Supplier<Integer> chainDelayTicks;
    public static final Supplier<Boolean> safeFlight;
    public static final Supplier<Boolean> allowMonsters;
    public static final Supplier<Boolean> allowOther;
    public static final Supplier<Integer> groupLaunchMaxEntities;
    public static final Supplier<Integer> groupLaunchMaxPlayers;

    public static final Supplier<TrajectoryDisplay> trajectoryDisplay;
    public static final Supplier<Integer> trajectoryDistance;
    public static final Supplier<Boolean> launchAnimations;
    public static final Supplier<Boolean> flightTrails;
    public static final Supplier<Boolean> speedLines;
    public static final Supplier<Boolean> screenBlips;

    static{
        IConfigBuilder builder = ConfigBuilders.newTomlConfig(LaunchPads.MODID, null, false);

        builder.push("General");

        builder.push("launchPad");
        launchPadRange = builder.comment("Horizontal range of the Launch Pad in blocks").define("range", 32, 4, 128);
        launchPadVerticalRange = builder.comment("Vertical range of the Launch Pad, up or down, in blocks").define("verticalRange", 16, 2, 128);
        launchPadMaxArcHeight = builder.comment("Maximum arc height of the Launch Pad's slider").define("maxArcHeight", 32, 2, 128);
        builder.pop();

        builder.push("advancedLaunchPad");
        advancedLaunchPadRange = builder.comment("Horizontal range of the Advanced Launch Pad in blocks").define("range", 96, 4, 256);
        advancedLaunchPadVerticalRange = builder.comment("Vertical range of the Advanced Launch Pad, up or down, in blocks").define("verticalRange", 48, 2, 128);
        advancedLaunchPadMaxArcHeight = builder.comment("Maximum arc height of the Advanced Launch Pad's slider").define("maxArcHeight", 64, 2, 128);
        builder.pop();

        cooldownTicks = builder.comment("Ticks before the same pad launches the same entity again").define("cooldownTicks", 10, 0, 100);
        chainDelayTicks = builder.comment("Ticks before a pad launches an entity that landed on it from a launch").define("chainDelayTicks", 10, 0, 100);
        safeFlight = builder.comment("Should launched entities take no fall damage until they next touch the ground?").define("safeFlight", true);
        allowMonsters = builder.comment("Can monsters be launched? If false, the Monsters toggle and its filter screen are hidden.").define("allowMonsters", true);
        allowOther = builder.comment("Can other entities (minecarts, boats, TNT, projectiles...) be launched? If false, the Other toggle is hidden.").define("allowOther", true);

        builder.push("groupLaunch");
        groupLaunchMaxEntities = builder.comment("Maximum number of entities in one group launch").define("maxEntities", 16, 1, 64);
        groupLaunchMaxPlayers = builder.comment("Maximum number of players in one group launch").define("maxPlayers", 2, 1, 16);
        builder.pop();

        builder.pop();

        builder.push("Client");

        builder.push("trajectory");
        trajectoryDisplay = builder.dontSync().comment("When are trajectories shown in the world? ALWAYS, HOLDING_PAD or NEVER").define("display", TrajectoryDisplay.ALWAYS);
        trajectoryDistance = builder.dontSync().comment("Up to how many blocks away from the nearest part of an arc is its trajectory shown?").define("distance", 48, 8, 128);
        builder.pop();

        builder.push("effects");
        launchAnimations = builder.dontSync().comment("Should pads show their launch animations (piston, flash, rings)?").define("launchAnimations", true);
        flightTrails = builder.dontSync().comment("Should flying entities leave a trail?").define("flightTrails", true);
        speedLines = builder.dontSync().comment("Should speed lines show during a flight? Only when the render-effects library is present.").define("speedLines", true);
        builder.pop();

        builder.push("sounds");
        screenBlips = builder.dontSync().comment("Should the screens use electronic blips? If false, they use vanilla clicks.").define("screenBlips", true);
        builder.pop();

        builder.pop();

        builder.build();
    }

    public static void init(){
        // Loads the class
    }

    public enum TrajectoryDisplay {
        ALWAYS, HOLDING_PAD, NEVER
    }
}
