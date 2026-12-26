/*
 * JustReadMe - modifications to Episteme Reader.
 * Copyright (C) 2026 Mulka
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as
 * published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */
package com.aryan.reader

import android.content.ActivityNotFoundException
import android.content.SharedPreferences
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import com.aryan.reader.cloud.CloudAccounts
import com.aryan.reader.designsystem.VellumShapes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.coroutines.cancellation.CancellationException

private enum class BackupState { OFF, WAITING, RUNNING, OK, ERROR }

/** Full screen backup page: automatic destinations first, manual file backup below. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BackupDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val scope = rememberCoroutineScope()
    var includeBooks by rememberSaveable { mutableStateOf(true) }
    var includeWebClips by rememberSaveable { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var restoreReady by remember { mutableStateOf(false) }

    // Uploads and the Google sign-in happen elsewhere, so follow the stored state.
    var revision by remember { mutableIntStateOf(0) }
    DisposableEffect(Unit) {
        val stores = listOf(CloudAccounts.prefs(appContext), AutoBackup.prefs(appContext))
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> revision++ }
        stores.forEach { it.registerOnSharedPreferenceChangeListener(listener) }
        revision++
        onDispose { stores.forEach { it.unregisterOnSharedPreferenceChangeListener(listener) } }
    }
    val autoTarget = remember(revision) { AutoBackup.target(appContext) }
    val megaEmail = remember(revision) { CloudAccounts.megaEmail(appContext) }
    val driveConnected = remember(revision) { CloudAccounts.driveConnected(appContext) }
    val lastSuccess = remember(revision) { AutoBackup.lastSuccess(appContext) }
    val lastError = remember(revision) { AutoBackup.lastError(appContext) }
    val configured = autoTarget != null || megaEmail != null || driveConnected

    /** Runs one operation at a time and shows what it returns or why it failed. */
    fun perform(block: suspend () -> String?) {
        if (busy) return
        busy = true
        message = null
        scope.launch {
            try {
                message = block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: SecurityException) {
                message = context.getString(R.string.backup_auto_unsupported)
            } catch (e: Exception) {
                message = e.message ?: e.javaClass.simpleName
            } finally {
                busy = false
                revision++
            }
        }
    }

    suspend fun uploadNow(success: Int): String? =
        if (AutoBackup.runNow(appContext)) context.getString(success) else AutoBackup.lastError(appContext)

    val createLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) perform {
            BackupManager.export(appContext, uri, includeBooks, includeWebClips)
            context.getString(R.string.backup_created)
        }
    }
    val openLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) perform {
            BackupManager.stageRestore(appContext, uri)
            restoreReady = true
            null
        }
    }
    val autoLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) perform {
            AutoBackup.enable(appContext, uri)
            uploadNow(R.string.backup_created)
        }
    }

    if (restoreReady) {
        AlertDialog(
            onDismissRequest = {},
            icon = { Icon(Icons.Default.Restore, contentDescription = null) },
            title = { Text(stringResource(R.string.backup_restore_ready_title)) },
            text = { Text(stringResource(R.string.backup_restore_ready_text)) },
            confirmButton = {
                Button(onClick = { BackupManager.restartApp(appContext) }) {
                    Text(stringResource(R.string.backup_restart_now))
                }
            },
        )
        return
    }

    Dialog(
        onDismissRequest = { if (!busy) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        val view = LocalView.current
        val lightBars = MaterialTheme.colorScheme.surface.luminance() > 0.5f
        SideEffect {
            (view.parent as? DialogWindowProvider)?.window?.let { window ->
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = lightBars
                    isAppearanceLightNavigationBars = lightBars
                }
            }
        }
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                Column {
                    TopAppBar(
                        title = { Text(stringResource(R.string.backup_title)) },
                        navigationIcon = {
                            IconButton(enabled = !busy, onClick = onDismiss) {
                                Icon(Icons.Default.Close, stringResource(R.string.web_import_close))
                            }
                        },
                    )
                    Box(Modifier.fillMaxWidth().height(4.dp)) {
                        androidx.compose.animation.AnimatedVisibility(visible = busy, enter = fadeIn(), exit = fadeOut()) {
                            LinearProgressIndicator(Modifier.fillMaxWidth())
                        }
                    }
                }
            },
            bottomBar = { MessageBanner(message, onClose = { message = null }) },
        ) { padding ->
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(
                    Modifier.widthIn(max = 600.dp).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Entrance(0) {
                        StatusHero(
                            state = when {
                                busy -> BackupState.RUNNING
                                !configured -> BackupState.OFF
                                lastError != null -> BackupState.ERROR
                                lastSuccess > 0L -> BackupState.OK
                                else -> BackupState.WAITING
                            },
                            lastSuccess = lastSuccess,
                            lastError = lastError,
                            showBackupNow = configured,
                            busy = busy,
                            onBackupNow = { perform { uploadNow(R.string.backup_created) } },
                        )
                    }

                    Entrance(1) { SectionTitle(stringResource(R.string.backup_section_automatic)) }
                    Entrance(2) {
                        MegaCard(
                            email = megaEmail,
                            busy = busy,
                            onConnect = { email, password, code, onSuccess ->
                                perform {
                                    withContext(Dispatchers.IO) { CloudAccounts.connectMega(appContext, email, password, code) }
                                    onSuccess()
                                    uploadNow(R.string.backup_cloud_connected)
                                }
                            },
                            onDisconnect = { CloudAccounts.disconnectMega(appContext) },
                        )
                    }
                    // Without a client ID in the build there is nothing to offer, so nothing is shown.
                    if (CloudAccounts.driveAvailable || driveConnected) {
                        Entrance(3) {
                            ProviderCard(
                                icon = Icons.Default.Cloud,
                                title = "Google Drive",
                                subtitle = stringResource(
                                    if (driveConnected) R.string.backup_cloud_drive_connected
                                    else R.string.backup_cloud_drive_hint,
                                ),
                                active = driveConnected,
                            ) {
                                if (driveConnected) {
                                    DisconnectButton(busy) { CloudAccounts.disconnectDrive(appContext) }
                                } else {
                                    FilledTonalButton(
                                        enabled = !busy,
                                        onClick = {
                                            try {
                                                CloudAccounts.startDriveSignIn(context)
                                            } catch (e: ActivityNotFoundException) {
                                                message = e.message
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                    ) { Text(stringResource(R.string.backup_cloud_drive_connect), maxLines = 1) }
                                }
                            }
                        }
                    }
                    Entrance(4) {
                        ProviderCard(
                            icon = Icons.Default.Folder,
                            title = stringResource(R.string.backup_file_title),
                            subtitle = stringResource(
                                if (autoTarget != null) R.string.backup_file_active else R.string.backup_auto_description,
                            ),
                            active = autoTarget != null,
                        ) {
                            if (autoTarget != null) {
                                DisconnectButton(busy) { AutoBackup.disable(appContext) }
                            } else {
                                FilledTonalButton(
                                    enabled = !busy,
                                    onClick = { autoLauncher.launch("vellum-auto-backup.zip") },
                                    modifier = Modifier.fillMaxWidth(),
                                ) { Text(stringResource(R.string.backup_auto_enable), maxLines = 1) }
                            }
                        }
                    }

                    Entrance(5) { SectionTitle(stringResource(R.string.backup_section_manual)) }
                    Entrance(6) {
                        ElevatedCard(Modifier.fillMaxWidth(), shape = VellumShapes.Large) {
                            Column(Modifier.padding(20.dp)) {
                                Text(
                                    stringResource(R.string.backup_description),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(Modifier.height(8.dp))
                                SwitchRow(R.string.backup_include_books, includeBooks, !busy) { includeBooks = it }
                                SwitchRow(R.string.backup_include_web_clips, includeWebClips, !busy) { includeWebClips = it }
                                Button(
                                    enabled = !busy,
                                    onClick = {
                                        val stamp = SimpleDateFormat("yyyy-MM-dd_HH-mm", Locale.US).format(Date())
                                        createLauncher.launch("vellum-backup-$stamp.zip")
                                    },
                                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                                ) { ButtonLabel(Icons.Default.Save, R.string.backup_create) }
                                OutlinedButton(
                                    enabled = !busy,
                                    onClick = { openLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) },
                                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                                ) { ButtonLabel(Icons.Default.Restore, R.string.backup_restore) }
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }
}

/** Lets the cards float in one after the other when the page opens. */
@Composable
private fun Entrance(index: Int, content: @Composable () -> Unit) {
    val visible = remember { MutableTransitionState(false).apply { targetState = true } }
    AnimatedVisibility(
        visibleState = visible,
        enter = fadeIn(tween(durationMillis = 300, delayMillis = index * 50)) +
            slideInVertically(tween(durationMillis = 400, delayMillis = index * 50)) { it / 3 },
    ) { content() }
}

@Composable
private fun StatusHero(
    state: BackupState,
    lastSuccess: Long,
    lastError: String?,
    showBackupNow: Boolean,
    busy: Boolean,
    onBackupNow: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val start by animateColorAsState(
        if (state == BackupState.ERROR) colors.errorContainer else colors.primaryContainer,
        tween(500),
        label = "heroStart",
    )
    val end by animateColorAsState(
        if (state == BackupState.ERROR) colors.errorContainer else colors.tertiaryContainer,
        tween(500),
        label = "heroEnd",
    )
    val onColor = if (state == BackupState.ERROR) colors.onErrorContainer else colors.onPrimaryContainer
    Column(
        Modifier
            .fillMaxWidth()
            .clip(VellumShapes.ExtraLarge)
            .background(Brush.linearGradient(listOf(start, end)))
            .animateContentSize(spring(stiffness = Spring.StiffnessMediumLow))
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        StatusOrb(state, onColor)
        AnimatedContent(
            targetState = state,
            transitionSpec = { (fadeIn() + slideInVertically { it / 2 }) togetherWith (fadeOut() + slideOutVertically { -it / 2 }) },
            label = "heroText",
        ) { shown ->
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    stringResource(
                        when (shown) {
                            BackupState.OFF -> R.string.backup_status_off
                            BackupState.WAITING -> R.string.backup_status_waiting
                            BackupState.RUNNING -> R.string.backup_status_running
                            BackupState.OK -> R.string.backup_status_ok
                            BackupState.ERROR -> R.string.backup_status_error
                        },
                    ),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = onColor,
                    modifier = Modifier.padding(top = 12.dp),
                )
                val detail = when {
                    shown == BackupState.OFF -> stringResource(R.string.backup_status_off_detail)
                    shown == BackupState.ERROR -> lastError.orEmpty()
                    lastSuccess > 0L -> stringResource(
                        R.string.backup_auto_last,
                        SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(Date(lastSuccess)),
                    )
                    else -> stringResource(R.string.backup_cloud_description)
                }
                Text(detail, style = MaterialTheme.typography.bodyMedium, color = onColor, modifier = Modifier.padding(top = 4.dp))
            }
        }
        AnimatedVisibility(visible = showBackupNow, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
            Button(enabled = !busy, onClick = onBackupNow, modifier = Modifier.padding(top = 16.dp)) {
                ButtonLabel(Icons.Default.Sync, R.string.backup_now)
            }
        }
    }
}

/** Round status symbol: spins while working, breathes softly once everything is safe. */
@Composable
private fun StatusOrb(state: BackupState, tint: Color) {
    val transition = rememberInfiniteTransition(label = "orb")
    val rotation by transition.animateFloat(
        0f, -360f, infiniteRepeatable(tween(1400, easing = LinearEasing)), label = "spin",
    )
    val breathe by transition.animateFloat(
        0f, 1f, infiniteRepeatable(tween(2200), RepeatMode.Reverse), label = "breathe",
    )
    Box(Modifier.size(104.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(80.dp)
                .graphicsLayer {
                    val scale = if (state == BackupState.OK || state == BackupState.RUNNING) 1f + 0.28f * breathe else 1f
                    scaleX = scale
                    scaleY = scale
                }
                .background(tint.copy(alpha = 0.10f), CircleShape),
        )
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface, modifier = Modifier.size(72.dp)) {
            AnimatedContent(
                targetState = state,
                transitionSpec = { (scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn()) togetherWith (scaleOut() + fadeOut()) },
                contentAlignment = Alignment.Center,
                label = "orbIcon",
            ) { shown ->
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = when (shown) {
                            BackupState.OFF, BackupState.WAITING -> Icons.Default.Cloud
                            BackupState.RUNNING -> Icons.Default.Sync
                            BackupState.OK -> Icons.Default.Check
                            BackupState.ERROR -> Icons.Default.Info
                        },
                        contentDescription = null,
                        tint = if (shown == BackupState.ERROR) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .size(36.dp)
                            .graphicsLayer { rotationZ = if (shown == BackupState.RUNNING) rotation else 0f },
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 8.dp, top = 8.dp),
    )
}

/** One backup destination: what it is, whether it is on, and its controls. */
@Composable
private fun ProviderCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    active: Boolean,
    content: @Composable ColumnScope.() -> Unit,
) {
    val tile by animateColorAsState(
        if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer,
        label = "tile",
    )
    ElevatedCard(Modifier.fillMaxWidth(), shape = VellumShapes.Large) {
        Column(Modifier.animateContentSize(spring(stiffness = Spring.StiffnessMediumLow)).padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(48.dp).background(tile, VellumShapes.Medium), contentAlignment = Alignment.Center) {
                    Icon(
                        icon,
                        contentDescription = null,
                        tint = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
                Column(Modifier.weight(1f).padding(horizontal = 16.dp)) {
                    Text(title, style = MaterialTheme.typography.titleMedium)
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                AnimatedVisibility(visible = active, enter = scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)), exit = scaleOut()) {
                    Icon(
                        Icons.Default.Check,
                        stringResource(R.string.backup_active),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun MegaCard(
    email: String?,
    busy: Boolean,
    onConnect: (email: String, password: String, code: String, onSuccess: () -> Unit) -> Unit,
    onDisconnect: () -> Unit,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    var address by rememberSaveable { mutableStateOf("") }
    // Deliberately not saveable: the password must not end up in saved instance state.
    var password by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var consent by rememberSaveable { mutableStateOf(false) }
    val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current

    ProviderCard(
        icon = Icons.Default.Cloud,
        title = "MEGA",
        subtitle = email ?: stringResource(R.string.backup_cloud_mega_hint),
        active = email != null,
    ) {
        if (email != null) {
            DisconnectButton(busy, onDisconnect)
            return@ProviderCard
        }
        AnimatedVisibility(visible = !open) {
            FilledTonalButton(enabled = !busy, onClick = { open = true }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.backup_cloud_mega_connect), maxLines = 1)
            }
        }
        AnimatedVisibility(visible = open, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text(stringResource(R.string.backup_cloud_email)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    singleLine = true,
                    enabled = !busy,
                    shape = VellumShapes.Medium,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text(stringResource(R.string.backup_cloud_password)) },
                    leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    singleLine = true,
                    enabled = !busy,
                    shape = VellumShapes.Medium,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it },
                    label = { Text(stringResource(R.string.backup_cloud_code)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    enabled = !busy,
                    shape = VellumShapes.Medium,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    Modifier
                        .fillMaxWidth()
                        .toggleable(value = consent, enabled = !busy, role = Role.Checkbox) { consent = it },
                ) {
                    Checkbox(checked = consent, onCheckedChange = null, enabled = !busy, modifier = Modifier.padding(top = 4.dp))
                    Text(
                        stringResource(R.string.backup_cloud_mega_consent),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(start = 12.dp),
                    )
                }
                TextButton(onClick = { uriHandler.openUri(PRIVACY_POLICY_URL) }) {
                    Text(stringResource(R.string.legal_privacy_policy))
                }
                Button(
                    enabled = !busy && consent && address.isNotBlank() && password.isNotEmpty(),
                    onClick = {
                        onConnect(address, password, code) {
                            password = ""
                            code = ""
                            open = false
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(R.string.backup_cloud_sign_in), maxLines = 1) }
            }
        }
    }
}

@Composable
private fun DisconnectButton(busy: Boolean, onClick: () -> Unit) {
    OutlinedButton(enabled = !busy, onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.backup_cloud_disconnect), maxLines = 1)
    }
}

@Composable
private fun SwitchRow(label: Int, checked: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onChange)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(label), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f).padding(end = 12.dp))
        Switch(checked = checked, onCheckedChange = null, enabled = enabled)
    }
}

@Composable
private fun ButtonLabel(icon: ImageVector, label: Int) {
    Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
    Spacer(Modifier.width(8.dp))
    Text(stringResource(label), maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun MessageBanner(message: String?, onClose: () -> Unit) {
    AnimatedContent(
        targetState = message,
        transitionSpec = { (slideInVertically { it } + fadeIn()) togetherWith (slideOutVertically { it } + fadeOut()) },
        label = "message",
    ) { text ->
        if (text != null) {
            Surface(
                color = MaterialTheme.colorScheme.inverseSurface,
                shape = VellumShapes.Medium,
                modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(12.dp),
            ) {
                Row(Modifier.padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f).padding(vertical = 12.dp))
                    IconButton(onClick = onClose) {
                        Icon(Icons.Default.Close, stringResource(R.string.web_import_close))
                    }
                }
            }
        } else {
            Spacer(Modifier.fillMaxWidth())
        }
    }
}
