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

package org.connectbot.util

/**
 * Host color palette in the exact order the color picker presents it.
 *
 * Sorting by color uses this order so the list matches what users see in the
 * picker. Stored values are either the hex value written by the current editor
 * or a legacy English name from older databases.
 */
object HostColors {
    data class Spec(val englishName: String, val hexValue: String)

    val ORDER: List<Spec> = listOf(
        Spec("Red", "#F44336"),
        Spec("Pink", "#E91E63"),
        Spec("Purple", "#9C27B0"),
        Spec("Deep Purple", "#673AB7"),
        Spec("Indigo", "#3F51B5"),
        Spec("Blue", "#2196F3"),
        Spec("Light Blue", "#03A9F4"),
        Spec("Cyan", "#00BCD4"),
        Spec("Teal", "#009688"),
        Spec("Green", "#4CAF50"),
        Spec("Light Green", "#8BC34A"),
        Spec("Lime", "#CDDC39"),
        Spec("Yellow", "#FFEB3B"),
        Spec("Amber", "#FFC107"),
        Spec("Orange", "#FF9800"),
        Spec("Gray", "#9E9E9E"),
    )

    /** Legacy English names still found in databases created before hex values. */
    private val LEGACY_NAMES: Map<String, String> = mapOf(
        "red" to "#F44336",
        "green" to "#4CAF50",
        "blue" to "#2196F3",
        "gray" to "#9E9E9E",
    )

    private const val RANK_UNKNOWN = Int.MAX_VALUE - 1
    private const val RANK_UNSET = Int.MAX_VALUE

    /**
     * Rank of a stored color value, used to sort hosts in palette order.
     *
     * Unset colors sort last, and values that are not part of the palette sort
     * just before them.
     */
    fun rank(color: String?): Int {
        if (color.isNullOrBlank()) return RANK_UNSET
        val normalized = LEGACY_NAMES[color.lowercase()] ?: color
        val index = ORDER.indexOfFirst { it.hexValue.equals(normalized, ignoreCase = true) }
        return if (index >= 0) index else RANK_UNKNOWN
    }

    /** English name of a palette color, or the raw value when it is unknown. */
    fun englishNameOf(hexValue: String): String =
        ORDER.firstOrNull { it.hexValue.equals(hexValue, ignoreCase = true) }?.englishName ?: hexValue
}
