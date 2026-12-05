package com.supermartijn642.launchpads;

import com.supermartijn642.core.registry.RegistrationHandler;
import net.minecraft.sounds.SoundEvent;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The mod's sound events. Each is defined in {@code sounds.json} as a vanilla sound with its own pitch and volume. Where two
 * vanilla sounds play together, the second is its own event ending in {@code _air}.
 */
public final class LaunchPadsSounds {

    private static final Map<String,SoundEvent> SOUNDS = new LinkedHashMap<>();

    public static final SoundEvent LAUNCH = create("block.launch_pad.launch");
    public static final SoundEvent LAUNCH_AIR = create("block.launch_pad.launch_air");
    public static final SoundEvent SETTLE = create("block.launch_pad.settle");
    public static final SoundEvent HUM = create("block.launch_pad.hum");
    public static final SoundEvent TURN_ON = create("block.launch_pad.turn_on");
    public static final SoundEvent TURN_OFF = create("block.launch_pad.turn_off");
    public static final SoundEvent CHEVRONS_TURN = create("block.launch_pad.chevrons_turn");
    public static final SoundEvent DYE = create("block.launch_pad.dye");
    public static final SoundEvent DYE_AIR = create("block.launch_pad.dye_air");
    public static final SoundEvent ADVANCED_LAUNCH = create("block.advanced_launch_pad.launch");
    public static final SoundEvent ADVANCED_LAUNCH_AIR = create("block.advanced_launch_pad.launch_air");
    public static final SoundEvent COUNTDOWN = create("block.advanced_launch_pad.countdown");
    public static final SoundEvent TARGET_SWITCH = create("block.advanced_launch_pad.target_switch");
    public static final SoundEvent WIND = create("entity.launch.wind");
    public static final SoundEvent LANDING = create("entity.launch.landing");
    public static final SoundEvent LANDING_AIR = create("entity.launch.landing_air");
    public static final SoundEvent AIM_CHARGE = create("ui.aim.charge");
    public static final SoundEvent AIM_SET = create("ui.aim.set");
    public static final SoundEvent AIM_SET_AIR = create("ui.aim.set_air");
    public static final SoundEvent AIM_REJECT = create("ui.aim.reject");
    public static final SoundEvent AIM_CANCEL = create("ui.aim.cancel");
    public static final SoundEvent SCREEN_ON = create("ui.screen.on");
    public static final SoundEvent SCREEN_OFF = create("ui.screen.off");
    public static final SoundEvent SCREEN_SLIDER = create("ui.screen.slider");
    public static final SoundEvent SHOW_TARGET = create("ui.show_target");

    private static SoundEvent create(String path){
        SoundEvent sound = SoundEvent.createVariableRangeEvent(LaunchPads.identifier(path));
        SOUNDS.put(path, sound);
        return sound;
    }

    /**
     * @return the paths of all sound events, in order
     */
    public static Iterable<String> getPaths(){
        return SOUNDS.keySet();
    }

    static void register(RegistrationHandler handler){
        SOUNDS.forEach(handler::registerSoundEvent);
    }
}
