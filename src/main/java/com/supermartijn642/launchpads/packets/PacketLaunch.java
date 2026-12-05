package com.supermartijn642.launchpads.packets;

import com.supermartijn642.core.network.BasePacket;
import com.supermartijn642.core.network.PacketContext;
import com.supermartijn642.launchpads.client.ClientFlights;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.phys.Vec3;

/**
 * Tells a client that an entity was launched.
 */
public class PacketLaunch implements BasePacket {

    public int entityId;
    public int flightId;
    public Vec3 start;
    public Vec3 target;
    public double apexY;
    public double gravity;
    public DyeColor color;
    public boolean safeFlight;

    public PacketLaunch(int entityId, int flightId, Vec3 start, Vec3 target, double apexY, double gravity, DyeColor color, boolean safeFlight){
        this.entityId = entityId;
        this.flightId = flightId;
        this.start = start;
        this.target = target;
        this.apexY = apexY;
        this.gravity = gravity;
        this.color = color;
        this.safeFlight = safeFlight;
    }

    public PacketLaunch(){
    }

    @Override
    public void write(FriendlyByteBuf buffer){
        buffer.writeVarInt(this.entityId);
        buffer.writeVarInt(this.flightId);
        writeVec(buffer, this.start);
        writeVec(buffer, this.target);
        buffer.writeDouble(this.apexY);
        buffer.writeDouble(this.gravity);
        buffer.writeEnum(this.color);
        buffer.writeBoolean(this.safeFlight);
    }

    @Override
    public void read(FriendlyByteBuf buffer){
        this.entityId = buffer.readVarInt();
        this.flightId = buffer.readVarInt();
        this.start = readVec(buffer);
        this.target = readVec(buffer);
        this.apexY = buffer.readDouble();
        this.gravity = buffer.readDouble();
        this.color = buffer.readEnum(DyeColor.class);
        this.safeFlight = buffer.readBoolean();
    }

    @Override
    public void handle(PacketContext context){
        if(context.getWorld() != null)
            ClientFlights.onLaunch(context.getWorld(), this);
    }

    static void writeVec(FriendlyByteBuf buffer, Vec3 vec){
        buffer.writeDouble(vec.x);
        buffer.writeDouble(vec.y);
        buffer.writeDouble(vec.z);
    }

    static Vec3 readVec(FriendlyByteBuf buffer){
        return new Vec3(buffer.readDouble(), buffer.readDouble(), buffer.readDouble());
    }
}
