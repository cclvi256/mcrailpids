package cc.cclvi.mcrailpids

import net.fabricmc.fabric.api.networking.v1.ClientboundPlayChannelEvents
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking
import net.minecraft.server.network.ServerGamePacketListenerImpl

// Null means the connection has not negotiated the companion protocol.
enum class Pathway { SILENT, BAR, PANEL }

fun pathway(muted: Boolean, mode: Mode?): Pathway = when {
    muted || mode == Mode.OFF -> Pathway.SILENT
    mode == null -> Pathway.BAR
    else -> Pathway.PANEL
}

class CompanionConnection(private val send: (Display) -> Unit) {
    var mode: Mode? = null
        private set
    private var visible = false

    init {
        send(Display.Request)
    }

    fun prefer(value: Mode): Boolean {
        if (value == mode) return false
        mode = value
        return true
    }

    fun show(panel: Panel) {
        send(Display.Show(panel))
        visible = true
    }

    fun clear() {
        if (visible) send(Display.Clear)
        visible = false
    }
}

object Delivery {
    private val connections = mutableMapOf<ServerGamePacketListenerImpl, CompanionConnection>()

    operator fun get(handler: ServerGamePacketListenerImpl) = connections[handler]

    fun connect(handler: ServerGamePacketListenerImpl, send: (Display) -> Unit) =
        connections.getOrPut(handler) { CompanionConnection(send) }

    fun disconnect(handler: ServerGamePacketListenerImpl) {
        connections.remove(handler)
        Riders.leave(handler.player)
    }

    private fun offer(handler: ServerGamePacketListenerImpl) {
        if (ServerPlayNetworking.canSend(handler, Display.TYPE)) {
            connect(handler) { ServerPlayNetworking.send(handler.player, it) }
        }
    }

    fun register() {
        registerProtocol()
        ServerPlayConnectionEvents.JOIN.register { handler, _, _ -> offer(handler) }
        ClientboundPlayChannelEvents.REGISTER.register { handler, _, _, channels ->
            if (Display.TYPE.id in channels) offer(handler)
        }
        ClientboundPlayChannelEvents.UNREGISTER.register { handler, _, _, channels ->
            if (Display.TYPE.id in channels) connections.remove(handler)
        }
        ServerPlayNetworking.registerGlobalReceiver(Preference.TYPE) { packet, context ->
            val player = context.player()
            val connection = connections[player.connection] ?: return@registerGlobalReceiver
            if (connection.prefer(packet.mode)) Riders.refresh(player)
        }
        ServerPlayConnectionEvents.DISCONNECT.register { handler, _ ->
            disconnect(handler)
        }
    }
}
