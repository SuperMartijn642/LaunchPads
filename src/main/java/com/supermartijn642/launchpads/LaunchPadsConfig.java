package com.supermartijn642.launchpads;

import com.supermartijn642.launchpads.client.ConfigPreviews;
import com.supermartijn642.launchpads.pad.PadType;
import com.supermartijn642.papyrus.api.ConfigSide;
import com.supermartijn642.papyrus.api.ConfigValue;
import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.Papyrus;
import com.supermartijn642.papyrus.api.builder.ConfigBuilder;
import com.supermartijn642.papyrus.api.condition.Condition;
import com.supermartijn642.papyrus.api.value.DurationUnit;
import net.minecraft.world.item.Items;

public class LaunchPadsConfig {

    public static final ConfigValue<Integer> launchPadRange;
    public static final ConfigValue<Integer> launchPadVerticalRange;
    public static final ConfigValue<Integer> launchPadMaxArcHeight;
    public static final ConfigValue<Integer> advancedLaunchPadRange;
    public static final ConfigValue<Integer> advancedLaunchPadVerticalRange;
    public static final ConfigValue<Integer> advancedLaunchPadMaxArcHeight;
    public static final ConfigValue<Long> cooldownTicks;
    public static final ConfigValue<Long> chainDelayTicks;
    public static final ConfigValue<Boolean> safeFlight;
    public static final ConfigValue<Boolean> allowMonsters;
    public static final ConfigValue<Boolean> allowOther;
    public static final ConfigValue<Integer> groupLaunchMaxEntities;
    public static final ConfigValue<Integer> groupLaunchMaxPlayers;

    public static final ConfigValue<TrajectoryDisplay> trajectoryDisplay;
    public static final ConfigValue<Integer> trajectoryDistance;
    public static final ConfigValue<Boolean> launchAnimations;
    public static final ConfigValue<Boolean> flightTrails;
    public static final ConfigValue<Boolean> screenBlips;

    static{
        ConfigBuilder builder = Papyrus.builder(LaunchPads.MODID, ConfigSide.COMMON);

        // Previews only exist on the client and PadType reads the values below, so only use them inside lambdas
        builder.push("pads")
            .comment("How far each launch pad reaches")
            .table()
            .perWorld()
            .icon(() -> Items.SPYGLASS);
        builder.push("launchPad")
            .icon(() -> LaunchPads.launch_pad_item)
            .preview(context -> ConfigPreviews.ranges(context, PadType.LAUNCH_PAD, null));
        launchPadRange = range(builder, false, 32, 128);
        launchPadVerticalRange = verticalRange(builder, false, 16);
        launchPadMaxArcHeight = maxArcHeight(builder, false, 32);
        builder.pop();
        builder.push("advancedLaunchPad")
            .icon(() -> LaunchPads.advanced_launch_pad_item)
            .preview(context -> ConfigPreviews.ranges(context, PadType.ADVANCED_LAUNCH_PAD, null));
        advancedLaunchPadRange = range(builder, true, 96, 256);
        advancedLaunchPadVerticalRange = verticalRange(builder, true, 48);
        advancedLaunchPadMaxArcHeight = maxArcHeight(builder, true, 64);
        builder.pop();
        builder.pop();

        builder.push("launching")
            .comment("What launch pads launch, and how often")
            .perWorld()
            .icon(() -> Items.WIND_CHARGE);
        cooldownTicks = builder.durationValue("cooldown", DurationUnit.TICKS)
            .comment("How long until the same pad launches the same entity again.")
            .range(0, 100)
            .defaultValue(10L)
            .live();
        chainDelayTicks = builder.durationValue("chainDelay", DurationUnit.TICKS)
            .comment("How long an entity that was launched onto another pad waits there before that pad launches it.")
            .range(0, 100)
            .defaultValue(10L)
            .live();
        safeFlight = builder.booleanValue("safeFlight")
            .comment("Whether launched entities take no fall damage until they next touch the ground.")
            .defaultValue(true)
            .live();
        allowMonsters = builder.booleanValue("allowMonsters")
            .comment("Whether pads can launch monsters. When off, the Monsters option is hidden in the screens of the pads.")
            .defaultValue(true)
            .live();
        allowOther = builder.booleanValue("allowOther")
            .comment("Whether pads can launch boats, minecarts, armor stands, TNT, arrows and tridents. When off, the Other option is hidden in the screens of the pads.")
            .defaultValue(true)
            .live();
        builder.pop();

        builder.push("groupLaunch")
            .comment("Limits for pads with Group launch turned on")
            .perWorld()
            .icon(() -> LaunchPads.advanced_launch_pad_item);
        groupLaunchMaxEntities = builder.intValue("maxEntities")
            .comment("How many entities a pad launches at once, players included.")
            .range(1, 64)
            .defaultValue(16)
            .live();
        groupLaunchMaxPlayers = builder.intValue("maxPlayers")
            .comment("How many players a pad launches at once.")
            .range(1, 16)
            .defaultValue(2)
            .live();
        builder.pop();

        builder.push("trajectories")
            .comment("The arcs of pads with Show trajectory turned on")
            .side(ConfigSide.CLIENT)
            .icon(() -> LaunchPads.launch_pad_item)
            .preview(context -> ConfigPreviews.trajectory(context));
        trajectoryDisplay = builder.enumValue("display", TrajectoryDisplay.class)
            .comment("Which arcs you see: those of every pad with Show trajectory turned on in its screen, the same but only while you hold a launch pad, or none. Pads with Show trajectory turned off never show an arc.")
            .defaultValue(TrajectoryDisplay.ALWAYS)
            .live();
        trajectoryDistance = builder.intValue("distance")
            .comment("How many blocks away from the nearest part of an arc you still see it.")
            .range(8, 128)
            .defaultValue(48)
            .live()
            .condition(Condition.when(trajectoryDisplay, display -> display != TrajectoryDisplay.NEVER, Message.translatable("config.launchpads.trajectories.distance.hidden", "Trajectories are never shown")));
        builder.pop();

        builder.push("effects")
            .comment("How launches look and how the screens of the pads sound")
            .side(ConfigSide.CLIENT)
            .icon(() -> Items.FIREWORK_ROCKET)
            .preview(context -> ConfigPreviews.effects(context));
        launchAnimations = builder.booleanValue("launchAnimations")
            .comment("Whether pads show a moving plate, a flash and rings when they launch something.")
            .defaultValue(true)
            .live();
        flightTrails = builder.booleanValue("flightTrails")
            .comment("Whether launched entities leave a trail in the color of the pad.")
            .defaultValue(true)
            .live();
        screenBlips = builder.booleanValue("screenBlips")
            .comment("Whether the screens of the pads make electronic sounds. When off, they make the normal click.")
            .defaultValue(true)
            .live();
        builder.pop();

        builder.build();
    }

    private static ConfigValue<Integer> range(ConfigBuilder builder, boolean advanced, int defaultValue, int max){
        return builder.intValue("range")
            .comment("How many blocks away from the pad its targets can be.")
            .range(4, max)
            .defaultValue(defaultValue)
            .live()
            .preview(context -> ConfigPreviews.ranges(context, advanced ? PadType.ADVANCED_LAUNCH_PAD : PadType.LAUNCH_PAD, ConfigPreviews.Dimension.RANGE));
    }

    private static ConfigValue<Integer> verticalRange(ConfigBuilder builder, boolean advanced, int defaultValue){
        return builder.intValue("verticalRange")
            .comment("How many blocks above or below the pad its targets can be.")
            .range(2, 128)
            .defaultValue(defaultValue)
            .live()
            .preview(context -> ConfigPreviews.ranges(context, advanced ? PadType.ADVANCED_LAUNCH_PAD : PadType.LAUNCH_PAD, ConfigPreviews.Dimension.VERTICAL_RANGE));
    }

    private static ConfigValue<Integer> maxArcHeight(ConfigBuilder builder, boolean advanced, int defaultValue){
        return builder.intValue("maxArcHeight")
            .comment("How many blocks an arc can rise above the pad or its target, whichever is higher.")
            .range(2, 128)
            .defaultValue(defaultValue)
            .live()
            .preview(context -> ConfigPreviews.ranges(context, advanced ? PadType.ADVANCED_LAUNCH_PAD : PadType.LAUNCH_PAD, ConfigPreviews.Dimension.ARC_HEIGHT));
    }

    public enum TrajectoryDisplay {
        ALWAYS, HOLDING_PAD, NEVER
    }
}
