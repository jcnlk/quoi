package quoi.module.impl.dungeon.autoroutes

import kotlinx.coroutines.launch
import net.minecraft.core.BlockPos
import net.minecraft.network.protocol.game.ServerboundUseItemOnPacket
import net.minecraft.world.phys.Vec3
import quoi.QuoiMod.logger
import quoi.QuoiMod.mc
import quoi.api.commands.internal.BaseCommand
import quoi.api.commands.internal.GreedyString
import quoi.api.commands.internal.SubCommand
import quoi.api.commands.parsers.arg
import quoi.api.events.ConfigEvent
import quoi.api.events.PacketEvent
import quoi.api.events.TickEvent
import quoi.api.events.core.EventListener
import quoi.api.events.core.Subscription
import quoi.api.events.core.on
import quoi.api.skyblock.dungeon.Dungeon.currentRoom
import quoi.api.skyblock.dungeon.Dungeon.inClear
import quoi.config.configPath
import quoi.config.configProfiles
import quoi.config.typeName
import quoi.module.impl.dungeon.autoroutes.AutoRoutes.breakerRing
import quoi.module.impl.dungeon.autoroutes.AutoRoutes.currentChain
import quoi.module.impl.dungeon.autoroutes.AutoRoutes.editMode
import quoi.module.impl.dungeon.autoroutes.AutoRoutes.routeNodes
import quoi.module.impl.dungeon.autoroutes.RouteRegistry.nodeEntries
import quoi.module.impl.dungeon.autoroutes.RouteRegistry.nodeTypes
import quoi.module.impl.dungeon.autoroutes.awaits.RaycastAwait
import quoi.module.impl.dungeon.autoroutes.awaits.SecretAwait
import quoi.module.impl.dungeon.autoroutes.converters.LegacyConverter
import quoi.module.impl.dungeon.autoroutes.converters.RsaConverter
import quoi.module.impl.dungeon.autoroutes.nodes.BreakerNode
import quoi.utils.*
import quoi.utils.ChatUtils.modMessage
import quoi.utils.skyblock.player.PlayerUtils.getEyeHeight
import java.io.File
import kotlin.math.floor

object AutoRoutesCommand : EventListener {
    private val ar = BaseCommand("route", "routes")
        .requires("&cEnable the module and be in a dungeon!") { AutoRoutes.enabled && inClear && currentRoom != null }

    private inline val room get() = currentRoom!!

    private val removedNodes = mutableListOf<List<RemovedNode>>()

    private var interactListener: Subscription<*>? = null
    private var tickListener: Subscription<*>? = null
    private var lastClickedBlock: BlockPos? = null

    init {
        on<ConfigEvent.Switch> {
            stopEditing()
            editMode = false
            currentChain = null
            AutoRoutes.updateCache(currentRoom)
        }
    }

    fun register() {
        ar.sub("em") {
            editMode = !editMode
            modMessage("Edit mode ${if (editMode) "&aenabled" else "&cdisabled"}&r!")
            stopEditing()
        }.description("Toggles edit mode.").aliases("editmode")

        ar.sub("add") { type: String, args: GreedyString? ->
            val factory = nodeEntries.find { it.first.equals(type, true) }?.second
                ?: return@sub modMessage("&cUnknown type: $type. Options: $nodeTypes")

            var (x, y, z) = room.getRelativeCoords(player.position())
            x = floor(x) + 0.5
            z = floor(z) + 0.5

            val args = parseArgs(type, args) ?: return@sub

            val chainName = args.chain ?: currentChain

            var routeChain: RouteChain? = null

            if (chainName != null) {
                val nodes = routeNodes[room.name]?.filter { it.chain?.name == chainName } ?: emptyList()

                val next = if (nodes.isEmpty()) 0 else nodes.maxOf { it.chain?.index ?: 0 } + 1
                val i = (args.index ?: next).coerceIn(0, next)
                routeChain = RouteChain(chainName, i)
            }

            val base = factory().apply {
                relative = Vec3(x, y, z)
                radius = args.radius
                height = args.height
                start = args.start
                unsneak = args.unsneak
                awaits = if (args.awaits.isEmpty()) null else args.awaits.toMutableList()
                chain = routeChain
            }

            val node = base.create(room) ?: return@sub modMessage("&cCould not create &e$type&c at this position.")

            routeChain?.let { shiftChain(room.name, it.name, it.index, 1) }

            val nodes = routeNodes.getOrPut(room.name) { mutableListOf() }
            nodes.add(node)

            modMessage("Added &e$type&r!")
            save()
        }.suggests("type", nodeTypes).suggestArgs()

        ar.sub("rm") { type: String? ->
            val nodes = routeNodes[room.name]

            if (nodes.isNullOrEmpty()) return@sub modMessage("&cNo nodes in this room!")

            val lower = type?.lowercase()
            if (type != null && lower != "last" && lower !in nodeTypes) {
                return@sub modMessage("&cUnknown type &e$type&c. Options: $nodeTypes")
            }

            if (lower == "last") {
                val removed = nodes.removeAt(nodes.size - 1)
                removed.chain?.let { shiftChain(room.name, it.name, it.index + 1, -1) }
                removedNodes.add(listOf(RemovedNode(room.name, removed)))
                modMessage("Removed last node &e${removed.typeName}&r!")
                save()
                return@sub
            }

            val toRm = nodes.filter {
                val intersects = player.boundingBox.inflate(5.0).intersects(it.aabb)
                val matches = type == null || it.typeName.equals(type, true)

                intersects && matches
            }.minByOrNull { it.pos.distanceToSqr(player.position()) } ?: return@sub modMessage("&cNo nodes around!")

            toRm.chain?.let { shiftChain(room.name, it.name, it.index + 1, -1) }

            nodes.remove(toRm)
            removedNodes.add(listOf(RemovedNode(room.name, toRm)))
            modMessage("Removed &e${toRm.typeName}&r!")
            save()
        }.suggests("type", listOf("last") + nodeTypes).aliases("remove", "delete")

        ar.sub("restore") {
            val entries = removedNodes.removeLastOrNull() ?: return@sub modMessage("&cNo nodes to restore!")

            entries.sortedBy { it.node.chain?.index }.forEach { entry ->
                entry.node.chain?.let { shiftChain(entry.room, it.name, it.index, 1) }
            }
            entries.forEach { entry ->
                routeNodes.getOrPut(entry.room) { mutableListOf() }.add(entry.node)
            }
            save()
            modMessage(
                "Restored &e${if (entries.size == 1) entries[0].node.typeName else "${entries.size} &rnodes"}&r!"
            )
        }.aliases("undo")

        ar.sub("clear") {
            val nodes = routeNodes[room.name] ?: return@sub modMessage("${room.name}&c has no nodes!")
            if (nodes.isEmpty()) return@sub modMessage("${room.name} &chas no nodes to clear.")

            val toRm = nodes.toList()
            removedNodes.add(toRm.map { RemovedNode(room.name, it) })

            nodes.clear()
            save()
            modMessage("Cleared &e${toRm.size}&r rings in &e${room.name}! &7(Use /route restore to undo)")
        }.description("Clears all nodes in the current room.")

        ar.sub("edit") { type: String, args: GreedyString ->
            val node = routeNodes[room.name]?.firstOrNull { it.inside() && it.typeName.equals(type, true) }
                ?: return@sub modMessage("&cNo &e$type&c ring found!")
            editNode(node, args)
        }.description("Modifies arguments of ring you're standing in.").suggestArgs(true)
            .suggests("type") {
                routeNodes[room.name]?.filter { it.inside() }?.map { it.typeName } ?: emptyList<String>()
            }

        ar.sub("editdb") {
            if (breakerRing == null) {
                val ring = routeNodes[room.name]?.firstOrNull { it.inside() && it is BreakerNode }
                    ?: return@sub modMessage("&cYou need to stand in a &edungeon_breaker&c ring!")
                editDBRing(ring as BreakerNode)
            } else {
                stopEditing()
                modMessage("Breaker editor &cdisabled&r.")
            }
        }

        ar.sub("chain") { name: String? ->
            if (name != null) {
                currentChain = name
                modMessage("Active chain set to &e$name&r!")
            } else if (currentChain != null) {
                currentChain = null
                modMessage("Chaining &cdisabled&r.")
            } else {
                modMessage("Usage: /chain <name>")
            }
        }.description("Sets the chain for newly placed rings.")
            .suggests { routeNodes[room.name]?.mapNotNull { it.chain?.name }?.distinct() ?: emptyList<String>() }

        ar.sub("convert") { from: String ->
            val name = when (from) {
                "legacy" -> "auto_routes"
                "rsa" -> "rsa"
                else -> return@sub modMessage("legacy or rsa only")
            }
            val file = File(configPath, "$name.json")
            if (!file.exists()) return@sub modMessage("&cFile not found!")
            modMessage("Converting..")
            val config = configProfiles.active
            asyncScope.launch {
                // route files come from users and can fail in many ways, report any failure in chat
                @Suppress("TooGenericExceptionCaught")
                try {
                    val converted = when (from) {
                        "legacy" -> LegacyConverter.convert(file)
                        "rsa" -> RsaConverter.convert(file)
                        else -> error("Unknown route format: $from")
                    }
                    mc.execute {
                        if (config !== configProfiles.active) {
                            modMessage("&cThe global config changed. Run the route conversion again.")
                            return@execute
                        }
                        routeNodes.putAll(
                            converted.mapValues { (name, nodes) ->
                                (routeNodes[name].orEmpty() + nodes).toMutableList()
                            }
                        )
                        AutoRoutes.updateCache(currentRoom)
                        modMessage("Converted routes.")
                    }
                } catch (e: Exception) {
                    modMessage(
                        ChatUtils.button(
                            "&cError occurred while converting! &7(click to copy)",
                            command = "/quoidev copy ${e.stackTraceToString()}",
                            hoverText = "Click to copy"
                        )
                    )
                    logger.error("Failed to convert $from routes", e)
                }
            }
        }.description("Converts configs. Must have auto_routes.json or rsa.json in the config folder.")
            .suggests("from", "legacy", "rsa")

        ar.sub("reload") {
            stopEditing()
            routeNodes.reload()
            AutoRoutes.updateCache(room)
            modMessage("Reloaded")
        }

        ar.register()
    }

    fun stopEditing() {
        interactListener?.unregister()
        interactListener = null
        tickListener?.unregister()
        tickListener = null
        breakerRing = null
        lastClickedBlock = null
    }

    private fun editDBRing(ring: BreakerNode) {
        if (interactListener != null) stopEditing()
        breakerRing = ring

        modMessage("Breaker editor &aenabled&r.")

        interactListener = AutoRoutes.on<PacketEvent.Sent, ServerboundUseItemOnPacket> {
            val editing = breakerRing ?: return@on
            val pos = packet.hitResult.blockPos
            val adding = !player.isCrouching

            if (lastClickedBlock == pos) return@on
            lastClickedBlock = pos

            val relativePos = room.getRelativeCoords(pos)

            val minY = editing.relative.y + getEyeHeight(true)
            val maxY = minY + (editing.height ?: 0.1f)
            val yPos = relativePos.y.toDouble().coerceIn(minY, maxY)

            if (relativePos.distToCenterSqr(editing.relative.x, yPos, editing.relative.z) > 36.0)
                return@on modMessage("&cBlock is too far!")

            val blocks = editing.blocks.toMutableList()

            if (adding) {
                if (blocks.contains(relativePos)) return@on
                if (blocks.size >= 20)
                    return@on modMessage("&cMaximum of 20 blocks reached for this ring!")

                blocks.add(relativePos)
            } else if (!blocks.remove(relativePos)) return@on

            editing.blocks = blocks
            breakerRing = editing
            save()
        }

        tickListener = AutoRoutes.on<TickEvent.Start> {
            lastClickedBlock = null
        }
    }

    private fun editNode(node: RouteNode, input: GreedyString?) {
        val str = input?.string?.lowercase()?.trim() ?: ""
        val new = parseArgs(node.typeName, input, edit = true) ?: return

        val keys = str.split(Regex("\\s+")).map { it.substringBefore(":") }.toSet()
        if ("radius" in keys) node.radius = new.radius
        if ("height" in keys) node.height = new.height
        if ("start" in keys) node.start = new.start
        if ("unsneak" in keys) node.unsneak = new.unsneak
        if ("await" in keys) node.awaits = new.awaits.takeIf { it.isNotEmpty() }?.toMutableList()

        val newName = if ("chain" in keys) new.chain?.takeIf { it.isNotEmpty() } else node.chain?.name
        val index = "index" in keys
        val chain = "chain" in keys

        if (index || chain) {
            val old = node.chain

            node.chain = null
            old?.let { shiftChain(room.name, it.name, it.index + 1, -1) }

            if (newName != null) {
                val nodes = routeNodes[room.name]?.filter { it.chain?.name == newName } ?: emptyList()

                val next = if (nodes.isEmpty()) 0 else nodes.maxOf { it.chain?.index ?: 0 } + 1

                val i = // new chain then force index to 0 else use curr/new index
                    if (chain && !index && nodes.isEmpty()) 0
                    else (new.index ?: old?.index ?: next).coerceIn(0, next)

                shiftChain(room.name, newName, i, 1)
                node.chain = RouteChain(newName, i)
            } else {
                node.chain = null
            }
        }

        save()
        modMessage("Updated &e${node.typeName}&r!")
    }

    private fun parseArgs(type: String, input: GreedyString?, edit: Boolean = false): NodeArgs? {
        val str = input?.string?.trim()
        if (str.isNullOrBlank()) return NodeArgs()
        val ether = type.equals("etherwarp", true)

        var radius: Float? = null
        var height: Float? = null
        var start: Boolean? = null
        var unsneak: Boolean? = null
        var chain: String? = null
        var index: Int? = null
        val awaits = mutableListOf<RouteAwait>()

        str.split(Regex("\\s+")).forEach { arg ->
            val parts = arg.split(":", limit = 2)
            val key = parts[0].lowercase()
            val value = parts.getOrNull(1) ?: ""

            if (!isValidArg(key, value, ether)) {
                modMessage("&cInvalid argument &e$arg&c!")
                return null
            }

            when (key) {
                "radius" -> radius = value.toFloatOrNull()?.takeIf { it.isFinite() && it > 0 }
                "height" -> height = value.toFloatOrNull()?.takeIf { it.isFinite() && it > 0 }
                "start" -> start = value.isEmpty() || value.equals("true", true)
                "unsneak" -> unsneak = !ether && (value.isEmpty() || value.equals("true", true))
                "chain" -> chain = value
                "index" -> index = value.toIntOrNull()
                "await" -> {
                    when (value.lowercase()) {
                        "" if (edit && parts.size == 2) -> Unit
                        "raycast" if (ether) -> awaits.add(RaycastAwait())
                        else -> awaits.add(SecretAwait((value.toIntOrNull() ?: 1).coerceAtLeast(0)))
                    }
                }
            }
        }
        return NodeArgs(radius, height, start, unsneak, chain, index, awaits)
    }

    private fun isValidArg(key: String, value: String, ether: Boolean) = when (key) {
        "radius", "height" -> value.isEmpty() || value.toFloatOrNull()?.let { it.isFinite() && it > 0 } == true
        "start", "unsneak" -> value.isEmpty() || value.lowercase().toBooleanStrictOrNull() != null
        "index" -> value.isEmpty() || value.toIntOrNull() != null
        "await" -> value.isEmpty() || value.toIntOrNull() != null || (ether && value.equals("raycast", true))
        else -> key == "chain"
    }

    private fun SubCommand.suggestArgs(edit: Boolean = false) = suggestsCtx("args") { ctx ->
        val type = if (edit) {
            if (ctx.arg(1) in nodeTypes) ctx.arg(1) else "edit"
        } else ctx.arg(0)

        val input = ctx.input.removePrefix("/route add $type ")
        val args = input.split(" ")
        val currentArg = args.lastOrNull().orEmpty()

        val providers = mapOf(
            "radius" to { listOf("1", "0.5", "4") },
            "height" to { listOf("0.1", "1", "4.1") },
            "await" to {
                val a = listOf("2", "3", "4")
                if (type == "etherwarp") a + "raycast" else a
            },
            "chain" to { routeNodes[room.name]?.mapNotNull { it.chain?.name }?.distinct() ?: emptyList() },
            "index" to { listOf("0", "1", "2", "3") }
        )

        val flags = listOf("start")

        val parts = currentArg.split(":", limit = 2)

        if (parts.size == 2) {
            val (key, value) = parts
            val suggestions = providers[key]?.invoke() ?: emptyList()

            suggestions.filter { it.contains(value, ignoreCase = true) }.map { "$key:$it" }
        } else {
            val usedAgrs = args.dropLast(1).map { it.substringBefore(":") }
            val available = (providers.keys + flags)
            available.filter { it !in usedAgrs && it.startsWith(currentArg, ignoreCase = true) }
        }
    }

    private fun save() {
        breakerRing?.let { if (it !in routeNodes[room.name].orEmpty()) stopEditing() }
        AutoRoutes.updateCache(room)
        routeNodes.save()
    }

    private fun shiftChain(room: String, chain: String, from: Int, amount: Int) {
        routeNodes[room]?.forEach {
            val c = it.chain
            if (c != null && c.name == chain && c.index >= from) {
                c.index += amount
            }
        }
    }

    private data class RemovedNode(val room: String, val node: RouteNode)

    private data class NodeArgs(
        val radius: Float? = null,
        val height: Float? = null,
        val start: Boolean? = null,
        val unsneak: Boolean? = null,
        val chain: String? = null,
        val index: Int? = null,
        val awaits: List<RouteAwait> = emptyList()
    )
}
