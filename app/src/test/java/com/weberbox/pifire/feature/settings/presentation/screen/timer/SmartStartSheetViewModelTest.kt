package com.weberbox.pifire.feature.settings.presentation.screen.timer

import com.weberbox.pifire.R
import com.weberbox.pifire.core.model.settings.SettingsData.Server
import com.weberbox.pifire.core.model.settings.SmartStart
import com.weberbox.pifire.core.ui.util.UiText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartStartSheetViewModelTest {
    private val viewModel = SmartStartSheetViewModel()
    private val state get() = viewModel.smartStartSheetState.value

    @Test
    fun `a whole number is valid`() {
        viewModel.validateStartUp(startUp = "120")
        assertFalse(state.startUpError.isError)
        assertNull(state.startUpError.errorMsg)
        assertEquals("120", state.startUpInput.value)
    }

    @Test
    fun `a blank value asks for one`() {
        viewModel.validateAugerOn(augerOn = " ")
        assertTrue(state.augerOnError.isError)
        assertEquals(UiText(R.string.error_text_blank), state.augerOnError.errorMsg)
    }

    @Test
    fun `text or a decimal isn't a number`() {
        viewModel.validateStartUp(startUp = "abc")
        assertEquals(UiText(R.string.settings_number_error), state.startUpError.errorMsg)
        viewModel.validateAugerOn(augerOn = "1.5")
        assertEquals(UiText(R.string.settings_number_error), state.augerOnError.errorMsg)
    }

    @Test
    fun `a temperature outside the range is an error`() {
        viewModel.validateTemp(temp = "-5")
        assertTrue(state.tempError.isError)
        viewModel.validateTemp(temp = "700")
        assertTrue(state.tempError.isError)
    }

    @Test
    fun `the last range is capped by the probe maximum in the server's units`() {
        viewModel.setInitialState(
            server = Server(settings = Server.Settings(tempUnits = "C")),
            index = 1,
            smartStartItems = listOf(SmartStart(temp = 0), SmartStart(temp = 100)),
        )
        viewModel.validateTemp(temp = "400")
        assertTrue(state.tempError.isError)
        viewModel.validateTemp(temp = "250")
        assertFalse(state.tempError.isError)
    }

    @Test
    fun `a temperature in range clears the error`() {
        viewModel.validateTemp(temp = "abc")
        assertEquals(UiText(R.string.settings_number_error), state.tempError.errorMsg)
        viewModel.validateTemp(temp = "225")
        assertFalse(state.tempError.isError)
        assertNull(state.tempError.errorMsg)
    }
}
