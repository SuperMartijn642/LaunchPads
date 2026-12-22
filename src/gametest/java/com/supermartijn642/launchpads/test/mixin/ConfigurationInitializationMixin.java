package com.supermartijn642.launchpads.test.mixin;

import com.supermartijn642.launchpads.test.client.ClientTestRunner;
import net.neoforged.neoforge.network.ConfigurationInitialization;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The dedicated server of client game tests shares its registries with the client. Syncing them would have the client reset the
 * server's tags.
 */
@Mixin(value = ConfigurationInitialization.class, remap = false)
public class ConfigurationInitializationMixin {

    @Inject(method = "configureEarlyTasks", at = @At("HEAD"), cancellable = true)
    private static void skipRegistrySync(CallbackInfo ci){
        if(ClientTestRunner.isEnabled())
            ci.cancel();
    }
}
