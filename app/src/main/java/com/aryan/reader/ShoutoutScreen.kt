package com.aryan.reader

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay
import com.aryan.reader.designsystem.VellumShapes
import com.aryan.reader.designsystem.VellumSpacing
import com.aryan.reader.designsystem.VellumTypography
import com.aryan.reader.ranobe.RanobeLogo

// "Shoutout": projects that Vellum builds on or uses. Opened from the account drawer.

private class ShoutoutLink(
    val label: String,
    val url: String,
    val icon: @Composable (Modifier) -> Unit,
)

private class ShoutoutProject(
    val name: String,
    val tagline: String,
    val body: String,
    val logo: @Composable () -> Unit,
    val discover: List<ShoutoutLink>,
    val support: List<ShoutoutLink>,
)

@Composable
internal fun ShoutoutDrawerEntry() {
    var open by rememberSaveable { mutableStateOf(false) }
    NavigationDrawerItem(
        icon = { Icon(Icons.Default.Favorite, null) },
        label = { Text(stringResource(R.string.shoutout_title), fontWeight = FontWeight.SemiBold) },
        selected = open,
        onClick = { open = true },
        colors = NavigationDrawerItemDefaults.colors(
            unselectedContainerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
            unselectedIconColor = MaterialTheme.colorScheme.tertiary,
            unselectedTextColor = MaterialTheme.colorScheme.onTertiaryContainer,
        ),
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
    )
    if (open) ShoutoutScreen { open = false }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ShoutoutScreen(onClose: () -> Unit) {
    val uriHandler = LocalUriHandler.current
    val github = ShoutoutLink(stringResource(R.string.shoutout_link_github), "") { m ->
        Icon(painterResource(R.drawable.github), null, m)
    }
    val projects = listOf(
        ShoutoutProject(
            name = "Episteme",
            tagline = stringResource(R.string.shoutout_episteme_tagline),
            body = stringResource(R.string.shoutout_episteme_body),
            // The logo lives in res/drawable-nodpi/logo_episteme.png.
            logo = { Image(painterResource(R.drawable.logo_episteme), null, Modifier.size(60.dp)) },
            discover = listOf(
                ShoutoutLink(github.label, "https://github.com/Aryan-Raj3112/episteme", github.icon),
                ShoutoutLink(stringResource(R.string.shoutout_link_play), "https://play.google.com/store/apps/details?id=com.aryan.reader") { m -> Icon(Icons.Default.PlayArrow, null, m) },
            ),
            support = listOf(
                ShoutoutLink(stringResource(R.string.shoutout_link_sponsors), "https://github.com/sponsors/Aryan-Raj3112") { m -> Icon(Icons.Default.Favorite, null, m) },
                ShoutoutLink(stringResource(R.string.shoutout_link_patreon), "https://www.patreon.com/cw/epistemereader") { m -> Icon(Icons.Default.Star, null, m) },
            ),
        ),
        ShoutoutProject(
            name = "RanobeDB",
            tagline = stringResource(R.string.shoutout_ranobedb_tagline),
            body = stringResource(R.string.shoutout_ranobedb_body),
            logo = { Icon(RanobeLogo, null, Modifier.size(36.dp), tint = Color.Unspecified) },
            discover = listOf(
                ShoutoutLink(stringResource(R.string.shoutout_link_website), "https://ranobedb.org/") { m -> Icon(Icons.Default.Language, null, m) },
                ShoutoutLink(github.label, "https://github.com/Blastose/ranobedb", github.icon),
            ),
            support = listOf(
                ShoutoutLink(stringResource(R.string.shoutout_link_sponsors), "https://github.com/sponsors/Blastose") { m -> Icon(Icons.Default.Favorite, null, m) },
            ),
        ),
    )

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.surface,
            topBar = {
                Row(
                    Modifier.statusBarsPadding().padding(horizontal = VellumSpacing.L, vertical = VellumSpacing.S),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilledTonalIconButton(onClick = onClose) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.shoutout_back))
                    }
                    Spacer(Modifier.width(VellumSpacing.M))
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.shoutout_title), style = VellumTypography.SectionTitle)
                        Text(
                            stringResource(R.string.shoutout_subtitle),
                            style = VellumTypography.Caption,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            },
        ) { padding ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(horizontal = VellumSpacing.L, vertical = VellumSpacing.S),
                verticalArrangement = Arrangement.spacedBy(VellumSpacing.L),
            ) {
                item { Entrance(0) { ShoutoutIntro() } }
                itemsIndexed(projects) { index, project ->
                    Entrance(index + 1) { ShoutoutCard(project) { url -> uriHandler.openUri(url) } }
                }
                item {
                    Text(
                        stringResource(R.string.shoutout_footer),
                        style = VellumTypography.Caption,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(vertical = VellumSpacing.Xl),
                    )
                }
            }
        }
    }
}

/** Cards float in one after the other on a soft spring. */
@Composable
private fun Entrance(position: Int, content: @Composable () -> Unit) {
    var played by rememberSaveable { mutableStateOf(false) }
    val progress = remember { Animatable(if (played) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!played) {
            delay(position * 90L)
            progress.animateTo(1f, spring(Spring.DampingRatioLowBouncy, Spring.StiffnessLow))
            played = true
        }
    }
    Box(
        Modifier.graphicsLayer {
            alpha = progress.value.coerceIn(0f, 1f)
            translationY = (1f - progress.value) * 48.dp.toPx()
        },
    ) { content() }
}

@Composable
private fun ShoutoutIntro() {
    Surface(
        shape = VellumShapes.ExtraLarge,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier.padding(VellumSpacing.Xl),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(VellumSpacing.L),
        ) {
            Surface(shape = VellumShapes.Pill, color = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary) {
                Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Favorite, null, Modifier.size(24.dp))
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(VellumSpacing.Xs)) {
                Text(stringResource(R.string.shoutout_intro_title), style = VellumTypography.CardTitle)
                Text(stringResource(R.string.shoutout_intro_body), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ShoutoutCard(project: ShoutoutProject, onOpen: (String) -> Unit) {
    Card(
        shape = VellumShapes.ExtraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(VellumSpacing.Xl), verticalArrangement = Arrangement.spacedBy(VellumSpacing.M)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(VellumSpacing.L)) {
                Surface(shape = VellumShapes.Large, color = MaterialTheme.colorScheme.secondaryContainer) {
                    Box(Modifier.size(60.dp), contentAlignment = Alignment.Center) { project.logo() }
                }
                Column(Modifier.weight(1f)) {
                    Text(project.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(project.tagline, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
            }
            Text(project.body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

            Spacer(Modifier.height(VellumSpacing.Xs))
            Text(stringResource(R.string.shoutout_discover), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(VellumSpacing.S), verticalArrangement = Arrangement.spacedBy(VellumSpacing.S)) {
                project.discover.forEach { link ->
                    FilledTonalButton(onClick = { onOpen(link.url) }, contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
                        link.icon(Modifier.size(18.dp))
                        Spacer(Modifier.width(VellumSpacing.S))
                        Text(link.label)
                    }
                }
            }

            Text(stringResource(R.string.shoutout_support), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(VellumSpacing.S), verticalArrangement = Arrangement.spacedBy(VellumSpacing.S)) {
                project.support.forEach { link ->
                    OutlinedButton(onClick = { onOpen(link.url) }, contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
                        link.icon(Modifier.size(18.dp))
                        Spacer(Modifier.width(VellumSpacing.S))
                        Text(link.label)
                    }
                }
            }
        }
    }
}
