package cc.cclvi.mcrailpids

import net.fabricmc.fabric.api.gametest.v1.GameTest
import net.minecraft.commands.CommandSource
import net.minecraft.core.BlockPos
import net.minecraft.network.chat.Component
import net.minecraft.server.permissions.PermissionSet
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.EntityTypes
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.gamerules.GameRules

class CrossingTest {
    @GameTest(maxTicks = 100)
    fun occupiedCart(helper: GameTestHelper) {
        val track = (0..6).map { BlockPos(it, 1, 2) }
        for (pos in track) {
            helper.setBlock(pos.below(), Blocks.STONE)
            helper.setBlock(pos, Blocks.RAIL)
        }
        val fast = java.lang.Boolean.getBoolean("mcrailpids.fastCarts")
        check(AbstractMinecart.useExperimentalMovement(helper.level) == fast)
        if (fast) helper.level.gameRules.set(GameRules.MAX_MINECART_SPEED, 80, helper.level.server)
        val cart = helper.spawn(EntityTypes.MINECART, 0.5f, 1.1f, 2.5f)
        val rider = helper.makeMockServerPlayerInLevel()
        val output = object : CommandSource {
            val messages = mutableListOf<String>()
            override fun sendSystemMessage(message: Component) { messages += message.string }
            override fun acceptsSuccess() = true
            override fun acceptsFailure() = true
            override fun shouldInformAdmins() = false
        }
        val builder = rider.createCommandSourceStack().withSource(output)
            .withPermission(PermissionSet.ALL_PERMISSIONS)
        val ordinary = builder.withPermission(PermissionSet.NO_PERMISSIONS)
        val dispatcher = builder.dispatcher()
        check(!dispatcher.root.getChild("pids").getChild("mark").canUse(ordinary))
        fun command(text: String) {
            check(dispatcher.execute("pids $text", builder) == 1) { "$text: ${output.messages}" }
        }
        fun mark(index: Int, key: String) {
            val pos = helper.absolutePos(track[index])
            rider.snapTo(pos.x + 0.5, pos.y + 1.0, pos.z + 0.5, 0f, 90f)
            command("mark $key")
            command("inspect")
        }
        mark(1, "redstone_hi_tech_park 3 d")
        mark(4, "zombified_piglin_farm 4 a")
        command("reload")
        command("check")
        check(output.messages.count { it.startsWith("Unmarked") } == 34)
        check(rider.startRiding(cart, true, false))
        val seen = mutableListOf<BlockPos>()
        val ticks = mutableListOf<Int>()
        val packets = mutableListOf<Display>()
        val snapshots = mutableListOf<Snapshot>()
        val record = { player: ServerPlayer, vehicle: AbstractMinecart, pos: BlockPos ->
            if (vehicle === cart && player === rider) {
                ticks += vehicle.tickCount
                seen += pos
                Riders.snapshot(rider)?.let { if (snapshots.lastOrNull() !== it) snapshots += it }
            }
        }
        RailPids.railObservers.add(record)
        helper.runAtTickTime(5) {
            check(seen.isEmpty() && Riders.snapshot(rider) == null)
            cart.setDeltaMovement(if (fast) 3.0 else 0.4, 0.0, 0.0)
        }
        helper.runAtTickTime(if (fast) 7 else 21) {
            if (fast) check(ticks.toSet().size < ticks.size) { "Expected multiple entries per tick: $ticks" }
            if (seen.take(5) != track.drop(1).take(5).map(helper::absolutePos)) helper.fail("Observed rails $seen")
            check(snapshots.map { it.actionBar() } == listOf(
                "7 · Next Zombified Piglin Farm", "Zombified Piglin Farm · P4"
            ))
            dispatcher.execute("pids", ordinary)
            check(output.messages.last().contains("Next Central Railway Station"))
            dispatcher.execute("pids route", ordinary)
            check(output.messages.last().startsWith("Central Railway Station"))
            // Negotiate during a ride, using a recording sender for the mock connection.
            val companion = Delivery.connect(rider.connection) { packets.add(it) }
            check(companion.prefer(Mode.CONTINUOUS))
            Riders.refresh(rider)
            val arrival = Display.Show(snapshots.last().panelOrNull()!!)
            check(packets == listOf(Display.Request, arrival))
            dispatcher.execute("pids off", ordinary)
            check(packets.removeLast() == Display.Clear)
            check(companion.prefer(Mode.BRIEF))
            Riders.refresh(rider)
            check(packets.size == 2)
            dispatcher.execute("pids on", ordinary)
            check(packets.last() == arrival && packets.size == 3)
            rider.stopRiding()
            check(packets.last() == Display.Clear)
            packets.clear()
            check(rider.startRiding(cart, true, false))
            check(Riders.snapshot(rider) == null)
            // Push backwards across A4 then D3. The pilot treats D as one-way.
            val start = helper.absolutePos(track[5])
            cart.snapTo(start.x + 0.5, start.y + 0.1, start.z + 0.5)
            cart.setDeltaMovement(-0.4, 0.0, 0.0)
            snapshots.clear()
        }
        helper.runAtTickTime(if (fast) 20 else 38) {
            check(snapshots.single().screen == Screen.DEPARTURE)
            check(seen.last() == helper.absolutePos(track.first())) { "Reverse path: $seen" }
            seen.clear()
            cart.setDeltaMovement(0.4, 0.0, 0.0)
        }
        helper.runAtTickTime(if (fast) 26 else 44) {
            check(helper.absolutePos(track[1]) in seen) { "Rebound path: $seen" }
            check(snapshots.size == 1) { "Duplicate departure after rebound" }
            RailPids.railObservers.remove(record)
            check(packets.single() == Display.Show(snapshots.single().panelOrNull()!!))
            rider.stopRiding()
            check(packets.last() == Display.Clear)
            Delivery.disconnect(rider.connection)
            val replacement = helper.makeMockServerPlayerInLevel()
            check(replacement.startRiding(cart, true, false))
            check(Riders.snapshot(replacement) == null && Delivery[replacement.connection] == null)
            replacement.stopRiding()
            cart.discard()
            rider.snapTo(helper.absolutePos(track.last()), 0f, 0f)
            for (index in listOf(1, 4)) {
                val pos = helper.absolutePos(track[index])
                val target = "minecraft:overworld ${pos.x} ${pos.y} ${pos.z}"
                helper.setBlock(track[index], Blocks.AIR)
                command("inspect $target")
                check(output.messages.last().contains("Missing rail"))
                helper.setBlock(track[index], Blocks.POWERED_RAIL)
                command("inspect $target")
                check(output.messages.last().contains("Active"))
                command("unmark $target")
            }
            testBend(helper, replacement, track)
        }
    }

    private fun testBend(helper: GameTestHelper, rider: ServerPlayer, oldTrack: List<BlockPos>) {
        oldTrack.forEach { helper.setBlock(it, Blocks.AIR) }
        val parallel = (0..5).map { BlockPos(it, 1, 0) }
        val path = listOf(
            BlockPos(0, 1, 1), BlockPos(1, 1, 1), BlockPos(2, 1, 1),
            BlockPos(2, 1, 2), BlockPos(2, 1, 3), BlockPos(2, 2, 4), BlockPos(2, 2, 5)
        )
        for (pos in path + parallel) {
            helper.setBlock(pos.below(), Blocks.STONE)
            helper.setBlock(pos, Blocks.RAIL)
        }
        val cart = helper.spawn(EntityTypes.MINECART, 0.5f, 1.1f, 1.5f)
        check(rider.startRiding(cart, true, false))
        val seen = mutableListOf<BlockPos>()
        val record = { _: ServerPlayer, vehicle: AbstractMinecart, pos: BlockPos ->
            if (vehicle === cart) seen += pos
        }
        RailPids.railObservers.add(record)
        cart.setDeltaMovement(0.4, 0.0, 0.0)
        helper.runAfterDelay(40) {
            RailPids.railObservers.remove(record)
            val expected = path.drop(1).map(helper::absolutePos)
            if (seen.take(expected.size) != expected) helper.fail("Expected $expected but crossed $seen")
            helper.succeed()
        }
    }
}
