package com.supermartijn642.launchpads.test.mixin;

import com.supermartijn642.launchpads.test.client.ClientTestRunner;
import net.minecraft.server.dedicated.DedicatedServer;
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Client game tests run a dedicated server in the client's game, which needs the executors after the server stopped.
 */
@Mixin(DedicatedServer.class)
public class DedicatedServerMixin {

    @Redirect(method = "stopServer", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/Util;shutdownExecutors()V"))
    private void keepExecutors(){
        if(!ClientTestRunner.isEnabled())
            Util.shutdownExecutors();
    }
}
