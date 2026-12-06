package com.weberbox.pifire.feature.settings.presentation.screen.timer

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.weberbox.pifire.R
import com.weberbox.pifire.core.model.settings.SettingsData.Server
import com.weberbox.pifire.core.model.settings.SmartStart
import com.weberbox.pifire.core.ui.model.ErrorStatus
import com.weberbox.pifire.core.ui.model.FieldInput
import com.weberbox.pifire.core.ui.util.UiText
import com.weberbox.pifire.core.ui.util.uiTextArgsOf
import java.text.DecimalFormat

data class SmartStartSheetState(
    val index: Int = 0,
    val minTemp: Int? = null,
    val maxTemp: Int? = null,
    val setTemp: Int = 0,
    val note: UiText = UiText(""),
    val pMode: String = "2",
    val deleteVisible: Boolean = false,
    val tempInput: FieldInput = FieldInput(),
    val tempError: ErrorStatus = ErrorStatus(isError = false),
    val startUpInput: FieldInput = FieldInput(),
    val startUpError: ErrorStatus = ErrorStatus(isError = false),
    val augerOnInput: FieldInput = FieldInput(),
    val augerOnError: ErrorStatus = ErrorStatus(isError = false),
)

class SmartStartSheetViewModel : ViewModel() {
    private val _smartStartSheetState = mutableStateOf(SmartStartSheetState())
    val smartStartSheetState = _smartStartSheetState

    private fun setState(reducer: SmartStartSheetState.() -> SmartStartSheetState) {
        val newState = smartStartSheetState.value.reducer()
        _smartStartSheetState.value = newState
    }

    private var _server by mutableStateOf(Server())

    fun setInitialState(
        server: Server,
        index: Int,
        smartStartItems: List<SmartStart>,
    ) {
        _server = server

        val smartStartItem = smartStartItems.getOrNull(index)
        // Adding to an empty table (or after the last range) starts from the defaults
        val lastItem = smartStartItems.lastOrNull() ?: SmartStart()

        val minTemp =
            when (index) {
                -1 -> null
                0 -> 0
                else -> smartStartItems[index - 1].temp + 1
            }

        val maxTemp =
            when (index) {
                -1 -> getMaxProbeTemp()
                smartStartItems.lastIndex -> null
                smartStartItems.size - 2 -> 100
                else -> smartStartItems[index + 1].temp - 1
            }

        val setTemp =
            when (index) {
                -1 -> lastItem.temp
                smartStartItems.lastIndex -> smartStartItems[index].temp - 1
                else -> smartStartItems[index].temp
            }

        val note =
            if (minTemp == null) {
                val temp = (setTemp - 1).toString()
                UiText(
                    R.string.settings_pwm_temp_range_note_max,
                    uiTextArgsOf(temp, server.settings.tempUnits),
                )
            } else if (maxTemp == null) {
                UiText(R.string.settings_pwm_temp_range_note_last)
            } else {
                UiText(
                    R.string.settings_pwm_temp_range_note_range,
                    uiTextArgsOf(
                        minTemp.toString(),
                        maxTemp.toString(),
                        server.settings.tempUnits,
                    ),
                )
            }

        val temp by mutableStateOf(
            (smartStartItem ?: lastItem).temp.toString(),
        )

        val startUp by mutableStateOf(
            (smartStartItem ?: lastItem).startUp.toString(),
        )

        val augerOn by mutableStateOf(
            (smartStartItem ?: lastItem).augerOn.toString(),
        )

        val pMode by mutableStateOf(
            (smartStartItem ?: lastItem).pMode.toString(),
        )

        setState {
            copy(
                index = index,
                minTemp = minTemp,
                maxTemp = maxTemp,
                setTemp = setTemp,
                note = note,
                pMode = pMode,
                // Deleting the only range would leave an empty table
                deleteVisible = index >= smartStartItems.lastIndex && smartStartItems.size > 2,
                tempInput = FieldInput(
                    value = temp,
                    hasInteracted = temp.isNotBlank(),
                ),
                tempError = ErrorStatus(isError = false),
                startUpInput = FieldInput(
                    value = startUp,
                    hasInteracted = startUp.isNotBlank(),
                ),
                startUpError = ErrorStatus(isError = false),
                augerOnInput = FieldInput(
                    value = augerOn,
                    hasInteracted = augerOn.isNotBlank(),
                ),
                augerOnError = ErrorStatus(isError = false),
            )
        }
    }

    fun setPmode(pMode: String) {
        setState {
            copy(
                pMode = pMode,
            )
        }
    }

    fun validateTemp(temp: String) {
        val state = _smartStartSheetState.value
        val minimum = state.minTemp ?: state.setTemp
        // The last range has no upper neighbor, so the server's probe maximum (in its units) caps it.
        val maximum = state.maxTemp ?: getMaxProbeTemp()
        val number = temp.toIntOrNull()
        val error = numberError(value = temp) ?: when {
            number == null -> null

            number < minimum -> UiText(
                R.string.settings_min_error,
                uiTextArgsOf(DecimalFormat("0.##").format(minimum)),
            )

            number > maximum -> UiText(
                R.string.settings_max_error,
                uiTextArgsOf(DecimalFormat("0.##").format(maximum)),
            )

            else -> null
        }
        setState {
            copy(
                tempInput = FieldInput(value = temp, hasInteracted = true),
                tempError = ErrorStatus(isError = error != null, errorMsg = error),
            )
        }
    }

    fun validateStartUp(startUp: String) {
        val error = numberError(value = startUp)
        setState {
            copy(
                startUpInput = FieldInput(value = startUp, hasInteracted = true),
                startUpError = ErrorStatus(isError = error != null, errorMsg = error),
            )
        }
    }

    fun validateAugerOn(augerOn: String) {
        val error = numberError(value = augerOn)
        setState {
            copy(
                augerOnInput = FieldInput(value = augerOn, hasInteracted = true),
                augerOnError = ErrorStatus(isError = error != null, errorMsg = error),
            )
        }
    }

    /** Null when [value] is a whole number. */
    private fun numberError(value: String): UiText? = when {
        value.isBlank() -> UiText(R.string.error_text_blank)
        value.toIntOrNull() == null -> UiText(R.string.settings_number_error)
        else -> null
    }

    private fun getMaxProbeTemp(): Int {
        if (_server.settings.tempUnits.equals("F", ignoreCase = true)) {
            return _server.settings.dashMaxPrimaryTempF
        }
        return _server.settings.dashMaxPrimaryTempC
    }
}
