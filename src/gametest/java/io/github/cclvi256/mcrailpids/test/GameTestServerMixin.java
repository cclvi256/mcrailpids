package io.github.cclvi256.mcrailpids.test;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.flag.FeatureFlags;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// Vanilla excludes the minecart experiment from GameTest worlds by default.
@Mixin(GameTestServer.class)
abstract class GameTestServerMixin {
    @ModifyExpressionValue(method = "<clinit>", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/flag/FeatureFlagSet;subtract(Lnet/minecraft/world/flag/FeatureFlagSet;)Lnet/minecraft/world/flag/FeatureFlagSet;"))
    private static FeatureFlagSet enableFastCarts(FeatureFlagSet flags) {
        return Boolean.getBoolean("mcrailpids.fastCarts")
            ? flags.join(FeatureFlagSet.of(FeatureFlags.MINECART_IMPROVEMENTS)) : flags;
    }
}
