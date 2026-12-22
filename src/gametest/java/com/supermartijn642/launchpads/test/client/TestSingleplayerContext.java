package com.supermartijn642.launchpads.test.client;

import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.server.MinecraftServer;

/**
 * A singleplayer world, which closing leaves and saves.
 */
public class TestSingleplayerContext implements AutoCloseable {

    private final ClientGameTestContext context;
    private final TestServerContext server;
    private final TestServerConnection connection;

    TestSingleplayerContext(ClientGameTestContext context, MinecraftServer server){
        this.context = context;
        this.server = new TestServerContext(context, server);
        this.connection = new TestServerConnection(context, this.server);
    }

    public TestServerContext getServer(){
        return this.server;
    }

    public TestServerConnection getConnection(){
        return this.connection;
    }

    @Override
    public void close(){
        this.context.runOnClient(TestServerConnection::leaveWorld);
        this.context.waitFor(client -> this.server.server.isShutdown() && client.level == null, 1200);
        this.context.waitTicks(2);
        this.context.runOnClient(client -> client.gui.setScreen(new TitleScreen()));
    }
}
