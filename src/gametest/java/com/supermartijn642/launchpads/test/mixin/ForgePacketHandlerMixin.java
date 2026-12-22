package com.supermartijn642.launchpads.test.mixin;

import com.supermartijn642.launchpads.test.client.ClientTestRunner;
import net.minecraft.network.Connection;
import net.minecraftforge.network.ForgePacketHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * The dedicated server of client game tests shares its configs with the client. A config synced to the client can't be saved, which
 * would crash the server as it stops.
 */
@Mixin(value = ForgePacketHandler.class, remap = false)
public class ForgePacketHandlerMixin {

    @Redirect(method = "handleConfigSync", at = @At(value = "INVOKE", target = "Lnet/minecraft/network/Connection;isMemoryConnection()Z"))
    private boolean skipConfigSync(Connection connection){
        return ClientTestRunner.isEnabled() || connection.isMemoryConnection();
    }
}
