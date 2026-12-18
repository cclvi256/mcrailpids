package cc.cclvi.mcrailpids.client

import cc.cclvi.mcrailpids.Display
import cc.cclvi.mcrailpids.Mode
import cc.cclvi.mcrailpids.Preference
import cc.cclvi.mcrailpids.registerProtocol
import net.fabricmc.api.ClientModInitializer
import net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLevelEvents
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.client.multiplayer.ClientPacketListener
import net.minecraft.network.chat.Component
import net.minecraft.resources.Identifier
import org.slf4j.LoggerFactory
import java.io.IOException
import java.util.Properties
import kotlin.io.path.*

object CompanionMod : ClientModInitializer {
    private val config = FabricLoader.getInstance().configDir.resolve("mcrailpids-client.properties")
    private val logger = LoggerFactory.getLogger("mcrailpids_client")
    private val state = DisplayState()
    private var reducedMotion = false
    private var requestedBy: ClientPacketListener? = null
    private var sent: Mode? = null

    override fun onInitializeClient() {
        readSettings()
        registerProtocol()
        ClientPlayNetworking.registerGlobalReceiver(Display.TYPE) { message, context ->
            val connection = context.player().connection
            if (context.client().connection !== connection) return@registerGlobalReceiver
            if (message == Display.Request) {
                requestedBy = connection
                sent = null
            } else if (requestedBy === connection) {
                when (message) {
                    Display.Clear -> state.clear()
                    is Display.Show -> state.show(message.panel, System.nanoTime())
                }
            }
        }
        // A request can arrive before Fabric advertises the return channel.
        ClientTickEvents.END_CLIENT_TICK.register { client ->
            if (requestedBy != null && client.connection === requestedBy && sent != state.mode &&
                ClientPlayNetworking.canSend(Preference.TYPE)) {
                ClientPlayNetworking.send(Preference(state.mode))
                sent = state.mode
            }
        }
        ClientPlayConnectionEvents.DISCONNECT.register { listener, _ ->
            if (listener === requestedBy) {
                requestedBy = null
                sent = null
                state.clear()
            }
        }
        ClientLevelEvents.AFTER_CLIENT_LEVEL_CHANGE.register { _, _ -> state.clear() }
        HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT,
            Identifier.fromNamespaceAndPath("mcrailpids", "panel")) { graphics, _ ->
            val now = System.nanoTime()
            state.visible(now)?.let { PassengerHud.draw(graphics, it, if (reducedMotion) null else now) }
        }
        ClientCommandRegistrationCallback.EVENT.register { dispatcher, _ ->
            val root = literal("pidsclient")
            for (mode in Mode.entries) {
                root.then(literal(mode.name.lowercase()).executes {
                    state.mode = mode
                    saveSettings()
                    it.source.sendFeedback(Component.literal("PIDS display: ${mode.name.lowercase()}"))
                    1
                })
            }
            for (setting in listOf("static", "animated")) {
                root.then(literal(setting).executes {
                    reducedMotion = setting == "static"
                    saveSettings()
                    it.source.sendFeedback(Component.literal("PIDS arrows: $setting"))
                    1
                })
            }
            dispatcher.register(root)
        }
    }

    private fun readSettings() {
        if (!config.exists()) return
        try {
            val settings = Properties()
            config.reader().use { settings.load(it) }
            state.mode = Mode.entries.find { it.name == settings.getProperty("mode") } ?: Mode.CONTINUOUS
            reducedMotion = settings.getProperty("reducedMotion").toBoolean()
        } catch (e: Exception) {
            logger.warn("Cannot read PIDS settings", e)
        }
    }

    private fun saveSettings() {
        val settings = Properties()
        settings.setProperty("mode", state.mode.name)
        settings.setProperty("reducedMotion", reducedMotion.toString())
        try {
            config.writer().use { settings.store(it, "MCRailPIDS") }
        } catch (e: IOException) {
            logger.warn("Cannot save PIDS settings", e)
        }
    }
}
