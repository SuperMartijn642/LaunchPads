package com.supermartijn642.launchpads.test.client;

import net.minecraft.server.MinecraftServer;

import java.util.concurrent.CompletionException;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * The integrated or dedicated server of a client game test. All methods are to be called from the test thread.
 */
public class TestServerContext {

    protected final ClientGameTestContext context;
    protected final MinecraftServer server;

    TestServerContext(ClientGameTestContext context, MinecraftServer server){
        this.context = context;
        this.server = server;
    }

    public <T> T computeOnServer(Function<MinecraftServer,T> function){
        try{
            return this.server.submit(() -> function.apply(this.server)).join();
        }catch(CompletionException e){
            throw ClientTestRunner.unwrap(e);
        }
    }

    public void runOnServer(Consumer<MinecraftServer> action){
        this.computeOnServer(s -> {
            action.accept(s);
            return null;
        });
    }

    public void runCommand(String command){
        this.runOnServer(s -> s.getCommands().performPrefixedCommand(s.createCommandSourceStack(), command));
    }

    /**
     * @return the number of client ticks waited
     */
    public int waitFor(Predicate<MinecraftServer> predicate, int timeout){
        for(int i = 0; i < timeout; i++){
            if(this.computeOnServer(predicate::test))
                return i;
            this.context.waitTick();
        }
        if(!this.computeOnServer(predicate::test))
            throw new AssertionError("Timed out waiting for predicate");
        return timeout;
    }
}
