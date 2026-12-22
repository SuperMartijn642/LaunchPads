package com.supermartijn642.launchpads.test.client;

import net.minecraft.client.gui.screens.TitleScreen;

/**
 * The connection to a dedicated server, which closing disconnects.
 */
public class TestDedicatedServerConnection extends TestServerConnection implements AutoCloseable {

    TestDedicatedServerConnection(ClientGameTestContext context, TestServerContext server){
        super(context, server);
    }

    @Override
    public void close(){
        this.context.runOnClient(TestServerConnection::leaveWorld);
        this.context.waitFor(client -> client.level == null, 1200);
        this.context.waitTicks(2);
        this.context.runOnClient(client -> client.gui.setScreen(new TitleScreen()));
    }
}
