package cc.cclvi.mcrailpids.client

import cc.cclvi.mcrailpids.Display
import cc.cclvi.mcrailpids.Header
import cc.cclvi.mcrailpids.Mode
import cc.cclvi.mcrailpids.Panel
import cc.cclvi.mcrailpids.Preference
import cc.cclvi.mcrailpids.Service
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback
import net.minecraft.commands.Commands.literal
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import javax.imageio.ImageIO

// Supply fixed panels from the integrated test server. Production servers
// derive these from Journey and never run inside the client.
class PanelGameTest : FabricClientGameTest {
    override fun runTest(context: ClientGameTestContext) {
        val recaps = AtomicInteger()
        CommandRegistrationCallback.EVENT.register { dispatcher, _, _ ->
            dispatcher.register(literal("pids").executes { recaps.incrementAndGet() }
                .then(literal("route").executes { recaps.incrementAndGet() }))
        }
        val mode = AtomicReference<Mode>()
        ServerPlayNetworking.registerGlobalReceiver(Preference.TYPE) { packet, _ -> mode.set(packet.mode) }
        val header = Header(Service("Line 7", 0x5eb6e4), "Fortress Portal", emptyList())
        val departure = Panel.Departure(header, listOf("Paper Factory", "Redstone Hi-Tech Park",
            "Zombified Piglin Farm", "Central Railway Station", "Diamond Plain"), 2)
        val arrival = Panel.Arrival(header, departure.station, "4", "Central Railway Station")
        context.worldBuilder().create().use { world ->
            fun scale(value: Int) = context.runOnClient<RuntimeException> {
                check(it.isGameLoadFinished) { "Minecraft resources did not finish loading" }
                it.options.guiScale().set(value)
                it.resizeGui()
            }
            scale(1)
            fun send(packet: Display) {
                world.server.runOnServer<RuntimeException> {
                    val player = world.connection.serverPlayer
                    check(ServerPlayNetworking.canSend(player, Display.TYPE))
                    ServerPlayNetworking.send(player, packet)
                }
                world.connection.waitForClientboundPackets()
                context.waitTicks(10)
            }
            send(Display.Request)
            context.waitFor { mode.get() == Mode.CONTINUOUS }
            fun command(value: String) {
                context.runOnClient<RuntimeException> { it.connection!!.sendCommand(value) }
                context.waitTicks(10)
            }
            command("pids")
            command("pids route")
            context.waitFor { recaps.get() == 2 }
            fun screenshot(name: String): IntArray {
                val path = context.takeScreenshot(name)
                val image = ImageIO.read(path.toFile())
                return image.getRGB(0, 0, image.width, image.height / 2, null, 0, image.width)
            }
            fun capture(name: String, panel: Panel?): IntArray {
                send(if (panel == null) Display.Clear else Display.Show(panel))
                val pixels = screenshot(name)
                fun contains(colour: Int) = pixels.count { (it and 0xffffff) == colour } > 100
                val routed = panel is Panel.Departure || panel is Panel.Arrival
                check(contains(header.line.colour) == routed) { "Incorrect line header in $name" }
                if (panel is Panel.Departure) {
                    check(pixels.count { (it and 0xffffff) == 0xffc329 } > 30) { "No gold highlight in $name" }
                    // A single grey ring remains in the narrow view. Only the
                    // five-stop view contains a long solid grey segment.
                    var run = 0
                    val completed = pixels.any {
                        run = if ((it and 0xffffff) == 0xa0aab6) run + 1 else 0
                        run >= 40
                    }
                    check(completed == (name == "departure")) { "Wrong route window in $name" }
                }
                if (panel is Panel.Confirmed) check(contains(0x142237)) { "No confirmation in $name" }
                return pixels
            }
            command("pidsclient static")
            val modern = capture("departure", departure)
            command("pids style vanilla")
            val vanilla = screenshot("vanilla")
            command("pids style modern")
            val restored = screenshot("restored")
            // Compare just the header text area inside the panel.
            fun headerPixels(pixels: IntArray) = pixels.indices.filter {
                it / 854 in 10..27 && it % 854 in 95..260
            }.map { pixels[it] }
            check(headerPixels(modern) != headerPixels(vanilla))
            check(headerPixels(modern) == headerPixels(restored))
            command("pidsclient animated")
            capture("arrival", arrival)
            capture("terminus", Panel.Arrival(header, header.destination, "1", null))
            capture("confirmed", Panel.Confirmed("Paper Factory", "02"))
            capture("interchange", arrival.copy(header = header.copy(transfers = listOf(Service("Line 3", 0x9a3b26)))))
            scale(2)
            context.waitTicks(4)
            capture("large-scale", departure)
            capture("cleared", null)
            for (setting in listOf(Mode.OFF, Mode.BRIEF, Mode.CONTINUOUS)) {
                context.runOnClient<RuntimeException> {
                    it.connection!!.sendCommand("pidsclient ${setting.name.lowercase()}")
                }
                context.waitFor { mode.get() == setting }
            }
        }
    }
}
