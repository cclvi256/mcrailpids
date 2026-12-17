package io.github.cclvi256.mcrailpids

import com.mojang.brigadier.CommandDispatcher
import com.mojang.brigadier.arguments.StringArgumentType.*
import com.mojang.brigadier.context.CommandContext
import net.minecraft.commands.CommandSourceStack
import net.minecraft.commands.Commands.*
import net.minecraft.commands.arguments.DimensionArgument
import net.minecraft.commands.arguments.coordinates.BlockPosArgument
import net.minecraft.core.BlockPos
import net.minecraft.network.chat.Component
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.level.block.BaseRailBlock
import net.minecraft.world.phys.HitResult

private typealias Context = CommandContext<CommandSourceStack>

internal fun ServerLevel.position(pos: BlockPos) =
    Position(dimension().identifier().toString(), pos.x, pos.y, pos.z)

private fun Context.target(): Position {
    val player = source.playerOrException
    val hit = player.pick(player.blockInteractionRange(), 1f, false)
    require(hit.type == HitResult.Type.BLOCK && hit is net.minecraft.world.phys.BlockHitResult) {
        "Look at a rail or specify a position"
    }
    return player.level().position(hit.blockPos)
}

private fun MinecraftServer.status(position: Position): String {
    val level = allLevels.firstOrNull { it.dimension().identifier().toString() == position.dimension }
        ?: return "Unchecked"
    val pos = BlockPos(position.x, position.y, position.z)
    return when {
        !level.isLoaded(pos) -> "Unchecked"
        BaseRailBlock.isRail(level, pos) -> "Active"
        else -> "Missing rail"
    }
}

private fun Context.reply(message: String) = source.sendSuccess({ Component.literal(message) }, false)

private fun Context.execute(action: Context.() -> Unit): Int = try {
    action()
    1
} catch (e: Exception) {
    source.sendFailure(Component.literal("PIDS: ${e.message ?: e.javaClass.simpleName}"))
    0
}

private fun Context.describe(marker: Marker): String {
    val route = RailPids.registry.network.calls.getValue(marker.key).route
    return "${source.server.status(marker.position)} · $marker · $route"
}

private fun Context.edit(position: Position, remove: Boolean) {
    val registry = RailPids.registry
    val marker = registry[position] ?: return reply("Unmarked at $position")
    val description = describe(marker)
    if (remove) registry.unmark(position)
    reply(if (remove) "Removed $description" else description)
}

internal fun registerCommands(dispatcher: CommandDispatcher<CommandSourceStack>) {
    val root = literal("pids").executes { ctx ->
        ctx.execute { reply(Riders.snapshot(source.playerOrException)?.recap() ?: "No active journey") }
    }
    root.then(literal("route").executes { ctx ->
        ctx.execute { reply(Riders.snapshot(source.playerOrException)?.routeText() ?: "No active journey") }
    })
    for (mode in listOf("off", "on")) {
        root.then(literal(mode).executes { ctx ->
            ctx.execute {
                Riders.automatic(source.playerOrException, mode == "on")
                reply("Automatic announcements $mode")
            }
        })
    }
    val builder = hasPermission<CommandSourceStack>(LEVEL_GAMEMASTERS)
    root.then(literal("mark").requires(builder)
        .then(argument("station", string())
            .then(argument("platform", string())
                .then(argument("role", word()).executes { ctx ->
                    ctx.execute {
                        val role = when (getString(this, "role").lowercase()) {
                            "a" -> Role.A
                            "d" -> Role.D
                            else -> error("Use a or d")
                        }
                        val key = Key(getString(this, "station"), getString(this, "platform"), role)
                        val pos = target()
                        require(source.server.status(pos) == "Active") { "Look at an existing rail" }
                        val marker = Marker(pos, key, source.playerOrException.uuid.toString())
                        reply(describe(RailPids.registry.mark(marker)))
                    }
                }))))
    for (name in listOf("inspect", "unmark")) {
        val remove = name == "unmark"
        root.then(literal(name).requires(builder)
            .executes { it.execute { edit(target(), remove) } }
            .then(argument("dimension", DimensionArgument.dimension())
                .then(argument("position", BlockPosArgument.blockPos()).executes { ctx ->
                    ctx.execute {
                        val level = DimensionArgument.getDimension(this, "dimension")
                        edit(level.position(BlockPosArgument.getBlockPos(this, "position")), remove)
                    }
                })))
    }
    root.then(literal("check").requires(builder).executes { ctx ->
        ctx.execute {
            val registry = RailPids.registry
            for (key in registry.network.calls.keys) {
                val marker = registry[key]
                reply(if (marker == null) "Unmarked · $key" else describe(marker))
            }
        }
    })
    root.then(literal("reload").requires(builder).executes { ctx ->
        ctx.execute {
            RailPids.reload(source.server)
            reply("Loaded ${RailPids.registry.network.calls.size} marker keys")
        }
    })
    dispatcher.register(root)
}
