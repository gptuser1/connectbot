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

package org.connectbot.ui.screens.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.preference.PreferenceManager
import java.util.UUID
import org.connectbot.R
import org.connectbot.terminal.VTermKey
import org.connectbot.ui.components.CustomTerminalKey
import org.connectbot.ui.components.CustomTerminalKeyAction
import org.connectbot.ui.components.TerminalKeyId
import org.connectbot.ui.components.TerminalKeyRef
import org.connectbot.ui.components.TerminalKeyboardLayout
import org.connectbot.ui.components.TerminalKeyboardLayoutStore
import org.connectbot.ui.components.TerminalKeyboardPage
import org.connectbot.ui.components.terminalKeyDescription
import org.connectbot.ui.components.terminalKeyIcon
import org.connectbot.ui.components.terminalKeyText

private data class KeySlot(val page: Int, val row: Int, val index: Int)

private enum class CustomKeyType {
    TEXT,
    COMBO,
}

/**
 * Lets the user rearrange terminal keyboard keys across two rows and pages and
 * add custom keys that send text or key combinations.
 *
 * Tap a key to select it, then tap another key to swap places or tap the
 * trailing "+" slot to move it. The layout is persisted on every change.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KeyboardLayoutEditorScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val prefs = remember { PreferenceManager.getDefaultSharedPreferences(context) }
    var layout by remember { mutableStateOf(TerminalKeyboardLayoutStore.load(prefs)) }
    var pageIndex by remember { mutableIntStateOf(0) }
    var selection by remember { mutableStateOf<KeySlot?>(null) }
    var addTargetRow by remember { mutableStateOf<Int?>(null) }
    var showCreateCustomDialog by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }

    val customKeysById = remember(layout.customKeys) {
        layout.customKeys.associateBy { it.id }
    }

    fun persist(newLayout: TerminalKeyboardLayout) {
        val usedIds = newLayout.pages
            .flatMap { page -> page.rows.flatten() }
            .filterIsInstance<TerminalKeyRef.Custom>()
            .map { it.id }
            .toSet()
        val cleaned = newLayout.copy(
            customKeys = newLayout.customKeys.filter { it.id in usedIds },
        )
        layout = cleaned
        TerminalKeyboardLayoutStore.save(prefs, cleaned)
        selection = null
    }

    fun mutablePages(): MutableList<MutableList<MutableList<TerminalKeyRef>>> =
        layout.pages.map { page ->
            page.rows.map { row -> row.toMutableList() }.toMutableList()
        }.toMutableList()

    fun persistPages(pages: List<List<List<TerminalKeyRef>>>) {
        persist(
            layout.copy(
                pages = pages.map { rows ->
                    TerminalKeyboardPage(rows.map { it.toList() })
                },
            ),
        )
    }

    fun mutatePage(slotPage: Int, mutation: (MutableList<MutableList<TerminalKeyRef>>) -> Unit) {
        val pages = mutablePages()
        mutation(pages[slotPage])
        persistPages(pages)
    }

    fun swapOrMove(target: KeySlot) {
        val selected = selection ?: return
        if (selected == target) {
            selection = null
            return
        }
        val pages = mutablePages()
        val sourceRow = pages[selected.page][selected.row]
        val key = sourceRow.removeAt(selected.index)
        val targetRow = pages[target.page][target.row]
        val adjustedIndex = if (selected.page == target.page &&
            selected.row == target.row &&
            selected.index < target.index
        ) {
            target.index - 1
        } else {
            target.index
        }
        if (adjustedIndex < targetRow.size) {
            val displaced = targetRow[adjustedIndex]
            targetRow[adjustedIndex] = key
            sourceRow.add(selected.index.coerceAtMost(sourceRow.size), displaced)
        } else {
            targetRow.add(key)
        }
        persistPages(pages)
    }

    fun moveToEndOfRow(targetPage: Int, targetRow: Int) {
        val selected = selection ?: return
        val pages = mutablePages()
        val key = pages[selected.page][selected.row].removeAt(selected.index)
        pages[targetPage][targetRow].add(key)
        persistPages(pages)
    }

    fun appendKey(key: TerminalKeyRef, targetPage: Int, targetRow: Int) {
        val pages = mutablePages()
        pages[targetPage][targetRow].add(key)
        persistPages(pages)
    }

    fun appendCustomKey(label: String, action: CustomTerminalKeyAction) {
        val custom = CustomTerminalKey(
            id = UUID.randomUUID().toString(),
            label = label,
            action = action,
        )
        val pages = mutablePages()
        val lastPage = pages.lastIndex
        val lastRow = pages[lastPage].lastIndex
        pages[lastPage][lastRow].add(TerminalKeyRef.Custom(custom.id))
        persist(
            layout.copy(
                pages = pages.map { rows ->
                    TerminalKeyboardPage(rows.map { it.toList() })
                },
                customKeys = layout.customKeys + custom,
            ),
        )
        pageIndex = lastPage
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            AppBarWithReset(
                onNavigateBack = onNavigateBack,
                onReset = { showResetDialog = true },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Text(
                text = stringResource(R.string.pref_keyboard_layout_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                TextButton(
                    enabled = pageIndex > 0,
                    onClick = {
                        pageIndex--
                        selection = null
                    },
                ) {
                    Text(stringResource(R.string.keyboard_layout_previous_page))
                }
                Text(
                    text = stringResource(
                        R.string.keyboard_layout_page_format,
                        pageIndex + 1,
                        layout.pageCount,
                    ),
                    style = MaterialTheme.typography.titleSmall,
                )
                TextButton(
                    enabled = pageIndex < layout.pageCount - 1,
                    onClick = {
                        pageIndex++
                        selection = null
                    },
                ) {
                    Text(stringResource(R.string.keyboard_layout_next_page))
                }
            }

            val page = layout.pages[pageIndex]
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height((EDITOR_KEY_HEIGHT_DP * TerminalKeyboardPage.ROW_COUNT).dp),
            ) {
                page.rows.take(TerminalKeyboardPage.ROW_COUNT).forEachIndexed { rowIndex, row ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(EDITOR_KEY_HEIGHT_DP.dp),
                    ) {
                        row.forEachIndexed { keyIndex, ref ->
                            val slot = KeySlot(pageIndex, rowIndex, keyIndex)
                            val customLabel = (ref as? TerminalKeyRef.Custom)
                                ?.let { customKeysById[it.id]?.label }
                            EditorKey(
                                ref = ref,
                                customLabel = customLabel,
                                selected = selection == slot,
                                onClick = {
                                    val current = selection
                                    selection = when {
                                        current == null -> slot
                                        current == slot -> null
                                        else -> {
                                            swapOrMove(slot)
                                            null
                                        }
                                    }
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        AddSlot(
                            modifier = Modifier.weight(1f),
                            onClick = {
                                if (selection != null) {
                                    moveToEndOfRow(pageIndex, rowIndex)
                                } else {
                                    addTargetRow = rowIndex
                                }
                            },
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TextButton(
                    enabled = selection != null,
                    onClick = {
                        val selected = selection ?: return@TextButton
                        mutatePage(selected.page) { rows ->
                            rows[selected.row].removeAt(selected.index)
                        }
                    },
                ) {
                    Text(stringResource(R.string.keyboard_layout_remove_key))
                }
                TextButton(
                    enabled = layout.pageCount < TerminalKeyboardLayoutStore.MAX_PAGES,
                    onClick = {
                        val newPage = TerminalKeyboardPage(
                            List(TerminalKeyboardPage.ROW_COUNT) { emptyList() },
                        )
                        persist(layout.copy(pages = layout.pages + newPage))
                        pageIndex = layout.pageCount - 1
                    },
                ) {
                    Text(stringResource(R.string.keyboard_layout_add_page))
                }
                TextButton(
                    enabled = layout.pageCount > 1,
                    onClick = {
                        persist(
                            layout.copy(
                                pages = layout.pages.filterIndexed { index, _ -> index != pageIndex },
                            ),
                        )
                        pageIndex = pageIndex.coerceAtMost(layout.pageCount - 1)
                    },
                ) {
                    Text(stringResource(R.string.keyboard_layout_delete_page))
                }
            }
        }
    }

    addTargetRow?.let { rowIndex ->
        AddKeyDialog(
            placedKeys = layout.pages
                .flatMap { page -> page.rows.flatten() }
                .filterIsInstance<TerminalKeyRef.BuiltIn>()
                .map { it.id }
                .toSet(),
            onDismiss = { addTargetRow = null },
            onCreateCustomKey = {
                addTargetRow = null
                showCreateCustomDialog = true
            },
            onKeySelected = { key ->
                appendKey(TerminalKeyRef.BuiltIn(key), pageIndex, rowIndex)
                addTargetRow = null
            },
        )
    }

    if (showCreateCustomDialog) {
        CreateCustomKeyDialog(
            onDismiss = { showCreateCustomDialog = false },
            onCreate = { label, action ->
                appendCustomKey(label, action)
                showCreateCustomDialog = false
            },
        )
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text(stringResource(R.string.keyboard_layout_reset_title)) },
            text = { Text(stringResource(R.string.keyboard_layout_reset_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        persist(TerminalKeyboardLayoutStore.defaultLayout())
                        pageIndex = 0
                        showResetDialog = false
                    },
                ) {
                    Text(stringResource(R.string.keyboard_layout_reset))
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text(stringResource(R.string.button_cancel))
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppBarWithReset(
    onNavigateBack: () -> Unit,
    onReset: () -> Unit,
) {
    TopAppBar(
        title = { Text(stringResource(R.string.keyboard_layout_editor_title)) },
        navigationIcon = {
            IconButton(onClick = onNavigateBack) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.button_navigate_up),
                )
            }
        },
        actions = {
            TextButton(onClick = onReset) {
                Text(stringResource(R.string.keyboard_layout_reset))
            }
        },
    )
}

@Composable
private fun EditorKey(
    ref: TerminalKeyRef,
    customLabel: String?,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val builtIn = (ref as? TerminalKeyRef.BuiltIn)?.id
    val description = builtIn?.let { terminalKeyDescription(it) }
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxSize(),
        shape = RectangleShape,
        border = BorderStroke(
            2.dp,
            if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outline
            },
        ),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surface
        },
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            val text = if (builtIn != null) terminalKeyText(builtIn) else customLabel
            val icon = builtIn?.let { terminalKeyIcon(it) }
            if (text != null) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelSmall,
                    textAlign = TextAlign.Center,
                )
            } else if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = description,
                    modifier = Modifier.size(EDITOR_KEY_CONTENT_SIZE_DP.dp),
                )
            }
        }
    }
}

@Composable
private fun AddSlot(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxSize(),
        shape = RectangleShape,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Icon(
                Icons.Default.Add,
                contentDescription = stringResource(R.string.keyboard_layout_add_key),
                modifier = Modifier.size(EDITOR_KEY_CONTENT_SIZE_DP.dp),
            )
        }
    }
}

@Composable
private fun AddKeyDialog(
    placedKeys: Set<TerminalKeyId>,
    onDismiss: () -> Unit,
    onCreateCustomKey: () -> Unit,
    onKeySelected: (TerminalKeyId) -> Unit,
) {
    val available = TerminalKeyId.entries.filterNot {
        it in placedKeys || it in FUNCTION_KEY_IDS
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.keyboard_layout_choose_key)) },
        text = {
            LazyColumn(modifier = Modifier.height(320.dp)) {
                item {
                    TextButton(onClick = onCreateCustomKey) {
                        Text(stringResource(R.string.custom_key_create))
                    }
                }
                items(available) { key ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onKeySelected(key) }
                            .padding(vertical = 12.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val text = terminalKeyText(key)
                        val icon = terminalKeyIcon(key)
                        if (text != null) {
                            Text(text = text)
                        } else if (icon != null) {
                            Icon(
                                imageVector = icon,
                                contentDescription = terminalKeyDescription(key),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.button_close))
            }
        },
    )
}

@Composable
private fun CreateCustomKeyDialog(
    onDismiss: () -> Unit,
    onCreate: (String, CustomTerminalKeyAction) -> Unit,
) {
    var label by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(CustomKeyType.COMBO) }
    var text by remember { mutableStateOf("") }
    var character by remember { mutableStateOf("") }
    var ctrl by remember { mutableStateOf(false) }
    var alt by remember { mutableStateOf(false) }
    var shift by remember { mutableStateOf(false) }
    var specialKey by remember { mutableStateOf<Int?>(null) }
    var showSpecialMenu by remember { mutableStateOf(false) }

    val isValid = label.isNotBlank() && when (type) {
        CustomKeyType.TEXT -> text.isNotEmpty()
        CustomKeyType.COMBO -> character.length == 1 || specialKey != null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.custom_key_create)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text(stringResource(R.string.custom_key_label)) },
                    singleLine = true,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = type == CustomKeyType.COMBO,
                        onClick = { type = CustomKeyType.COMBO },
                        label = { Text(stringResource(R.string.custom_key_type_combo)) },
                    )
                    FilterChip(
                        selected = type == CustomKeyType.TEXT,
                        onClick = { type = CustomKeyType.TEXT },
                        label = { Text(stringResource(R.string.custom_key_type_text)) },
                    )
                }
                if (type == CustomKeyType.TEXT) {
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it },
                        label = { Text(stringResource(R.string.custom_key_text)) },
                        singleLine = true,
                    )
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = ctrl,
                            onClick = { ctrl = !ctrl },
                            label = { Text(stringResource(R.string.button_key_ctrl)) },
                        )
                        FilterChip(
                            selected = alt,
                            onClick = { alt = !alt },
                            label = { Text(stringResource(R.string.button_key_alt)) },
                        )
                        FilterChip(
                            selected = shift,
                            onClick = { shift = !shift },
                            label = { Text("Shift") },
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = character,
                            onValueChange = {
                                if (it.length <= 1) {
                                    character = it
                                    if (it.isNotEmpty()) specialKey = null
                                }
                            },
                            label = { Text(stringResource(R.string.custom_key_character)) },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        Box {
                            OutlinedButton(onClick = { showSpecialMenu = true }) {
                                Text(
                                    text = specialKey?.let { specialKeyLabel(it) }
                                        ?: stringResource(R.string.custom_key_special_none),
                                )
                            }
                            DropdownMenu(
                                expanded = showSpecialMenu,
                                onDismissRequest = { showSpecialMenu = false },
                            ) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.custom_key_special_none)) },
                                    onClick = {
                                        specialKey = null
                                        showSpecialMenu = false
                                    },
                                )
                                SPECIAL_KEYS.forEach { option ->
                                    DropdownMenuItem(
                                        text = { Text(option.label) },
                                        onClick = {
                                            specialKey = option.key
                                            character = ""
                                            showSpecialMenu = false
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = isValid,
                onClick = {
                    val action = if (type == CustomKeyType.TEXT) {
                        CustomTerminalKeyAction.Text(text)
                    } else {
                        CustomTerminalKeyAction.Combo(
                            ctrl = ctrl,
                            alt = alt,
                            shift = shift,
                            character = character.takeIf { it.isNotEmpty() },
                            specialKey = specialKey,
                        )
                    }
                    onCreate(label.trim(), action)
                },
            ) {
                Text(stringResource(R.string.custom_key_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.button_cancel))
            }
        },
    )
}

private data class SpecialKeyOption(val key: Int, val label: String)

/** Function keys only exist on the FN overlay, so they are not placeable keys. */
private val FUNCTION_KEY_IDS = setOf(
    TerminalKeyId.F1,
    TerminalKeyId.F2,
    TerminalKeyId.F3,
    TerminalKeyId.F4,
    TerminalKeyId.F5,
    TerminalKeyId.F6,
    TerminalKeyId.F7,
    TerminalKeyId.F8,
    TerminalKeyId.F9,
    TerminalKeyId.F10,
    TerminalKeyId.F11,
    TerminalKeyId.F12,
)

private val SPECIAL_KEYS = listOf(
    SpecialKeyOption(VTermKey.ESCAPE, "Esc"),
    SpecialKeyOption(VTermKey.TAB, "Tab"),
    SpecialKeyOption(VTermKey.ENTER, "Enter"),
    SpecialKeyOption(VTermKey.BACKSPACE, "⌫"),
    SpecialKeyOption(VTermKey.UP, "↑"),
    SpecialKeyOption(VTermKey.DOWN, "↓"),
    SpecialKeyOption(VTermKey.LEFT, "←"),
    SpecialKeyOption(VTermKey.RIGHT, "→"),
    SpecialKeyOption(VTermKey.HOME, "Home"),
    SpecialKeyOption(VTermKey.END, "End"),
    SpecialKeyOption(VTermKey.PAGEUP, "PgUp"),
    SpecialKeyOption(VTermKey.PAGEDOWN, "PgDn"),
    SpecialKeyOption(VTermKey.FUNCTION_1, "F1"),
    SpecialKeyOption(VTermKey.FUNCTION_2, "F2"),
    SpecialKeyOption(VTermKey.FUNCTION_3, "F3"),
    SpecialKeyOption(VTermKey.FUNCTION_4, "F4"),
    SpecialKeyOption(VTermKey.FUNCTION_5, "F5"),
    SpecialKeyOption(VTermKey.FUNCTION_6, "F6"),
    SpecialKeyOption(VTermKey.FUNCTION_7, "F7"),
    SpecialKeyOption(VTermKey.FUNCTION_8, "F8"),
    SpecialKeyOption(VTermKey.FUNCTION_9, "F9"),
    SpecialKeyOption(VTermKey.FUNCTION_10, "F10"),
    SpecialKeyOption(VTermKey.FUNCTION_11, "F11"),
    SpecialKeyOption(VTermKey.FUNCTION_12, "F12"),
)

private fun specialKeyLabel(key: Int): String? =
    SPECIAL_KEYS.firstOrNull { it.key == key }?.label

private const val EDITOR_KEY_HEIGHT_DP = 44
private const val EDITOR_KEY_CONTENT_SIZE_DP = 20
