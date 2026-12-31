package quoi.utils.skyblock.player

import net.minecraft.client.KeyMapping
import quoi.annotations.Init
import quoi.api.events.KeyEvent
import quoi.api.events.MouseEvent
import quoi.api.events.TickEvent
import quoi.api.events.core.EventListener
import quoi.api.events.core.Priority
import quoi.api.events.core.on
import quoi.api.input.Keyboard
import quoi.utils.Shortcuts

/**
 * Inputs that can be blocked for the player and every module
 */
enum class InputLock {
    USE,
    MOVEMENT, // doesn't include sneaking
    EVERYTHING
}

/**
 * The only place that should change the real key state. Use [KeyEvent.Input] or [KeyEvent.Hold] to hold a key
 */
@Init
object InputLocks : EventListener, Shortcuts {
    private val locks = mutableMapOf<Any, InputLock>()

    private val everythingLocked get() = InputLock.EVERYTHING in locks.values
    private val movementLocked get() = everythingLocked || InputLock.MOVEMENT in locks.values
    private val useLocked get() = everythingLocked || InputLock.USE in locks.values

    init {
        on<TickEvent.Start>(Priority.HIGHEST + 1) { dropClicks() }

        // after everyone else so locks also apply to modules
        on<KeyEvent.Input>(Priority.LOWEST - 2) {
            if (!movementLocked) return@on
            val shift = input.shift && !everythingLocked
            input.release()
            input.shift = shift
        }

        on<KeyEvent.Hold>(Priority.LOWEST - 2) {
            if (useLocked) use = false
            if (everythingLocked) attack = false
        }

        on<KeyEvent.Press> { if (everythingLocked) cancel() }
        on<KeyEvent.Release> { if (everythingLocked) cancel() }
        on<MouseEvent.Click> { if (everythingLocked) cancel() }
        on<MouseEvent.Scroll> { if (everythingLocked) cancel() }
        on<MouseEvent.Move> { if (everythingLocked) cancel() }
    }

    /**
     * Sets the lock of [owner], `null` removes it. Prefer [locked] in coroutines
     */
    fun set(owner: Any, lock: InputLock?) {
        val wasEverything = everythingLocked
        if (lock == null) locks.remove(owner) else locks[owner] = lock

        if (lock != null) dropClicks()
        if (wasEverything && !everythingLocked) restoreKeys()
    }

    /**
     * Holds [lock] until [block] is done or cancelled
     */
    suspend fun <T> locked(lock: InputLock, block: suspend () -> T): T {
        val owner = Any()
        set(owner, lock)
        try {
            return block()
        } finally {
            set(owner, null)
        }
    }

    private fun dropClicks() {
        // like opening a screen, including toggled keys
        if (everythingLocked) return KeyMapping.releaseAll()
        if (!useLocked) return
        while (mc.options.keyUse.consumeClick()) {
            // drain queued clicks
        }
    }

    /**
     * Like closing a screen, no-op while one is open since closing it restores them
     */
    private fun restoreKeys() {
        if (mc.gui.screen() != null) return
        KeyMapping.restoreToggleStatesOnScreenClosed()
        KeyMapping.setAll()
        // setAll skips mouse buttons
        mc.options.keyUse.let { if (Keyboard.isKeyDown(it.key)) it.isDown = true }
    }
}
