package quoi.api.commands

import quoi.api.actionrings.RingTimer
import quoi.api.commands.internal.BaseCommand
import quoi.utils.ChatUtils.modMessage

object TimerCommands {
    fun addTo(command: BaseCommand) {
        val timer = command.sub("timer").description("Starts and stops the timer.").aliases("stopwatch")

        timer.sub("start") {
            RingTimer.start()
            modMessage("&7Timer started.")
        }.description("Starts the timer, or restarts it when it is running.")

        timer.sub("stop") { RingTimer.stopAndPrint() }
            .description("Stops the timer and prints its time.")

        timer.sub("time") {
            val elapsed = RingTimer.elapsed() ?: return@sub modMessage("&7The timer is not running.")
            modMessage("&eTimer &f${RingTimer.format(elapsed)}")
        }.description("Shows the current time without stopping.")

        timer.sub("cancel") {
            RingTimer.cancel()
            modMessage("Timer cancelled.")
        }.description("Stops the timer without printing its time.").aliases("reset")
    }
}
