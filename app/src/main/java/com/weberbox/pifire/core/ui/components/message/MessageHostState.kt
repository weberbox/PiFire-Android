package com.weberbox.pifire.core.ui.components.message

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.weberbox.pifire.core.ui.util.UiMessage

/**
 * The message [MessageHost] shows. One at a time: a new message replaces the one showing.
 *
 * Sheets and dialogs are windows above the activity, so each open one places its own host; only
 * the most recently added host draws, which keeps the message above whatever is on top.
 */
@Stable
class MessageHostState {
    var current: ShownMessage? by mutableStateOf(null)
        private set

    private val hosts = mutableStateListOf<Any>()

    fun show(message: UiMessage) {
        if (current?.message == message) return
        current = ShownMessage(message = message)
    }

    /** Only dismisses [shown] if it's still the current message, not one that replaced it. */
    fun dismiss(shown: ShownMessage) {
        if (current === shown) current = null
    }

    /**
     * [onTop] for a sheet's or dialog's host. The activity's host goes under every other one, even
     * when a sheet restored after rotation registers first.
     */
    internal fun addHost(host: Any, onTop: Boolean) {
        if (onTop) hosts.add(host) else hosts.add(0, host)
    }

    internal fun removeHost(host: Any) {
        hosts.remove(host)
    }

    internal fun isTopHost(host: Any): Boolean = hosts.lastOrNull() === host
}

/** Not a data class: each [MessageHostState.show] is a new card, even with the same text. */
class ShownMessage(val message: UiMessage)
