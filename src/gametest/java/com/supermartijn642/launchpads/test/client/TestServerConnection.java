package com.supermartijn642.launchpads.test.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ChunkTrackingView;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.status.ChunkStatus;

/**
 * The connection between the client and a server of a client game test.
 */
public class TestServerConnection {

    protected final ClientGameTestContext context;
    private final TestServerContext server;

    TestServerConnection(ClientGameTestContext context, TestServerContext server){
        this.context = context;
        this.server = server;
    }

    /**
     * The client's player on the server. To be called on the server thread.
     */
    public ServerPlayer getServerPlayer(){
        return this.server.server.getPlayerList().getPlayer(Minecraft.getInstance().getGameProfile().getId());
    }

    /**
     * The server's copy of the level the client is in. To be called on the server thread.
     */
    public ServerLevel getServerLevel(){
        return this.server.server.getLevel(Minecraft.getInstance().level.dimension());
    }

    public void waitForChunksDownload(){
        this.context.waitFor(client -> {
            int distance = client.options.getEffectiveRenderDistance();
            ChunkPos center = client.player.chunkPosition();
            // Older versions don't send the corners of the square
            ChunkTrackingView sent = ChunkTrackingView.of(center, distance);
            for(int x = -distance; x <= distance; x++){
                for(int z = -distance; z <= distance; z++){
                    if(sent.contains(center.x + x, center.z + z) && client.level.getChunk(center.x + x, center.z + z, ChunkStatus.FULL, false) == null)
                        return false;
                }
            }
            return true;
        }, 1200);
    }

    public void waitForClientboundPackets(){
        this.waitForServerTicks();
        this.context.waitTicks(2);
    }

    public void waitForServerboundPackets(){
        this.context.waitTick();
        this.waitForServerTicks();
        this.context.waitTick();
    }

    private void waitForServerTicks(){
        int target = this.server.computeOnServer(s -> s.getTickCount()) + 2;
        this.server.waitFor(s -> s.getTickCount() >= target || s.isPaused(), 1200);
    }

    static void leaveWorld(Minecraft client){
        if(client.level == null)
            throw new IllegalStateException("Left the world before the test closed it");
        client.level.disconnect();
        client.disconnect(new GenericMessageScreen(Component.translatable("menu.savingLevel")), false);
    }
}
