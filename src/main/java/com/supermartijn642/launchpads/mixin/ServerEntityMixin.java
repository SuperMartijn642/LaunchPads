package com.supermartijn642.launchpads.mixin;

import com.supermartijn642.launchpads.flight.Flights;
import net.minecraft.server.level.ServerEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Players who come into range of an entity in flight get its flight as well, or it would seem to fall.
 */
@Mixin(ServerEntity.class)
public class ServerEntityMixin {

    @Final
    @Shadow
    private Entity entity;

    @Inject(method = "addPairing", at = @At("RETURN"))
    private void addPairing(ServerPlayer player, CallbackInfo ci){
        Flights.onStartTracking(this.entity, player);
    }
}
