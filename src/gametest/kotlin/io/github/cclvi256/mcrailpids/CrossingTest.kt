package io.github.cclvi256.mcrailpids

import net.fabricmc.fabric.api.gametest.v1.GameTest
import net.minecraft.core.BlockPos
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
        check(rider.startRiding(cart))
        val seen = mutableListOf<BlockPos>()
        val record = { player: ServerPlayer, vehicle: AbstractMinecart, pos: BlockPos ->
            if (vehicle === cart && player === rider) seen += pos
        }
        RailPids.railObservers.add(record)
        helper.runAtTickTime(5) { cart.setDeltaMovement(0.4, 0.0, 0.0) }
        helper.runAtTickTime(21) {
            RailPids.railObservers.remove(record)
            if (seen.take(5) != track.drop(1).take(5).map(helper::absolutePos)) helper.fail("Observed rails $seen")
            helper.succeed()
        }
    }
}
