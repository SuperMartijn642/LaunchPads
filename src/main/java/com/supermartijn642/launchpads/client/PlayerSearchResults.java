package com.supermartijn642.launchpads.client;

import com.supermartijn642.launchpads.LaunchPads;
import com.supermartijn642.launchpads.packets.PacketPlayerListRequest;
import com.supermartijn642.launchpads.pad.KnownPlayers;
import net.minecraft.core.BlockPos;

import java.util.List;
import java.util.function.Consumer;

/**
 * Asks the server for players to show in a players filter. Only the answer to the latest request is passed on.
 */
public final class PlayerSearchResults {

    private static int lastRequest;
    private static Consumer<List<KnownPlayers.Entry>> listener;

    public static void request(BlockPos pad, String search, Consumer<List<KnownPlayers.Entry>> listener){
        lastRequest++;
        PlayerSearchResults.listener = listener;
        LaunchPads.CHANNEL.sendToServer(new PacketPlayerListRequest(pad, lastRequest, search));
    }

    public static void receive(int requestId, List<KnownPlayers.Entry> players){
        if(requestId == lastRequest && listener != null)
            listener.accept(players);
    }

    public static void clear(){
        listener = null;
    }
}
