package com.supermartijn642.launchpads.client;

import com.supermartijn642.launchpads.flight.Flights;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Input;

/**
 * Movement keys that were held when the local player was launched are ignored for a while, so walking onto a pad doesn't steer
 * the flight. A key that is let go and pressed again counts.
 */
public final class FlightKeys {

    private static final int IGNORE_TICKS = 40;

    private static boolean forward, backward, left, right;
    private static int ticksLeft;

    public static void capture(Input keys){
        forward = keys.forward();
        backward = keys.backward();
        left = keys.left();
        right = keys.right();
        ticksLeft = IGNORE_TICKS;
    }

    /**
     * @return the keys with the ignored ones released
     */
    public static Input filter(Input keys){
        if(ticksLeft <= 0)
            return keys;
        LocalPlayer player = Minecraft.getInstance().player;
        // On a pad the next launch may be about to follow: still holding the key would walk the player off it
        if(player == null || (!Flights.isFlying(player.getRootVehicle()) && Flights.findPad(player.getRootVehicle()) == null)){
            ticksLeft = 0;
            return keys;
        }
        ticksLeft--;
        forward &= keys.forward();
        backward &= keys.backward();
        left &= keys.left();
        right &= keys.right();
        return new Input(keys.forward() && !forward, keys.backward() && !backward, keys.left() && !left, keys.right() && !right, keys.jump(), keys.shift(), keys.sprint());
    }
}
