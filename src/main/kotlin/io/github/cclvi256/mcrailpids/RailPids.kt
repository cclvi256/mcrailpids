package io.github.cclvi256.mcrailpids

import net.fabricmc.api.ModInitializer
import net.minecraft.core.BlockPos
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart
import org.slf4j.LoggerFactory

object RailPids : ModInitializer {
    private val logger = LoggerFactory.getLogger("mcrailpids")
    private val trace = java.lang.Boolean.getBoolean("mcrailpids.trace")

    val railObservers = mutableListOf<(ServerPlayer, AbstractMinecart, BlockPos) -> Unit>()

    override fun onInitialize() = Unit

    @JvmStatic
    fun crossed(rider: ServerPlayer, cart: AbstractMinecart, pos: BlockPos) {
        if (trace) logger.info("tick={} cart={} rail={} {}", cart.tickCount, cart.id,
            rider.level().dimension().identifier(), pos)
        railObservers.forEach { it(rider, cart, pos) }
    }
}
