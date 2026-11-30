/*
 * Episteme Reader - A native Android document reader.
 * Copyright (C) 2026 Episteme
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
 *
 * mail: epistemereader@gmail.com
 */
// EpubReaderScreen.kt
@file:OptIn(ExperimentalSerializationApi::class, kotlinx.coroutines.ExperimentalCoroutinesApi::class) @file:Suppress("VariableNeverRead",
    "UnusedVariable", "Unused", "SimplifyBooleanWithConstants", "KotlinConstantConditions"
)

package com.aryan.reader.epubreader

import kotlinx.serialization.ExperimentalSerializationApi

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.webkit.WebView
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsEndWidth
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.windowInsetsStartWidth
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.ui.graphics.toArgb
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalContext
import androidx.media3.common.util.UnstableApi
import com.aryan.reader.shared.AiDefinitionResult
import com.aryan.reader.BuildConfig
import com.aryan.reader.copyPlainTextToClipboard
import com.aryan.reader.BookWordReplacementsSheet
import com.aryan.reader.BuiltInThemes
import com.aryan.reader.MainViewModel
import com.aryan.reader.R
import com.aryan.reader.ReaderBrightnessEffect
import com.aryan.reader.ReaderFileInfoDialogs
import com.aryan.reader.ReaderBrightnessSheet
import com.aryan.reader.ReaderScreenOrientationEffect
import com.aryan.reader.ReaderScreenOrientationSheet
import com.aryan.reader.ReaderThemePanel
import com.aryan.reader.RenderMode
import com.aryan.reader.audiobook.ACTION_AUDIOBOOK_STOP
import com.aryan.reader.audiobook.AudiobookPlaybackService
import com.aryan.reader.shared.SearchResult
import com.aryan.reader.shared.SummarizationResult
import com.aryan.reader.shared.AnnotationExportFormat
import com.aryan.reader.shared.AnnotationExportFormatter
import com.aryan.reader.shared.FileType
import com.aryan.reader.shared.hasSpendableBalance
import com.aryan.reader.shared.spendableDisplayText
import com.aryan.reader.shared.parseSpendGuardSentinel
import com.aryan.reader.shared.formatSpendGuardCountdown
import com.aryan.reader.shared.highlightFillCss
import com.aryan.reader.SummaryCacheManager
import com.aryan.reader.TtsSettingsSheet
import com.aryan.reader.TtsWordReplacementsSheet
import com.aryan.reader.areReaderAiFeaturesEnabled
import com.aryan.reader.isByokCloudTtsAvailable
import com.aryan.reader.isByokModelReady
import com.aryan.reader.isByokTtsReady
import com.aryan.reader.shared.ReaderAiFeature as AiFeature
import com.aryan.reader.shared.ui.SharedAnnotationExportFormatDialog
import com.aryan.reader.shared.ui.rememberSharedReaderClockTime
import com.aryan.reader.shared.ui.sharedAnnotationExportFormatOptions
import com.aryan.reader.data.CustomFontEntity
import com.aryan.reader.epub.EpubBook
import com.aryan.reader.epub.hasReadableExtractedContent
import com.aryan.reader.epub.plainTextCharacterCount
import com.aryan.reader.fetchAiDefinition
import com.aryan.reader.loadCustomThemes
import com.aryan.reader.loadGlobalTextureTransparency
import com.aryan.reader.loadBookReplacementPreferences
import com.aryan.reader.loadReaderBrightnessSettings
import com.aryan.reader.loadReaderScreenOrientationMode
import com.aryan.reader.nextInToggleCycle
import com.aryan.reader.loadEpubRightToLeftPagination
import com.aryan.reader.loadReaderThemeId
import com.aryan.reader.loadReaderSliderToggled
import com.aryan.reader.loadReaderTextureBitmap
import com.aryan.reader.loadTtsReplacementPreferences
import com.aryan.reader.readerSliderBookmarkPosition
import com.aryan.reader.readerSliderChromeColors
import com.aryan.reader.readerSliderToggleState
import com.aryan.reader.paginatedreader.CssParser
import com.aryan.reader.paginatedreader.EpubPageSpread
import com.aryan.reader.paginatedreader.EpubSpreadBlinkTag
import com.aryan.reader.paginatedreader.BookPaginator
import com.aryan.reader.paginatedreader.HeaderBlock
import com.aryan.reader.paginatedreader.IPaginator
import com.aryan.reader.paginatedreader.ListItemBlock
import com.aryan.reader.paginatedreader.Locator
import com.aryan.reader.paginatedreader.LocatorConverter
import com.aryan.reader.paginatedreader.NativeVerticalLocation
import com.aryan.reader.paginatedreader.NativeVerticalReaderScreen
import com.aryan.reader.paginatedreader.PaginatedReaderScreen
import com.aryan.reader.paginatedreader.ParagraphBlock
import com.aryan.reader.paginatedreader.QuoteBlock
import com.aryan.reader.paginatedreader.TextContentBlock
import com.aryan.reader.paginatedreader.TtsChunk
import com.aryan.reader.paginatedreader.buildEpubFontFaceCss
import com.aryan.reader.paginatedreader.data.BookCacheDatabase
import com.aryan.reader.paginatedreader.locatorForPersistence
import com.aryan.reader.paginatedreader.nativeVerticalChapterPageInfo
import com.aryan.reader.paginatedreader.nativeVerticalProgressForCompatPage
import com.aryan.reader.paginatedreader.semanticBlockModule
import com.aryan.reader.rememberSearchState
import com.aryan.reader.saveCustomThemes
import com.aryan.reader.saveGlobalTextureTransparency
import com.aryan.reader.saveBookReplacementPreferences
import com.aryan.reader.saveReaderBrightnessSettings
import com.aryan.reader.saveReaderScreenOrientationMode
import com.aryan.reader.saveEpubRightToLeftPagination
import com.aryan.reader.saveReaderThemeId
import com.aryan.reader.saveReaderSliderToggled
import com.aryan.reader.saveTtsReplacementPreferences
import com.aryan.reader.shouldRenderReaderSlider
import com.aryan.reader.shared.ReaderBookReplacementPreferences
import com.aryan.reader.shared.ReaderTtsReplacementPreferences
import com.aryan.reader.shared.ReaderLocator as SharedReaderLocator
import com.aryan.reader.shared.EpubBlockPosition
import com.aryan.reader.shared.EpubVisibleTextRange
import com.aryan.reader.shared.findEpubBookmarkForLocation
import com.aryan.reader.tts.SpeakerSamplePlayer
import com.aryan.reader.tts.TtsPlaybackManager
import com.aryan.reader.tts.isReaderTtsVoiceChangeLocked
import com.aryan.reader.tts.loadTtsMode
import com.aryan.reader.tts.loadReaderTtsOverlaySize
import com.aryan.reader.tts.readerTtsOverlayAlignmentBias
import com.aryan.reader.tts.saveReaderTtsOverlaySize
import com.aryan.reader.tts.splitTextIntoChunks
import com.aryan.reader.withTtsReplacements
import com.aryan.reader.shared.reader.ReaderJumpHistory
import com.aryan.reader.shared.reader.SharedMediaOverlayProjection
import com.aryan.reader.shared.ui.SharedMobileEpubMediaOverlayBar
import com.aryan.reader.shared.reader.mobileEpubChapterScrollFraction
import com.aryan.reader.shared.reader.mobileEpubCharacterProgress
import com.aryan.reader.shared.reader.mobileEpubCharacterDisplayProgress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.sample
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import com.aryan.reader.cardTitle
import com.aryan.reader.shared.ReaderTabKind
import com.aryan.reader.shared.isDerivedReflowBookId
import com.aryan.reader.shared.readerTabKind
import kotlinx.serialization.protobuf.ProtoBuf
import org.jsoup.Jsoup
import com.aryan.reader.shared.ui.SharedMobileReaderDrawer
import com.aryan.reader.shared.ui.SharedMobileReaderScaffold
import com.aryan.reader.shared.ui.SharedMobileReaderRecoveryGate
import com.aryan.reader.shared.ui.rememberReaderMotionPolicy
import com.aryan.reader.shared.ui.SharedReaderPageInfoBarRow
import com.aryan.reader.shared.ui.SharedReaderPageInfoBarSidePadding
import com.aryan.reader.shared.ui.sharedMobileEpubBottomChromePadding
import com.aryan.reader.shared.ui.sharedMobileEpubMediaOverlayBottomPadding
import com.aryan.reader.shared.ui.sharedMobileEpubPageInfoBarContentHeight
import com.aryan.reader.shared.ui.sharedMobileEpubPageInfoCornerClearance
import com.aryan.reader.shared.ui.SharedMobileEpubLoading
import com.aryan.reader.shared.reader.MobileEpubReaderBackAction
import com.aryan.reader.shared.reader.selectMobileEpubReaderBackAction
import org.json.JSONArray
import org.json.JSONObject
import timber.log.Timber
import java.io.File
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private const val AUTO_SCROLL_USE_SLIDER_KEY = "auto_scroll_use_slider"
private const val AUTO_SCROLL_MIN_SPEED_KEY = "auto_scroll_min_speed"
private const val AUTO_SCROLL_MAX_SPEED_KEY = "auto_scroll_max_speed"
private const val PAGE_TURN_ANIMATION_KEY = "page_turn_animation_enabled"
private const val TTS_MODE_KEY = "tts_mode"

private const val AUTO_SCROLL_IS_LOCAL_PREFIX = "auto_scroll_is_local_"
private const val AUTO_SCROLL_LOCAL_SPEED_PREFIX = "auto_scroll_local_speed_"
private const val AUTO_SCROLL_LOCAL_MIN_PREFIX = "auto_scroll_local_min_"
private const val AUTO_SCROLL_LOCAL_MAX_PREFIX = "auto_scroll_local_max_"
private const val MUSICIAN_MODE_KEY = "musician_mode_enabled"
private const val KEEP_SCREEN_ON_KEY = "keep_screen_on_enabled"
private const val HIDDEN_TOOLS_KEY = "hidden_reader_tools"
private const val TOOL_ORDER_KEY = "reader_tool_order"
private const val BOTTOM_TOOLS_KEY = "reader_bottom_tools"
private const val HIDDEN_TOOLS_DEFAULTS_VERSION_KEY = "reader_hidden_tools_defaults_version"
private const val HIDDEN_TOOLS_DEFAULTS_VERSION = 2
private const val TTS_LOCATE_REASON_INITIAL_RESTORE = "initial_restore"
private const val TTS_LOCATE_REASON_LIFECYCLE_RESUME = "lifecycle_resume"
private const val TTS_LOCATE_REASON_OVERLAY = "overlay"

private const val TAG_LINK_NAV = "LINK_NAV"
private const val TAG_VERTICAL_JITTER = "EpubVerticalJitter"
private const val TAG_STABLE_PAGE_NAV = "StablePageNav"
private const val TAG_PAGINATED_HIGHLIGHT_DIAG = "PaginatedHighlightDiag"


@Composable
fun EpubReaderScreen(
    epubBook: EpubBook,
    renderMode: RenderMode,
    initialLocator: Locator?,
    initialCfi: String?,
    initialBookmarksJson: String?,
    isProUser: Boolean,
    onNavigateBack: () -> Unit,
    onSavePosition: (locator: Locator, cfiForWebView: String?, progress: Float) -> Unit,
    onBookmarksChanged: (bookmarksJson: String) -> Unit,
    onNavigateToPro: () -> Unit,
    coverImagePath: String?,
    onRenderModeChange: (RenderMode) -> Unit,
    customFonts: List<CustomFontEntity>,
    onImportFonts: (List<Uri>) -> Unit,
    viewModel: MainViewModel
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val isReflowFile = uiState.selectedBookId?.endsWith("_reflow") == true
    val originalBookId = if (isReflowFile) uiState.selectedBookId!!.removeSuffix("_reflow") else null

    val onOpenOriginal: ((Int) -> Unit)? = if (originalBookId != null) {
        { currentChapter ->
            val originalItem = uiState.recentFiles.find { it.bookId == originalBookId }
            if (originalItem != null) {
                viewModel.switchToFileSeamlessly(originalItem, currentChapter)
            } else {
                viewModel.showBanner("Original PDF not found.", true)
            }
        }
    } else null

    val hasValidExtractionBasePath = remember(epubBook.extractionBasePath, epubBook.chapters) {
        epubBook.hasReadableExtractedContent()
    }
    var requestedContentRecovery by remember(epubBook.extractionBasePath, uiState.selectedBookId) {
        mutableStateOf(false)
    }

    LaunchedEffect(hasValidExtractionBasePath, uiState.selectedBookId, uiState.selectedEpubUri) {
        if (!hasValidExtractionBasePath && !requestedContentRecovery && uiState.selectedEpubUri != null) {
            requestedContentRecovery = true
            viewModel.recoverSelectedEpubContent()
        }
    }

    if (!hasValidExtractionBasePath) {
        val isRecovering = uiState.isLoading || (requestedContentRecovery && uiState.errorMessage == null)
        val message = uiState.errorMessage ?: if (isRecovering) {
            "Recovering book content..."
        } else {
            "Book content not found. Reopen the book to recreate its cache."
        }

        SharedMobileReaderRecoveryGate(
            message = message,
            recovering = isRecovering,
            isError = uiState.errorMessage != null,
            onBack = onNavigateBack,
        )
        return
    }

    EpubReaderHost(
        epubBook = epubBook,
        renderMode = renderMode,
        initialLocator = initialLocator,
        initialCfi = initialCfi,
        initialBookmarksJson = initialBookmarksJson,
        initialHighlightsJson = uiState.initialHighlightsJson,
        isProUser = isProUser,
        credits = uiState.credits,
        walletMicros = uiState.walletMicros,
        walletMigrated = uiState.walletMigrated,
        onNavigateBack = onNavigateBack,
        onSavePosition = onSavePosition,
        onBookmarksChanged = onBookmarksChanged,
        onHighlightsChanged = { json ->
            uiState.selectedBookId?.let { id ->
                viewModel.saveHighlights(id, json)
            }
        },
        onNavigateToPro = onNavigateToPro,
        coverImagePath = coverImagePath,
        onRenderModeChange = onRenderModeChange,
        customFonts = customFonts,
        onImportFonts = onImportFonts,
        onToggleReflow = onOpenOriginal,
        onDeleteReflow = if (isReflowFile) {
            {
                uiState.selectedBookId?.let { id ->
                    viewModel.deleteBookPermanently(id) {
                        onNavigateBack()
                    }
                }
            }
        } else null,
        stableBookId = uiState.selectedBookId,
        viewModel = viewModel
    )
}

@Suppress("ControlFlowWithEmptyBody")
@SuppressLint("UnusedBoxWithConstraintsScope", "ObsoleteSdkInt", "LocalContextGetResourceValueCall")
@androidx.annotation.OptIn(UnstableApi::class)
@RequiresApi(Build.VERSION_CODES.VANILLA_ICE_CREAM)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EpubReaderHost(
    epubBook: EpubBook,
    renderMode: RenderMode,
    initialLocator: Locator?,
    initialCfi: String?,
    initialBookmarksJson: String?,
    initialHighlightsJson: String?,
    isProUser: Boolean,
    credits: Int,
    walletMicros: Long = 0L,
    walletMigrated: Boolean = false,
    onNavigateBack: () -> Unit,
    onSavePosition: (locator: Locator, cfiForWebView: String?, progress: Float) -> Unit,
    onBookmarksChanged: (bookmarksJson: String) -> Unit,
    onHighlightsChanged: (highlightsJson: String) -> Unit,
    onNavigateToPro: () -> Unit,
    coverImagePath: String?,
    onRenderModeChange: (RenderMode) -> Unit,
    customFonts: List<CustomFontEntity>,
    onImportFonts: (List<Uri>) -> Unit,
    onToggleReflow: ((Int) -> Unit)? = null,
    onDeleteReflow: (() -> Unit)? = null,
    stableBookId: String? = null,
    viewModel: MainViewModel
) {
    val view = LocalView.current
    val context = LocalContext.current
    val motionPolicy = rememberReaderMotionPolicy()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val window = (view.context as? Activity)?.window
    val activity = context as? Activity
    val scope = rememberCoroutineScope()
    var readerBrightnessSettings by remember { mutableStateOf(loadReaderBrightnessSettings(context)) }
    var showBrightnessSheet by remember { mutableStateOf(false) }
    ReaderBrightnessEffect(window, readerBrightnessSettings)

    val updateReaderBrightness: (com.aryan.reader.ReaderBrightnessSettings) -> Unit = { settings ->
        readerBrightnessSettings = settings
        saveReaderBrightnessSettings(context, settings)
    }

    fun showBanner(message: String, isError: Boolean = false, isPersistent: Boolean = false) {
        viewModel.showBanner(message, isError, isPersistent)
    }
    DisposableEffect(window, view) {
        onDispose {
            window?.let {
                WindowCompat.getInsetsController(it, view).show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }
    val focusManager = LocalFocusManager.current
    val searchFocusRequester = remember { FocusRequester() }
    val containerFocusRequester = remember { FocusRequester() }
    val navigation = rememberEpubReaderNavigationState()

    val snackbarHostState = remember { SnackbarHostState() }

    val prefs = rememberEpubReaderReadingPrefsState(context)
    ReaderScreenOrientationEffect(prefs.screenOrientationMode)

    val dictTools = rememberEpubReaderDictionaryToolsState(context)

    val readerCacheBookId = remember(stableBookId, epubBook.title, epubBook.fileName) {
        stableBookId ?: if (epubBook.fileName.length > 20) epubBook.fileName else getBookIdForPrefs(epubBook.title)
    }
    val bookId = readerCacheBookId

    var isPageSliderVisible by remember(bookId) {
        mutableStateOf(loadReaderSliderToggled(context, bookId))
    }

    val locatorConverter = remember(context, readerCacheBookId) {
        LocatorConverter(
            bookCacheDao = BookCacheDatabase.getDatabase(context).bookCacheDao(),
            proto = ProtoBuf { serializersModule = semanticBlockModule },
            context = context,
            stableBookId = readerCacheBookId
        )
    }

    val userHighlights = remember(epubBook.title) {
        mutableStateListOf<UserHighlight>().apply {
            if (initialHighlightsJson != null) {
                addAll(parseHighlightsJson(initialHighlightsJson))
            } else {
                addAll(loadHighlightsFromPrefs(context, epubBook.title))
            }
        }
    }

    LaunchedEffect(userHighlights.size, userHighlights.toList()) {
        val json = highlightsToJson(userHighlights)
        onHighlightsChanged(json)

        if (initialHighlightsJson == null && userHighlights.isNotEmpty()) {
            clearHighlightsFromPrefs(context, epubBook.title)
        }
    }

    var isAutoScrollCollapsed by remember { mutableStateOf(false) }
    var ttsOverlaySize by remember(context) { mutableStateOf(loadReaderTtsOverlaySize(context)) }

    val autoScroll = rememberEpubReaderAutoScrollSpeedState(context, bookId)

    val currentHighlightPaletteState = remember {
        mutableStateOf(loadHighlightPalette(context))
    }
    var currentHighlightPalette by currentHighlightPaletteState

    val onUpdateHighlightPalette: (Int, Int) -> Unit = { index, newColor ->
        val newList = currentHighlightPalette.toMutableList()
        if (index in newList.indices) {
            newList[index] = newColor
            currentHighlightPalette = newList
            saveHighlightPalette(context, newList)
        }
    }

    // Dictionary
    val showDictionaryUpsellDialogState = remember { mutableStateOf(false) }
    var showDictionaryUpsellDialog by showDictionaryUpsellDialogState
    var showSummarizationUpsellDialog by remember { mutableStateOf(false) }

    @Suppress("KotlinConstantConditions") val onDictionaryLookup = { word: String ->
        val effectiveUseOnline = areReaderAiFeaturesEnabled(context) && dictTools.useOnlineDictionary

        if (effectiveUseOnline) {
            // Smart Dictionary is Pro-only (worker enforces it too). No
            // upsell when the user's own key covers definitions: the request
            // routes through BYOK and never touches credits.
            if (BuildConfig.FLAVOR != "oss" && !isProUser && !isByokModelReady(context, AiFeature.DEFINE)) {
                showDictionaryUpsellDialog = true
            } else {
                dictTools.selectedTextForAi = word
                dictTools.showAiDefinitionPopup = true
                scope.launch {
                    val token = viewModel.getAuthToken()
                    dictTools.isAiDefinitionLoading = true
                    dictTools.aiDefinitionResult = null
                    fetchAiDefinition(
                        text = word,
                        onUpdate = { chunk ->
                            val currentDefinition = dictTools.aiDefinitionResult?.definition ?: ""
                            dictTools.aiDefinitionResult = AiDefinitionResult(definition = currentDefinition + chunk)
                        },
                        authToken = token,
                        onError = { error ->
                            handleAiRequestError(
                                error = error,
                                navigation = navigation,
                                onInsufficientCredits = {
                                    navigation.showInsufficientCreditsDialog = true
                                    dictTools.showAiDefinitionPopup = false
                                    dictTools.isAiDefinitionLoading = false
                                },
                                onGuardNotice = { dictTools.isAiDefinitionLoading = false },
                                onOtherError = {
                                    dictTools.aiDefinitionResult = AiDefinitionResult(error = error)
                                }
                            )
                        },
                        onFinish = { dictTools.isAiDefinitionLoading = false },
                        context = context
                    )
                }
            }
        } else {
            if (!dictTools.selectedDictPackage.isNullOrEmpty()) {
                ExternalDictionaryHelper.launchDictionary(context, dictTools.selectedDictPackage!!, word)
            } else {
                Toast.makeText(context, context.getString(R.string.toast_select_dictionary_first), Toast.LENGTH_SHORT).show()
                dictTools.showDictionarySettingsSheet = true
            }
        }
    }

    val onTranslateLookup = { text: String ->
        if (!dictTools.selectedTranslatePackage.isNullOrEmpty()) {
            ExternalDictionaryHelper.launchTranslate(context, dictTools.selectedTranslatePackage!!, text)
        } else {
            Toast.makeText(context, context.getString(R.string.toast_select_translate_first), Toast.LENGTH_SHORT).show()
            dictTools.showDictionarySettingsSheet = true
        }
    }

    val onSearchLookup = { text: String ->
        if (!dictTools.selectedSearchPackage.isNullOrEmpty()) {
            ExternalDictionaryHelper.launchSearch(context, dictTools.selectedSearchPackage!!, text)
        } else {
            Toast.makeText(context, context.getString(R.string.toast_select_search_first), Toast.LENGTH_SHORT).show()
            dictTools.showDictionarySettingsSheet = true
        }
    }

    val summaryCacheManager = remember(context) { SummaryCacheManager(context) }
    var showRecapPopup by remember { mutableStateOf(false) }

    val currentRenderModeState = remember(renderMode) { mutableStateOf(renderMode) }
    var currentRenderMode by currentRenderModeState
    var useNativeVerticalRenderer by remember { mutableStateOf(loadNativeVerticalRenderer(context)) }
    val isNativeVerticalMode = currentRenderMode == RenderMode.VERTICAL_SCROLL && useNativeVerticalRenderer
    var epubJumpHistory by remember(readerCacheBookId) { mutableStateOf(ReaderJumpHistory()) }
    val lastKnownLocatorState = remember(initialLocator) { mutableStateOf(initialLocator) }
    var lastKnownLocator by lastKnownLocatorState

    LaunchedEffect(useNativeVerticalRenderer) {
        saveNativeVerticalRenderer(context, useNativeVerticalRenderer)
    }

    val bottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val roundedCornerBottomPadding = rememberBottomRoundedCornerPadding(view)
    val pageInfoCornerBottomPadding = roundedCornerBottomPadding.coerceAtMost(8.dp)

    val bookmarksState = remember(epubBook.title) {
        mutableStateOf(
            loadBookmarks(context, epubBook.title, epubBook.chapters, initialBookmarksJson).also {
                Timber.d("Initial load for '${epubBook.title}': ${it.size} bookmarks loaded -> $it")
            }
        )
    }
    var bookmarks by bookmarksState

    LaunchedEffect(bookmarks) {
        Timber.d("Bookmarks changed, saving...")
        onBookmarksChanged(bookmarksToJson(bookmarks))
    }

    var activeBookmarkInVerticalView by remember { mutableStateOf<Bookmark?>(null) }
    val addBookmarkRequestState = remember { mutableStateOf(false) }
    var addBookmarkRequest by addBookmarkRequestState
    val isChapterReadyForBookmarkCheckState = remember { mutableStateOf(false) }
    var isChapterReadyForBookmarkCheck by isChapterReadyForBookmarkCheckState
    var lastBookmarkCheckTime by remember { mutableLongStateOf(0L) }
    val isSwitchingToPaginatedState = remember { mutableStateOf(false) }
    var isSwitchingToPaginated by isSwitchingToPaginatedState

    val initialIsAppearanceLightStatusBars = remember(window, view) {
        window?.let {
            WindowCompat.getInsetsController(
                it,
                view
            ).isAppearanceLightStatusBars
        } == true
    }
    val initialSystemBarsBehavior = remember(window, view) {
        window?.let { WindowCompat.getInsetsController(it, view).systemBarsBehavior }
            ?: WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    }

    val keyboardController = LocalSoftwareKeyboardController.current
    val isSavingAndExitingState = remember { mutableStateOf(false) }
    var isSavingAndExiting by isSavingAndExitingState

    val ttsShouldStartOnChapterLoadState = remember { mutableStateOf(false) }
    var ttsShouldStartOnChapterLoad by ttsShouldStartOnChapterLoadState
    val userStoppedTtsState = remember { mutableStateOf(false) }
    var userStoppedTts by userStoppedTtsState
    val ttsChapterIndexState = remember { mutableStateOf<Int?>(null) }
    var ttsChapterIndex by ttsChapterIndexState
    var pendingTtsLocateRequest by remember { mutableStateOf(false) }
    var pendingTtsLocateReason by remember { mutableStateOf<String?>(null) }
    var hasQueuedInitialTtsLocate by remember(epubBook.title) { mutableStateOf(false) }
    var isDetachedFromVerticalTts by remember { mutableStateOf(false) }
    var detachedVerticalTtsChunkKey by remember { mutableStateOf<String?>(null) }
    var suppressNextVerticalTtsDetach by remember { mutableStateOf(false) }

    val searchHighlightTargetState = remember { mutableStateOf<SearchResult?>(null) }
    var searchHighlightTarget by searchHighlightTargetState
    val lastHighlightClickTimeState = remember { mutableLongStateOf(0L) }
    var lastHighlightClickTime by lastHighlightClickTimeState
    val lastScrollHideTimeState = remember { mutableLongStateOf(0L) }
    var lastScrollHideTime by lastScrollHideTimeState

    val webViewRefForTtsState = remember { mutableStateOf<WebView?>(null) }
    var webViewRefForTts by webViewRefForTtsState

    val isVerticalRestoreSettledState = remember { mutableStateOf(true) }
    var isVerticalRestoreSettled by isVerticalRestoreSettledState
    var verticalRestoreStartedAtMillis by remember { mutableLongStateOf(0L) }

    // Last position handed to the persistence layer. The locator doubles as the dedupe key for
    // the background flush so lifecycle events never re-write a position already stored, and the
    // CFI is retained separately because the vertical surface restores from it: writing a position
    // without one would fall the next open back to a chapter-start restore.
    val lastPersistedLocatorState = remember { mutableStateOf(initialLocator) }
    var lastPersistedLocator by lastPersistedLocatorState
    val lastPersistedCfiState = remember { mutableStateOf(initialCfi) }
    var lastPersistedCfi by lastPersistedCfiState
    var lastPersistedCfiChapter by remember { mutableIntStateOf(initialLocator?.chapterIndex ?: -1) }
    // Total text length used only as a fallback when measured paginator pages or a
    // resolvable EPUB locator are not available.
    val statsTotalChars = remember(epubBook) {
        epubBook.chapters.sumOf { it.plainTextCharacterCount().toLong() }.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
    }
    val emitReadingPosition by rememberUpdatedState<(Locator, String?, Float) -> Unit>({ locator, cfi, progress ->
        lastPersistedLocator = locator
        if (!cfi.isNullOrBlank()) {
            lastPersistedCfi = cfi
            lastPersistedCfiChapter = locator.chapterIndex
        }
        // Fallback for page counting. It uses the same book key as the viewport reports below (the
        // old call in AppNavigation used a different key whenever there was no stable book id, which
        // split one book into two page ledgers).
        com.aryan.reader.stats.ReadingSessionTracker.onEpubProgress(readerCacheBookId, progress, statsTotalChars)
        onSavePosition(locator, cfi, progress)
    })

    val showAiHubSheetState = remember { mutableStateOf(false) }
    var showAiHubSheet by showAiHubSheetState
    val summarizationResultState = remember { mutableStateOf<SummarizationResult?>(null) }
    var summarizationResult by summarizationResultState
    val isSummarizationLoadingState = remember { mutableStateOf(false) }
    var isSummarizationLoading by isSummarizationLoadingState

    val recapResultState = remember { mutableStateOf<SummarizationResult?>(null) }
    var recapResult by recapResultState
    val isRecapLoadingState = remember { mutableStateOf(false) }
    var isRecapLoading by isRecapLoadingState
    var recapProgressMessage by remember { mutableStateOf("") }
    val isRequestingRecapCfiState = remember { mutableStateOf(false) }
    var isRequestingRecapCfi by isRequestingRecapCfiState

    val epubSearcher = remember(epubBook) { createEpubSearcher(epubBook) }

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    // A reflowed PDF is a reading mode of a fixed-layout document, not a book of its own: neither
    // the drawer nor the tab strip may offer or own a text tab while one is open.
    val reflowSession = uiState.selectedBookId?.isDerivedReflowBookId() == true
    val showBarsState = remember { mutableStateOf(false) }
    var showBars by showBarsState
    val chapters = remember(epubBook.chapters) { epubBook.chapters }

    LaunchedEffect(epubBook, uiState.selectedBookId) {
        showBars = false
    }

    var readerImages by remember(epubBook) { mutableStateOf<List<EpubReaderImageReference>>(emptyList()) }
    var readerImagesLoaded by remember(epubBook) { mutableStateOf(false) }

    LaunchedEffect(epubBook, drawerState.isOpen) {
        if (!drawerState.isOpen || readerImagesLoaded) return@LaunchedEffect
        readerImages = withContext(Dispatchers.IO) {
            if (prefs.hideImages) emptyList() else epubBook.readerImageReferencesForDrawer()
        }
        readerImagesLoaded = true
    }

    val currentChapterIndexState = rememberSaveable(epubBook.title) {
        mutableIntStateOf(
            initialLocator?.chapterIndex?.coerceIn(0, max(0, chapters.size - 1)) ?: 0
        )
    }
    var currentChapterIndex by currentChapterIndexState

    LaunchedEffect(chapters.size) {
        epubJumpHistory = epubJumpHistory.pruned(chapters.size)
    }

    val paginatorState = remember { mutableStateOf<IPaginator?>(null) }
    var paginator by paginatorState
    // Two-page split view (global Visual Options toggle, paginated mode only):
    // the pager speaks spreads while BookPaginator speaks book pages. The
    // helpers below are the only spread<->book boundary; everything else stays
    // in book-page space. Mirrors shared ReaderSpreadLayout semantics.
    // NOTE: pageCount reads state directly (not the isTwoPageSpread val) so a
    // remembered PagerState never observes a stale spread flag.
    val isTwoPageSpread = prefs.pageSpreadMode == ReaderPageSpreadMode.TWO_PAGE &&
        currentRenderMode == RenderMode.PAGINATED
    val paginatedPagerState = rememberPagerState(pageCount = {
        val twoPage = prefs.pageSpreadMode == ReaderPageSpreadMode.TWO_PAGE &&
            currentRenderMode == RenderMode.PAGINATED
        EpubPageSpread.spreadCount((paginator as? BookPaginator)?.totalPageCount ?: 0, twoPage)
    })
    fun totalBookPageCount(): Int = (paginator as? BookPaginator)?.totalPageCount ?: 0
    fun spreadToBookPage(spreadIndex: Int): Int =
        EpubPageSpread.spreadToBookPage(spreadIndex, totalBookPageCount(), isTwoPageSpread)
    fun bookPageToSpread(bookPage: Int): Int =
        EpubPageSpread.bookPageToSpread(bookPage, totalBookPageCount(), isTwoPageSpread)
    fun currentSpreadFirstBookPage(): Int = spreadToBookPage(paginatedPagerState.currentPage)
    fun currentSpreadBookPages(): List<Int> =
        EpubPageSpread.visibleBookPages(paginatedPagerState.currentPage, totalBookPageCount(), isTwoPageSpread)
    val isPagerInitializedState = remember(initialLocator) { mutableStateOf(initialLocator == null) }
    var isPagerInitialized by isPagerInitializedState
    val paginatedExplicitNavigationEpochState = remember(epubBook) { mutableLongStateOf(0L) }
    var paginatedExplicitNavigationEpoch by paginatedExplicitNavigationEpochState
    val paginatedExplicitNavigationAnchorState = remember(epubBook) { mutableStateOf<Locator?>(null) }
    var paginatedExplicitNavigationAnchor by paginatedExplicitNavigationAnchorState

    val ttsController = viewModel.ttsController
    val ttsState by ttsController.ttsState.collectAsStateWithLifecycle()

    val totalBookLengthChars = remember(chapters) {
        chapters.sumOf { it.plainTextCharacterCount().toLong() }
    }

    // Cumulative character offset at which each chapter starts; the last entry is the book total.
    val chapterStartChars = remember(chapters) {
        val starts = LongArray(chapters.size + 1)
        chapters.forEachIndexed { index, chapter ->
            starts[index + 1] = starts[index] + chapter.plainTextCharacterCount().toLong()
        }
        starts
    }

    val topVisibleChunkIndexState = remember { mutableIntStateOf(0) }
    var topVisibleChunkIndex by topVisibleChunkIndexState
    val loadedChunkCountState = remember { mutableIntStateOf(1) }
    var loadedChunkCount by loadedChunkCountState
    val loadUpToChunkIndexState = remember(currentChapterIndex) { mutableIntStateOf(0) }
    var loadUpToChunkIndex by loadUpToChunkIndexState

    val chapterChunksState = remember(currentChapterIndex) { mutableStateOf<List<String>>(emptyList()) }
    var chapterChunks by chapterChunksState
    val chapterChunkElementStartIndicesState = remember(currentChapterIndex) { mutableStateOf<List<Int>>(emptyList()) }
    var chapterChunkElementStartIndices by chapterChunkElementStartIndicesState
    val chapterChunkElementCountsState = remember(currentChapterIndex) { mutableStateOf<List<Int>>(emptyList()) }
    var chapterChunkElementCounts by chapterChunkElementCountsState
    val chapterHeadState = remember(currentChapterIndex) { mutableStateOf("") }
    var chapterHead by chapterHeadState
    // Font sibling expansion stats font directories on disk (File.isFile/listFiles) and
    // parses every stylesheet; on books with huge font dirs or slow storage that blocks the
    // main thread and ANRs (see docs/crashlytics-triage.md#5). Build it on IO with an empty
    // initial value — ChapterWebView re-injects combined CSS via JS when it arrives, so the
    // only cost is custom fonts popping in late instead of an ANR.
    val epubFontFaceCss by produceState("", epubBook.css, epubBook.extractionBasePath) {
        value = withContext(Dispatchers.IO) {
            val fontFaces = epubBook.css.flatMap { (path, content) ->
                CssParser.parseFontFaces(
                    cssContent = content,
                    cssPath = path,
                    constraints = Constraints(maxWidth = 1, maxHeight = 1),
                    isDarkTheme = false,
                    adaptThemeColors = false
                )
            }
            buildEpubFontFaceCss(fontFaces, epubBook.extractionBasePath)
        }
    }
    val isChapterParsingState = remember(currentChapterIndex) { mutableStateOf(true) }
    var isChapterParsing by isChapterParsingState

    val cfiToLoadState = remember { mutableStateOf(initialCfi) }
    var cfiToLoad by cfiToLoadState
    val fragmentToLoadState = remember { mutableStateOf<String?>(null) }
    var fragmentToLoad by fragmentToLoadState
    val imageToLoadState = remember { mutableStateOf<EpubReaderImageReference?>(null) }
    var imageToLoad by imageToLoadState
    var isInitialCfiLoad by remember(initialLocator) { mutableStateOf(initialLocator != null) }
    var bookmarkPageMap by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    var bookmarkLocatorMap by remember { mutableStateOf<Map<String, Locator>>(emptyMap()) }

    LaunchedEffect(Unit) {
        Timber.tag("POS_DIAG").d("Reader Opening: initialLocator=$initialLocator, initialCfi=$initialCfi")
        Timber.tag(TAG_EPUB_PAGINATED_OPEN_DIAG).d(
            "open_start mode=$currentRenderMode initialLocator=$initialLocator initialCfi=${initialCfi?.take(80)} bookId=$bookId"
        )
    }

    val initialScrollTargetForChapterState = rememberSaveable(epubBook.title) {
        mutableStateOf(if (initialLocator != null) null else ChapterScrollPosition.START)
    }
    var initialScrollTargetForChapter by initialScrollTargetForChapterState

    val pullToPrevProgressState = remember { mutableFloatStateOf(0f) }
    var pullToPrevProgress by pullToPrevProgressState
    val pullToNextProgressState = remember { mutableFloatStateOf(0f) }
    var pullToNextProgress by pullToNextProgressState


    val density = LocalDensity.current
    val dragThresholdPx = with(density) { DRAG_TO_CHANGE_CHAPTER_THRESHOLD_DP.toPx() * prefs.pullToTurnMultiplier }

    val currentScrollYPositionState = rememberSaveable(epubBook.title) {
        mutableIntStateOf(0)
    }
    var currentScrollYPosition by currentScrollYPositionState

    val currentScrollHeightValueState = remember { mutableIntStateOf(0) }
    var currentScrollHeightValue by currentScrollHeightValueState
    val currentClientHeightValueState = remember { mutableIntStateOf(0) }
    var currentClientHeightValue by currentClientHeightValueState
    val nativeVerticalCurrentPageState = rememberSaveable(epubBook.title) { mutableIntStateOf(0) }
    var nativeVerticalCurrentPage by nativeVerticalCurrentPageState
    val nativeVerticalTotalPagesState = remember { mutableIntStateOf(0) }
    var nativeVerticalTotalPages by nativeVerticalTotalPagesState
    val nativeVerticalProgressState = remember { mutableFloatStateOf(0f) }
    var nativeVerticalProgress by nativeVerticalProgressState
    val nativeVerticalLocationState = remember { mutableStateOf<NativeVerticalLocation?>(null) }
    var nativeVerticalLocation by nativeVerticalLocationState
    val verticalScrollRequests = rememberEpubReaderVerticalScrollRequests()

    fun currentNativeVerticalLocator(): Locator? {
        val bookPaginator = paginator as? BookPaginator
        val pageChapterIndex = bookPaginator?.findChapterIndexForPage(nativeVerticalCurrentPage)
        return nativeVerticalLocation?.locatorForPersistence()
            ?: lastKnownLocator?.takeIf { pageChapterIndex == null || it.chapterIndex == pageChapterIndex }
            ?: bookPaginator?.getLocatorForPage(nativeVerticalCurrentPage)
    }

    fun requestNativeVerticalLocatorScroll(
        locator: Locator?,
        fallbackPage: Int? = null,
        fallbackChapterIndex: Int? = locator?.chapterIndex,
        keepVisible: Boolean = false
    ) {
        if (locator != null) {
            verticalScrollRequests.nativeVerticalScrollRequest = null
            verticalScrollRequests.nativeVerticalProgressScrollRequest = null
            verticalScrollRequests.nativeVerticalLocatorScrollRequest = locator
            verticalScrollRequests.nativeVerticalLocatorScrollRequestId += 1L
            verticalScrollRequests.nativeVerticalLocatorScrollKeepVisible = keepVisible
            lastKnownLocator = locator
            currentChapterIndex = locator.chapterIndex
        } else if (fallbackPage != null) {
            verticalScrollRequests.nativeVerticalScrollRequest = fallbackPage
            verticalScrollRequests.nativeVerticalLocatorScrollKeepVisible = false
            fallbackChapterIndex?.let { currentChapterIndex = it }
        }
    }

    fun requestNativeVerticalProgressScroll(progressPercent: Float) {
        verticalScrollRequests.nativeVerticalProgressScrollRequest = progressPercent.coerceIn(0f, 100f)
        verticalScrollRequests.nativeVerticalProgressScrollRequestId += 1L
    }

    val currentBookProgress by remember(
        currentChapterIndex,
        currentScrollYPosition,
        currentScrollHeightValue,
        currentClientHeightValue,
        totalBookLengthChars,
        isNativeVerticalMode,
        nativeVerticalProgress
    ) {
        derivedStateOf {
            if (isNativeVerticalMode) {
                return@derivedStateOf nativeVerticalProgress.coerceIn(0f, 100f)
            }
            if (totalBookLengthChars > 0) {
                val completedCharsInPreviousChapters =
                    chapters.take(currentChapterIndex)
                        .sumOf { it.plainTextCharacterCount().toLong() }

                val progressWithinChapter = mobileEpubChapterScrollFraction(
                    scrollY = currentScrollYPosition,
                    scrollHeight = currentScrollHeightValue,
                    clientHeight = currentClientHeightValue
                )

                val currentChapterLengthChars =
                    chapters.getOrNull(currentChapterIndex)?.plainTextCharacterCount()?.toLong() ?: 0L
                val charsScrolledInCurrentChapter = (progressWithinChapter * currentChapterLengthChars).toLong()
                val isLastChapter = currentChapterIndex == chapters.size - 1
                val isAtEndOfBook = isLastChapter && (currentScrollYPosition + currentClientHeightValue) >= (currentScrollHeightValue - 2)
                mobileEpubCharacterProgress(
                    totalBookCharacters = totalBookLengthChars,
                    completedChapterCharacters = completedCharsInPreviousChapters,
                    currentChapterOffset = charsScrolledInCurrentChapter,
                    isAtEndOfBook = isAtEndOfBook
                )
            } else {
                0f
            }
        }
    }


    var isFormatLocal by remember { mutableStateOf(loadFormatIsLocal(context, bookId)) }
    val format = remember(isFormatLocal, bookId) { EpubReaderFormatState(context, bookId, isFormatLocal) }

    var showFontSelectionSheet by remember { mutableStateOf(false) }
    val fontSheetState = rememberModalBottomSheetState()
    var showNewTabSheet by remember { mutableStateOf(false) }
    val newTabSheetState = rememberModalBottomSheetState()

    LaunchedEffect(format.currentFontSizeEm, format.currentLineHeight, format.currentParagraphGap, format.currentImageSize, format.currentHorizontalMargin, format.currentVerticalMargin, format.currentFontFamily, format.currentCustomFontPath, format.currentTextAlign, format.currentFontWeight, format.currentLetterSpacing, format.currentSpreadGapDp, isFormatLocal) {
        if (isFormatLocal) {
            saveLocalReaderSettings(
                context, bookId, format.currentFontSizeEm, format.currentLineHeight, format.currentParagraphGap, format.currentImageSize, format.currentHorizontalMargin, format.currentVerticalMargin, format.currentFontFamily, format.currentCustomFontPath, format.currentTextAlign, format.currentFontWeight, format.currentLetterSpacing, format.currentSpreadGapDp
            )
        } else {
            saveReaderSettings(
                context, format.currentFontSizeEm, format.currentLineHeight, format.currentParagraphGap, format.currentImageSize, format.currentHorizontalMargin, format.currentVerticalMargin, format.currentFontFamily, format.currentCustomFontPath, format.currentTextAlign, format.currentFontWeight, format.currentLetterSpacing, format.currentSpreadGapDp
            )
        }
    }

    val configuration = LocalConfiguration.current
    var lastOrientation by remember { mutableIntStateOf(configuration.orientation) }

    LaunchedEffect(configuration.orientation) {
        if (lastOrientation != configuration.orientation) {
            lastOrientation = configuration.orientation
            if (currentRenderMode == RenderMode.VERTICAL_SCROLL) {
                lastKnownLocator?.let { locator ->
                    scope.launch {
                        val cfi = locatorConverter.getCfiFromLocator(epubBook, locator)
                        if (cfi != null) {
                            delay(300L)
                            webViewRefForTts?.evaluateJavascript("javascript:window.scrollToCfi('${escapeJsString(cfi)}');", null)
                        }
                    }
                }
            }
        }
    }

    LaunchedEffect(ttsState.errorMessage) {
        ttsState.errorMessage?.let { message ->
            if (message == "INSUFFICIENT_CREDITS") {
                navigation.showInsufficientCreditsDialog = true
                ttsController.stop()
            } else {
                val guard = parseSpendGuardSentinel(message)
                if (guard != null) {
                    navigation.aiSpendNotice = guard
                    // Spend cap halts like an empty wallet; rate limit auto-retries
                    // once in the playback manager, so playback continues.
                    if (guard.first == "DAILY_SPEND_LIMIT") ttsController.stop()
                } else {
                    showBanner(message, isError = true)
                }
            }
        }
    }

    // Rate-limit countdown banner (auto-dismisses; playback auto-retried once).
    val spendNotice = navigation.aiSpendNotice
    LaunchedEffect(spendNotice) {
        if (spendNotice?.first == "RATE_LIMITED") {
            showBanner(
                context.getString(
                    R.string.snackbar_rate_limited_retry,
                    formatSpendGuardCountdown(spendNotice.second)
                ),
                isError = true
            )
            navigation.aiSpendNotice = null
        }
    }

    val searchState = rememberSearchState(scope = scope, searcher = epubSearcher)
    val isEpubSliderReady = when {
        isNativeVerticalMode -> nativeVerticalTotalPages > 0
        currentRenderMode == RenderMode.VERTICAL_SCROLL -> true
        else -> paginatedPagerState.pageCount > 0
    }
    val epubSliderChromeVisible = shouldRenderReaderSlider(
        isToggledOn = isPageSliderVisible,
        isBottomChromeVisible = showBars,
        isSearchActive = searchState.isSearchActive
    ) && isEpubSliderReady
    val speakerPlayer = remember(context, scope) {
        SpeakerSamplePlayer(context, scope, getAuthToken = { viewModel.getAuthToken() })
    }

    val isAutoScrollModeActiveState = remember { mutableStateOf(false) }
    var isAutoScrollModeActive by isAutoScrollModeActiveState
    val isAutoScrollPlayingState = remember { mutableStateOf(false) }
    var isAutoScrollPlaying by isAutoScrollPlayingState
    var isAutoScrollTempPaused by remember { mutableStateOf(false) }
    val autoScrollResumeJob = remember { mutableStateOf<Job?>(null) }

    LaunchedEffect(isNativeVerticalMode) {
        if (isNativeVerticalMode) {
            webViewRefForTts = null
        } else {
            nativeVerticalLocation = null
        }
    }

    val isMusicianModeState = remember { mutableStateOf(loadMusicianMode(context)) }
    var isMusicianMode by isMusicianModeState
    var autoScrollUseSlider by remember { mutableStateOf(loadAutoScrollUseSlider(context)) }

    var isKeepScreenOn by remember { mutableStateOf(loadKeepScreenOn(context)) }

    DisposableEffect(isKeepScreenOn) {
        view.keepScreenOn = isKeepScreenOn
        onDispose {
            view.keepScreenOn = false
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            Timber.d("Disposing sample MediaPlayer.")
            speakerPlayer.release()
        }
    }

    fun updateAutoScrollState(playing: Boolean, speed: Float) {
        val effectivePlaying = playing && !isAutoScrollTempPaused
        updateAutoScrollJs(webViewRefForTts, effectivePlaying, speed * 0.5f)
    }

    fun triggerAutoScrollTempPause(durationMs: Long) {
        if (!isAutoScrollModeActive || !isAutoScrollPlaying) return

        autoScrollResumeJob.value?.cancel()

        isAutoScrollTempPaused = true
        updateAutoScrollState(isAutoScrollPlaying, autoScroll.autoScrollSpeed)

        autoScrollResumeJob.value = scope.launch {
            delay(durationMs)
            if (isActive && isAutoScrollModeActive && isAutoScrollPlaying) {
                isAutoScrollTempPaused = false
                @Suppress("KotlinConstantConditions") updateAutoScrollState(isAutoScrollPlaying, autoScroll.autoScrollSpeed)
            }
        }
    }

    LaunchedEffect(isAutoScrollModeActive, isAutoScrollPlaying, autoScroll.autoScrollSpeed, isAutoScrollTempPaused, isNativeVerticalMode) {
        if (isNativeVerticalMode) {
            webViewRefForTts?.evaluateJavascript("javascript:window.autoScroll.stop();", null)
        } else if (isAutoScrollModeActive) {
            updateAutoScrollState(isAutoScrollPlaying, autoScroll.autoScrollSpeed)
        } else {
            webViewRefForTts?.evaluateJavascript("javascript:window.autoScroll.stop();", null)
        }
    }

    // While auto-scroll is playing, the bars stay hidden. Scrolling, flinging or
    // other incidental events must not bring them back. A tap that pauses
    // auto-scroll flips isAutoScrollPlaying to false in the same step it shows
    // the bars, so pausing still reveals them.
    LaunchedEffect(showBars, isAutoScrollModeActive, isAutoScrollPlaying) {
        if (isAutoScrollModeActive && isAutoScrollPlaying && showBars &&
            !searchState.isSearchActive && !isPageSliderVisible
        ) {
            showBars = false
            navigation.showFormatAdjustmentBars = false
        }
    }

    LaunchedEffect(isNativeVerticalMode, isAutoScrollModeActive, isAutoScrollPlaying, autoScroll.autoScrollSpeed, isAutoScrollTempPaused) {
        if (!isNativeVerticalMode) return@LaunchedEffect
        // Frame-synchronised and time-based: the distance per frame follows the real
        // frame time, so speed is steady and not tied to delay(16) + overhead.
        var lastFrameNanos = 0L
        while (isActive && isAutoScrollModeActive && isAutoScrollPlaying && !isAutoScrollTempPaused) {
            val frameNanos = androidx.compose.runtime.withFrameNanos { it }
            val dtSeconds = if (lastFrameNanos == 0L) 0f
            else ((frameNanos - lastFrameNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
            lastFrameNanos = frameNanos

            if (nativeVerticalLocation?.isAtEnd == true) {
                isAutoScrollPlaying = false
                break
            }
            // Speed is "px per frame at 60 fps" (as before: speed * 0.5).
            val pxPerSecond = autoScroll.autoScrollSpeed.coerceAtLeast(0f) * 0.5f * 60f
            // Keep a not-yet-consumed request so no distance is lost between frames.
            val carried = verticalScrollRequests.nativeVerticalScrollDeltaRequest ?: 0f
            val delta = carried + pxPerSecond * dtSeconds
            if (delta > 0f) {
                verticalScrollRequests.nativeVerticalScrollDeltaRequestId += 1L
                verticalScrollRequests.nativeVerticalScrollDeltaAnimated = false
                verticalScrollRequests.nativeVerticalScrollDeltaRequest = delta
            }
        }
    }

    var showPermissionRationaleDialog by remember { mutableStateOf(false) }
    var showTtsSettingsSheet by remember { mutableStateOf(false) }
    var showTtsReplacementsSheet by remember { mutableStateOf(false) }
    var showBookReplacementsSheet by remember { mutableStateOf(false) }
    var showTtsControlsSheet by remember { mutableStateOf(false) }
    var showThemePanel by remember { mutableStateOf(false) }
    var showPaletteManager by remember { mutableStateOf(false) }
    var ttsReplacementPreferences by remember { mutableStateOf(loadTtsReplacementPreferences(context)) }
    val updateTtsReplacementPreferences: (ReaderTtsReplacementPreferences) -> Unit = { next ->
        ttsReplacementPreferences = next
        saveTtsReplacementPreferences(context, next)
    }
    val bookReplacementPreferencesState = remember { mutableStateOf(loadBookReplacementPreferences(context)) }
    var bookReplacementPreferences by bookReplacementPreferencesState
    val updateBookReplacementPreferences: (ReaderBookReplacementPreferences) -> Unit = { next ->
        bookReplacementPreferences = next
        saveBookReplacementPreferences(context, next)
    }
    val bookReplacementSignature = remember(bookReplacementPreferences, bookId) {
        bookReplacementPreferences.signatureForFile(bookId)
    }

    var currentThemeId by remember { mutableStateOf(loadReaderThemeId(context)) }
    var customThemes by remember { mutableStateOf(loadCustomThemes(context)) }
    var globalTextureTransparency by remember { mutableFloatStateOf(loadGlobalTextureTransparency(context)) }

    val activeTheme = remember(currentThemeId, customThemes) {
        BuiltInThemes.find { it.id == currentThemeId }
            ?: customThemes.find { it.id == currentThemeId }
            ?: BuiltInThemes[0]
    }

    val systemIsDark = isSystemInDarkTheme()
    val isDarkTheme = if (activeTheme.id == "system") systemIsDark else activeTheme.isDark

    val effectiveBg = remember(activeTheme, systemIsDark) {
        if (activeTheme.id == "system") {
            if (systemIsDark) Color(0xFF121212) else Color(0xFFFFFFFF)
        } else activeTheme.backgroundColor
    }
    val effectiveText = remember(activeTheme, systemIsDark) {
        if (activeTheme.id == "system") {
            if (systemIsDark) Color(0xFFE0E0E0) else Color(0xFF000000)
        } else activeTheme.textColor
    }
    val epubReaderSliderColors = readerSliderChromeColors(
        pageBackground = effectiveBg,
        pageText = effectiveText,
        themePrimary = MaterialTheme.colorScheme.primary
    )
    val activeTextureId = activeTheme.textureId
    val activeTextureAlpha = 1f - globalTextureTransparency
    val activeTextureBitmap = remember(activeTextureId) {
        loadReaderTextureBitmap(context, activeTextureId)
    }
    val activeTextureModifier = activeTextureBitmap?.let { bitmap ->
        Modifier.drawBehind {
            drawRect(
                brush = ShaderBrush(ImageShader(bitmap, TileMode.Repeated, TileMode.Repeated)),
                blendMode = BlendMode.SrcOver,
                alpha = activeTextureAlpha.coerceIn(0f, 1f)
            )
        }
    } ?: Modifier

    val infoBarBgColor = remember(effectiveBg, isDarkTheme) {
        val overlayAlpha = if (isDarkTheme) 0.08f else 0.06f
        val overlayColor = if (isDarkTheme) Color.White else Color.Black
        val outR = overlayColor.red * overlayAlpha + effectiveBg.red * (1 - overlayAlpha)
        val outG = overlayColor.green * overlayAlpha + effectiveBg.green * (1 - overlayAlpha)
        val outB = overlayColor.blue * overlayAlpha + effectiveBg.blue * (1 - overlayAlpha)
        Color(outR, outG, outB).copy(alpha = 0.95f)
    }

    val currentChapterInPaginatedMode by remember {
        derivedStateOf {
            if (currentRenderMode == RenderMode.PAGINATED) {
                (paginator as? BookPaginator)?.findChapterIndexForPage(currentSpreadFirstBookPage())
            } else {
                null
            }
        }
    }

    fun isActiveReaderTtsForCurrentBook(): Boolean {
        val isReaderSession = ttsState.playbackSource == "READER"
        val hasReaderSessionState =
            ttsState.isPlaying ||
                ttsState.isLoading ||
                ttsState.sessionFinished ||
                ttsState.chapterIndex != null ||
                !ttsState.currentWordSourceCfi.isNullOrBlank() ||
                !ttsState.sourceCfi.isNullOrBlank() ||
                !ttsState.currentText.isNullOrBlank()
        val isSameBook = ttsState.bookId?.let { it == bookId }
            ?: (ttsState.bookTitle == null || ttsState.bookTitle == epubBook.title)
        return isReaderSession && hasReaderSessionState && isSameBook
    }

    fun getActiveTtsChapterIndex(): Int? = ttsState.chapterIndex ?: ttsChapterIndex

    fun buildTtsDiagState(): String {
        val sourceCfiPreview = ttsState.sourceCfi?.take(48)
        val pendingCfiPreview = cfiToLoad?.take(48)
        return "render=$currentRenderMode currentChapter=$currentChapterIndex activeTtsChapter=${getActiveTtsChapterIndex()} " +
            "pendingLocate=$pendingTtsLocateRequest locateReason=$pendingTtsLocateReason detached=$isDetachedFromVerticalTts suppressDetach=$suppressNextVerticalTtsDetach " +
            "chunkOverride=$navigation.chunkTargetOverride pendingCfi=$pendingCfiPreview ttsCfi=$sourceCfiPreview offset=${ttsState.startOffsetInSource}"
    }

    fun logTtsChapterDiag(message: String) {
        Timber.tag("TTS_CHAPTER_CHANGE_DIAG").d("$message | ${buildTtsDiagState()}")
    }

    fun currentTtsChunkKey(): String? {
        val cfi = ttsState.sourceCfi?.takeIf { it.isNotBlank() } ?: return null
        val offset = ttsState.startOffsetInSource.takeIf { it >= 0 } ?: return null
        return "$cfi@$offset"
    }

    fun queuePendingTtsLocate(reason: String) {
        pendingTtsLocateReason = reason
        pendingTtsLocateRequest = true
    }

    fun detachVerticalReaderFromTts(reason: String) {
        logTtsChapterDiag("Detaching vertical reader from active TTS chapter. reason=$reason")
        isDetachedFromVerticalTts = true
        detachedVerticalTtsChunkKey = currentTtsChunkKey()
        pendingTtsLocateRequest = false
        pendingTtsLocateReason = null
        navigation.isNavigatingToPosition = false
        suppressNextVerticalTtsDetach = false
    }

    fun clearPendingTtsRelocationState(reason: String) {
        logTtsChapterDiag("Clearing pending TTS relocation state. reason=$reason")
        pendingTtsLocateRequest = false
        pendingTtsLocateReason = null
        navigation.chunkTargetOverride = null
        cfiToLoad = null
        fragmentToLoad = null
        imageToLoad = null
        navigation.isNavigatingToPosition = false
        suppressNextVerticalTtsDetach = false
    }

    suspend fun saveResolvedLocatorPosition(locator: Locator, cfiForWebView: String?) {
        lastKnownLocator = locator

        val chapterLengthChars = chapters.getOrNull(locator.chapterIndex)?.plainTextCharacterCount()?.toLong() ?: 0L
        val exactOffset = locatorConverter.getTextOffset(epubBook, locator)?.coerceAtLeast(0) ?: 0
        val boundedOffset = exactOffset.coerceAtMost(chapterLengthChars.toInt()).toLong()

        val completedCharsInPreviousChapters =
            chapters.take(locator.chapterIndex).sumOf { it.plainTextCharacterCount().toLong() }
        val progress = mobileEpubCharacterProgress(
            totalBookCharacters = totalBookLengthChars,
            completedChapterCharacters = completedCharsInPreviousChapters,
            currentChapterOffset = boundedOffset,
            isAtEndOfBook = locator.chapterIndex == chapters.lastIndex && chapterLengthChars > 0 && boundedOffset >= chapterLengthChars
        )

        Timber.tag("TTS_LOCATE")
            .d("Saving resolved locator position. chapter=${locator.chapterIndex}, block=${locator.blockIndex}, progress=$progress")
        emitReadingPosition(locator, cfiForWebView, progress)
    }

    /**
     * Persists the last locator this reader is certain about, without waiting on the WebView.
     *
     * The live position for the vertical surfaces can only be resolved by a JavaScript round trip
     * that needs the main looper. Android freezes cached processes shortly after the app leaves the
     * foreground, so that round trip is regularly cut short and the session's last position is lost.
     * Writing the locator we already resolved in memory keeps a durable record; whenever the
     * JavaScript path does complete it lands afterwards and overwrites this with the exact value.
     */
    fun flushInMemoryReadingPosition(reason: String) {
        val locator = if (isNativeVerticalMode) currentNativeVerticalLocator() else lastKnownLocator
        if (locator == null || locator == lastPersistedLocator) {
            Timber.tag(TAG_EPUB_VERTICAL_OPEN_DIAG).d(
                "flush_skip reason=$reason locator=${locator ?: "none"} persisted=${lastPersistedLocator ?: "none"}"
            )
            return
        }

        val chapterLengthChars = chapters.getOrNull(locator.chapterIndex)?.plainTextCharacterCount()?.toLong() ?: 0L
        val boundedOffset = locator.charOffset.toLong().coerceIn(0L, chapterLengthChars)
        val completedCharsInPreviousChapters =
            chapters.take(locator.chapterIndex).sumOf { it.plainTextCharacterCount().toLong() }
        val progress = if (totalBookLengthChars > 0) {
            mobileEpubCharacterProgress(
                totalBookCharacters = totalBookLengthChars,
                completedChapterCharacters = completedCharsInPreviousChapters,
                currentChapterOffset = boundedOffset,
                isAtEndOfBook = locator.chapterIndex == chapters.lastIndex && chapterLengthChars > 0 && boundedOffset >= chapterLengthChars
            )
        } else {
            0f
        }
        // Only reuse a retained CFI when it was resolved for this same chapter; a CFI from another
        // chapter would resolve against the wrong document and drop the next open to chapter start.
        val cfiForFlushedLocator = lastPersistedCfi.takeIf { lastPersistedCfiChapter == locator.chapterIndex }

        Timber.tag(TAG_EPUB_VERTICAL_OPEN_DIAG).d(
            "flush reason=$reason locator=$locator progress=$progress"
        )
        emitReadingPosition(locator, cfiForFlushedLocator, progress)
    }

    /**
     * Persists the *live* reading position, the one a tab switch must not lose.
     *
     * A tab switch tears this reader down while its host reads the stored row, so the position has
     * to be both current and already written. Native surfaces already know it on the main thread;
     * the WebView is asked for its current CFI and waited on. If the round trip fails or takes too
     * long, the in-memory flush is the fallback and the ViewModel's pending-write join before the
     * reopen still guarantees ordering.
     */
    suspend fun captureLiveReadingPosition(reason: String): Boolean {
        if (currentRenderMode == RenderMode.VERTICAL_SCROLL && isNativeVerticalMode) {
            val locator = currentNativeVerticalLocator()
            if (locator == null) {
                flushInMemoryReadingPosition(reason)
                return false
            }
            saveResolvedLocatorPosition(locator, null)
            return true
        }
        if (currentRenderMode == RenderMode.PAGINATED) {
            // The paginated surface records its spread on every page change; the flush writes it.
            flushInMemoryReadingPosition(reason)
            return false
        }
        val webView = webViewRefForTts
        if (webView == null || !isVerticalRestoreSettled) {
            flushInMemoryReadingPosition(reason)
            return false
        }
        val rawResponse = withTimeoutOrNull(CAPTURE_LIVE_POSITION_TIMEOUT_MS) {
            suspendCancellableCoroutine { continuation ->
                // A teardown can destroy the WebView between the tap and this call; the flush
                // fallback is the right answer then, not a crash.
                runCatching {
                    webView.evaluateJavascript("javascript:window.getCurrentCfi();") { result ->
                        continuation.resume(result)
                    }
                }.onFailure {
                    if (continuation.isActive) continuation.resume(null)
                }
            }
        }
        val cfi = readingPositionCfiFromJavascriptResult(rawResponse)
        val locator = cfi?.let { locatorConverter.getLocatorFromCfi(epubBook, currentChapterIndex, it) }
        if (locator == null) {
            Timber.tag(TAG_EPUB_VERTICAL_OPEN_DIAG).d(
                "capture_live_miss reason=$reason cfi=${cfi?.take(48) ?: "timeout"}"
            )
            flushInMemoryReadingPosition(reason)
            return false
        }
        saveResolvedLocatorPosition(locator, cfi)
        return true
    }

    fun ensureVerticalChunksLoaded(targetChunk: Int) {
        if (targetChunk >= loadedChunkCount) {
            val chunksToInject = loadedChunkCount..targetChunk
            chunksToInject.forEach { idx ->
                val content = chapterChunks.getOrNull(idx) ?: return@forEach
                webViewRefForTts?.evaluateJavascript(
                    "javascript:window.virtualization.appendChunk($idx, '${escapeJsString(content)}');",
                    null
                )
            }
            loadUpToChunkIndex = targetChunk
            loadedChunkCount = max(loadedChunkCount, targetChunk + 1)
        } else {
            chapterChunks.getOrNull(targetChunk)?.let { content ->
                webViewRefForTts?.evaluateJavascript(
                    "javascript:window.virtualization.appendChunk($targetChunk, '${escapeJsString(content)}');",
                    null
                )
            }
        }
    }

    suspend fun saveActiveTtsPosition(reason: String): Boolean {
        if (!isActiveReaderTtsForCurrentBook()) return false

        val chapterIndex = getActiveTtsChapterIndex() ?: return false
        val sourceCfi = (ttsState.currentWordSourceCfi ?: ttsState.sourceCfi)?.takeIf { it.isNotBlank() } ?: return false
        val sourceOffset = ttsState.currentWordStartOffset.takeIf { it >= 0 }
            ?: ttsState.startOffsetInSource.takeIf { it >= 0 }
        val locator = locatorConverter.getLocatorFromCfi(epubBook, chapterIndex, sourceCfi)
            ?.let { baseLocator ->
                sourceOffset?.let { baseLocator.copy(charOffset = it) } ?: baseLocator
            }
            ?: return false

        logTtsChapterDiag("Persisting active TTS position. reason=$reason chapter=$chapterIndex cfi=${sourceCfi.take(48)} sourceOffset=$sourceOffset")
        saveResolvedLocatorPosition(locator, sourceCfi)
        return true
    }

    suspend fun navigateToActiveTtsPosition(reason: String): Boolean {
        if (!isActiveReaderTtsForCurrentBook()) {
            logTtsChapterDiag("navigateToActiveTtsPosition aborted: inactive reader TTS. reason=$reason")
            return false
        }

        val chapterIndex = getActiveTtsChapterIndex() ?: run {
            logTtsChapterDiag("navigateToActiveTtsPosition aborted: no active TTS chapter. reason=$reason")
            return false
        }
        val sourceCfi = (ttsState.currentWordSourceCfi ?: ttsState.sourceCfi)?.takeIf { it.isNotBlank() } ?: run {
            logTtsChapterDiag("navigateToActiveTtsPosition aborted: no active source CFI. reason=$reason")
            return false
        }
        val sourceOffset =
            ttsState.currentWordStartOffset.takeIf { it >= 0 }
                ?: ttsState.startOffsetInSource.takeIf { it >= 0 }
        val locator = locatorConverter.getLocatorFromCfi(epubBook, chapterIndex, sourceCfi)?.let { baseLocator ->
            sourceOffset?.let { baseLocator.copy(charOffset = it) } ?: baseLocator
        } ?: run {
            logTtsChapterDiag("navigateToActiveTtsPosition aborted: locator conversion failed. reason=$reason chapter=$chapterIndex cfi=${sourceCfi.take(48)}")
            return false
        }
        val targetChunk = max(0, locator.blockIndex / 20)

        saveResolvedLocatorPosition(locator, sourceCfi)
        logTtsChapterDiag("Navigating to active TTS position. reason=$reason targetChapter=$chapterIndex targetChunk=$targetChunk sourceOffset=$sourceOffset")

        when (currentRenderMode) {
            RenderMode.VERTICAL_SCROLL -> {
                if (isNativeVerticalMode) {
                    val bookPaginator = paginator as? BookPaginator ?: run {
                        logTtsChapterDiag("Native vertical locate aborted: paginator unavailable. reason=$reason")
                        return false
                    }
                    val pageIndex =
                        bookPaginator.findStablePageForLocator(locator)
                            ?: bookPaginator.findStableChapterStartPage(chapterIndex) ?: run {
                                logTtsChapterDiag("Native vertical locate aborted: page lookup failed. reason=$reason chapter=$chapterIndex")
                                return false
                            }
                    logTtsChapterDiag("Native vertical locate scrolling to page=$pageIndex. reason=$reason")
                    navigation.isNavigatingToPosition = true
                    requestNativeVerticalLocatorScroll(
                        locator = locator,
                        fallbackPage = pageIndex,
                        fallbackChapterIndex = chapterIndex
                    )
                    navigation.isNavigatingToPosition = false
                    return true
                }
                navigation.isNavigatingToPosition = true
                initialScrollTargetForChapter = null
                isDetachedFromVerticalTts = false
                detachedVerticalTtsChunkKey = null
                suppressNextVerticalTtsDetach = true

                if (chapterIndex != currentChapterIndex) {
                    logTtsChapterDiag("Vertical locate switching chapters. reason=$reason from=$currentChapterIndex to=$chapterIndex targetChunk=$targetChunk")
                    navigation.chunkTargetOverride = targetChunk
                    cfiToLoad = sourceCfi
                    currentScrollYPosition = 0
                    currentScrollHeightValue = 0
                    currentChapterIndex = chapterIndex
                } else {
                    if (webViewRefForTts == null) {
                        logTtsChapterDiag("Vertical locate queued because WebView is null. reason=$reason targetChunk=$targetChunk")
                        navigation.chunkTargetOverride = targetChunk
                        cfiToLoad = sourceCfi
                    } else {
                        logTtsChapterDiag("Vertical locate in current chapter. reason=$reason targetChunk=$targetChunk usingHighlight=${ttsState.currentText?.isNotBlank() == true}")
                        ensureVerticalChunksLoaded(targetChunk)
                        val chunkText = ttsState.currentText?.takeIf { it.isNotBlank() }
                        val chunkStartOffset = ttsState.startOffsetInSource.takeIf { it >= 0 }
                        if (chunkText != null && chunkStartOffset != null) {
                            webViewRefForTts?.evaluateJavascript(
                                "javascript:window.highlightFromCfi('${escapeJsString(sourceCfi)}', '${escapeJsString(chunkText)}', $chunkStartOffset);",
                                null
                            )
                        } else {
                            webViewRefForTts?.evaluateJavascript(
                                "javascript:window.scrollToCfi('${escapeJsString(sourceCfi)}');",
                                null
                            )
                        }
                        scope.launch {
                            delay(3000L)
                            if (navigation.isNavigatingToPosition) {
                                navigation.isNavigatingToPosition = false
                            }
                        }
                    }
                }
                return true
            }

            RenderMode.PAGINATED -> {
                if (!isPagerInitialized) {
                    logTtsChapterDiag("Paginated locate aborted: pager not initialized. reason=$reason")
                    return false
                }
                val bookPaginator = paginator as? BookPaginator ?: run {
                    logTtsChapterDiag("Paginated locate aborted: paginator unavailable. reason=$reason")
                    return false
                }
                val pageIndex =
                    bookPaginator.findStablePageForLocator(locator)
                        ?: bookPaginator.findStableChapterStartPage(chapterIndex) ?: run {
                            logTtsChapterDiag("Paginated locate aborted: page lookup failed. reason=$reason chapter=$chapterIndex")
                            return false
                        }

                logTtsChapterDiag("Paginated locate scrolling to page=$pageIndex. reason=$reason")
                navigation.isNavigatingToPosition = true
                paginatedPagerState.scrollToPage(bookPageToSpread(pageIndex))
                navigation.isNavigatingToPosition = false
                return true
            }
        }
    }

    val onHighlightColorChange: (UserHighlight, Int) -> Unit = { targetHighlight, newColorArgb ->
        val index = userHighlights.indexOfFirst { it.id == targetHighlight.id }
        if (index != -1) {
            val legacyColor = legacyHighlightColorForArgb(newColorArgb)
            // Applied to the entry in the list, not to the snapshot the sheet was opened with: a
            // locator repaired while the sheet was open would otherwise be reverted by this write.
            userHighlights[index] = userHighlights[index].recoloredTo(newColorArgb)
            if (currentRenderMode == RenderMode.VERTICAL_SCROLL && targetHighlight.chapterIndex == currentChapterIndex) {
                val cssClass = legacyColor.cssClass
                // The shared fill rule, not a local #RRGGBB. The bridge applies this as an inline
                // background-color with !important, so an opaque hex here beat the stylesheet's
                // tinted rule and a recoloured highlight jumped to a solid slab in a different tone
                // from the same highlight in pagination — while an unrecoloured one stayed correct.
                val colorCss = newColorArgb.highlightFillCss()
                val jsCommand = "javascript:window.HighlightBridgeHelper.updateHighlightStyle('${escapeJsString(targetHighlight.cfi)}', '$cssClass', '$newColorArgb', '$colorCss', '${targetHighlight.style.id}');"
                webViewRefForTts?.evaluateJavascript(jsCommand, null)
            }
        }
    }

    val onHighlightStyleChange: (UserHighlight, HighlightStyle) -> Unit = { targetHighlight, newStyle ->
        val index = userHighlights.indexOfFirst { it.id == targetHighlight.id }
        if (index != -1) {
            val current = userHighlights[index]
            userHighlights[index] = current.copy(style = newStyle)
            if (currentRenderMode == RenderMode.VERTICAL_SCROLL && targetHighlight.chapterIndex == currentChapterIndex) {
                val colorArgb = current.colorArgb ?: current.color.color.toArgb()
                val cssClass = current.color.cssClass
                // Same shared rule as the recolour above; see the note there.
                val colorCss = colorArgb.highlightFillCss()
                val jsCommand = "javascript:window.HighlightBridgeHelper.updateHighlightStyle('${escapeJsString(targetHighlight.cfi)}', '$cssClass', '$colorArgb', '$colorCss', '${newStyle.id}');"
                webViewRefForTts?.evaluateJavascript(jsCommand, null)
            }
        }
    }

    fun startTts() {
        // BYOK TTS never spends credits, so it bypasses the balance gate.
        if (BuildConfig.FLAVOR != "oss" && prefs.currentTtsMode == TtsPlaybackManager.TtsMode.CLOUD && !hasSpendableBalance(credits, walletMicros) && !isByokTtsReady(context)) {
            navigation.showInsufficientCreditsDialog = true
            return
        }

        if (isAutoScrollModeActive) {
            isAutoScrollModeActive = false
            isAutoScrollPlaying = false
        }
        Timber.d("TTS button clicked: Starting TTS")
        userStoppedTts = false

        initiateTtsPlayback(
            renderMode = if (isNativeVerticalMode) RenderMode.PAGINATED else currentRenderMode,
            webView = if (isNativeVerticalMode) null else webViewRefForTts,
            onPaginatedStart = {
                scope.launch {
                    val token = viewModel.getAuthToken()
                    val bookPaginator = paginator as? BookPaginator ?: return@launch
                    val nativeStartLocator = if (isNativeVerticalMode) currentNativeVerticalLocator() else null
                    val currentPage = nativeStartLocator
                        ?.let { locator -> bookPaginator.findStablePageForLocator(locator) }
                        ?: if (isNativeVerticalMode) {
                            nativeVerticalCurrentPage
                        } else {
                            currentSpreadFirstBookPage()
                        }
                    val chapterIndex = nativeStartLocator?.chapterIndex
                        ?: bookPaginator.findChapterIndexForPage(currentPage)
                    if (chapterIndex != null) {
                        val chapterStartPage = bookPaginator.chapterStartPageIndices[chapterIndex] ?: 0
                        val pageInChapter = currentPage - chapterStartPage

                        val allTtsChunks = bookPaginator.getTtsChunksForChapter(chapterIndex)
                        val firstChunkOnPage = if (nativeStartLocator != null && !allTtsChunks.isNullOrEmpty()) {
                            val sourceCfi = locatorConverter.getCfiFromLocator(epubBook, nativeStartLocator, bookId)
                            val target = TtsChunk(
                                text = "",
                                sourceCfi = sourceCfi?.substringBefore(':').orEmpty(),
                                startOffsetInSource = nativeStartLocator.charOffset
                            )
                            val nativeStartChunkIndex = findTtsChunkStartIndex(allTtsChunks, target)
                                ?: allTtsChunks.indexOfFirst { chunk ->
                                    nativeStartLocator.charOffset >= chunk.startOffsetInSource &&
                                        nativeStartLocator.charOffset < chunk.startOffsetInSource + chunk.text.length
                                }.takeIf { it >= 0 }
                            val nativeStartChunk = nativeStartChunkIndex?.let { allTtsChunks.getOrNull(it) }
                            if (nativeStartChunk != null) {
                                val relativeOffset = nativeStartLocator.charOffset - nativeStartChunk.startOffsetInSource
                                val safeRelativeOffset = relativeOffset.coerceIn(0, nativeStartChunk.text.length)
                                if (safeRelativeOffset > 0) {
                                    val slicedText = nativeStartChunk.text.substring(safeRelativeOffset)
                                    nativeStartChunk.copy(
                                        text = slicedText,
                                        startOffsetInSource = nativeStartLocator.charOffset,
                                        spokenText = slicedText
                                    )
                                } else {
                                    nativeStartChunk
                                }
                            } else {
                                null
                            }
                        } else if (pageInChapter > 0) {
                            bookPaginator.getTtsChunksForChapter(
                                chapterIndex = chapterIndex,
                                startingFromPageInChapter = pageInChapter
                            )?.firstOrNull()
                        } else {
                            allTtsChunks?.firstOrNull()
                        }
                        val startChunkIndex = findTtsChunkStartIndex(allTtsChunks.orEmpty(), firstChunkOnPage) ?: 0

                        if (!allTtsChunks.isNullOrEmpty() && firstChunkOnPage != null) {
                            val chapterTitle = chapters.getOrNull(chapterIndex)?.title
                            val coverUriString = coverImagePath?.let { Uri.fromFile(File(it)).toString() }
                            ttsChapterIndex = chapterIndex
                            ttsController.start(
                                chunks = allTtsChunks.withInitialChunkOverride(startChunkIndex, firstChunkOnPage)
                                    .withTtsReplacements(ttsReplacementPreferences, bookId),
                                bookTitle = epubBook.title,
                                chapterTitle = chapterTitle,
                                coverImageUri = coverUriString,
                                bookId = bookId,
                                chapterIndex = chapterIndex,
                                totalChapters = chapters.size,
                                startChunkIndex = startChunkIndex,
                                ttsMode = prefs.currentTtsMode,
                                playbackSource = "READER",
                                authToken = token
                            )
                        }
                    }
                }
            }
        )
    }

    var pendingImageDownload by remember { mutableStateOf<EpubReaderImageReference?>(null) }
    val imageSaveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/*"),
        onResult = { uri ->
            val image = pendingImageDownload
            pendingImageDownload = null
            if (uri != null && image != null) {
                scope.launch {
                    val saved = withContext(Dispatchers.IO) {
                        runCatching {
                            val bytes = image.readDownloadBytes() ?: error("Image bytes are unavailable")
                            context.contentResolver.openOutputStream(uri)?.use { output ->
                                output.write(bytes)
                            } ?: error("Could not open image destination")
                        }.isSuccess
                    }
                    val message = if (saved) {
                        context.getString(R.string.saved_image_message, image.suggestedDownloadFileName())
                    } else {
                        context.getString(R.string.error_save_image)
                    }
                    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                }
            }
        }
    )

    var showAnnotationExportDialog by remember { mutableStateOf(false) }
    var pendingAnnotationExportText by remember { mutableStateOf<String?>(null) }
    val saveMarkdownAnnotationsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(AnnotationExportFormat.MARKDOWN.mimeType)
    ) { uri ->
        val exportText = pendingAnnotationExportText
        pendingAnnotationExportText = null
        if (uri != null && exportText != null) viewModel.saveAnnotationExport(exportText, uri)
    }
    val saveTextAnnotationsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(AnnotationExportFormat.TEXT.mimeType)
    ) { uri ->
        val exportText = pendingAnnotationExportText
        pendingAnnotationExportText = null
        if (uri != null && exportText != null) viewModel.saveAnnotationExport(exportText, uri)
    }
    val saveJsonAnnotationsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(AnnotationExportFormat.JSON.mimeType)
    ) { uri ->
        val exportText = pendingAnnotationExportText
        pendingAnnotationExportText = null
        if (uri != null && exportText != null) viewModel.saveAnnotationExport(exportText, uri)
    }
    val saveCsvAnnotationsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(AnnotationExportFormat.CSV.mimeType)
    ) { uri ->
        val exportText = pendingAnnotationExportText
        pendingAnnotationExportText = null
        if (uri != null && exportText != null) viewModel.saveAnnotationExport(exportText, uri)
    }

    fun exportReaderAnnotations(format: AnnotationExportFormat) {
        val currentHighlights = userHighlights.toList()
        val sourceType = uiState.recentFiles.firstOrNull { it.bookId == (uiState.selectedBookId ?: stableBookId) }?.type
            ?: FileType.EPUB
        val document = AnnotationExportFormatter.fromEpubHighlights(
            bookTitle = epubBook.title,
            sourceType = sourceType,
            highlights = currentHighlights
        )
        val exportText = AnnotationExportFormatter.render(document, format)
        if (exportText.isBlank()) {
            viewModel.showBanner(context.getString(R.string.banner_no_annotations_to_export), isError = true)
            return
        }
        pendingAnnotationExportText = exportText
        val fileName = AnnotationExportFormatter.suggestedFileName(document.bookTitle, format)
        try {
            when (format) {
                AnnotationExportFormat.MARKDOWN -> saveMarkdownAnnotationsLauncher.launch(fileName)
                AnnotationExportFormat.TEXT -> saveTextAnnotationsLauncher.launch(fileName)
                AnnotationExportFormat.JSON -> saveJsonAnnotationsLauncher.launch(fileName)
                AnnotationExportFormat.CSV -> saveCsvAnnotationsLauncher.launch(fileName)
            }
        } catch (_: android.content.ActivityNotFoundException) {
            pendingAnnotationExportText = null
            viewModel.showBanner(context.getString(R.string.document_picker_unavailable), isError = true)
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { _ ->
            startTts()
        }
    )

    fun startTtsFromSelectionPaginated(
        baseCfi: String,
        startOffset: Int,
        chapterIndexOverride: Int? = null
    ) {
        // BYOK TTS never spends credits, so it bypasses the balance gate.
        if (BuildConfig.FLAVOR != "oss" && prefs.currentTtsMode == TtsPlaybackManager.TtsMode.CLOUD && !hasSpendableBalance(credits, walletMicros) && !isByokTtsReady(context)) {
            navigation.showInsufficientCreditsDialog = true
            return
        }

        val action = {
            scope.launch {
                val token = viewModel.getAuthToken()
                val bookPaginator = paginator as? BookPaginator
                val chapterIndex = if (isNativeVerticalMode) {
                    chapterIndexOverride ?: currentChapterIndex
                } else {
                    currentChapterInPaginatedMode ?: return@launch
                }
                val chunks = bookPaginator?.getTtsChunksForChapter(chapterIndex) ?: return@launch
                val foundIdx = findTtsChunkStartIndex(
                    chunks = chunks,
                    target = TtsChunk(
                        text = "",
                        sourceCfi = baseCfi,
                        startOffsetInSource = startOffset
                    )
                ) ?: -1

                if (foundIdx != -1) {
                    val target = chunks[foundIdx]
                    val relativeOffset = startOffset - target.startOffsetInSource
                    val safeRelativeOffset = relativeOffset.coerceIn(0, target.text.length)
                    val slicedText = target.text.substring(safeRelativeOffset)
                    val newChunk = target.copy(
                        text = slicedText,
                        startOffsetInSource = startOffset,
                        spokenText = slicedText,
                    )

                    val sessionChunks = chunks.toMutableList().also {
                        it[foundIdx] = newChunk
                    }

                    if (sessionChunks.isNotEmpty()) {
                        ttsShouldStartOnChapterLoad = false
                        ttsChapterIndex = chapterIndex
                        val chapterTitle = chapters.getOrNull(chapterIndex)?.title
                        val coverUriString = coverImagePath?.let { Uri.fromFile(File(it)).toString() }
                        ttsController.start(
                            chunks = sessionChunks.withTtsReplacements(ttsReplacementPreferences, bookId),
                            bookTitle = epubBook.title,
                            chapterTitle = chapterTitle,
                            coverImageUri = coverUriString,
                            bookId = bookId,
                            chapterIndex = chapterIndex,
                            totalChapters = chapters.size,
                            startChunkIndex = foundIdx,
                            ttsMode = prefs.currentTtsMode,
                            playbackSource = "READER",
                            authToken = token
                        )
                    }
                }
            }
        }

        if (isAutoScrollModeActive) {
            isAutoScrollModeActive = false
            isAutoScrollPlaying = false
        }
        userStoppedTts = false

        if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
            action()
        } else if (activity?.shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS) == true) {
            showPermissionRationaleDialog = true
        } else {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    TtsSessionObserver(
        ttsState = ttsState,
        ttsController = ttsController,
        currentRenderMode = currentRenderMode,
        chapters = chapters,
        epubBookTitle = epubBook.title,
        coverImagePath = coverImagePath,
        webViewRef = webViewRefForTts,
        loadedChunkCount = loadedChunkCount,
        totalChunksInChapter = chapterChunks.size,
        paginator = paginator,
        pagerState = paginatedPagerState,
        ttsChapterIndex = ttsChapterIndex,
        onTtsChapterIndexChange = { newIndex -> ttsChapterIndex = newIndex },
        onNavigateToChapter = { nextIndex ->
            Timber.tag(TAG_LINK_NAV)
                .d("[CHAPTER-NAV] source=TTS_CHAPTER_CHANGE, from=$currentChapterIndex, to=$nextIndex")
            Timber.tag("TTS_CHAPTER_CHANGE_DIAG").d("TtsSessionObserver triggered onNavigateToChapter to: $nextIndex")
            if (isNativeVerticalMode) {
                requestNativeVerticalLocatorScroll(
                    locator = Locator(nextIndex, 0, 0),
                    fallbackChapterIndex = nextIndex
                )
                verticalScrollRequests.nativeVerticalProgressScrollRequest = null
                webViewRefForTts = null
            } else {
                initialScrollTargetForChapter = ChapterScrollPosition.START
                cfiToLoad = null
                currentScrollYPosition = 0
                currentScrollHeightValue = 0
                currentChapterIndex = nextIndex
            }
        },
        onToggleTtsStartOnLoad = { shouldStart ->
            Timber.tag("TTS_CHAPTER_CHANGE_DIAG").d("ttsShouldStartOnChapterLoad set to: $shouldStart")
            ttsShouldStartOnChapterLoad = shouldStart
        },
        userStoppedTts = userStoppedTts,
        scope = scope,
        currentTtsMode = prefs.currentTtsMode,
        getAuthToken = { viewModel.getAuthToken() },
        locatorConverter = locatorConverter,
        epubBook = epubBook,
        ttsReplacementPreferences = ttsReplacementPreferences,
        ttsReplacementBookId = bookId,
        isTwoPageSpread = isTwoPageSpread,
        totalBookPageCount = totalBookPageCount()
    )

    TtsHighlightHandler(
        ttsState = ttsState,
        currentRenderMode = currentRenderMode,
        currentChapterIndex = currentChapterIndex,
        webViewRef = webViewRefForTts,
        paginator = paginator,
        pagerState = paginatedPagerState,
        ttsChapterIndex = ttsChapterIndex,
        scope = scope,
        isTwoPageSpread = isTwoPageSpread,
        totalBookPageCount = totalBookPageCount()
    )

    // --- EPUB media overlays: the publisher's own narration -------------------------------------
    //
    // One engine, one projection, one follow rule, mirroring the read-aloud wiring directly above.
    // The two never run at once (starting narration stops read-aloud and vice versa), so the
    // surfaces' single playback fragment parameter always holds the live engine's position.

    val mediaOverlayBookFile = remember(uiState.selectedEpubUri, epubBook.fileName) {
        mediaOverlayArchiveFile(uiState.selectedEpubUri?.toString())
    }
    val mediaOverlaySession = rememberEpubMediaOverlaySession(
        bookId = bookId,
        bookTitle = epubBook.title,
        narrator = epubBook.mediaOverlays.narrator,
        totalDurationMs = epubBook.mediaOverlays.total