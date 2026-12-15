// SPDX-License-Identifier: GPL-3.0-only
package org.myonionfamily.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import org.myonionfamily.R
import org.myonionfamily.model.Relay

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AddRelayDialog(
    state: HomeState,
    query: String,
    family: Boolean,
    onQueryChange: (String) -> Unit,
    onFamilyChange: (Boolean) -> Unit,
    onSearch: () -> Unit,
    onSelect: (Relay) -> Unit,
    onConfirmFamily: () -> Unit,
    onDismiss: () -> Unit
) {
    val keyboard = LocalSoftwareKeyboardController.current
    val listState = rememberLazyListState()
    LaunchedEffect(state.familyPreview) { listState.scrollToItem(0) }
    val search = { if (!state.busy) { keyboard?.hide(); onSearch() } }
    Dialog(onDismissRequest = { if (!state.busy) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.padding(horizontal = Spacing.large, vertical = Spacing.extraLarge)
                .widthIn(max = 560.dp).fillMaxWidth()) {
            Column(Modifier.heightIn(max = 640.dp)) {
                Text(stringResource(R.string.add_node_family), style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(start = Spacing.extraLarge, end = Spacing.extraLarge,
                        top = Spacing.extraLarge, bottom = Spacing.large))
                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f, fill = false).fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = Spacing.extraLarge, vertical = Spacing.small),
                    verticalArrangement = Arrangement.spacedBy(Spacing.large)
                ) {
                    if (!state.familyPreview) {
                        item {
                            Text(stringResource(if (family) R.string.family_intro else R.string.node_intro),
                                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        item {
                            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                                SegmentedButton(selected = !family, onClick = { onFamilyChange(false) }, enabled = !state.busy,
                                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)) {
                                    Text(stringResource(R.string.node))
                                }
                                SegmentedButton(selected = family, onClick = { onFamilyChange(true) }, enabled = !state.busy,
                                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)) {
                                    Text(stringResource(R.string.family))
                                }
                            }
                        }
                        item {
                            OutlinedTextField(value = query, onValueChange = onQueryChange,
                                modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium,
                                label = { Text(stringResource(R.string.nickname_fingerprint)) },
                                supportingText = { Text(stringResource(R.string.search_hint)) },
                                singleLine = true, enabled = !state.busy, isError = state.notice == Notice.INVALID,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = { search() }))
                        }
                        item {
                            Button(onClick = search, enabled = !state.busy, shape = MaterialTheme.shapes.medium,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                                Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(Spacing.small))
                                Text(stringResource(R.string.search))
                            }
                        }
                    } else item {
                        Text(stringResource(R.string.family_import_hint), style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (state.busy) item { LoadingIndicator() }
                    if (state.notice != Notice.NONE) item { NoticePanel(state.notice) }
                    if (state.candidates.isNotEmpty()) item {
                        Text(stringResource(if (state.familyPreview) R.string.family_preview else R.string.search_results),
                            style = MaterialTheme.typography.titleSmall)
                    }
                    items(state.candidates, key = { it.fingerprint }) { relay ->
                        CandidateCard(relay, state.familyPreview, family, state.busy, onSelect)
                    }
                }
                FlowRow(Modifier.fillMaxWidth().padding(Spacing.large),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.small, Alignment.End),
                    verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
                    TextButton(onClick = onDismiss, enabled = !state.busy) { Text(stringResource(R.string.cancel)) }
                    if (state.familyPreview) {
                        Button(onClick = onConfirmFamily, enabled = !state.busy) { Text(stringResource(R.string.add_family)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun CandidateCard(relay: Relay, preview: Boolean, family: Boolean, busy: Boolean, onSelect: (Relay) -> Unit) {
    OutlinedCard(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(Spacing.large), verticalArrangement = Arrangement.spacedBy(Spacing.small)) {
            Text(relay.nickname, style = MaterialTheme.typography.titleMedium)
            SelectionContainer {
                Text(relay.fingerprint, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (!preview) TextButton(onClick = { onSelect(relay) }, enabled = !busy) {
                Text(stringResource(if (family) R.string.preview_family else R.string.add_node))
            }
        }
    }
}
