package com.supermartijn642.launchpads.client;

import com.supermartijn642.launchpads.LaunchPads;
import com.supermartijn642.launchpads.flight.Flights;
import com.supermartijn642.launchpads.flight.LaunchFlight;
import com.supermartijn642.launchpads.flight.Trajectory;
import com.supermartijn642.launchpads.packets.PacketFlightEnd;
import com.supermartijn642.launchpads.packets.PacketLaunch;
import com.supermartijn642.launchpads.packets.PacketLaunchReceived;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Starts and ends flights on the client from the server's packets.
 */
public final class ClientFlights {

    public static void onLaunch(Level level, PacketLaunch packet){
        Entity entity = level.getEntity(packet.entityId);
        if(entity == null)
            return;
        LaunchFlight current = Flights.get(entity);
        if(current != null && current.id == packet.flightId)
            return;

        // An entity this client moves itself starts from where it is here, the others from where the server launched them
        Vec3 start = entity.isLocalInstanceAuthoritative() ? entity.position() : packet.start;
        Trajectory trajectory = Trajectory.create(start, packet.target, packet.apexY, packet.gravity);
        LaunchFlight flight = new LaunchFlight(packet.flightId, trajectory, null, packet.color, entity.tickCount);
        flight.skip(packet.moves);
        Flights.start(entity, flight);
        FlightTrails.track(entity, flight);
        Flights.setSafeFlight(entity, packet.safeFlight);
        for(Entity passenger : entity.getIndirectPassengers())
            Flights.setSafeFlight(passenger, packet.safeFlight);

        LocalPlayer player = Minecraft.getInstance().player;
        if(player != null && (entity == player || entity.hasIndirectPassenger(player))){
            if(entity.isLocalInstanceAuthoritative())
                LaunchPads.CHANNEL.sendToServer(new PacketLaunchReceived(packet.flightId));
            FlightKeys.capture(start);
            if(entity == player)
                flight.walkDirection = () -> FlightKeys.heldDirection(player);
            FlightSounds.startWind(entity);
        }
    }

    public static void onFlightEnd(Level level, PacketFlightEnd packet){
        Entity entity = level.getEntity(packet.entityId);
        if(entity == null)
            return;
        LaunchFlight flight = Flights.get(entity);
        if(flight != null && flight.id == packet.flightId)
            Flights.end(entity, packet.reason);
    }
}
