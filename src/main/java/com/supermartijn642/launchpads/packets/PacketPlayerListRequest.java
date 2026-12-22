package com.supermartijn642.launchpads.packets;

import com.supermartijn642.core.network.PacketContext;
import com.supermartijn642.launchpads.LaunchPads;
import com.supermartijn642.launchpads.block.LaunchPadBlockEntity;
import com.supermartijn642.launchpads.pad.KnownPlayers;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;

/**
 * Asks the server for the players matching a search, for the players filter of the pad whose screen is open.
 */
public class PacketPlayerListRequest extends PadPacket {

    public static final int MAX_SEARCH_LENGTH = 16;

    private int requestId;
    private String search;

    public PacketPlayerListRequest(BlockPos pos, int requestId, String search){
        super(pos);
        this.requestId = requestId;
        this.search = search.length() > MAX_SEARCH_LENGTH ? search.substring(0, MAX_SEARCH_LENGTH) : search;
    }

    public PacketPlayerListRequest(){
    }

    @Override
    public void write(FriendlyByteBuf buffer){
        super.write(buffer);
        buffer.writeVarInt(this.requestId);
        buffer.writeUtf(this.search, MAX_SEARCH_LENGTH);
    }

    @Override
    public void read(FriendlyByteBuf buffer){
        super.read(buffer);
        this.requestId = buffer.readVarInt();
        this.search = buffer.readUtf(MAX_SEARCH_LENGTH);
    }

    @Override
    protected void handle(LaunchPadBlockEntity pad, PacketContext context){
        if(context.getPlayer() instanceof ServerPlayer player && pad.isViewer(player))
            LaunchPads.CHANNEL.sendToPlayer(player, new PacketPlayerList(this.requestId, KnownPlayers.search(player.level().getServer(), this.search)));
    }
}
