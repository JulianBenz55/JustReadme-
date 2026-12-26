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

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.LibraryBooks
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.aryan.reader.designsystem.VellumEntrance
import com.aryan.reader.designsystem.VellumFloatingOrb
import com.aryan.reader.designsystem.VellumFullscreenPage
import com.aryan.reader.designsystem.VellumPressCard
import com.aryan.reader.designsystem.VellumShapes
import com.aryan.reader.shared.VELLUM_POLICY_BASE_URL

/** "About Vellum" as a full screen page. The name is kept for its callers. */
@Composable
fun AboutDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    var showLicenses by remember { mutableStateOf(false) }
    val scheme = MaterialTheme.colorScheme

    val version = stringResource(R.string.about_version_name, BuildConfig.VERSION_NAME)
    val build = stringResource(R.string.about_build_code, BuildConfig.VERSION_CODE.toString())
    val edition = stringResource(
        if (BuildConfig.FLAVOR == "oss") R.string.about_oss_version else R.string.about_play_version,
    )
    // AGPL-3.0: every build tells its users where the exact source of this version can be found.
    val commit = BuildConfig.SOURCE_CODE_COMMIT.take(7)
    val sourceDescription = stringResource(R.string.about_github_desc) + if (commit.isNotEmpty()) " ($commit)" else ""
    val copied = stringResource(R.string.about_copied)

    VellumFullscreenPage(title = stringResource(R.string.about_title), onDismiss = onDismiss) {
        item {
            VellumEntrance(0) {
                AboutHero(
                    version = version,
                    build = build,
                    edition = edition,
                    onCopy = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        val info = "Vellum ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) $commit".trim()
                        clipboard.setPrimaryClip(ClipData.newPlainText("Vellum", info))
                        Toast.makeText(context, copied, Toast.LENGTH_SHORT).show()
                    },
                )
            }
        }
        item { VellumEntrance(1) { AboutSection(stringResource(R.string.about_section_links)) } }
        item {
            VellumEntrance(2) {
                AboutCard(
                    title = stringResource(R.string.about_website),
                    subtitle = stringResource(R.string.about_website_desc),
                    color = scheme.secondaryContainer,
                    contentColor = scheme.onSecondaryContainer,
                    onClick = { uriHandler.openUri(VELLUM_POLICY_BASE_URL) },
                ) { Icon(Icons.Default.Language, null, Modifier.size(28.dp)) }
            }
        }
        item {
            VellumEntrance(3) {
                AboutCard(
                    title = stringResource(R.string.about_github),
                    subtitle = sourceDescription,
                    color = scheme.tertiaryContainer,
                    contentColor = scheme.onTertiaryContainer,
                    onClick = { uriHandler.openUri(BuildConfig.SOURCE_CODE_URL) },
                ) { Icon(painterResource(R.drawable.github), null, Modifier.size(28.dp)) }
            }
        }
        item { VellumEntrance(4) { AboutSection(stringResource(R.string.about_section_legal)) } }
        item {
            VellumEntrance(5) {
                AboutCard(
                    title = stringResource(R.string.legal_privacy_policy),
                    subtitle = stringResource(R.string.about_privacy_desc),
                    color = scheme.surfaceContainerHigh,
                    contentColor = scheme.onSurface,
                    onClick = { uriHandler.openUri(PRIVACY_POLICY_URL) },
                ) { Icon(Icons.Default.Policy, null, Modifier.size(28.dp), tint = scheme.primary) }
            }
        }
        item {
            VellumEntrance(6) {
                AboutCard(
                    title = stringResource(R.string.legal_terms_of_service),
                    subtitle = stringResource(R.string.about_terms_desc),
                    color = scheme.surfaceContainerHigh,
                    contentColor = scheme.onSurface,
                    onClick = { uriHandler.openUri(TERMS_URL) },
                ) { Icon(Icons.Default.Gavel, null, Modifier.size(28.dp), tint = scheme.primary) }
            }
        }
        item {
            VellumEntrance(7) {
                AboutCard(
                    title = stringResource(R.string.legal_licenses),
                    subtitle = stringResource(R.string.about_licenses_desc),
                    color = scheme.surfaceContainerHigh,
                    contentColor = scheme.onSurface,
                    onClick = { showLicenses = true },
                ) { Icon(Icons.Default.FileOpen, null, Modifier.size(28.dp), tint = scheme.primary) }
            }
        }
    }
    if (showLicenses) {
        LicensesDialog(onDismiss = { showLicenses = false })
    }
}

@Composable
private fun AboutHero(version: String, build: String, edition: String, onCopy: () -> Unit) {
    // Tapping the logo sends it for a spin.
    var turns by remember { mutableIntStateOf(0) }
    val rotation by animateFloatAsState(
        turns * 360f,
        spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessVeryLow),
        label = "logoSpin",
    )
    Surface(
        shape = VellumShapes.ExtraLarge,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            Modifier.padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            VellumFloatingOrb(
                Icons.AutoMirrored.Filled.LibraryBooks,
                Modifier
                    .graphicsLayer { rotationY = rotation }
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { turns++ },
            )
            Text(
                stringResource(R.string.about_app_name),
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
            )
            Text(stringResource(R.string.about_tagline), style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
            Text(
                "$version · $build\n$edition · ${stringResource(R.string.about_based_on_episteme)}",
                style = MaterialTheme.typography.labelLarge,
                textAlign = TextAlign.Center,
            )
            AssistChip(
                onClick = onCopy,
                label = { Text(stringResource(R.string.about_copy_version)) },
                leadingIcon = { Icon(Icons.Default.ContentCopy, null, Modifier.size(AssistChipDefaults.IconSize)) },
            )
        }
    }
}

@Composable
private fun AboutSection(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 8.dp, top = 8.dp),
    )
}

@Composable
private fun AboutCard(
    title: String,
    subtitle: String,
    color: Color,
    contentColor: Color,
    onClick: () -> Unit,
    icon: @Composable () -> Unit,
) {
    VellumPressCard(onClick = onClick, color = color, contentColor = contentColor) {
        Row(
            Modifier.padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            icon()
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall)
            }
            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(20.dp))
        }
    }
}
