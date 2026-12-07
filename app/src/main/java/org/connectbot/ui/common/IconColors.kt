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

package org.connectbot.ui.common

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import org.connectbot.R
import org.connectbot.util.HostColors

/**
 * Color data for visual identification of hosts/profiles.
 * English names are kept for backward compatibility with old database entries.
 * New entries always store hex values.
 */
data class ColorOption(val englishName: String, val hexValue: String, val localizedName: String)

/**
 * 16 icon colors for visual identification of hosts/profiles.
 * Returns list with English names (for backward compatibility), hex values (for DB storage),
 * and localized names (for UI display).
 *
 * The palette order lives in [HostColors] so the color sort and the picker
 * cannot drift apart.
 */
@Composable
fun getIconColors(): List<ColorOption> = HostColors.ORDER.map { spec ->
    ColorOption(
        englishName = spec.englishName,
        hexValue = spec.hexValue,
        localizedName = stringResource(colorLabelRes(spec.englishName)),
    )
}

@StringRes
private fun colorLabelRes(englishName: String): Int = when (englishName) {
    "Red" -> R.string.color_red
    "Pink" -> R.string.color_pink
    "Purple" -> R.string.color_purple
    "Deep Purple" -> R.string.color_deep_purple
    "Indigo" -> R.string.color_indigo
    "Blue" -> R.string.color_blue
    "Light Blue" -> R.string.color_light_blue
    "Cyan" -> R.string.color_cyan
    "Teal" -> R.string.color_teal
    "Green" -> R.string.color_green
    "Light Green" -> R.string.color_light_green
    "Lime" -> R.string.color_lime
    "Yellow" -> R.string.color_yellow
    "Amber" -> R.string.color_amber
    "Orange" -> R.string.color_orange
    else -> R.string.color_gray
}
