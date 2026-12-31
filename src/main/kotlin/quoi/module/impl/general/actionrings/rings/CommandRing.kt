package quoi.module.impl.general.actionrings.rings

import net.minecraft.network.protocol.game.ServerboundChatCommandPacket
import quoi.api.colour.Colour
import quoi.config.TypeName
import quoi.module.impl.general.actionrings.ActionRing
import quoi.module.impl.general.actionrings.RingArgs
import quoi.module.impl.general.actionrings.RingRunner
import quoi.utils.ChatUtils
import quoi.utils.ChatUtils.modMessage

@TypeName("command")
class CommandRing : ActionRing() {
    var command = ""
    var client = false

    override val colour: Colour get() = Colour.RGB(255, 145, 40)
    override val priority: Int get() = 30

    override val args get() = listOf("cmd", "side")

    override fun applyOwnArg(arg: RingArgs.Arg): String? = when (arg.key) {
        "cmd" -> {
            command = arg.value.trim().removePrefix("/")
            null
        }
        "side" -> when (arg.value) {
            "server" -> null.also { client = false }
            "client" -> null.also { client = true }
            else -> invalid("server or client")
        }
        else -> unknown(arg)
    }

    override fun ownArgValue(key: String): String? = when (key) {
        "cmd" -> command
        "side" -> if (client) "client" else "server"
        else -> null
    }

    override fun validate(): String? = if (command.isBlank()) "Enter a command." else null

    override fun execute(runner: RingRunner): Boolean {
        if (!client) {
            // sent as a packet, so a client command with the same name cannot catch it
            player.connection.send(ServerboundChatCommandPacket(command))
        } else if (!ChatUtils.executeClientCommand(command)) {
            modMessage("&cCommand ring: &e/${command.substringBefore(' ')}&c is not a client command.")
        }
        return true
    }

    override fun describe() = if (command.isEmpty()) "no command" else "/$command"
}
