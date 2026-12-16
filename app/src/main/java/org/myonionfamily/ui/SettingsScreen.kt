// SPDX-License-Identifier: GPL-3.0-only
package org.myonionfamily.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.myonionfamily.BuildConfig
import org.myonionfamily.R
import org.myonionfamily.model.*
import org.myonionfamily.monitor.*
import java.time.Instant

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingsScreen(model: HomeViewModel, onBack: () -> Unit) {
    val preferences by model.preferences.collectAsStateWithLifecycle()
    val error by model.preferencesError.collectAsStateWithLifecycle()
    val home by model.state.collectAsStateWithLifecycle()
    val status by model.monitorStatus.collectAsStateWithLifecycle()
    val monitorStorageFault by model.monitorStorageFault.collectAsStateWithLifecycle()
    val monitorReadError by model.monitorReadError.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var permitted by remember { mutableStateOf(model.notificationsAllowed()) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) permitted = model.notificationsAllowed() }
        lifecycle.addObserver(observer); onDispose { lifecycle.removeObserver(observer) }
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { permitted = model.notificationsAllowed() }
    val requestPermission = {
        if (Build.VERSION.SDK_INT >= 33) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        else context.openNotificationSettings()
    }
    SettingsContent(preferences.value, preferences.ready, preferences.failed, error, home.nodes, status, permitted,
        onBack = onBack, onChange = model::updatePreferences, onRetry = model::retryPreferences,
        onPermission = requestPermission, onSystemNotifications = context::openNotificationSettings,
        monitorFault = monitorStorageFault || monitorReadError)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingsContent(preferences: AppPreferences, ready: Boolean, failed: Boolean, saveError: Boolean,
    nodes: List<Relay>, status: MonitorLedger, permitted: Boolean, onBack: () -> Unit,
    onChange: ((AppPreferences) -> AppPreferences) -> Unit, onRetry: () -> Unit,
    onPermission: () -> Unit, onSystemNotifications: () -> Unit, monitorFault: Boolean = false) {
    var aliases by rememberSaveable { mutableStateOf(false) }
    var document by rememberSaveable { mutableStateOf<LocalDocument?>(null) }
    var privacy by rememberSaveable { mutableStateOf(false) }
    var linkFailed by remember { mutableStateOf(false) }
    val context = LocalContext.current
    if (aliases) { AliasScreen(nodes, preferences, saveError, onChange, onBack = { aliases = false }); return }
    if (document != null || privacy) {
        DocumentScreen(document, privacy, onBack = { document = null; privacy = false }); return
    }
    Scaffold(topBar = { TopAppBar(title = { Text(stringResource(R.string.settings)) }, navigationIcon = {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) }
    }) }) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(Spacing.large),
            verticalArrangement = Arrangement.spacedBy(Spacing.medium)) {
            if (!ready && !failed) item { LoadingIndicator() }
            if (failed) item { Text(stringResource(R.string.preferences_failed)); TextButton(onClick = onRetry) { Text(stringResource(R.string.retry)) } }
            if (saveError) item { Text(stringResource(R.string.preferences_save_failed), color = MaterialTheme.colorScheme.error) }
            item { SettingsHeading(R.string.appearance) }
            item { ChoiceSetting(stringResource(R.string.theme), preferences.theme, AppTheme.entries.toList(), ready,
                label = { stringResource(when (it) { AppTheme.SYSTEM -> R.string.theme_system; AppTheme.LIGHT -> R.string.theme_light; AppTheme.DARK -> R.string.theme_dark }) },
                onSelect = { value -> onChange { it.copy(theme = value) } }) }
            item { ChoiceSetting(stringResource(R.string.language), preferences.language, AppLanguage.entries.toList(), ready,
                label = { stringResource(when (it) { AppLanguage.SYSTEM -> R.string.language_system; AppLanguage.ENGLISH -> R.string.language_english; AppLanguage.ITALIAN -> R.string.language_italian }) },
                onSelect = { value -> onChange { it.copy(language = value) } }) }
            item { SettingsHeading(R.string.monitoring) }
            item { ToggleSetting(R.string.refresh_open, R.string.refresh_open_hint, preferences.refreshOnOpen, ready) { value -> onChange { it.copy(refreshOnOpen = value) } } }
            item { ToggleSetting(R.string.background_monitoring, R.string.background_hint, preferences.background, ready) { value -> onChange { it.copy(background = value) } } }
            item { ChoiceSetting(stringResource(R.string.frequency), preferences.frequencyHours, AppPreferences.FREQUENCIES, ready && preferences.background,
                label = { stringResource(R.string.frequency_hours, it) }, onSelect = { value -> onChange { it.copy(frequencyHours = value) } })
                SettingsHint(R.string.frequency_hint) }
            item { ToggleSetting(R.string.wifi_only, R.string.wifi_hint, preferences.wifiOnly, ready) { value -> onChange { it.copy(wifiOnly = value) } } }
            item {
                SettingsHint(if (monitorFault) R.string.monitor_checkpoint_error else when (status.outcome) {
                    MonitorOutcome.NEVER -> R.string.monitor_never; MonitorOutcome.SUCCESS -> R.string.monitor_success
                    MonitorOutcome.NETWORK_ERROR -> R.string.monitor_network_error; MonitorOutcome.STORAGE_ERROR -> R.string.monitor_storage_error
                })
                if (status.attemptedAt > 0) SummaryValue(stringResource(R.string.last_attempt), timeText(Instant.ofEpochMilli(status.attemptedAt)))
                if (status.succeededAt > 0) SummaryValue(stringResource(R.string.last_success), timeText(Instant.ofEpochMilli(status.succeededAt)))
            }
            item { SettingsHeading(R.string.notifications); SettingsHint(R.string.notification_hint) }
            if (!permitted) item {
                SettingsHint(R.string.notifications_blocked)
                TextButton(onClick = onPermission) { Text(stringResource(R.string.notification_access)) }
                TextButton(onClick = onSystemNotifications) { Text(stringResource(R.string.notification_system_settings)) }
            }
            items(AlertKind.entries) { kind -> ToggleSetting(alertLabel(kind), null, kind in preferences.alerts, ready) { enabled ->
                onChange { it.copy(alerts = if (enabled) it.alerts + kind else it.alerts - kind) }
                if (enabled && !permitted) onPermission()
            } }
            item { ChoiceSetting(stringResource(R.string.weight_threshold), preferences.weightDropPercent, AppPreferences.THRESHOLDS,
                ready && AlertKind.WEIGHT in preferences.alerts, label = { stringResource(R.string.threshold_value, it) },
                onSelect = { value -> onChange { it.copy(weightDropPercent = value) } }) }
            item { SettingsHeading(R.string.personalization) }
            item { SettingsAction(R.string.aliases, enabled = ready) { aliases = true } }
            item { ChoiceSetting(stringResource(R.string.sorting), preferences.order, RelayOrder.entries.toList(), ready,
                label = { stringResource(when (it) { RelayOrder.ADDED -> R.string.sort_added; RelayOrder.NAME -> R.string.sort_name; RelayOrder.STATUS -> R.string.sort_status; RelayOrder.WEIGHT -> R.string.sort_weight }) },
                onSelect = { value -> onChange { it.copy(order = value) } }) }
            item { ToggleSetting(R.string.haptics, R.string.haptics_hint, preferences.haptics, ready) { value -> onChange { it.copy(haptics = value) } } }
            item { SettingsHeading(R.string.about); Text(stringResource(R.string.app_version, BuildConfig.VERSION_NAME)) }
            item { SettingsAction(R.string.gpl_license) { document = LocalDocument.GPL } }
            item { SettingsAction(R.string.dependency_licenses) { document = LocalDocument.DEPENDENCIES } }
            item { SettingsAction(R.string.apache_license) { document = LocalDocument.APACHE } }
            item { SettingsAction(R.string.mpl_license) { document = LocalDocument.MPL } }
            item { SettingsAction(R.string.public_suffix_notice) { document = LocalDocument.NOTICE } }
            item { SettingsAction(R.string.privacy_policy) { privacy = true } }
            items(ProjectLink.entries) { link -> SettingsAction(when (link) {
                ProjectLink.REPOSITORY -> R.string.github_repository; ProjectLink.BUGS -> R.string.report_bug; ProjectLink.TRANSLATIONS -> R.string.contribute_translations
            }) { linkFailed = !context.openProjectLink(link) } }
            if (linkFailed) item { Text(stringResource(R.string.open_link_failed)) }
        }
    }
}

internal fun alertLabel(kind: AlertKind) = when (kind) {
    AlertKind.OFFLINE -> R.string.notify_offline; AlertKind.ONLINE -> R.string.notify_online
    AlertKind.VERSION -> R.string.notify_version; AlertKind.FLAGS -> R.string.notify_flags; AlertKind.WEIGHT -> R.string.notify_weight
}
@Composable private fun SettingsHeading(label: Int) {
    Text(stringResource(label), Modifier.padding(top = Spacing.large), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
}
@Composable private fun SettingsHint(label: Int) {
    Text(stringResource(label), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
@Composable private fun ToggleSetting(title: Int, hint: Int?, checked: Boolean, enabled: Boolean, onChecked: (Boolean) -> Unit) {
    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Row(Modifier.fillMaxWidth().toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onChecked)
            .padding(Spacing.large), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.medium)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.tiny)) {
                Text(stringResource(title), style = MaterialTheme.typography.bodyLarge)
                if (hint != null) SettingsHint(hint)
            }
            Switch(checked, onCheckedChange = null, enabled = enabled, modifier = Modifier.heightIn(min = 48.dp))
        }
    }
}
@Composable private fun SettingsAction(label: Int, enabled: Boolean = true, onClick: () -> Unit) {
    TextButton(onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth()) { Text(stringResource(label)) }
}
@Composable private fun <T> ChoiceSetting(title: String, selected: T, choices: List<T>, enabled: Boolean,
    label: @Composable (T) -> String, onSelect: (T) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth().alpha(if (enabled) 1f else 0.45f).clickable(enabled = enabled) { open = true }) {
        Column(Modifier.padding(Spacing.large), verticalArrangement = Arrangement.spacedBy(Spacing.tiny)) {
            Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(label(selected), style = MaterialTheme.typography.bodyLarge)
        }
    }
    if (open) AlertDialog(onDismissRequest = { open = false }, title = { Text(title) }, text = {
        Column { choices.forEach { choice -> Row(Modifier.fillMaxWidth().selectable(selected = selected == choice, role = Role.RadioButton,
            onClick = { onSelect(choice); open = false }),
            verticalAlignment = Alignment.CenterVertically) {
            RadioButton(selected == choice, onClick = null, modifier = Modifier.size(48.dp))
            Text(label(choice), Modifier.padding(Spacing.small))
        } } }
    }, confirmButton = {}, dismissButton = { TextButton(onClick = { open = false }) { Text(stringResource(R.string.cancel)) } })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AliasScreen(nodes: List<Relay>, preferences: AppPreferences, saveError: Boolean, onChange: ((AppPreferences) -> AppPreferences) -> Unit, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    var editing by remember { mutableStateOf<Relay?>(null) }
    var alias by rememberSaveable { mutableStateOf("") }
    Scaffold(topBar = { TopAppBar(title = { Text(stringResource(R.string.aliases)) }, navigationIcon = {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) }
    }) }) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(Spacing.large),
            verticalArrangement = Arrangement.spacedBy(Spacing.large)) {
            item { SettingsHint(R.string.aliases_hint) }
            if (saveError) item { Text(stringResource(R.string.preferences_save_failed), color = MaterialTheme.colorScheme.error) }
            if (nodes.isEmpty()) item { Text(stringResource(R.string.empty_nodes)) }
            items(nodes, key = { it.fingerprint }) { relay ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(preferences.displayName(relay), style = MaterialTheme.typography.titleMedium)
                        Text(relay.nickname, style = MaterialTheme.typography.bodyMedium)
                        Text(stringResource(R.string.identity_hint, identityPrefix(relay, nodes)), style = MaterialTheme.typography.labelSmall)
                    }
                    IconButton(onClick = { editing = relay; alias = preferences.aliases[relay.fingerprint].orEmpty() }) {
                        Icon(Icons.Default.Edit, stringResource(R.string.edit_alias, preferences.displayName(relay)))
                    }
                }
            }
        }
    }
    editing?.let { relay -> AlertDialog(onDismissRequest = { editing = null }, title = { Text(stringResource(R.string.alias)) },
        text = { OutlinedTextField(alias, onValueChange = { alias = it }, singleLine = true,
            label = { Text(relay.nickname) }, supportingText = { Text(stringResource(R.string.alias_limit)) },
            isError = alias.trim().length > 40 || alias.any { it.isISOControl() }) },
        confirmButton = { TextButton(onClick = { onChange { it.withAlias(relay.fingerprint, alias) }; editing = null },
            enabled = alias.trim().length <= 40 && alias.none { it.isISOControl() }) { Text(stringResource(R.string.save)) } },
        dismissButton = { TextButton(onClick = { editing = null }) { Text(stringResource(R.string.cancel)) } }) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DocumentScreen(document: LocalDocument?, privacy: Boolean, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    var content by remember(document) { mutableStateOf<String?>(null) }
    var failed by remember(document) { mutableStateOf(false) }
    LaunchedEffect(document) {
        if (document != null) try { content = withContext(Dispatchers.IO) { context.assets.open(document.path).bufferedReader().use { it.readText() } } }
        catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (_: Exception) { failed = true }
    }
    Scaffold(topBar = { TopAppBar(title = { Text(stringResource(if (privacy) R.string.privacy_policy else R.string.about)) }, navigationIcon = {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) }
    }) }) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(Spacing.large)) {
            item { if (privacy) Text(stringResource(R.string.privacy_text))
                else if (failed) Text(stringResource(R.string.document_failed))
                else if (content == null) LoadingIndicator()
                else SelectionContainer { Text(requireNotNull(content), style = MaterialTheme.typography.bodySmall) }
            }
        }
    }
}
