package com.supermartijn642.launchpads.packets;

import com.supermartijn642.core.network.BasePacket;
import com.supermartijn642.core.network.PacketContext;
import com.supermartijn642.launchpads.client.PlayerSearchResults;
import com.supermartijn642.launchpads.pad.KnownPlayers;
import net.minecraft.network.FriendlyByteBuf;

import java.util.ArrayList;
import java.util.List;

/**
 * The server's answer to {@link PacketPlayerListRequest}.
 */
public class PacketPlayerList implements BasePacket {

    private int requestId;
    private List<KnownPlayers.Entry> players;

    public PacketPlayerList(int requestId, List<KnownPlayers.Entry> players){
        this.requestId = requestId;
        this.players = players;
    }

    public PacketPlayerList(){
    }

    @Override
    public void write(FriendlyByteBuf buffer){
        buffer.writeVarInt(this.requestId);
        buffer.writeVarInt(this.players.size());
        for(KnownPlayers.Entry player : this.players){
            buffer.writeUUID(player.uuid());
            buffer.writeUtf(player.name(), KnownPlayers.MAX_NAME_LENGTH);
            buffer.writeBoolean(player.online());
        }
    }

    @Override
    public void read(FriendlyByteBuf buffer){
        this.requestId = buffer.readVarInt();
        int size = Math.min(buffer.readVarInt(), KnownPlayers.MAX_RESULTS);
        this.players = new ArrayList<>(size);
        for(int i = 0; i < size; i++)
            this.players.add(new KnownPlayers.Entry(buffer.readUUID(), buffer.readUtf(KnownPlayers.MAX_NAME_LENGTH), buffer.readBoolean()));
    }

    @Override
    public void handle(PacketContext context){
        PlayerSearchResults.receive(this.requestId, this.players);
    }
}
