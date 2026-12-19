package cc.cclvi.mcrailpids

import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart
import java.util.UUID

private class Ride(val cart: AbstractMinecart) {
    val level = cart.level()
    val journey = Journey()
    var announcedAt: Int? = null

    fun valid(player: ServerPlayer) = !cart.isRemoved && player.vehicle === cart &&
        player.level() === level && cart.level() === level

    fun clearBar(player: ServerPlayer) {
        val tick = announcedAt ?: return
        if (player.tickCount - tick < 60 && !player.hasDisconnected()) {
            player.sendOverlayMessage(Component.empty())
        }
        announcedAt = null
    }
}

object Riders {
    private val rides = mutableMapOf<ServerPlayer, Ride>()
    private val muted = mutableSetOf<UUID>()

    @JvmStatic
    fun leave(player: ServerPlayer) {
        val ride = rides.remove(player) ?: return
        ride.clearBar(player)
        Delivery[player.connection]?.clear()
    }

    fun prune() {
        rides.filterNot { (player, ride) -> ride.valid(player) }.keys.forEach(::leave)
    }

    fun clear() = rides.keys.toList().forEach(::leave)

    fun stop() {
        rides.clear()
        muted.clear()
    }

    fun automatic(player: ServerPlayer, enabled: Boolean) {
        val changed = if (enabled) muted.remove(player.uuid) else muted.add(player.uuid)
        if (changed) refresh(player)
    }

    fun refresh(player: ServerPlayer) {
        val ride = rides[player] ?: return
        if (!ride.valid(player)) return leave(player)
        ride.journey.snapshot?.let { deliver(player, ride, it) }
    }

    private fun deliver(player: ServerPlayer, ride: Ride, update: Snapshot) {
        val companion = Delivery[player.connection]
        when (pathway(player.uuid in muted, companion?.mode)) {
            Pathway.SILENT -> {
                ride.clearBar(player)
                companion?.clear()
                return
            }
            Pathway.PANEL -> {
                val panel = update.panelOrNull()
                if (panel != null) {
                    ride.clearBar(player)
                    companion!!.show(panel)
                    return
                }
                companion!!.clear()
            }
            Pathway.BAR -> Unit
        }
        player.sendOverlayMessage(Component.literal(update.actionBar()))
        ride.announcedAt = player.tickCount
    }

    fun snapshot(player: ServerPlayer): Snapshot? =
        rides[player]?.takeIf { it.valid(player) }?.journey?.snapshot

    fun cross(player: ServerPlayer, cart: AbstractMinecart, network: Network, key: Key) {
        if (rides[player]?.valid(player) == false) leave(player)
        val ride = rides.getOrPut(player) { Ride(cart) }
        val update = ride.journey.cross(network, key) ?: return
        deliver(player, ride, update)
    }
}
