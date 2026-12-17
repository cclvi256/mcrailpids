package io.github.cclvi256.mcrailpids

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
        rides.remove(player)?.clearBar(player)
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
        if (enabled) muted.remove(player.uuid) else {
            muted.add(player.uuid)
            rides[player]?.clearBar(player)
        }
    }

    fun snapshot(player: ServerPlayer): Snapshot? =
        rides[player]?.takeIf { it.valid(player) }?.journey?.snapshot

    fun cross(player: ServerPlayer, cart: AbstractMinecart, network: Network, key: Key) {
        if (rides[player]?.valid(player) == false) leave(player)
        val ride = rides.getOrPut(player) { Ride(cart) }
        val update = ride.journey.cross(network, key) ?: return
        if (player.uuid !in muted) {
            player.sendOverlayMessage(Component.literal(update.actionBar()))
            ride.announcedAt = player.tickCount
        }
    }
}
