// SPDX-License-Identifier: GPL-3.0-only
package org.myonionfamily.ui

import androidx.compose.runtime.*
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback

internal val LocalHapticsEnabled = staticCompositionLocalOf { true }
@Composable
internal fun rememberAppHaptic(): () -> Unit {
    val enabled by rememberUpdatedState(LocalHapticsEnabled.current)
    val feedback = LocalHapticFeedback.current
    return remember(feedback) { { if (enabled) feedback.performHapticFeedback(HapticFeedbackType.TextHandleMove) } }
}
