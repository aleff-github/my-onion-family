// SPDX-License-Identifier: GPL-3.0-only
package org.myonionfamily.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import org.myonionfamily.R

/** A non-interactive badge: status and flags should not look like selectable filters. */
@Composable
internal fun InfoBadge(
    text: String,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    contentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant
) {
    Surface(modifier.semantics(mergeDescendants = true) {}, shape = CircleShape,
        color = containerColor, contentColor = contentColor) {
        Text(text, style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = Spacing.medium, vertical = Spacing.tiny))
    }
}

@Composable
internal fun LoadingIndicator() {
    val description = stringResource(R.string.loading)
    LinearProgressIndicator(Modifier.fillMaxWidth().semantics { contentDescription = description })
}

@Composable
internal fun NoticePanel(notice: Notice) {
    val id = when (notice) {
        Notice.NONE -> return
        Notice.INVALID -> R.string.invalid
        Notice.FAILED -> R.string.failed
        Notice.EMPTY -> R.string.no_results
        Notice.TRUNCATED -> R.string.truncated
        Notice.STORAGE -> R.string.storage_error
        Notice.SAVE_FAILED -> R.string.save_error
    }
    val isError = notice != Notice.EMPTY && notice != Notice.TRUNCATED
    Surface(
        modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
        shape = MaterialTheme.shapes.medium,
        color = if (isError) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer,
        contentColor = if (isError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSecondaryContainer
    ) {
        Row(Modifier.padding(Spacing.large), horizontalArrangement = Arrangement.spacedBy(Spacing.medium),
            verticalAlignment = Alignment.Top) {
            Icon(Icons.Outlined.Info, contentDescription = null, modifier = Modifier.size(20.dp))
            Text(stringResource(id), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        }
    }
}
