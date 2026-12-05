package com.supermartijn642.launchpads.packets;

import com.supermartijn642.core.network.BasePacket;
import com.supermartijn642.core.network.PacketContext;
import com.supermartijn642.launchpads.LaunchPads;
import com.supermartijn642.launchpads.pad.KnownPlayers;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;

/**
 * Asks the server for the players matching a search, for the players filter.
 */
public class PacketPlayerListRequest implements BasePacket {

    public static final int MAX_SEARCH_LENGTH = 16;

    private int requestId;
    private String search;

    public PacketPlayerListRequest(int requestId, String search){
        this.requestId = requestId;
        this.search = search.length() > MAX_SEARCH_LENGTH ? search.substring(0, MAX_SEARCH_LENGTH) : search;
    }

    public PacketPlayerListRequest(){
    }

    @Override
    public void write(FriendlyByteBuf buffer){
        buffer.writeVarInt(this.requestId);
        buffer.writeUtf(this.search, MAX_SEARCH_LENGTH);
    }

    @Override
    public void read(FriendlyByteBuf buffer){
        this.requestId = buffer.readVarInt();
        this.search = buffer.readUtf(MAX_SEARCH_LENGTH);
    }

    @Override
    public void handle(PacketContext context){
        if(!(context.getPlayer() instanceof ServerPlayer player))
            return;
        LaunchPads.CHANNEL.sendToPlayer(player, new PacketPlayerList(this.requestId, KnownPlayers.search(player.level().getServer(), this.search)));
    }
}
