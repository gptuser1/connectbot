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

import org.assertj.core.api.Assertions.assertThat
import org.junit.Test

class HostColorsTest {
    @Test
    fun rank_followsPaletteOrder() {
        assertThat(HostColors.rank("#F44336")).isEqualTo(0)
        assertThat(HostColors.rank("#E91E63")).isEqualTo(1)
        assertThat(HostColors.rank("#9E9E9E")).isEqualTo(HostColors.ORDER.lastIndex)
    }

    @Test
    fun rank_mapsLegacyNamesToTheirPaletteSlot() {
        assertThat(HostColors.rank("red")).isEqualTo(HostColors.rank("#F44336"))
        assertThat(HostColors.rank("green")).isEqualTo(HostColors.rank("#4CAF50"))
        assertThat(HostColors.rank("blue")).isEqualTo(HostColors.rank("#2196F3"))
        assertThat(HostColors.rank("gray")).isEqualTo(HostColors.rank("#9E9E9E"))
    }

    @Test
    fun rank_ignoresHexCase() {
        assertThat(HostColors.rank("#f44336")).isEqualTo(0)
    }

    @Test
    fun rank_putsUnsetAndUnknownLast() {
        assertThat(HostColors.rank(null)).isEqualTo(Int.MAX_VALUE)
        assertThat(HostColors.rank("")).isEqualTo(Int.MAX_VALUE)

        val unknown = HostColors.rank("#123456")
        assertThat(unknown).isGreaterThan(HostColors.ORDER.lastIndex)
        assertThat(unknown).isLessThan(Int.MAX_VALUE)
    }
}
