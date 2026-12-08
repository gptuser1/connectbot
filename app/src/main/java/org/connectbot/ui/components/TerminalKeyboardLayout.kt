/*
 * ConnectBot: simple, powerful, open-source SSH client for Android
 * Copyright 2026 Kenny Root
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.KeyboardHide
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import org.connectbot.R
import org.connectbot.terminal.VTermKey
import org.json.JSONArray
import org.json.JSONObject

/**
 * Identifiers for every built-in key that can be placed on the terminal keyboard.
 *
 * The order of the enum is also the order used by the layout editor when it
 * lists built-in keys that are not placed yet.
 */
enum class TerminalKeyId {
    ESC,
    TAB,
    CTRL,
    ALT,
    SLASH,
    PIPE,
    MINUS,
    HOME,
    UP,
    END,
    PGUP,
    FN,
    LEFT,
    DOWN,
    RIGHT,
    PGDN,
    KEYBOARD,
    COMPOSE,
    F1,
    F2,
    F3,
    F4,
    F5,
    F6,
    F7,
    F8,
    F9,
    F10,
    F11,
    F12,
}

/** A slot on the keyboard: either a built-in key or a user-defined custom key. */
sealed interface TerminalKeyRef {
    data class BuiltIn(val id: TerminalKeyId) : TerminalKeyRef

    data class Custom(val id: String) : TerminalKeyRef
}

/** What happens when a custom key is pressed. */
sealed interface CustomTerminalKeyAction {
    /** Sends literal text, for example a shell command like "ls -lh". */
    data class Text(val text: String) : CustomTerminalKeyAction

    /**
     * Sends a key with any combination of Ctrl, Alt and Shift.
     *
     * Either [character] (a single printable character) or [specialKey]
     * (a [VTermKey] constant) must be set.
     */
    data class Combo(
        val ctrl: Boolean = false,
        val alt: Boolean = false,
        val shift: Boolean = false,
        val character: String? = null,
        val specialKey: Int? = null,
    ) : CustomTerminalKeyAction
}

/** A user-defined key, for example "CLR" that sends Ctrl+L. */
data class CustomTerminalKey(
    val id: String,
    val label: String,
    val action: CustomTerminalKeyAction,
)

/** A single page of the terminal keyboard. It always contains exactly two rows. */
data class TerminalKeyboardPage(
    val rows: List<List<TerminalKeyRef>>,
) {
    companion object {
        const val ROW_COUNT = 2
    }
}

/** User-defined terminal keyboard layout made of one or more pages. */
data class TerminalKeyboardLayout(
    val pages: List<TerminalKeyboardPage>,
    val customKeys: List<CustomTerminalKey> = emptyList(),
) {
    val pageCount: Int get() = pages.size

    fun customKey(id: String): CustomTerminalKey? = customKeys.firstOrNull { it.id == id }
}

/**
 * Stores the terminal keyboard layout in the default SharedPreferences.
 *
 * The layout is persisted as JSON so that pages, rows, key order and custom
 * key definitions are preserved. Invalid values fall back to [defaultLayout].
 */
object TerminalKeyboardLayoutStore {
    const val PREF_KEY: String = "terminalKeyboardLayout"

    /** Maximum number of pages the layout editor allows. */
    const val MAX_PAGES: Int = 4

    private const val VERSION = 2
    private const val BUILT_IN_PREFIX = "B:"
    private const val CUSTOM_PREFIX = "C:"

    fun defaultLayout(): TerminalKeyboardLayout = TerminalKeyboardLayout(
        pages = listOf(
            TerminalKeyboardPage(
                rows = listOf(
                    listOf(
                        TerminalKeyId.ESC,
                        TerminalKeyId.SLASH,
                        TerminalKeyId.PIPE,
                        TerminalKeyId.MINUS,
                        TerminalKeyId.HOME,
                        TerminalKeyId.UP,
                        TerminalKeyId.END,
                        TerminalKeyId.PGUP,
                        TerminalKeyId.FN,
                    ).map { TerminalKeyRef.BuiltIn(it) },
                    listOf(
                        TerminalKeyId.TAB,
                        TerminalKeyId.CTRL,
                        TerminalKeyId.ALT,
                        TerminalKeyId.LEFT,
                        TerminalKeyId.DOWN,
                        TerminalKeyId.RIGHT,
                        TerminalKeyId.PGDN,
                        TerminalKeyId.KEYBOARD,
                    ).map { TerminalKeyRef.BuiltIn(it) },
                ),
            ),
            TerminalKeyboardPage(
                rows = listOf(
                    listOf(
                        TerminalKeyId.F1,
                        TerminalKeyId.F2,
                        TerminalKeyId.F3,
                        TerminalKeyId.F4,
                        TerminalKeyId.F5,
                        TerminalKeyId.F6,
                    ).map { TerminalKeyRef.BuiltIn(it) },
                    listOf(
                        TerminalKeyId.F7,
                        TerminalKeyId.F8,
                        TerminalKeyId.F9,
                        TerminalKeyId.F10,
                        TerminalKeyId.F11,
                        TerminalKeyId.F12,
                    ).map { TerminalKeyRef.BuiltIn(it) },
                ),
            ),
        ),
    )

    fun load(prefs: SharedPreferences): TerminalKeyboardLayout =
        parse(prefs.getString(PREF_KEY, null))

    fun save(prefs: SharedPreferences, layout: TerminalKeyboardLayout) {
        prefs.edit().putString(PREF_KEY, serialize(layout)).apply()
    }

    fun serialize(layout: TerminalKeyboardLayout): String {
        val pages = JSONArray()
        layout.pages.take(MAX_PAGES).forEach { page ->
            val rows = JSONArray()
            page.rows.take(TerminalKeyboardPage.ROW_COUNT).forEach { row ->
                val keys = JSONArray()
                row.forEach { keys.put(serializeRef(it)) }
                rows.put(keys)
            }
            pages.put(rows)
        }
        val customKeys = JSONArray()
        layout.customKeys.forEach { custom ->
            customKeys.put(
                JSONObject()
                    .put("id", custom.id)
                    .put("label", custom.label)
                    .put("action", serializeAction(custom.action)),
            )
        }
        return JSONObject()
            .put("version", VERSION)
            .put("pages", pages)
            .put("customKeys", customKeys)
            .toString()
    }

    fun parse(raw: String?): TerminalKeyboardLayout {
        if (raw.isNullOrBlank()) return defaultLayout()
        return try {
            val json = JSONObject(raw)
            val customKeys = parseCustomKeys(json.optJSONArray("customKeys"))
            val customIds = customKeys.map { it.id }.toSet()
            val pagesJson = json.getJSONArray("pages")
            val pages = mutableListOf<TerminalKeyboardPage>()
            val seen = mutableSetOf<String>()
            for (pageIndex in 0 until minOf(pagesJson.length(), MAX_PAGES)) {
                val rowsJson = pagesJson.getJSONArray(pageIndex)
                val rows = mutableListOf<List<TerminalKeyRef>>()
                for (rowIndex in 0 until TerminalKeyboardPage.ROW_COUNT) {
                    if (rowIndex >= rowsJson.length()) {
                        rows += emptyList()
                        continue
                    }
                    val rowJson = rowsJson.getJSONArray(rowIndex)
                    val keys = mutableListOf<TerminalKeyRef>()
                    for (keyIndex in 0 until rowJson.length()) {
                        val ref = parseRef(rowJson.optString(keyIndex), customIds) ?: continue
                        if (seen.add(serializeRef(ref))) keys += ref
                    }
                    rows += keys
                }
                pages += TerminalKeyboardPage(rows)
            }
            if (pages.isEmpty()) defaultLayout() else TerminalKeyboardLayout(pages, customKeys)
        } catch (_: Exception) {
            defaultLayout()
        }
    }

    private fun serializeRef(ref: TerminalKeyRef): String = when (ref) {
        is TerminalKeyRef.BuiltIn -> BUILT_IN_PREFIX + ref.id.name
        is TerminalKeyRef.Custom -> CUSTOM_PREFIX + ref.id
    }

    private fun parseRef(raw: String, customIds: Set<String>): TerminalKeyRef? {
        val value = raw.removePrefix(BUILT_IN_PREFIX)
        TerminalKeyId.entries.firstOrNull { it.name == value }?.let {
            return TerminalKeyRef.BuiltIn(it)
        }
        val customId = raw.removePrefix(CUSTOM_PREFIX)
        return if (customId in customIds) TerminalKeyRef.Custom(customId) else null
    }

    private fun serializeAction(action: CustomTerminalKeyAction): JSONObject = when (action) {
        is CustomTerminalKeyAction.Text -> JSONObject()
            .put("type", "text")
            .put("text", action.text)

        is CustomTerminalKeyAction.Combo -> JSONObject()
            .put("type", "combo")
            .put("ctrl", action.ctrl)
            .put("alt", action.alt)
            .put("shift", action.shift)
            .put("character", action.character)
            .put("specialKey", action.specialKey)
    }

    private fun parseCustomKeys(json: JSONArray?): List<CustomTerminalKey> {
        if (json == null) return emptyList()
        val result = mutableListOf<CustomTerminalKey>()
        for (index in 0 until json.length()) {
            val item = json.optJSONObject(index) ?: continue
            val id = item.optString("id")
            val label = item.optString("label")
            val actionJson = item.optJSONObject("action") ?: continue
            if (id.isBlank() || label.isBlank()) continue
            val action = when (actionJson.optString("type")) {
                "text" -> {
                    val text = actionJson.optString("text")
                    if (text.isEmpty()) continue else CustomTerminalKeyAction.Text(text)
                }

                "combo" -> {
                    val character = actionJson.optString("character").takeIf { it.isNotEmpty() }
                    val specialKey = if (actionJson.isNull("specialKey")) {
                        null
                    } else {
                        actionJson.optInt("specialKey")
                    }
                    if (character == null && specialKey == null) continue
                    CustomTerminalKeyAction.Combo(
                        ctrl = actionJson.optBoolean("ctrl"),
                        alt = actionJson.optBoolean("alt"),
                        shift = actionJson.optBoolean("shift"),
                        character = character,
                        specialKey = specialKey,
                    )
                }

                else -> continue
            }
            result += CustomTerminalKey(id = id, label = label, action = action)
        }
        return result
    }
}

/**
 * Text shown on a built-in key, or null for keys that are drawn with an icon.
 */
@Composable
internal fun terminalKeyText(id: TerminalKeyId): String? = when (id) {
    TerminalKeyId.ESC -> stringResource(R.string.button_key_esc)
    TerminalKeyId.TAB -> "⇥"
    TerminalKeyId.CTRL -> stringResource(R.string.button_key_ctrl)
    TerminalKeyId.ALT -> stringResource(R.string.button_key_alt)
    TerminalKeyId.SLASH -> "/"
    TerminalKeyId.PIPE -> "|"
    TerminalKeyId.MINUS -> "-"
    TerminalKeyId.HOME -> stringResource(R.string.button_key_home)
    TerminalKeyId.END -> stringResource(R.string.button_key_end)
    TerminalKeyId.PGUP -> stringResource(R.string.button_key_pgup)
    TerminalKeyId.PGDN -> stringResource(R.string.button_key_pgdn)
    TerminalKeyId.FN -> stringResource(R.string.button_key_fn)
    TerminalKeyId.COMPOSE -> stringResource(R.string.button_key_ime)
    TerminalKeyId.F1 -> stringResource(R.string.button_key_f1)
    TerminalKeyId.F2 -> stringResource(R.string.button_key_f2)
    TerminalKeyId.F3 -> stringResource(R.string.button_key_f3)
    TerminalKeyId.F4 -> stringResource(R.string.button_key_f4)
    TerminalKeyId.F5 -> stringResource(R.string.button_key_f5)
    TerminalKeyId.F6 -> stringResource(R.string.button_key_f6)
    TerminalKeyId.F7 -> stringResource(R.string.button_key_f7)
    TerminalKeyId.F8 -> stringResource(R.string.button_key_f8)
    TerminalKeyId.F9 -> stringResource(R.string.button_key_f9)
    TerminalKeyId.F10 -> stringResource(R.string.button_key_f10)
    TerminalKeyId.F11 -> stringResource(R.string.button_key_f11)
    TerminalKeyId.F12 -> stringResource(R.string.button_key_f12)
    TerminalKeyId.UP,
    TerminalKeyId.DOWN,
    TerminalKeyId.LEFT,
    TerminalKeyId.RIGHT,
    TerminalKeyId.KEYBOARD,
    -> null
}

/** Icon shown on a built-in key, or null for keys that are drawn with text. */
internal fun terminalKeyIcon(id: TerminalKeyId, imeVisible: Boolean = false): ImageVector? = when (id) {
    TerminalKeyId.UP -> Icons.Default.KeyboardArrowUp
    TerminalKeyId.DOWN -> Icons.Default.KeyboardArrowDown
    TerminalKeyId.LEFT -> Icons.Default.KeyboardArrowLeft
    TerminalKeyId.RIGHT -> Icons.Default.KeyboardArrowRight
    TerminalKeyId.KEYBOARD -> if (imeVisible) Icons.Default.KeyboardHide else Icons.Default.Keyboard
    else -> null
}

/** Content description for accessibility, or null when the key is self-describing. */
@Composable
internal fun terminalKeyDescription(id: TerminalKeyId, imeVisible: Boolean = false): String? = when (id) {
    TerminalKeyId.ESC -> stringResource(R.string.image_description_send_escape_character)
    TerminalKeyId.TAB -> stringResource(R.string.image_description_send_tab_character)
    TerminalKeyId.CTRL -> stringResource(R.string.image_description_toggle_control_character)
    TerminalKeyId.ALT -> stringResource(R.string.image_description_toggle_alt_key)
    TerminalKeyId.UP -> stringResource(R.string.image_description_up)
    TerminalKeyId.DOWN -> stringResource(R.string.image_description_down)
    TerminalKeyId.LEFT -> stringResource(R.string.image_description_left)
    TerminalKeyId.RIGHT -> stringResource(R.string.image_description_right)
    TerminalKeyId.COMPOSE -> stringResource(R.string.image_description_toggle_compose_mode)
    TerminalKeyId.KEYBOARD -> stringResource(
        if (imeVisible) {
            R.string.image_description_hide_keyboard
        } else {
            R.string.image_description_show_keyboard
        },
    )
    else -> null
}
