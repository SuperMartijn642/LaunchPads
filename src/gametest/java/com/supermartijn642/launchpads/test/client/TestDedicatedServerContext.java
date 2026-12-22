package com.supermartijn642.launchpads.test.client;

import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.server.dedicated.DedicatedServer;

/**
 * A dedicated server, running next to the client in the same game, which closing stops.
 */
public class TestDedicatedServerContext extends TestServerContext implements AutoCloseable {

    TestDedicatedServerContext(ClientGameTestContext context, DedicatedServer server){
        super(context, server);
    }

    public TestDedicatedServerConnection connect(){
        String address = "127.0.0.1:" + this.server.getPort();
        this.context.runOnClient(client -> ConnectScreen.startConnecting(
            client.gui.screen(), client, ServerAddress.parseString(address), new ServerData("localhost", address, ServerData.Type.OTHER), false, null
        ));
        TestWorldBuilder.waitForWorld(this.context);
        return new TestDedicatedServerConnection(this.context, this);
    }

    @Override
    public void close(){
        this.server.halt(false);
        this.context.waitFor(client -> this.server.isShutdown(), 1200);
    }
}
