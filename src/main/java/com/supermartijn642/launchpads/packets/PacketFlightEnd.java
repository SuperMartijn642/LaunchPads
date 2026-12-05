package com.supermartijn642.launchpads.packets;

import com.supermartijn642.core.network.BasePacket;
import com.supermartijn642.core.network.PacketContext;
import com.supermartijn642.launchpads.client.ClientFlights;
import com.supermartijn642.launchpads.flight.Flights;
import net.minecraft.network.FriendlyByteBuf;

/**
 * Tells a client that the server ended an entity's flight.
 */
public class PacketFlightEnd implements BasePacket {

    public int entityId;
    public int flightId;
    public Flights.EndReason reason;

    public PacketFlightEnd(int entityId, int flightId, Flights.EndReason reason){
        this.entityId = entityId;
        this.flightId = flightId;
        this.reason = reason;
    }

    public PacketFlightEnd(){
    }

    @Override
    public void write(FriendlyByteBuf buffer){
        buffer.writeVarInt(this.entityId);
        buffer.writeVarInt(this.flightId);
        buffer.writeEnum(this.reason);
    }

    @Override
    public void read(FriendlyByteBuf buffer){
        this.entityId = buffer.readVarInt();
        this.flightId = buffer.readVarInt();
        this.reason = buffer.readEnum(Flights.EndReason.class);
    }

    @Override
    public void handle(PacketContext context){
        if(context.getWorld() != null)
            ClientFlights.onFlightEnd(context.getWorld(), this);
    }
}
