package com.supermartijn642.launchpads.test.mixin;

import com.supermartijn642.launchpads.test.client.ClientTestRunner;
import net.minecraft.network.Connection;
import net.minecraftforge.network.tasks.SyncRegistriesTask;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * The dedicated server of client game tests shares its registries with the client. Syncing them would have the client reset the
 * server's tags.
 */
@Mixin(value = SyncRegistriesTask.class, remap = false)
public class SyncRegistriesTaskMixin {

    @Redirect(
        method = "start(Lnet/minecraftforge/network/config/ConfigurationTaskContext;)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/network/Connection;isMemoryConnection()Z")
    )
    private boolean skipRegistrySync(Connection connection){
        return ClientTestRunner.isEnabled() || connection.isMemoryConnection();
    }
}
