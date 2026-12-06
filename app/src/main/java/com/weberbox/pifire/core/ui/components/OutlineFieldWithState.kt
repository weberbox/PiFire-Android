package com.weberbox.pifire.core.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.weberbox.pifire.R
import com.weberbox.pifire.core.ui.base.outlinedTextFieldColors
import com.weberbox.pifire.core.ui.model.ErrorStatus
import com.weberbox.pifire.core.ui.model.FieldInput
import com.weberbox.pifire.core.ui.util.asString

@Composable
fun OutlineFieldWithState(
    modifier: Modifier = Modifier,
    placeholder: String,
    fieldInput: FieldInput,
    errorStatus: ErrorStatus,
    enabled: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    isPasswordField: Boolean = false,
    onKeyboardAction: KeyboardActionHandler? = null,
    colors: TextFieldColors = outlinedTextFieldColors(),
    shape: CornerBasedShape = MaterialTheme.shapes.small,
    leadingIcon: ImageVector? = null,
    singleLine: Boolean = true,
    onValueChange: (String) -> Unit,
) {
    var passwordVisible by remember { mutableStateOf(false) }
    val textFieldState = rememberTextFieldState(initialText = fieldInput.value)
    val currentFieldInput by rememberUpdatedState(fieldInput)
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    var lastReported by remember { mutableStateOf<String?>(null) }

    // Only a value the ViewModel set itself (restored state, a scanned QR code). An echo of what
    // the user typed is skipped: by the time it arrives they may have typed more.
    LaunchedEffect(fieldInput) {
        val text = textFieldState.text.toString()
        if (fieldInput.value != lastReported && text != fieldInput.value) {
            textFieldState.setTextAndPlaceCursorAtEnd(fieldInput.value)
        }
    }
    // Reports the user's edits. Text the ViewModel set (or the first value) matches fieldInput and
    // isn't reported back, so it doesn't count as the user interacting.
    LaunchedEffect(textFieldState) {
        snapshotFlow { textFieldState.text.toString() }.collect { text ->
            if (text != currentFieldInput.value) {
                lastReported = text
                currentOnValueChange(text)
            }
        }
    }

    val showError = fieldInput.hasInteracted && errorStatus.isError
    val placeholderText: @Composable () -> Unit = {
        Text(
            text = placeholder,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
    val leading: (@Composable () -> Unit)? = leadingIcon?.let {
        {
            Icon(imageVector = it, contentDescription = null)
        }
    }
    val supportingText: @Composable () -> Unit = {
        val message = errorStatus.errorMsg
        if (showError && message != null) {
            Text(
                text = message.asString(),
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        } else {
            Text(text = "")
        }
    }

    if (isPasswordField) {
        OutlinedSecureTextField(
            state = textFieldState,
            modifier = modifier,
            enabled = enabled,
            placeholder = placeholderText,
            leadingIcon = leading,
            trailingIcon = {
                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                    Icon(
                        imageVector = if (passwordVisible) {
                            Icons.Outlined.Visibility
                        } else {
                            Icons.Outlined.VisibilityOff
                        },
                        contentDescription = if (passwordVisible) {
                            stringResource(R.string.hide_password)
                        } else {
                            stringResource(R.string.show_password)
                        },
                    )
                }
            },
            supportingText = supportingText,
            isError = showError,
            textObfuscationMode = if (passwordVisible) {
                TextObfuscationMode.Visible
            } else {
                TextObfuscationMode.RevealLastTyped
            },
            keyboardOptions = keyboardOptions,
            onKeyboardAction = onKeyboardAction,
            shape = shape,
            colors = colors,
        )
    } else {
        OutlinedTextField(
            state = textFieldState,
            modifier = modifier,
            enabled = enabled,
            placeholder = placeholderText,
            leadingIcon = leading,
            trailingIcon = if (showError) {
                {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
            } else {
                null
            },
            supportingText = supportingText,
            isError = showError,
            keyboardOptions = keyboardOptions,
            onKeyboardAction = onKeyboardAction,
            lineLimits = if (singleLine) TextFieldLineLimits.SingleLine else TextFieldLineLimits.Default,
            shape = shape,
            colors = colors,
        )
    }
}
