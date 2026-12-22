package com.supermartijn642.launchpads.test.mixin;

import com.supermartijn642.launchpads.test.client.ClientTestRunner;
import net.minecraft.network.Connection;
import net.minecraftforge.client.ForgeHooksClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Leaving the dedicated server of client game tests would have the client reload the registries, while the server still uses them.
 */
@Mixin(value = ForgeHooksClient.class, remap = false)
public class ForgeHooksClientMixin {

    @Redirect(method = "handleClientLevelClosing", at = @At(value = "INVOKE", target = "Lnet/minecraft/network/Connection;isMemoryConnection()Z"))
    private static boolean skipRegistryRevert(Connection connection){
        return ClientTestRunner.isEnabled() || connection.isMemoryConnection();
    }
}
