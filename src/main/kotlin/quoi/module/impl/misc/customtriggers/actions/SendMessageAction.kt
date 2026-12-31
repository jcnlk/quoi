package quoi.module.impl.misc.customtriggers.actions

import quoi.api.abobaui.elements.ElementScope
import quoi.config.TypeName
import quoi.module.impl.misc.customtriggers.TriggerContext
import quoi.module.impl.misc.customtriggers.choiceField
import quoi.module.impl.misc.customtriggers.settingRow
import quoi.module.impl.misc.customtriggers.textField
import quoi.utils.ChatUtils

@TypeName("send_message")
class SendMessageAction(var message: String = "", var client: Boolean = true) : TriggerAction {
    override fun validationError() = if (message.isBlank()) "Enter a message." else null

    override fun execute(ctx: TriggerContext) {
        val msg = ctx.expand(message)

        if (client) ChatUtils.modMessage(msg, prefix = "")
        else ChatUtils.say(msg)
    }

    override fun displayString(): String {
        val msg = if (message.length > 25) message.take(25) + "..." else message
        val side = if (client) "client" else "server"
        return "Send \"$msg\" $side side"
    }

    override fun ElementScope<*>.draw() = settingRow(
        { textField("Message", message) { message = it } },
        {
            choiceField("Destination", { client }, listOf(true, false), { if (it) "Client" else "Server" }) {
                client = it
            }
        }
    )
}
