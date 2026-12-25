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
package com.aryan.reader.cloud

import android.content.ActivityNotFoundException
import android.content.SharedPreferences
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.aryan.reader.AutoBackup
import com.aryan.reader.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.coroutines.cancellation.CancellationException

/** Sign-in for MEGA and Google Drive inside the backup dialog. */
@Composable
internal fun CloudAccountsSection(
    busy: Boolean,
    onBusyChange: (Boolean) -> Unit,
    onMessage: (String?) -> Unit,
) {
    val context = LocalContext.current.applicationContext
    val activityContext = LocalContext.current
    val scope = rememberCoroutineScope()
    var revision by remember { mutableIntStateOf(0) }
    // The Google sign-in finishes in another activity, so follow the stored state.
    DisposableEffect(Unit) {
        val prefs = CloudAccounts.prefs(context)
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> revision++ }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        revision++
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    val megaEmail = remember(revision) { CloudAccounts.megaEmail(context) }
    val driveConnected = remember(revision) { CloudAccounts.driveConnected(context) }

    var megaForm by rememberSaveable { mutableStateOf(false) }
    var email by rememberSaveable { mutableStateOf("") }
    // Deliberately not saveable: the password must not end up in saved instance state.
    var password by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }

    Column(Modifier.fillMaxWidth().padding(top = 16.dp)) {
        Text(stringResource(R.string.backup_cloud_title), style = MaterialTheme.typography.titleSmall)
        Text(
            stringResource(R.string.backup_cloud_description),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val button = Modifier.fillMaxWidth().padding(top = 8.dp)

        if (megaEmail != null) {
            Text(
                stringResource(R.string.backup_cloud_mega_connected, megaEmail),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 8.dp),
            )
            OutlinedButton(enabled = !busy, onClick = { CloudAccounts.disconnectMega(context) }, modifier = button) {
                Text(stringResource(R.string.backup_cloud_disconnect), maxLines = 1)
            }
        } else if (!megaForm) {
            OutlinedButton(enabled = !busy, onClick = { megaForm = true }, modifier = button) {
                Text(stringResource(R.string.backup_cloud_mega_connect), maxLines = 1)
            }
        } else {
            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text(stringResource(R.string.backup_cloud_email)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                singleLine = true,
                enabled = !busy,
                modifier = button,
            )
            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text(stringResource(R.string.backup_cloud_password)) },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                singleLine = true,
                enabled = !busy,
                modifier = button,
            )
            OutlinedTextField(
                value = code,
                onValueChange = { code = it },
                label = { Text(stringResource(R.string.backup_cloud_code)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                enabled = !busy,
                modifier = button,
            )
            OutlinedButton(
                enabled = !busy && email.isNotBlank() && password.isNotEmpty(),
                onClick = {
                    scope.launch {
                        onBusyChange(true)
                        onMessage(null)
                        try {
                            val uploaded = withContext(Dispatchers.IO) {
                                CloudAccounts.connectMega(context, email, password, code)
                                AutoBackup.runNow(context)
                            }
                            password = ""
                            code = ""
                            megaForm = false
                            onMessage(
                                if (uploaded) context.getString(R.string.backup_cloud_connected)
                                else AutoBackup.lastError(context),
                            )
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            onMessage(e.message ?: e.javaClass.simpleName)
                        } finally {
                            onBusyChange(false)
                        }
                    }
                },
                modifier = button,
            ) { Text(stringResource(R.string.backup_cloud_sign_in), maxLines = 1) }
        }

        when {
            driveConnected -> {
                Text(
                    stringResource(R.string.backup_cloud_drive_connected),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 8.dp),
                )
                OutlinedButton(enabled = !busy, onClick = { CloudAccounts.disconnectDrive(context) }, modifier = button) {
                    Text(stringResource(R.string.backup_cloud_disconnect), maxLines = 1)
                }
            }
            CloudAccounts.driveAvailable -> OutlinedButton(
                enabled = !busy,
                onClick = {
                    try {
                        CloudAccounts.startDriveSignIn(activityContext)
                    } catch (e: ActivityNotFoundException) {
                        onMessage(e.message)
                    }
                },
                modifier = button,
            ) { Text(stringResource(R.string.backup_cloud_drive_connect), maxLines = 1) }
            else -> Text(
                stringResource(R.string.backup_cloud_drive_missing),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}
