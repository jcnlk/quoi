package quoi.api.commands.internal

import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback
import net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal
import quoi.utils.ChatUtils.modMessage

class BaseCommand(name: String, vararg aliases: String = emptyArray(), private var cb: (() -> Unit)? = null) :
    CommandNode<BaseCommand>(name) {
    private val aliases = aliases.toList()

    override fun path() = name

    /**
     * Runs [block] when the command is used without a subcommand
     */
    fun onExecute(block: () -> Unit) {
        cb = block
    }

    fun register() {
        addHelp()

        val node = literal(name)

        node.executes { ctx ->
            executeSafe(ctx) { cb?.invoke() ?: modMessage(buildHelpMessage()) }
        }

        attachSubcommands(node)

//        node.then( // todo figure a way to handle this without the console spam..
//            ClientCommands.argument("invalid", StringArgumentType.greedyString())
//                .executes { ctx -> executeSafe(ctx) { modMessage(buildHelpMessage()) } }
//        )

        ClientCommandRegistrationCallback.EVENT.register { dispatcher, _ ->
            val main = dispatcher.register(node)
            aliases.forEach { alias ->
                dispatcher.register(
                    literal(alias).executes { ctx ->
                        executeSafe(ctx) { cb?.invoke() ?: modMessage(buildHelpMessage()) }
                    }.redirect(main)
                )
            }
        }
    }
}
