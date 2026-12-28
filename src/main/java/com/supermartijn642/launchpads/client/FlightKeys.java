package com.supermartijn642.launchpads.client;

import com.supermartijn642.launchpads.flight.Flights;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Movement keys that were held when the local player was launched are ignored for a while, so walking onto a pad doesn't steer
 * the flight. A key that is let go and pressed again counts, and all of them count again on landing.
 */
public final class FlightKeys {

    private static final int IGNORE_TICKS = 40;

    private static boolean forward, backward, left, right;
    private static int ticksLeft;
    private static Vec3 launchedFrom = Vec3.ZERO;
    /**
     * The keys that are really held, including ignored ones.
     */
    private static boolean heldForward, heldBackward, heldLeft, heldRight;

    /**
     * Ignores the keys held right now, including those still ignored from an earlier launch.
     * @param start where the player was launched from
     */
    public static void capture(Vec3 start){
        forward = heldForward;
        backward = heldBackward;
        left = heldLeft;
        right = heldRight;
        ticksLeft = IGNORE_TICKS;
        launchedFrom = start;
    }

    /**
     * Releases the ignored keys.
     * @return whether the movement impulses have to be calculated again
     */
    public static boolean filter(Input keys){
        heldForward = keys.up;
        heldBackward = keys.down;
        heldLeft = keys.left;
        heldRight = keys.right;
        if(ticksLeft <= 0)
            return false;
        LocalPlayer player = Minecraft.getInstance().player;
        // On a pad that launches the player on, still holding the key would walk them off it
        if(player == null || (!Flights.isFlying(player.getRootVehicle()) && !Flights.launchesOn(player.getRootVehicle(), launchedFrom))){
            ticksLeft = 0;
            return false;
        }
        ticksLeft--;
        forward &= keys.up;
        backward &= keys.down;
        left &= keys.left;
        right &= keys.right;
        keys.up &= !forward;
        keys.down &= !backward;
        keys.left &= !left;
        keys.right &= !right;
        return true;
    }

    /**
     * The horizontal direction the held keys move a player in, of length 1, or zero without held keys.
     */
    public static Vec3 heldDirection(LocalPlayer player){
        int ahead = (heldForward ? 1 : 0) - (heldBackward ? 1 : 0);
        int aside = (heldLeft ? 1 : 0) - (heldRight ? 1 : 0);
        if(ahead == 0 && aside == 0)
            return Vec3.ZERO;
        double yaw = Math.toRadians(player.getYRot());
        double sin = Math.sin(yaw), cos = Math.cos(yaw);
        return new Vec3(aside * cos - ahead * sin, 0, ahead * cos + aside * sin).normalize();
    }
}
