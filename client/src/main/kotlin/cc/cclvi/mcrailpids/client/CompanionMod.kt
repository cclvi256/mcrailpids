package cc.cclvi.mcrailpids.client

import cc.cclvi.mcrailpids.Display
import cc.cclvi.mcrailpids.Mode
import cc.cclvi.mcrailpids.Preference
import cc.cclvi.mcrailpids.registerProtocol
import com.mojang.brigadier.builder.LiteralArgumentBuilder
import net.fabricmc.api.ClientModInitializer
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientSuggestionProvider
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

internal enum class Style { MODERN, VANILLA }

object CompanionMod : ClientModInitializer {
    private val config = FabricLoader.getInstance().configDir.resolve("mcrailpids-client.properties")
    private val logger = LoggerFactory.getLogger("mcrailpids_client")
    private val state = DisplayState()
    private var style = Style.MODERN
    private var reducedMotion = false
    private var requestedBy: ClientPacketListener? = null
    private var sent: Mode? = null

    override fun onInitializeClient() {
        readSettings()
        registerProtocol()
        // A Fabric client root named "pids" would swallow unknown arguments
        // such as "route". Only consume exact local style commands.
        ClientSendMessageEvents.ALLOW_COMMAND.register { command ->
            val selected = Style.entries.find { command == "pids style ${it.name.lowercase()}" }
                ?: return@register true
            style = selected
            saveSettings()
            val client = Minecraft.getInstance()
            refreshImage(client)
            client.player?.sendSystemMessage(Component.literal("PIDS style: ${style.name.lowercase()}"))
            false
        }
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
            addStyleSuggestions(client)
            refreshImage(client)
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
                ModernHud.clear()
            }
        }
        ClientLevelEvents.AFTER_CLIENT_LEVEL_CHANGE.register { _, _ ->
            state.clear()
            ModernHud.clear()
        }
        HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT,
            Identifier.fromNamespaceAndPath("mcrailpids", "panel")) { graphics, _ ->
            val now = System.nanoTime()
            val panel = state.visible(now) ?: return@attachElementBefore
            val time = if (reducedMotion) null else now
            when (style) {
                Style.MODERN -> ModernHud.draw(graphics, panel, time)
                Style.VANILLA -> PassengerHud.draw(graphics, panel, time)
            }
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

    private fun refreshImage(client: Minecraft) {
        ModernHud.update(client, if (style == Style.MODERN) state.visible(System.nanoTime()) else null)
    }

    // The suggestion tree is replaced when the server resends commands.
    private fun addStyleSuggestions(client: Minecraft) {
        val commands = client.connection?.commands ?: return
        if (commands.root.getChild("pids")?.getChild("style") != null) return
        fun node(name: String) = LiteralArgumentBuilder.literal<ClientSuggestionProvider>(name)
        val options = node("style")
        Style.entries.forEach { options.then(node(it.name.lowercase()).executes { 1 }) }
        commands.register(node("pids").then(options))
    }

    private fun readSettings() {
        if (!config.exists()) return
        try {
            val settings = Properties()
            config.reader().use { settings.load(it) }
            style = Style.entries.find { it.name == settings.getProperty("style") } ?: Style.MODERN
            state.mode = Mode.entries.find { it.name == settings.getProperty("mode") } ?: Mode.CONTINUOUS
            reducedMotion = settings.getProperty("reducedMotion").toBoolean()
        } catch (e: Exception) {
            logger.warn("Cannot read PIDS settings", e)
        }
    }

    private fun saveSettings() {
        val settings = Properties()
        settings.setProperty("style", style.name)
        settings.setProperty("mode", state.mode.name)
        settings.setProperty("reducedMotion", reducedMotion.toString())
        try {
            config.writer().use { settings.store(it, "MCRailPIDS") }
        } catch (e: IOException) {
            logger.warn("Cannot save PIDS settings", e)
        }
    }
}
