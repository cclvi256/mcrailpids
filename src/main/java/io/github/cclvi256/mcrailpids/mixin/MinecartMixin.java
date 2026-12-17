package io.github.cclvi256.mcrailpids.mixin;

import io.github.cclvi256.mcrailpids.RailPids;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.state.properties.RailShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractMinecart.class)
abstract class MinecartMixin {
    @Unique private BlockPos mcrailpids$previous;
    @Unique private ServerPlayer mcrailpids$rider;

    // Seed after portal handling. Sitting down on a marked rail is not a crossing.
    @Inject(method = "tick", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/vehicle/minecart/MinecartBehavior;tick()V"))
    private void mcrailpids$start(CallbackInfo ci) {
        AbstractMinecart cart = (AbstractMinecart) (Object) this;
        mcrailpids$rider = cart.getFirstPassenger() instanceof ServerPlayer player ? player : null;
        mcrailpids$previous = mcrailpids$rider == null ? null : cart.getCurrentBlockPosOrRailBelow();
    }

    // The minecart improvements experiment can complete multiple steps per tick.
    @Inject(method = "makeStepAlongTrack", at = @At("RETURN"))
    private void mcrailpids$step(BlockPos pos, RailShape shape, double distance,
                                 CallbackInfoReturnable<Double> cir) {
        mcrailpids$observe();
    }

    @Inject(method = "tick", at = @At("RETURN"))
    private void mcrailpids$finish(CallbackInfo ci) {
        mcrailpids$observe();
        mcrailpids$rider = null;
    }

    @Unique
    private void mcrailpids$observe() {
        AbstractMinecart cart = (AbstractMinecart) (Object) this;
        if (mcrailpids$rider == null || cart.getFirstPassenger() != mcrailpids$rider || !cart.isOnRails()) return;
        BlockPos pos = cart.getCurrentBlockPosOrRailBelow();
        if (pos.equals(mcrailpids$previous)) return;
        mcrailpids$previous = pos;
        if (BaseRailBlock.isRail(cart.level(), pos)) {
            RailPids.crossed(mcrailpids$rider, cart, pos);
        }
    }
}
