/*
 * ConnectBot: simple, powerful, open-source SSH client for Android
 * Copyright 2025-2026 Kenny Root
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.connectbot.ui.components

import android.content.SharedPreferences
import android.view.HapticFeedbackConstants
import android.view.ViewConfiguration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.preference.PreferenceManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.connectbot.R
import org.connectbot.service.ModifierLevel
import org.connectbot.service.ModifierState
import org.connectbot.service.TerminalBridge
import org.connectbot.service.TerminalKeyListener
import org.connectbot.terminal.VTermKey
import org.connectbot.util.PreferenceConstants
import org.connectbot.util.TerminalKeyModifiers

private const val UI_OPACITY = 0.5f

/**
 * Function keys shown in place of the current page while FN is active.
 * Seven slots per row; the last slot has no key.
 */
private val FN_PAGE_ROWS: List<List<TerminalKeyRef?>> = listOf(
    listOf(
        TerminalKeyId.F1,
        TerminalKeyId.F2,
        TerminalKeyId.F3,
        TerminalKeyId.F4,
        TerminalKeyId.F5,
        TerminalKeyId.F6,
        TerminalKeyId.FN,
    ).map<TerminalKeyId, TerminalKeyRef?> { TerminalKeyRef.BuiltIn(it) },
    listOf(
        TerminalKeyId.F7,
        TerminalKeyId.F8,
        TerminalKeyId.F9,
        TerminalKeyId.F10,
        TerminalKeyId.F11,
        TerminalKeyId.F12,
    ).map<TerminalKeyId, TerminalKeyRef?> { TerminalKeyRef.BuiltIn(it) } + null,
)

/**
 * Height of a single row of virtual keyboard keys in dp.
 */
const val TERMINAL_KEYBOARD_ROW_HEIGHT_DP = 30

/**
 * Height of the virtual keyboard in dp. The keyboard always shows two rows.
 */
const val TERMINAL_KEYBOARD_HEIGHT_DP = TERMINAL_KEYBOARD_ROW_HEIGHT_DP * TerminalKeyboardPage.ROW_COUNT

/**
 * Size of the content (icons and text) for the virtual keyboard keys in dp.
 */
private const val TERMINAL_KEYBOARD_CONTENT_SIZE_DP = 20

/**
 * Virtual keyboard with terminal special keys (Ctrl, Esc, arrows, function keys, etc.)
 * Positioned at bottom of console screen, showing two rows per page.
 * Pages can be swiped left/right and their keys can be rearranged in settings.
 * Auto-hide timer is managed by parent ConsoleScreen.
 */
@Composable
fun TerminalKeyboard(
    bridge: TerminalBridge,
    onInteraction: () -> Unit,
    modifier: Modifier = Modifier,
    onHideIme: () -> Unit = {},
    onShowIme: () -> Unit = {},
    onScrollInProgressChange: (Boolean) -> Unit = {},
    imeVisible: Boolean = false,
    playAnimation: Boolean = false,
    showImeToggleKey: Boolean = true,
    isComposeModeActive: Boolean = false,
    onToggleComposeMode: () -> Unit = {},
    onShortcutModifierChange: () -> Unit = {},
) {
    val context = LocalContext.current
    val prefs = remember { PreferenceManager.getDefaultSharedPreferences(context) }
    val keyHandler = bridge.keyHandler
    val modifierState by keyHandler.modifierState.collectAsState()
    var bumpyArrows by remember(prefs) {
        mutableStateOf(prefs.getBoolean(PreferenceConstants.BUMPY_ARROWS, true))
    }
    var layout by remember(prefs) {
        mutableStateOf(TerminalKeyboardLayoutStore.load(prefs))
    }
    DisposableEffect(prefs) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { preferences, key ->
            if (key == PreferenceConstants.BUMPY_ARROWS || key == null) {
                bumpyArrows = preferences.getBoolean(PreferenceConstants.BUMPY_ARROWS, true)
            }
            if (key == TerminalKeyboardLayoutStore.PREF_KEY || key == null) {
                layout = TerminalKeyboardLayoutStore.load(preferences)
            }
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    TerminalKeyboardContent(
        modifierState = modifierState,
        layout = layout,
        onCtrlPress = {
            keyHandler.metaPress(TerminalKeyListener.CTRL_ON, true)
            onShortcutModifierChange()
            onInteraction()
        },
        onAltPress = {
            keyHandler.metaPress(TerminalKeyListener.ALT_ON, true)
            onShortcutModifierChange()
            onInteraction()
        },
        onEscPress = {
            keyHandler.sendEscape()
            onInteraction()
        },
        onTabPress = {
            keyHandler.sendTab()
            onInteraction()
        },
        onKeyPress = { key ->
            keyHandler.sendPressedKey(key)
            onInteraction()
        },
        onTextPress = { text ->
            bridge.injectString(text)
            keyHandler.clearTransients()
            onInteraction()
        },
        onCustomKeyPress = { customKey ->
            when (val action = customKey.action) {
                is CustomTerminalKeyAction.Text -> {
                    bridge.injectString(action.text)
                    keyHandler.clearTransients()
                }

                is CustomTerminalKeyAction.Combo -> {
                    val specialKey = action.specialKey
                    if (specialKey != null) {
                        var modifiers = 0
                        if (action.ctrl) modifiers = modifiers or TerminalKeyModifiers.CTRL
                        if (action.alt) modifiers = modifiers or TerminalKeyModifiers.ALT
                        if (action.shift) modifiers = modifiers or TerminalKeyModifiers.SHIFT
                        keyHandler.sendKeyWithModifiers(specialKey, modifiers)
                    } else {
                        bridge.injectString(action.toText())
                        keyHandler.clearTransients()
                    }
                }
            }
            onInteraction()
        },
        onInteraction = onInteraction,
        onHideIme = onHideIme,
        onShowIme = onShowIme,
        onScrollInProgressChange = onScrollInProgressChange,
        imeVisible = imeVisible,
        playAnimation = playAnimation,
        bumpyArrows = bumpyArrows,
        showImeToggleKey = showImeToggleKey,
        isComposeModeActive = isComposeModeActive,
        onToggleComposeMode = onToggleComposeMode,
        modifier = modifier,
    )
}

/**
 * Stateless UI component for the terminal keyboard.
 * Separated from [TerminalKeyboard] to enable preview without TerminalBridge dependency.
 */
@Composable
internal fun TerminalKeyboardContent(
    modifierState: ModifierState,
    onCtrlPress: () -> Unit,
    onAltPress: () -> Unit,
    onEscPress: () -> Unit,
    onTabPress: () -> Unit,
    onKeyPress: (Int) -> Unit,
    onInteraction: () -> Unit,
    onHideIme: () -> Unit,
    onShowIme: () -> Unit,
    onScrollInProgressChange: (Boolean) -> Unit,
    imeVisible: Boolean,
    playAnimation: Boolean,
    bumpyArrows: Boolean,
    layout: TerminalKeyboardLayout = TerminalKeyboardLayoutStore.defaultLayout(),
    onTextPress: (String) -> Unit = {},
    onCustomKeyPress: (CustomTerminalKey) -> Unit = {},
    showImeToggleKey: Boolean = true,
    isComposeModeActive: Boolean = false,
    onToggleComposeMode: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val pagerState = rememberPagerState(pageCount = { layout.pageCount })
    val currentOnScrollInProgressChange by rememberUpdatedState(onScrollInProgressChange)
    val customKeysById = remember(layout.customKeys) {
        layout.customKeys.associateBy { it.id }
    }
    val view = LocalView.current
    var fnOverlayVisible by remember { mutableStateOf(false) }

    fun haptic() {
        if (bumpyArrows) {
            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        }
    }

    fun withHapticFeedback(action: () -> Unit): () -> Unit = {
        haptic()
        action()
    }

    // Notify parent when the pager is being dragged
    LaunchedEffect(pagerState.isScrollInProgress) {
        currentOnScrollInProgressChange(pagerState.isScrollInProgress)
    }

    // Keep the pager within bounds when pages are removed in the layout editor
    LaunchedEffect(layout.pageCount) {
        if (pagerState.currentPage >= layout.pageCount) {
            pagerState.scrollToPage(layout.pageCount - 1)
        }
    }

    // Briefly flash the function key overlay on first appearance
    LaunchedEffect(playAnimation) {
        if (playAnimation) {
            delay(100)
            fnOverlayVisible = true
            delay(800)
            fnOverlayVisible = false
        }
    }

    Surface(
        modifier = modifier
            .pointerInput(Unit) {
                // Reset timer on any touch interaction
                detectTapGestures(
                    onPress = {
                        onInteraction()
                        tryAwaitRelease()
                    },
                )
            },
        color = MaterialTheme.colorScheme.surface.copy(alpha = UI_OPACITY),
        tonalElevation = 8.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(TERMINAL_KEYBOARD_HEIGHT_DP.dp),
        ) {
            HorizontalPager(
                state = pagerState,
                userScrollEnabled = !fnOverlayVisible,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(TERMINAL_KEYBOARD_HEIGHT_DP.dp)
                    .testTag("terminal_keyboard_pager"),
            ) { pageIndex ->
                val page = layout.pages.getOrNull(pageIndex) ?: return@HorizontalPager
                val rows: List<List<TerminalKeyRef?>> = if (fnOverlayVisible) {
                    FN_PAGE_ROWS
                } else {
                    page.rows
                }
                Column(modifier = Modifier.fillMaxSize()) {
                    rows.take(TerminalKeyboardPage.ROW_COUNT).forEach { row ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(TERMINAL_KEYBOARD_ROW_HEIGHT_DP.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Start,
                        ) {
                            row.forEach { ref ->
                                if (ref == null) {
                                    Spacer(modifier = Modifier.weight(1f))
                                    return@forEach
                                }
                                TerminalKeyboardKey(
                                    ref = ref,
                                    customKeys = customKeysById,
                                    modifierState = modifierState,
                                    imeVisible = imeVisible,
                                    isComposeModeActive = isComposeModeActive,
                                    showComposeKey = showImeToggleKey,
                                    onCtrlPress = withHapticFeedback(onCtrlPress),
                                    onAltPress = withHapticFeedback(onAltPress),
                                    onEscPress = withHapticFeedback(onEscPress),
                                    onTabPress = withHapticFeedback(onTabPress),
                                    onKeyPress = { key ->
                                        haptic()
                                        onKeyPress(key)
                                    },
                                    onTextPress = { text ->
                                        haptic()
                                        onTextPress(text)
                                    },
                                    onCustomKeyPress = { customKey ->
                                        haptic()
                                        onCustomKeyPress(customKey)
                                    },
                                    onToggleComposeMode = withHapticFeedback {
                                        onToggleComposeMode()
                                        onInteraction()
                                    },
                                    onToggleIme = withHapticFeedback {
                                        if (imeVisible) {
                                            onHideIme()
                                        } else {
                                            onShowIme()
                                        }
                                        onInteraction()
                                    },
                                    onFnPress = withHapticFeedback {
                                        fnOverlayVisible = !fnOverlayVisible
                                        onInteraction()
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TerminalKeyboardKey(
    ref: TerminalKeyRef,
    customKeys: Map<String, CustomTerminalKey>,
    modifierState: ModifierState,
    imeVisible: Boolean,
    isComposeModeActive: Boolean,
    showComposeKey: Boolean,
    onCtrlPress: () -> Unit,
    onAltPress: () -> Unit,
    onEscPress: () -> Unit,
    onTabPress: () -> Unit,
    onKeyPress: (Int) -> Unit,
    onTextPress: (String) -> Unit,
    onCustomKeyPress: (CustomTerminalKey) -> Unit,
    onToggleComposeMode: () -> Unit,
    onToggleIme: () -> Unit,
    onFnPress: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val customKey = (ref as? TerminalKeyRef.Custom)?.let { customKeys[it.id] }
    if (customKey != null) {
        KeyButton(
            text = customKey.label,
            contentDescription = customKey.label,
            onClick = { onCustomKeyPress(customKey) },
            modifier = modifier,
        )
        return
    }

    val id = (ref as TerminalKeyRef.BuiltIn).id
    when (id) {
        TerminalKeyId.CTRL -> ModifierKeyButton(
            text = stringResource(R.string.button_key_ctrl),
            contentDescription = stringResource(R.string.image_description_toggle_control_character),
            modifierLevel = modifierState.ctrlState,
            onClick = onCtrlPress,
            modifier = modifier,
        )
        TerminalKeyId.ALT -> ModifierKeyButton(
            text = stringResource(R.string.button_key_alt),
            contentDescription = stringResource(R.string.image_description_toggle_alt_key),
            modifierLevel = modifierState.altState,
            onClick = onAltPress,
            modifier = modifier,
        )
        TerminalKeyId.UP -> RepeatableKeyButton(
            icon = Icons.Default.KeyboardArrowUp,
            contentDescription = stringResource(R.string.image_description_up),
            onPress = { onKeyPress(VTermKey.UP) },
            modifier = modifier,
        )
        TerminalKeyId.DOWN -> RepeatableKeyButton(
            icon = Icons.Default.KeyboardArrowDown,
            contentDescription = stringResource(R.string.image_description_down),
            onPress = { onKeyPress(VTermKey.DOWN) },
            modifier = modifier,
        )
        TerminalKeyId.LEFT -> RepeatableKeyButton(
            icon = Icons.Default.KeyboardArrowLeft,
            contentDescription = stringResource(R.string.image_description_left),
            onPress = { onKeyPress(VTermKey.LEFT) },
            modifier = modifier,
        )
        TerminalKeyId.RIGHT -> RepeatableKeyButton(
            icon = Icons.Default.KeyboardArrowRight,
            contentDescription = stringResource(R.string.image_description_right),
            onPress = { onKeyPress(VTermKey.RIGHT) },
            modifier = modifier,
        )
        TerminalKeyId.ESC -> KeyButton(
            text = stringResource(R.string.button_key_esc),
            contentDescription = stringResource(R.string.image_description_send_escape_character),
            onClick = onEscPress,
            modifier = modifier,
        )
        TerminalKeyId.TAB -> KeyButton(
            text = "⇥",
            contentDescription = stringResource(R.string.image_description_send_tab_character),
            onClick = onTabPress,
            modifier = modifier,
        )
        TerminalKeyId.HOME -> KeyButton(
            text = stringResource(R.string.button_key_home),
            contentDescription = null,
            onClick = { onKeyPress(VTermKey.HOME) },
            modifier = modifier,
        )
        TerminalKeyId.END -> KeyButton(
            text = stringResource(R.string.button_key_end),
            contentDescription = null,
            onClick = { onKeyPress(VTermKey.END) },
            modifier = modifier,
        )
        TerminalKeyId.PGUP -> KeyButton(
            text = stringResource(R.string.button_key_pgup),
            contentDescription = null,
            onClick = { onKeyPress(VTermKey.PAGEUP) },
            modifier = modifier,
        )
        TerminalKeyId.PGDN -> KeyButton(
            text = stringResource(R.string.button_key_pgdn),
            contentDescription = null,
            onClick = { onKeyPress(VTermKey.PAGEDOWN) },
            modifier = modifier,
        )
        TerminalKeyId.FN -> KeyButton(
            text = stringResource(R.string.button_key_fn),
            contentDescription = stringResource(R.string.image_description_fn_key),
            onClick = onFnPress,
            modifier = modifier,
        )
        TerminalKeyId.SLASH -> KeyButton(
            text = "/",
            contentDescription = null,
            onClick = { onTextPress("/") },
            modifier = modifier,
        )
        TerminalKeyId.PIPE -> KeyButton(
            text = "|",
            contentDescription = null,
            onClick = { onTextPress("|") },
            modifier = modifier,
        )
        TerminalKeyId.MINUS -> KeyButton(
            text = "-",
            contentDescription = null,
            onClick = { onTextPress("-") },
            modifier = modifier,
        )
        TerminalKeyId.COMPOSE -> {
            if (showComposeKey) {
                val backgroundColor = if (isComposeModeActive) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.8f)
                } else {
                    MaterialTheme.colorScheme.surface.copy(alpha = UI_OPACITY)
                }
                val tint = if (isComposeModeActive) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurface
                }
                KeyButton(
                    text = stringResource(R.string.button_key_ime),
                    contentDescription = stringResource(R.string.image_description_toggle_compose_mode),
                    onClick = onToggleComposeMode,
                    backgroundColor = backgroundColor,
                    tint = tint,
                    modifier = modifier,
                )
            }
        }
        TerminalKeyId.KEYBOARD -> KeyButton(
            icon = terminalKeyIcon(id, imeVisible),
            contentDescription = stringResource(
                if (imeVisible) {
                    R.string.image_description_hide_keyboard
                } else {
                    R.string.image_description_show_keyboard
                },
            ),
            onClick = onToggleIme,
            modifier = modifier,
        )
        TerminalKeyId.F1 -> KeyButton(
            text = stringResource(R.string.button_key_f1),
            contentDescription = null,
            onClick = { onKeyPress(VTermKey.FUNCTION_1) },
            modifier = modifier,
        )
        TerminalKeyId.F2 -> KeyButton(
            text = stringResource(R.string.button_key_f2),
            contentDescription = null,
            onClick = { onKeyPress(VTermKey.FUNCTION_2) },
            modifier = modifier,
        )
        TerminalKeyId.F3 -> KeyButton(
            text = stringResource(R.string.button_key_f3),
            contentDescription = null,
            onClick = { onKeyPress(VTermKey.FUNCTION_3) },
            modifier = modifier,
        )
        TerminalKeyId.F4 -> KeyButton(
            text = stringResource(R.string.button_key_f4),
            contentDescription = null,
            onClick = { onKeyPress(VTermKey.FUNCTION_4) },
            modifier = modifier,
        )
        TerminalKeyId.F5 -> KeyButton(
            text = stringResource(R.string.button_key_f5),
            contentDescription = null,
            onClick = { onKeyPress(VTermKey.FUNCTION_5) },
            modifier = modifier,
        )
        TerminalKeyId.F6 -> KeyButton(
            text = stringResource(R.string.button_key_f6),
            contentDescription = null,
            onClick = { onKeyPress(VTermKey.FUNCTION_6) },
            modifier = modifier,
        )
        TerminalKeyId.F7 -> KeyButton(
            text = stringResource(R.string.button_key_f7),
            contentDescription = null,
            onClick = { onKeyPress(VTermKey.FUNCTION_7) },
            modifier = modifier,
        )
        TerminalKeyId.F8 -> KeyButton(
            text = stringResource(R.string.button_key_f8),
            contentDescription = null,
            onClick = { onKeyPress(VTermKey.FUNCTION_8) },
            modifier = modifier,
        )
        TerminalKeyId.F9 -> KeyButton(
            text = stringResource(R.string.button_key_f9),
            contentDescription = null,
            onClick = { onKeyPress(VTermKey.FUNCTION_9) },
            modifier = modifier,
        )
        TerminalKeyId.F10 -> KeyButton(
            text = stringResource(R.string.button_key_f10),
            contentDescription = null,
            onClick = { onKeyPress(VTermKey.FUNCTION_10) },
            modifier = modifier,
        )
        TerminalKeyId.F11 -> KeyButton(
            text = stringResource(R.string.button_key_f11),
            contentDescription = null,
            onClick = { onKeyPress(VTermKey.FUNCTION_11) },
            modifier = modifier,
        )
        TerminalKeyId.F12 -> KeyButton(
            text = stringResource(R.string.button_key_f12),
            contentDescription = null,
            onClick = { onKeyPress(VTermKey.FUNCTION_12) },
            modifier = modifier,
        )
    }
}

/**
 * A button for single-press keys (Ctrl, Esc, Tab, Home, End, PgUp, PgDn, F1-F12)
 * Styled to match the old keyboard layout: rectangular keys that fill the row height.
 */
@Composable
private fun KeyButton(
    contentDescription: String?,
    modifier: Modifier = Modifier,
    text: String? = null,
    icon: ImageVector? = null,
    onClick: (() -> Unit)? = null,
    backgroundColor: Color = MaterialTheme.colorScheme.surface.copy(alpha = UI_OPACITY),
    tint: Color = MaterialTheme.colorScheme.onSurface,
) {
    val surfaceModifier = modifier
        .fillMaxHeight()

    val content: @Composable () -> Unit = {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxSize(),
        ) {
            if (text != null) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelSmall,
                    color = tint,
                )
            } else if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = tint,
                    modifier = Modifier.height(TERMINAL_KEYBOARD_CONTENT_SIZE_DP.dp),
                )
            }
        }
    }

    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = surfaceModifier,
            shape = RectangleShape,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            color = backgroundColor,
            content = content,
        )
    } else {
        Surface(
            modifier = surfaceModifier,
            shape = RectangleShape,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            color = backgroundColor,
            content = content,
        )
    }
}

/**
 * A button for repeatable keys (arrow keys)
 * Starts repeating after initial delay when held down
 */
@Composable
private fun RepeatableKeyButton(
    icon: ImageVector,
    contentDescription: String?,
    onPress: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentOnPress by rememberUpdatedState(onPress)
    val coroutineScope = rememberCoroutineScope()
    var isPressed by remember { mutableStateOf(false) }
    var repeatJob by remember { mutableStateOf<Job?>(null) }

    // Cleanup on unmount
    DisposableEffect(Unit) {
        onDispose {
            repeatJob?.cancel()
        }
    }

    val backgroundColor =
        if (isPressed) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = UI_OPACITY)
        } else {
            MaterialTheme.colorScheme.surface.copy(alpha = UI_OPACITY)
        }

    KeyButton(
        icon = icon,
        contentDescription = contentDescription,
        onClick = null,
        modifier = modifier.pointerInput(Unit) {
            detectTapGestures(
                onPress = {
                    isPressed = true
                    var sentPress = false

                    // Start a job that handles initial delay, first press, and repeat
                    val tapTimeout = ViewConfiguration.getTapTimeout().toLong()
                    repeatJob = coroutineScope.launch {
                        // Delay before first press to allow scroll gestures to steal touch
                        delay(tapTimeout)
                        if (!isPressed) return@launch

                        // First press after initial tap delay
                        sentPress = true
                        currentOnPress()

                        // Wait before starting repeat
                        delay(500 - tapTimeout)
                        while (isPressed) {
                            sentPress = true
                            currentOnPress()
                            delay(50) // Repeat interval
                        }
                    }

                    // Wait for release - returns true if normal release, false if gesture stolen
                    val released = tryAwaitRelease()
                    isPressed = false

                    if (released && !sentPress) {
                        // User released but key hasn't been sent yet (quick tap) - send it now
                        repeatJob?.cancel()
                        currentOnPress()
                    } else {
                        repeatJob?.cancel()
                    }
                },
            )
        },
        backgroundColor = backgroundColor,
    )
}

@Composable
private fun ModifierKeyButton(
    text: String,
    contentDescription: String?,
    modifierLevel: ModifierLevel,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val backgroundColor = when (modifierLevel) {
        ModifierLevel.OFF -> MaterialTheme.colorScheme.surface.copy(alpha = UI_OPACITY)
        ModifierLevel.TRANSIENT -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
        ModifierLevel.LOCKED -> MaterialTheme.colorScheme.primary.copy(alpha = 0.8f)
    }

    val textColor = when (modifierLevel) {
        ModifierLevel.OFF -> MaterialTheme.colorScheme.onSurface
        ModifierLevel.TRANSIENT -> MaterialTheme.colorScheme.onPrimaryContainer
        ModifierLevel.LOCKED -> MaterialTheme.colorScheme.onPrimary
    }

    KeyButton(
        text = text,
        contentDescription = contentDescription,
        onClick = onClick,
        modifier = modifier,
        backgroundColor = backgroundColor,
        tint = textColor,
    )
}

private const val SHIFTED_FROM = "1234567890-=[];',./\\`"
private const val SHIFTED_TO = "!@#$%^&*()_+{}:\"<>?|~"

/**
 * Converts a printable character plus modifiers into the bytes a terminal
 * expects. Ctrl maps letters and a few symbols to control characters.
 */
private fun CustomTerminalKeyAction.Combo.toText(): String {
    val base = character?.takeIf { it.length == 1 } ?: return ""
    var ch = base[0]
    if (shift) {
        val index = SHIFTED_FROM.indexOf(ch)
        ch = if (index >= 0) SHIFTED_TO[index] else ch.uppercaseChar()
    }
    if (ctrl) {
        val upper = ch.uppercaseChar()
        if (upper in 'A'..'Z' || upper in "@[\\]^_?") {
            ch = (upper.code and 0x1F).toChar()
        }
    }
    return (if (alt) "\u001B" else "") + ch
}

@Preview(name = "Terminal Keyboard - Default State", showBackground = true)
@Composable
private fun TerminalKeyboardPreview() {
    MaterialTheme {
        TerminalKeyboardContent(
            modifierState = ModifierState(
                ctrlState = ModifierLevel.OFF,
                altState = ModifierLevel.OFF,
                shiftState = ModifierLevel.OFF,
            ),
            onCtrlPress = {},
            onAltPress = {},
            onEscPress = {},
            onTabPress = {},
            onKeyPress = {},
            onInteraction = {},
            onHideIme = {},
            onShowIme = {},
            onScrollInProgressChange = {},
            imeVisible = false,
            playAnimation = false,
            bumpyArrows = false,
        )
    }
}

@Preview(name = "Terminal Keyboard - Ctrl Pressed", showBackground = true)
@Composable
private fun TerminalKeyboardCtrlPressedPreview() {
    MaterialTheme {
        TerminalKeyboardContent(
            modifierState = ModifierState(
                ctrlState = ModifierLevel.TRANSIENT,
                altState = ModifierLevel.OFF,
                shiftState = ModifierLevel.OFF,
            ),
            onCtrlPress = {},
            onAltPress = {},
            onEscPress = {},
            onTabPress = {},
            onKeyPress = {},
            onInteraction = {},
            onHideIme = {},
            onShowIme = {},
            onScrollInProgressChange = {},
            imeVisible = false,
            playAnimation = false,
            bumpyArrows = false,
        )
    }
}

@Preview(name = "Terminal Keyboard - Ctrl Locked", showBackground = true)
@Composable
private fun TerminalKeyboardCtrlLockedPreview() {
    MaterialTheme {
        TerminalKeyboardContent(
            modifierState = ModifierState(
                ctrlState = ModifierLevel.LOCKED,
                altState = ModifierLevel.OFF,
                shiftState = ModifierLevel.OFF,
            ),
            onCtrlPress = {},
            onAltPress = {},
            onEscPress = {},
            onTabPress = {},
            onKeyPress = {},
            onInteraction = {},
            onHideIme = {},
            onShowIme = {},
            onScrollInProgressChange = {},
            imeVisible = false,
            playAnimation = false,
            bumpyArrows = false,
        )
    }
}

@Preview(name = "Terminal Keyboard - IME Visible", showBackground = true)
@Composable
private fun TerminalKeyboardImeVisiblePreview() {
    MaterialTheme {
        TerminalKeyboardContent(
            modifierState = ModifierState(
                ctrlState = ModifierLevel.OFF,
                altState = ModifierLevel.OFF,
                shiftState = ModifierLevel.OFF,
            ),
            onCtrlPress = {},
            onAltPress = {},
            onEscPress = {},
            onTabPress = {},
            onKeyPress = {},
            onInteraction = {},
            onHideIme = {},
            onShowIme = {},
            onScrollInProgressChange = {},
            imeVisible = true,
            playAnimation = false,
            bumpyArrows = false,
        )
    }
}
