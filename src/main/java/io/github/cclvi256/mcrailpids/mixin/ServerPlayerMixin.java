package io.github.cclvi256.mcrailpids.mixin;

import io.github.cclvi256.mcrailpids.Riders;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayer.class)
abstract class ServerPlayerMixin {
    // A dismount and remount can happen before the next server tick.
    @Inject(method = "removeVehicle", at = @At("RETURN"))
    private void mcrailpids$leave(CallbackInfo ci) {
        Riders.leave((ServerPlayer) (Object) this);
    }
}
