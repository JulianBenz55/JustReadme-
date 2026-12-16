package com.aryan.reader.epubreader

import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import com.aryan.reader.R
import com.aryan.reader.shared.ReaderBrightnessSettings
import com.aryan.reader.shared.ReaderTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * "Schnellwechsel": an invisible 3x3 grid over the reading surface. A double tap on a zone
 * triggers the action the user bound to it (swap colour scheme, swap brightness, ...).
 */
enum class QuickSwitchAction { NONE, THEME, BRIGHTNESS, KEEP_SCREEN_ON, TOGGLE_BARS }

/** Brightness value meaning "follow the system brightness". */
const val QuickSwitchSystemBrightness = -1f

data class QuickSwitchCell(
    val action: QuickSwitchAction = QuickSwitchAction.NONE,
    val themeA: String = "",
    val themeB: String = "",
    val brightnessA: Float = 1f,
    val brightnessB: Float = 0.2f,
)

data class QuickSwitchConfig(
    val enabled: Boolean = true,
    val cells: List<QuickSwitchCell> = List(9) { QuickSwitchCell() },
    /** Zones in which a single tap may bring up the toolbars (while quick switch is active). */
    val barZones: List<Boolean> = List(9) { true },
) {
    val hasAnyAction: Boolean get() = cells.any { it.action != QuickSwitchAction.NONE }
}

data class QuickSwitchHud(
    val id: Long,
    val icon: ImageVector,
    val text: String,
)

private const val QuickSwitchPrefsName = "reader_prefs"
private const val QuickSwitchPrefsKey = "reader_quick_switch_v1"

fun loadQuickSwitchConfig(context: Context): QuickSwitchConfig {
    val raw = context.getSharedPreferences(QuickSwitchPrefsName, Context.MODE_PRIVATE)
        .getString(QuickSwitchPrefsKey, null) ?: return QuickSwitchConfig()
    return runCatching {
        val root = JSONObject(raw)
        val array = root.optJSONArray("cells") ?: JSONArray()
        QuickSwitchConfig(
            enabled = root.optBoolean("enabled", true),
            barZones = root.optJSONArray("barZones")?.let { zones ->
                List(9) { zones.optBoolean(it, true) }
            } ?: List(9) { true },
            cells = List(9) { index ->
                val o = array.optJSONObject(index) ?: return@List QuickSwitchCell()
                QuickSwitchCell(
                    action = runCatching { QuickSwitchAction.valueOf(o.optString("action", "NONE")) }
                        .getOrDefault(QuickSwitchAction.NONE),
                    themeA = o.optString("themeA", ""),
                    themeB = o.optString("themeB", ""),
                    brightnessA = o.optDouble("brightnessA", 1.0).toFloat(),
                    brightnessB = o.optDouble("brightnessB", 0.2).toFloat(),
                )
            },
        )
    }.getOrDefault(QuickSwitchConfig())
}

fun saveQuickSwitchConfig(context: Context, config: QuickSwitchConfig) {
    val array = JSONArray()
    config.cells.forEach { cell ->
        array.put(
            JSONObject()
                .put("action", cell.action.name)
                .put("themeA", cell.themeA)
                .put("themeB", cell.themeB)
                .put("brightnessA", cell.brightnessA.toDouble())
                .put("brightnessB", cell.brightnessB.toDouble())
        )
    }
    val zones = JSONArray()
    config.barZones.forEach { zones.put(it) }
    val json = JSONObject().put("enabled", config.enabled).put("cells", array).put("barZones", zones).toString()
    context.getSharedPreferences(QuickSwitchPrefsName, Context.MODE_PRIVATE).edit {
        putString(QuickSwitchPrefsKey, json)
    }
}

fun quickSwitchCellIndex(x: Float, y: Float, width: Int, height: Int): Int {
    val col = ((x / width) * 3).toInt().coerceIn(0, 2)
    val row = ((y / height) * 3).toInt().coerceIn(0, 2)
    return row * 3 + col
}

fun quickSwitchBrightnessMatches(a: Float, b: Float): Boolean =
    (a < 0f && b < 0f) || (a >= 0f && b >= 0f && abs(a - b) < 0.03f)

/**
 * Remembers in which of the 3x3 zones the last touch started, so the reader's tap handlers can
 * ask whether a tap there may bring up the toolbars. Only restricts anything while quick switch
 * is enabled; hiding the toolbars by tap is always allowed.
 */
object QuickSwitchBarZones {
    @Volatile private var active = false
    @Volatile private var zones: List<Boolean> = List(9) { true }
    @Volatile private var lastCell = -1

    fun update(active: Boolean, zones: List<Boolean>, cell: Int) {
        this.active = active
        this.zones = zones
        this.lastCell = cell
    }

    fun mayShowBars(): Boolean {
        if (!active || zones.none { it }) return true
        return zones.getOrNull(lastCell) ?: true
    }
}

/**
 * Watches taps in the Initial pass (before the reader sees them) and reports a double tap
 * inside one of the 3x3 zones. The second tap of a recognised double tap is hidden from the
 * reader, so it can neither turn a page nor toggle the toolbars a second time.
 */
@Composable
fun Modifier.readerQuickSwitchGestures(
    config: QuickSwitchConfig,
    barsVisible: Boolean,
    onFirstTap: () -> Unit,
    onTrigger: (Int) -> Unit,
): Modifier {
    val latestConfig by rememberUpdatedState(config)
    val latestBars by rememberUpdatedState(barsVisible)
    val chromeEdgePx = with(LocalDensity.current) { 84.dp.toPx() }
    val latestFirstTap by rememberUpdatedState(onFirstTap)
    val latestTrigger by rememberUpdatedState(onTrigger)
    return this.pointerInput(Unit) {
        var lastTapUptime = 0L
        var lastTapPosition = Offset.Zero
        var lastTapCell = -1
        val slop = viewConfiguration.touchSlop
        val longPressMs = viewConfiguration.longPressTimeoutMillis
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val cfg = latestConfig
            val areaSize = size
            val zonesActive = cfg.enabled && areaSize.width > 0 && areaSize.height > 0
            QuickSwitchBarZones.update(
                active = zonesActive,
                zones = cfg.barZones,
                cell = if (zonesActive) {
                    quickSwitchCellIndex(down.position.x, down.position.y, areaSize.width, areaSize.height)
                } else {
                    -1
                },
            )
            if (!cfg.enabled || !cfg.hasAnyAction || areaSize.width <= 0 || areaSize.height <= 0) {
                lastTapCell = -1
                return@awaitEachGesture
            }
            if (latestBars && (down.position.y < chromeEdgePx || down.position.y > areaSize.height - chromeEdgePx)) {
                lastTapCell = -1
                return@awaitEachGesture
            }
            val cell = quickSwitchCellIndex(down.position.x, down.position.y, areaSize.width, areaSize.height)
            val cellActive = cfg.cells.getOrNull(cell)?.action?.let { it != QuickSwitchAction.NONE } == true
            val isSecondTap = cellActive &&
                lastTapCell == cell &&
                down.uptimeMillis - lastTapUptime <= 320L &&
                (down.position - lastTapPosition).getDistance() <= slop * 6f
            if (isSecondTap) down.consume() else latestFirstTap()

            var moved = false
            var up: androidx.compose.ui.input.pointer.PointerInputChange? = null
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.changes.size > 1) moved = true
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if ((change.position - down.position).getDistance() > slop) moved = true
                if (change.uptimeMillis - down.uptimeMillis > longPressMs) moved = true
                // Muss VOR consume() geprüft werden: changedToUp() ist für bereits konsumierte
                // Änderungen immer false, der zweite Tap würde sonst nie als "losgelassen" erkannt.
                val released = change.changedToUpIgnoreConsumed()
                if (isSecondTap) change.consume()
                if (released) {
                    up = change
                    break
                }
                if (!change.pressed) break
            }
            val upChange = up
            if (upChange != null && !moved) {
                if (isSecondTap) {
                    lastTapCell = -1
                    lastTapUptime = 0L
                    latestTrigger(cell)
                } else {
                    lastTapCell = cell
                    lastTapUptime = upChange.uptimeMillis
                    lastTapPosition = upChange.position
                }
            } else {
                lastTapCell = -1
            }
        }
    }
}

/** Everything the quick switch needs from the reader screen, handed over at trigger time. */
class QuickSwitchEnv(
    val context: Context,
    val scope: CoroutineScope,
    val themeId: String,
    val themes: List<ReaderTheme>,
    val setTheme: (String) -> Unit,
    val brightness: ReaderBrightnessSettings,
    val setBrightness: (ReaderBrightnessSettings) -> Unit,
    val keepScreenOn: Boolean,
    val setKeepScreenOn: (Boolean) -> Unit,
    val setShowBars: (Boolean) -> Unit,
)

/**
 * Holds the quick-switch state and logic outside of the (very large) reader composable, so it
 * adds next to nothing to that function's bytecode.
 */
@Stable
class QuickSwitchController(initial: QuickSwitchConfig) {
    var config by mutableStateOf(initial)
    var showSheet by mutableStateOf(false)
    var hud by mutableStateOf<QuickSwitchHud?>(null)
    var barsAtFirstTap: Boolean = false

    fun clearHud(id: Long) {
        if (hud?.id == id) hud = null
    }

    fun run(cellIndex: Int, env: QuickSwitchEnv) {
        val cell = config.cells.getOrNull(cellIndex) ?: return
        val icon = cell.action.icon()
        var message: String? = null
        when (cell.action) {
            QuickSwitchAction.NONE -> return
            QuickSwitchAction.THEME -> {
                if (cell.themeA.isBlank() || cell.themeB.isBlank()) return
                val next = if (env.themeId == cell.themeA) cell.themeB else cell.themeA
                env.setTheme(next)
                message = env.themes.firstOrNull { it.id == next }?.name ?: next
            }
            QuickSwitchAction.BRIGHTNESS -> {
                val settings = env.brightness
                val current = if (settings.useSystemBrightness) {
                    QuickSwitchSystemBrightness
                } else {
                    settings.safeCustomBrightness
                }
                val target = if (quickSwitchBrightnessMatches(current, cell.brightnessA)) cell.brightnessB else cell.brightnessA
                env.setBrightness(
                    if (target < 0f) {
                        settings.copy(useSystemBrightness = true)
                    } else {
                        settings.copy(useSystemBrightness = false, customBrightness = target)
                    }
                )
                message = if (target < 0f) {
                    env.context.getString(R.string.qs_hud_brightness_system)
                } else {
                    env.context.getString(R.string.qs_hud_brightness, (target * 100f + 0.5f).toInt())
                }
            }
            QuickSwitchAction.KEEP_SCREEN_ON -> {
                val next = !env.keepScreenOn
                env.setKeepScreenOn(next)
                message = env.context.getString(if (next) R.string.qs_hud_keep_on else R.string.qs_hud_keep_off)
            }
            QuickSwitchAction.TOGGLE_BARS -> Unit
        }
        // The first tap of the double tap already toggled the bars; put them back (or flip
        // them for the toolbar action), once now and once after the reader's own tap delay.
        val wantBars = if (cell.action == QuickSwitchAction.TOGGLE_BARS) !barsAtFirstTap else barsAtFirstTap
        env.setShowBars(wantBars)
        env.scope.launch {
            delay(450)
            env.setShowBars(wantBars)
        }
        if (message != null && icon != null) {
            hud = QuickSwitchHud(System.nanoTime(), icon, message)
        }
    }

    @Composable
    fun Sheet(context: Context, themes: List<ReaderTheme>) {
        if (showSheet) {
            ReaderQuickSwitchSheet(
                config = config,
                themes = themes,
                tapToTurnEnabled = loadTapToNavigateSetting(context),
                onConfigChange = {
                    config = it
                    saveQuickSwitchConfig(context, it)
                },
                onDismiss = { showSheet = false },
            )
        }
    }
}

@Composable
fun QuickSwitchHudHost(
    hud: QuickSwitchHud?,
    onTimeout: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    var shown by remember { mutableStateOf<QuickSwitchHud?>(null) }
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(hud?.id) {
        if (hud != null) {
            shown = hud
            visible = true
            delay(1500)
            visible = false
            onTimeout(hud.id)
        }
    }
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = fadeIn(tween(140)) +
            scaleIn(initialScale = 0.8f, animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium)) +
            slideInVertically(tween(240)) { it / 2 },
        exit = fadeOut(tween(220)) + slideOutVertically(tween(220)) { it / 2 },
    ) {
        val current = shown
        if (current != null) {
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.95f),
                contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                shadowElevation = 8.dp,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(current.icon, contentDescription = null, modifier = Modifier.size(20.dp))
                    Text(current.text, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

fun QuickSwitchAction.icon(): ImageVector? = when (this) {
    QuickSwitchAction.NONE -> null
    QuickSwitchAction.THEME -> Icons.Default.Palette
    QuickSwitchAction.BRIGHTNESS -> Icons.Default.Tune
    QuickSwitchAction.KEEP_SCREEN_ON -> Icons.Default.Smartphone
    QuickSwitchAction.TOGGLE_BARS -> Icons.Default.Visibility
}

private val QuickSwitchZoneNames = listOf(
    R.string.qs_pos_top_left, R.string.qs_pos_top_center, R.string.qs_pos_top_right,
    R.string.qs_pos_mid_left, R.string.qs_pos_center, R.string.qs_pos_mid_right,
    R.string.qs_pos_bottom_left, R.string.qs_pos_bottom_center, R.string.qs_pos_bottom_right,
)

@Composable
private fun QuickSwitchAction.label(): String = stringResource(
    when (this) {
        QuickSwitchAction.NONE -> R.string.qs_action_none
        QuickSwitchAction.THEME -> R.string.qs_action_theme
        QuickSwitchAction.BRIGHTNESS -> R.string.qs_action_brightness
        QuickSwitchAction.KEEP_SCREEN_ON -> R.string.qs_action_keep_screen_on
        QuickSwitchAction.TOGGLE_BARS -> R.string.qs_action_toggle_bars
    }
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderQuickSwitchSheet(
    config: QuickSwitchConfig,
    themes: List<ReaderTheme>,
    tapToTurnEnabled: Boolean,
    onConfigChange: (QuickSwitchConfig) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selected by remember { mutableStateOf(0) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                stringResource(R.string.qs_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                stringResource(R.string.qs_description),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.qs_enabled),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = config.enabled,
                    onCheckedChange = { onConfigChange(config.copy(enabled = it)) },
                )
            }
            Spacer(Modifier.height(12.dp))
            QuickSwitchBarZonesEditor(
                zones = config.barZones,
                onToggle = { index ->
                    onConfigChange(
                        config.copy(barZones = config.barZones.mapIndexed { i, z -> if (i == index) !z else z })
                    )
                },
            )
            Spacer(Modifier.height(24.dp))
            QuickSwitchGrid(
                config = config,
                selected = selected,
                onSelect = { selected = it },
            )
            Spacer(Modifier.height(16.dp))
            AnimatedContent(
                targetState = selected,
                transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(120)) },
                label = "quickSwitchEditor",
            ) { index ->
                QuickSwitchCellEditor(
                    index = index,
                    cell = config.cells[index],
                    themes = themes,
                    tapToTurnHint = tapToTurnEnabled && index % 3 != 1,
                    onChange = { newCell ->
                        onConfigChange(
                            config.copy(cells = config.cells.mapIndexed { i, c -> if (i == index) newCell else c })
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun QuickSwitchGrid(
    config: QuickSwitchConfig,
    selected: Int,
    onSelect: (Int) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth(0.6f)
            .aspectRatio(0.58f)
            .clip(RoundedCornerShape(24.dp))
            .border(2.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        repeat(3) { row ->
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                repeat(3) { col ->
                    val index = row * 3 + col
                    val action = config.cells[index].action
                    val isSelected = index == selected
                    val container by animateColorAsState(
                        targetValue = when {
                            isSelected -> MaterialTheme.colorScheme.primaryContainer
                            action != QuickSwitchAction.NONE -> MaterialTheme.colorScheme.secondaryContainer
                            else -> MaterialTheme.colorScheme.surfaceContainerHighest
                        },
                        animationSpec = tween(220),
                        label = "cellColor",
                    )
                    val scale by animateFloatAsState(
                        targetValue = if (isSelected) 1f else 0.95f,
                        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
                        label = "cellScale",
                    )
                    val borderWidth by animateDpAsState(if (isSelected) 2.dp else 0.dp, tween(180), label = "cellBorder")
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .graphicsLayer { scaleX = scale; scaleY = scale }
                            .clip(RoundedCornerShape(14.dp))
                            .background(container)
                            .border(borderWidth, MaterialTheme.colorScheme.primary, RoundedCornerShape(14.dp))
                            .clickable { onSelect(index) },
                        contentAlignment = Alignment.Center,
                    ) {
                        val icon = action.icon()
                        if (icon != null) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(22.dp),
                            )
                        } else {
                            Text(
                                text = (index + 1).toString(),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.outline,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickSwitchBarZonesEditor(
    zones: List<Boolean>,
    onToggle: (Int) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            stringResource(R.string.qs_bar_zones_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(4.dp))
        Text(
            stringResource(R.string.qs_bar_zones_description),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(12.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth(0.6f)
                .aspectRatio(0.58f)
                .clip(RoundedCornerShape(24.dp))
                .border(2.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(24.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .padding(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            repeat(3) { row ->
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    repeat(3) { col ->
                        val index = row * 3 + col
                        val on = zones.getOrNull(index) ?: true
                        val container by animateColorAsState(
                            targetValue = if (on) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHighest
                            },
                            animationSpec = tween(200),
                            label = "barZoneColor",
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(14.dp))
                                .background(container)
                                .clickable { onToggle(index) },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (on) {
                                Icon(
                                    imageVector = Icons.Filled.Visibility,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(22.dp),
                                )
                            } else {
                                Text(
                                    text = (index + 1).toString(),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.outline,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickSwitchCellEditor(
    index: Int,
    cell: QuickSwitchCell,
    themes: List<ReaderTheme>,
    tapToTurnHint: Boolean,
    onChange: (QuickSwitchCell) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            stringResource(R.string.qs_zone_format, stringResource(QuickSwitchZoneNames[index])),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            QuickSwitchAction.entries.forEach { action ->
                val actionIcon = action.icon()
                FilterChip(
                    selected = cell.action == action,
                    onClick = {
                        var next = cell.copy(action = action)
                        if (action == QuickSwitchAction.THEME && (next.themeA.isBlank() || next.themeB.isBlank())) {
                            val light = themes.firstOrNull { !it.isDark && it.backgroundColor.isSpecified }
                            val dark = themes.firstOrNull { it.isDark && it.backgroundColor.isSpecified }
                            next = next.copy(
                                themeA = next.themeA.ifBlank { light?.id ?: themes.firstOrNull()?.id.orEmpty() },
                                themeB = next.themeB.ifBlank { dark?.id ?: themes.lastOrNull()?.id.orEmpty() },
                            )
                        }
                        onChange(next)
                    },
                    label = { Text(action.label()) },
                    leadingIcon = if (actionIcon != null) {
                        { Icon(actionIcon, contentDescription = null, modifier = Modifier.size(18.dp)) }
                    } else null,
                )
            }
        }
        AnimatedVisibility(
            visible = cell.action == QuickSwitchAction.THEME,
            enter = expandVertically(tween(260)) + fadeIn(tween(260)),
            exit = shrinkVertically(tween(200)) + fadeOut(tween(160)),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                QuickSwitchThemePicker(
                    label = stringResource(R.string.qs_scheme_a),
                    selectedId = cell.themeA,
                    themes = themes,
                    onSelect = { onChange(cell.copy(themeA = it)) },
                )
                QuickSwitchThemePicker(
                    label = stringResource(R.string.qs_scheme_b),
                    selectedId = cell.themeB,
                    themes = themes,
                    onSelect = { onChange(cell.copy(themeB = it)) },
                )
            }
        }
        AnimatedVisibility(
            visible = cell.action == QuickSwitchAction.BRIGHTNESS,
            enter = expandVertically(tween(260)) + fadeIn(tween(260)),
            exit = shrinkVertically(tween(200)) + fadeOut(tween(160)),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                QuickSwitchBrightnessPicker(
                    label = stringResource(R.string.qs_brightness_a),
                    value = cell.brightnessA,
                    onChange = { onChange(cell.copy(brightnessA = it)) },
                )
                QuickSwitchBrightnessPicker(
                    label = stringResource(R.string.qs_brightness_b),
                    value = cell.brightnessB,
                    onChange = { onChange(cell.copy(brightnessB = it)) },
                )
            }
        }
        if (tapToTurnHint && cell.action != QuickSwitchAction.NONE) {
            Text(
                stringResource(R.string.qs_hint_tap_to_turn),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (cell.action != QuickSwitchAction.NONE) {
            TextButton(onClick = { onChange(QuickSwitchCell()) }) {
                Text(stringResource(R.string.qs_reset_zone))
            }
        }
    }
}

@Composable
private fun QuickSwitchThemePicker(
    label: String,
    selectedId: String,
    themes: List<ReaderTheme>,
    onSelect: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            themes.forEach { theme ->
                val isSelected = theme.id == selectedId
                val background = if (theme.backgroundColor.isSpecified) theme.backgroundColor else MaterialTheme.colorScheme.surface
                val foreground = if (theme.textColor.isSpecified) theme.textColor else MaterialTheme.colorScheme.onSurface
                val ring by animateDpAsState(if (isSelected) 3.dp else 1.dp, tween(180), label = "swatchRing")
                val scale by animateFloatAsState(
                    targetValue = if (isSelected) 1.08f else 1f,
                    animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium),
                    label = "swatchScale",
                )
                Column(
                    modifier = Modifier.width(60.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .graphicsLayer { scaleX = scale; scaleY = scale }
                            .clip(CircleShape)
                            .background(background)
                            .border(
                                BorderStroke(
                                    ring,
                                    if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                ),
                                CircleShape,
                            )
                            .clickable { onSelect(theme.id) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("Aa", color = foreground, style = MaterialTheme.typography.titleSmall)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        theme.name,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickSwitchBrightnessPicker(
    label: String,
    value: Float,
    onChange: (Float) -> Unit,
) {
    val isSystem = value < 0f
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            Text(
                if (isSystem) stringResource(R.string.qs_brightness_system) else "${(value * 100f).roundToInt()} %",
                style = MaterialTheme.typography.labelLarge,
            )
            Spacer(Modifier.width(8.dp))
            FilterChip(
                selected = isSystem,
                onClick = { onChange(if (isSystem) 0.5f else QuickSwitchSystemBrightness) },
                label = { Text(stringResource(R.string.qs_brightness_system)) },
            )
        }
        Slider(
            value = if (isSystem) 0.5f else value.coerceIn(0.02f, 1f),
            onValueChange = { onChange(it.coerceIn(0.02f, 1f)) },
            valueRange = 0.02f..1f,
            enabled = !isSystem,
        )
    }
}
