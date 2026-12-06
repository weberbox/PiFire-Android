package com.weberbox.pifire.feature.settings.presentation.contract

import com.weberbox.pifire.core.ui.base.ViewEvent
import com.weberbox.pifire.core.ui.base.ViewSideEffect
import com.weberbox.pifire.core.ui.base.ViewState
import com.weberbox.pifire.core.ui.util.UiText

class AdminContract {

    sealed class Event : ViewEvent {
        data object DeleteEvents : Event()
        data object DeleteHistory : Event()
        data object DeletePellets : Event()
        data object DeletePelletsLog : Event()
        data object FactoryReset : Event()
        data object RebootSystem : Event()
        data object RestartControl : Event()
        data object RestartWebApp : Event()
        data object RestartSupervisor : Event()
        data object ShutdownSystem : Event()
        data class SetBootToMonitor(val enabled: Boolean) : Event()
        data class SetDebugMode(val enabled: Boolean) : Event()
    }

    data class State(
        val adminDebug: Boolean,
        val bootToMonitor: Boolean,
        val isInitialLoading: Boolean,
        val isLoading: Boolean,
        val isDataError: Boolean,
    ) : ViewState

    sealed class Effect : ViewSideEffect {
        /** [isToast]: a short confirmation of what the user just did (see `UiMessage`). */
        data class Notification(val text: UiText, val error: Boolean, val isToast: Boolean = false) : Effect()

        sealed class Navigation : Effect() {
            data object Back : Navigation()
            data class NavRoute(
                val route: Any,
                val popUpToRoute: Any? = null,
                val inclusive: Boolean = true,
            ) : Navigation()
        }
    }
}
