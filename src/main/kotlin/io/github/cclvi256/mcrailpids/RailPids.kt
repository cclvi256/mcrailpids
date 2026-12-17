package io.github.cclvi256.mcrailpids

import net.fabricmc.api.ModInitializer
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents
import net.minecraft.core.BlockPos
import net.minecraft.server.MinecraftServer
import net.minecraft.world.level.storage.LevelResource
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart
import org.slf4j.LoggerFactory

object RailPids : ModInitializer {
    private val logger = LoggerFactory.getLogger("mcrailpids")
    private val trace = java.lang.Boolean.getBoolean("mcrailpids.trace")

    val railObservers = mutableListOf<(ServerPlayer, AbstractMinecart, BlockPos) -> Unit>()

    private var active: Registry? = null
    internal val registry get() = checkNotNull(active) { "Fix the world configuration and run /pids reload" }

    override fun onInitialize() {
        CommandRegistrationCallback.EVENT.register { dispatcher, _, _ -> registerCommands(dispatcher) }
        ServerLifecycleEvents.SERVER_STARTED.register { server ->
            try {
                reload(server)
            } catch (e: Exception) {
                logger.error("PIDS disabled until a successful /pids reload", e)
            }
        }
        ServerLifecycleEvents.SERVER_STOPPED.register { active = null }
    }

    internal fun reload(server: MinecraftServer) {
        val current = active
        if (current == null) {
            active = Registry(server.getWorldPath(LevelResource.ROOT).resolve("mcrailpids"))
        } else {
            current.reload()
        }
    }

    @JvmStatic
    fun crossed(rider: ServerPlayer, cart: AbstractMinecart, pos: BlockPos) {
        if (trace) logger.info("tick={} cart={} rail={} {}", cart.tickCount, cart.id,
            rider.level().dimension().identifier(), pos)
        railObservers.forEach { it(rider, cart, pos) }
    }
}
