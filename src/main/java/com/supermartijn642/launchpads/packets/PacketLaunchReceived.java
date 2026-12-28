package com.supermartijn642.launchpads.packets;

import com.supermartijn642.core.network.BasePacket;
import com.supermartijn642.core.network.PacketContext;
import com.supermartijn642.launchpads.flight.Flights;
import net.minecraft.network.FriendlyByteBuf;

/**
 * Tells the server that the client knows about the launch of an entity it moves itself. The positions it sends from now on are
 * from the flight.
 */
public class PacketLaunchReceived implements BasePacket {

    private int flightId;

    public PacketLaunchReceived(int flightId){
        this.flightId = flightId;
    }

    public PacketLaunchReceived(){
    }

    @Override
    public void write(FriendlyByteBuf buffer){
        buffer.writeVarInt(this.flightId);
    }

    @Override
    public void read(FriendlyByteBuf buffer){
        this.flightId = buffer.readVarInt();
    }

    @Override
    public void handle(PacketContext context){
        Flights.confirm(context.getPlayer(), this.flightId);
    }
}
