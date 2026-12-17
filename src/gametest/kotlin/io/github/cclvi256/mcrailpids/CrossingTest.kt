package io.github.cclvi256.mcrailpids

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

class CrossingTest {
    @GameTest(maxTicks = 40)
    fun occupiedCart(helper: GameTestHelper) {
        val track = (0..6).map { BlockPos(it, 1, 2) }
        for (pos in track) {
            helper.setBlock(pos.below(), Blocks.STONE)
            helper.setBlock(pos, Blocks.RAIL)
        }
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
        val snapshots = mutableListOf<Snapshot>()
        val record = { player: ServerPlayer, vehicle: AbstractMinecart, pos: BlockPos ->
            if (vehicle === cart && player === rider) {
                seen += pos
                Riders.snapshot(rider)?.let { if (snapshots.lastOrNull() !== it) snapshots += it }
            }
        }
        RailPids.railObservers.add(record)
        helper.runAtTickTime(5) { cart.setDeltaMovement(0.4, 0.0, 0.0) }
        helper.runAtTickTime(21) {
            RailPids.railObservers.remove(record)
            if (seen.take(5) != track.drop(1).take(5).map(helper::absolutePos)) helper.fail("Observed rails $seen")
            check(snapshots.map { it.actionBar() } == listOf(
                "7 · Next Zombified Piglin Farm", "Zombified Piglin Farm · P4"
            ))
            dispatcher.execute("pids", ordinary)
            check(output.messages.last().contains("Next Central Railway Station"))
            dispatcher.execute("pids route", ordinary)
            check(output.messages.last().startsWith("Central Railway Station"))
            dispatcher.execute("pids off", ordinary)
            dispatcher.execute("pids on", ordinary)
            rider.stopRiding()
            check(rider.startRiding(cart, true, false))
            check(Riders.snapshot(rider) == null)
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
            helper.succeed()
        }
    }
}
