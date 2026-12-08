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

package org.connectbot

import org.connectbot.ui.components.CustomTerminalKey
import org.connectbot.ui.components.CustomTerminalKeyAction
import org.connectbot.ui.components.TerminalKeyId
import org.connectbot.ui.components.TerminalKeyRef
import org.connectbot.ui.components.TerminalKeyboardLayoutStore
import org.connectbot.ui.components.TerminalKeyboardPage
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class TerminalKeyboardLayoutTest {
    @Test
    fun defaultLayout_hasTwoRowsPerPageAndFunctionKeyPage() {
        val layout = TerminalKeyboardLayoutStore.defaultLayout()

        assertEquals(2, layout.pageCount)
        layout.pages.forEach { page ->
            assertEquals(TerminalKeyboardPage.ROW_COUNT, page.rows.size)
        }
        assertEquals(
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
            layout.pages[0].rows[0],
        )
        assertEquals(
            TerminalKeyRef.BuiltIn(TerminalKeyId.F1),
            layout.pages[1].rows[0].first(),
        )
    }

    @Test
    fun serializeAndParse_preservesCustomLayoutAndCustomKeys() {
        val layout = TerminalKeyboardLayoutStore.defaultLayout()
        val customKey = CustomTerminalKey(
            id = "custom-1",
            label = "CLR",
            action = CustomTerminalKeyAction.Combo(ctrl = true, character = "l"),
        )
        val custom = layout.copy(
            pages = listOf(
                layout.pages[0].copy(
                    rows = listOf(
                        listOf(
                            TerminalKeyRef.BuiltIn(TerminalKeyId.FN),
                            TerminalKeyRef.BuiltIn(TerminalKeyId.ESC),
                        ),
                        listOf(
                            TerminalKeyRef.BuiltIn(TerminalKeyId.KEYBOARD),
                            TerminalKeyRef.Custom("custom-1"),
                        ),
                    ),
                ),
            ),
            customKeys = listOf(customKey),
        )

        val parsed = TerminalKeyboardLayoutStore.parse(
            TerminalKeyboardLayoutStore.serialize(custom),
        )

        assertEquals(custom, parsed)
    }

    @Test
    fun parse_dropsCustomKeyWithoutDefinition() {
        val raw = """
            {"version":2,"pages":[[["C:missing"],[]]],"customKeys":[]}
        """.trimIndent()

        val layout = TerminalKeyboardLayoutStore.parse(raw)

        assertEquals(1, layout.pageCount)
        assertEquals(emptyList<TerminalKeyRef>(), layout.pages[0].rows[0])
        assertEquals(emptyList<CustomTerminalKey>(), layout.customKeys)
    }

    @Test
    fun parse_invalidValueFallsBackToDefault() {
        assertEquals(
            TerminalKeyboardLayoutStore.defaultLayout(),
            TerminalKeyboardLayoutStore.parse("not a layout"),
        )
    }

    @Test
    fun parse_dropsUnknownAndDuplicateKeys() {
        val raw = """
            {"version":1,"pages":[[["ESC","NOPE","ESC"],["TAB"]]]}
        """.trimIndent()

        val layout = TerminalKeyboardLayoutStore.parse(raw)

        assertEquals(1, layout.pageCount)
        assertEquals(
            listOf(TerminalKeyRef.BuiltIn(TerminalKeyId.ESC)),
            layout.pages[0].rows[0],
        )
        assertEquals(
            listOf(TerminalKeyRef.BuiltIn(TerminalKeyId.TAB)),
            layout.pages[0].rows[1],
        )
    }
}
