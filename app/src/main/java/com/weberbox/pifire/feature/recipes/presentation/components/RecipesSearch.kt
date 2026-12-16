package com.weberbox.pifire.feature.recipes.presentation.components

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocalDining
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SearchBarDefaults.InputField
import androidx.compose.material3.SearchBarDefaults.inputFieldColors
import androidx.compose.material3.SearchBarState
import androidx.compose.material3.SearchBarValue
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.weberbox.pifire.R
import com.weberbox.pifire.core.model.recipes.RecipesData.Recipes.Recipe
import com.weberbox.pifire.core.ui.theme.spacing
import com.weberbox.pifire.core.ui.util.keyboardAsState
import com.weberbox.pifire.core.ui.util.showToast
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.hazeBlur
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import timber.log.Timber
import java.util.Locale
import kotlin.time.Duration.Companion.milliseconds

@Composable
internal fun RecipesInputField(
    modifier: Modifier = Modifier,
    searchBarState: SearchBarState,
    textFieldState: TextFieldState,
    hazeState: HazeState,
    searchStyle: HazeBlurStyle,
    onNavigate: () -> Unit,
    onSearch: (String) -> Unit,
    onSearchClear: () -> Unit,
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isKeyboardOpen by keyboardAsState()
    val inputFieldColor by animateColorAsState(
        targetValue = if (searchBarState.targetValue == SearchBarValue.Collapsed) {
            Color.Transparent
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = tween(durationMillis = 400),
    )
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        if (it.resultCode == Activity.RESULT_OK) {
            val data = it.data
            val result = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
            if (result != null) {
                textFieldState.setTextAndPlaceCursorAtEnd(result)
                onSearch(result)
            } else {
                context.showToast(R.string.error_no_speech_detected)
            }
        } else {
            context.showToast(R.string.error_recognition_canceled)
        }
    }
    InputField(
        modifier = modifier
            .focusProperties { canFocus = searchBarState.currentValue == SearchBarValue.Expanded }
            .then(
                if (searchBarState.currentValue == SearchBarValue.Collapsed) {
                    Modifier.hazeBlur(
                        input = HazeInput.Sources(state = hazeState),
                        style = searchStyle,
                    )
                } else {
                    Modifier
                },
            ),
        searchBarState = searchBarState,
        textFieldState = textFieldState,
        onSearch = onSearch,
        placeholder = { Text(text = stringResource(R.string.search_ellipsis)) },
        leadingIcon = {
            IconButton(
                onClick = {
                    if (searchBarState.currentValue == SearchBarValue.Expanded) {
                        scope.launch {
                            keyboardController?.hide()
                            while (isKeyboardOpen) {
                                // Wait until keyboard is closed to animate, or it flashes keyboard
                                delay(10.milliseconds)
                            }
                            searchBarState.animateToCollapsed()
                        }
                    } else {
                        onNavigate()
                    }
                },
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Default.ArrowBack,
                    contentDescription = stringResource(R.string.back),
                )
            }
        },
        trailingIcon = {
            val showClear = textFieldState.text.isNotEmpty()
            AnimatedContent(
                targetState = showClear,
            ) { clear ->
                if (clear) {
                    IconButton(
                        onClick = {
                            textFieldState.clearText()
                            onSearchClear()
                        },
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.clear),
                        )
                    }
                } else {
                    val message = stringResource(R.string.recipes_voice_input_message)
                    IconButton(
                        onClick = {
                            if (searchBarState.currentValue == SearchBarValue.Collapsed) {
                                scope.launch { searchBarState.animateToExpanded() }
                            }
                            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                            intent.putExtra(
                                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
                            )
                            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                            intent.putExtra(RecognizerIntent.EXTRA_PROMPT, message)
                            try {
                                launcher.launch(intent)
                            } catch (e: ActivityNotFoundException) {
                                // No speech recognizer installed (emulators, de-Googled devices)
                                Timber.w(e, "No activity handles speech recognition")
                                context.showToast(R.string.error_speech_recognition_unavailable)
                            }
                        },
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Mic,
                            contentDescription = stringResource(R.string.voice_input),
                        )
                    }
                }
            }
        },
        colors = inputFieldColors(
            focusedContainerColor = inputFieldColor,
            unfocusedContainerColor = inputFieldColor,
            disabledContainerColor = inputFieldColor,
        ),
    )
}

@Composable
internal fun RecipesSearchResults(
    modifier: Modifier = Modifier,
    recipeData: List<Recipe>,
    searchQuery: CharSequence,
    onResultClick: (title: String) -> Unit,
) {
    val filteredList = remember(searchQuery, recipeData) {
        recipeData.filter { recipe ->
            recipe.metadata.title.contains(searchQuery, ignoreCase = true)
        }
    }
    Column(
        modifier = modifier.verticalScroll(rememberScrollState()),
    ) {
        filteredList.forEach { recipe ->
            ListItem(
                supportingContent = {
                    if (recipe.metadata.description.isNotBlank()) {
                        Row(
                            modifier = Modifier.padding(vertical = MaterialTheme.spacing.extraSmall),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(
                                MaterialTheme.spacing.extraSmall,
                            ),
                        ) {
                            Text(
                                text = recipe.metadata.description,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                },
                leadingContent = {
                    Icon(
                        imageVector = Icons.Filled.LocalDining,
                        contentDescription = null,
                    )
                },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                modifier = Modifier
                    .clickable { onResultClick(recipe.metadata.title) }
                    .fillMaxWidth()
                    .padding(
                        horizontal = MaterialTheme.spacing.smallThree,
                        vertical = MaterialTheme.spacing.extraSmall,
                    ),
            ) {
                Text(text = recipe.metadata.title)
            }
        }
    }
}
