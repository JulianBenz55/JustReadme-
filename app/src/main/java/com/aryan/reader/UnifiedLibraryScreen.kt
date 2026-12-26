package com.aryan.reader

import kotlinx.coroutines.flow.map
import android.app.Activity
import android.content.ActivityNotFoundException
import android.net.Uri
import android.view.View
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import com.aryan.reader.shared.ui.luneAmbientBlobs
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.LibraryBooks
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import com.aryan.reader.data.SYSTEM_TAG_FINISHED
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.navigation.NavHostController
import coil.request.ImageRequest
import com.aryan.reader.data.RecentFileItem
import com.aryan.reader.data.AppDatabase
import com.aryan.reader.data.AudiobookImporter
import com.aryan.reader.audiobook.AudiobookController
import com.aryan.reader.shared.AnnotationExportFormat
import com.aryan.reader.shared.CloudFolderSyncSelection
import com.aryan.reader.shared.ui.AppIcon
import com.aryan.reader.shared.ui.MobileUnifiedLibraryDrawerAppearance
import com.aryan.reader.shared.ui.MobileUnifiedLibraryDrawerCapabilities
import com.aryan.reader.shared.ui.MobileUnifiedLibraryDrawerDestination
import com.aryan.reader.shared.ui.mobileUnifiedLibraryDrawerModel
import com.aryan.reader.shared.ui.SharedAnnotationExportFormatDialog
import com.aryan.reader.shared.ui.sharedAnnotationExportFormatOptions
import com.aryan.reader.shared.ui.activeFilterCount
import com.aryan.reader.shared.ui.matchesMobileUnifiedLibraryFilter
import com.aryan.reader.shared.ui.mobileUnifiedContinueReadingBook
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import timber.log.Timber

internal typealias UnifiedLibrarySection = com.aryan.reader.shared.ui.MobileUnifiedLibrarySection
internal typealias UnifiedLibraryFilter = com.aryan.reader.shared.ui.MobileUnifiedLibraryFilter

@androidx.annotation.OptIn(UnstableApi::class)
internal fun shouldAutoStartTtsAudiobook(
    requestedBookId: String?,
    playback: com.aryan.reader.tts.TtsPlaybackManager.TtsState
): Boolean = requestedBookId == null ||
    playback.playbackSource != "AUDIOBOOK_TTS" ||
    playback.bookId != requestedBookId

/** Android-only successor experiment for the separate Home and Library destinations. */
@androidx.annotation.OptIn(UnstableApi::class)
@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun UnifiedLibraryScreen(
    viewModel: MainViewModel,
    navController: NavHostController,
    widthSizeClass: WindowWidthSizeClass,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val accountDrawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val audiobookImporter = remember(context) { AudiobookImporter(context.applicationContext) }
    val importedAudiobooks by remember(context) { AppDatabase.getDatabase(context).audiobookDao().observeAll() }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val bookTtsProgress by remember(context) { AppDatabase.getDatabase(context).bookTtsListeningProgressDao().observeAll() }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val globalAudiobookController = remember(context) { AudiobookController(context) }
    val importedPlayback by globalAudiobookController.state.collectAsStateWithLifecycle()
    val ttsPlayback by viewModel.ttsController.ttsState.collectAsStateWithLifecycle()
    LaunchedEffect(importedAudiobooks.isNotEmpty()) {
        if (importedAudiobooks.isNotEmpty()) globalAudiobookController.connectSession()
    }
    DisposableEffect(globalAudiobookController) { onDispose(globalAudiobookController::release) }
    val activeListeningItemId = when {
        ttsPlayback.playbackSource == "AUDIOBOOK_TTS" ->
            ttsPlayback.bookId?.let { "tts-$it" }

        importedPlayback.bookId != null ->
            importedPlayback.bookId

        else -> null
    }
    var selectedShelfId by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedTagId by rememberSaveable { mutableStateOf<String?>(null) }
    // An opened series playlist inside the open tag, and the dialogs that belong to series.
    var selectedTagSeriesId by rememberSaveable { mutableStateOf<String?>(null) }
    var manageSeriesName by remember { mutableStateOf<String?>(null) }
    var showAddSeriesToTag by remember { mutableStateOf(false) }
    var showTrackingSettings by rememberSaveable { mutableStateOf(false) }
    var showTagEditor by rememberSaveable { mutableStateOf(false) }
    var editingTagId by rememberSaveable { mutableStateOf<String?>(null) }
    val trackingSettings by viewModel.tagTrackingSettings.collectAsStateWithLifecycle()
    var filter by rememberSaveable { mutableStateOf(UnifiedLibraryFilter.ALL) }
    var query by rememberSaveable { mutableStateOf("") }
    // Filtering + sorting is O(n log n) on Main; debounce keystrokes so each
    // character doesn't pay a full pass. The field itself stays instant —
    // only the list lags up to 300ms behind fast typing.
    var debouncedQuery by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(query) {
        delay(300)
        debouncedQuery = query
    }
    var showLibraryControls by rememberSaveable { mutableStateOf(false) }
    var showAdvancedFilters by rememberSaveable { mutableStateOf(false) }
    var showThemeSheet by rememberSaveable { mutableStateOf(false) }
    var showSignOutConfirmation by rememberSaveable { mutableStateOf(false) }
    var showAboutDialog by rememberSaveable { mutableStateOf(false) }
    var showPermanentDeleteConfirmation by rememberSaveable { mutableStateOf(false) }
    var showSelectedBookInfo by rememberSaveable { mutableStateOf(false) }
    var selectedBookForInfo by remember { mutableStateOf<RecentFileItem?>(null) }
    var pendingSaveOriginalItems by remember { mutableStateOf<List<RecentFileItem>>(emptyList()) }
    var pendingAnnotationExportText by remember { mutableStateOf<String?>(null) }
    var showAnnotationExportFormatDialogFor by remember { mutableStateOf<RecentFileItem?>(null) }
    var showAudiobookAddSheet by rememberSaveable { mutableStateOf(false) }
    var showAddBookMenu by rememberSaveable { mutableStateOf(false) }
    var showBackupDialog by rememberSaveable { mutableStateOf(false) }
    var showServerSheet by rememberSaveable { mutableStateOf(false) }
    val serverConnections by com.aryan.reader.server.ServerConnectionStore.get(context).connections.collectAsStateWithLifecycle()
    val serverConnected = serverConnections.any { it.status == com.aryan.reader.server.ServerStatus.CONNECTED }
    var overviewBookId by rememberSaveable { mutableStateOf<String?>(null) }
    var showBulkMetadata by rememberSaveable { mutableStateOf(false) }
    var webImportMode by remember { mutableStateOf<com.aryan.reader.webimport.WebImportMode?>(null) }
    var showWebSources by rememberSaveable { mutableStateOf(false) }
    var showTtsBookPicker by rememberSaveable {
        mutableStateOf(false)
    }
    var audiobookPlayerItem by remember { mutableStateOf<AudiobookUiItem?>(null) }
    // Shelf CRUD moved here from the retired Library screen: rename, delete, add books,
    // and remove-from-shelf are driven off the ViewModel's shelf dialogs so both the
    // section and its dialogs share one source of truth.
    var shelfIdPendingRename by remember { mutableStateOf<String?>(null) }
    var shelfIdPendingDelete by remember { mutableStateOf<String?>(null) }
    var showRemoveSelectedFromShelfConfirmation by remember { mutableStateOf(false) }
    var shelfIdAddingBooks by remember { mutableStateOf<String?>(null) }
    var showCloseAllTabsDialog by remember { mutableStateOf(false) }
    // The top-bar tab switcher covers both readers. Keyed on the projected lists so closing or
    // switching a tab re-reads them.
    val openTabs = remember(
        uiState.textOpenTabs,
        uiState.openTabs,
        uiState.tabState,
        uiState.usePdfFileNameAsDisplayName,
    ) {
        // Disabling multi-tab reading parks each reader on one tab; the button would then
        // advertise a single "tab" and open an empty panel, so it follows the toggle.
        if (uiState.isTabsEnabled) uiState.homeOpenTabs() else emptyList()
    }
    val canUseCloudFolderSync = uiState.canUseCloudFolderSync()
    val canPullToSync = com.aryan.reader.shared.ui.canPullToSyncLibrary(
        cloudSyncEnabled = uiState.isSyncEnabled,
        foldersWithLocalSyncEnabled = uiState.syncedFolders.map { it.localSyncEnabled },
    )
    var cloudFolderSelection by remember(uiState.currentUser?.uid) {
        mutableStateOf(viewModel.cloudFolderSyncSelection())
    }

    LaunchedEffect(uiState.currentUser?.uid) {
        cloudFolderSelection = viewModel.cloudFolderSyncSelection()
    }
    LaunchedEffect(Unit) {
        CloudFolderSyncEvents.stateChanged.collect {
            cloudFolderSelection = viewModel.cloudFolderSyncSelection()
        }
    }

    // Drive consent is requested by the ViewModel but the intent must be launched by
    // whichever host screen is mounted, so this observer follows Home into Library Beta.
    val drivePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            viewModel.onDrivePermissionResult(result.data)
        } else {
            Timber.w("Google Sign In for Drive failed with result code: ${result.resultCode}")
            viewModel.onDrivePermissionFlowCancelled()
        }
    }
    LaunchedEffect(uiState.isRequestingDrivePermission) {
        if (uiState.isRequestingDrivePermission) {
            drivePermissionLauncher.launch(viewModel.getDriveSignInIntent(context))
        }
    }

    val filePicker = rememberFilePickerLauncher(viewModel::onFilesSelected)
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        uri?.let(viewModel::addSyncedFolder)
    }
    // After a backup restore Android has forgotten the folder grants. One tap on the
    // prompt below re-grants them, so books and covers return without re-adding folders.
    var folderAccessTick by remember { mutableStateOf(0) }
    var folderAccessPromptDismissed by rememberSaveable { mutableStateOf(false) }
    var folderAccessTarget by remember { mutableStateOf<String?>(null) }
    val foldersNeedingAccess = remember(uiState.syncedFolders, folderAccessTick) {
        uiState.syncedFolders.filter {
            !it.isAppManaged && !it.isCloudPlaceholder && it.localSyncEnabled &&
                !viewModel.hasPersistedFolderPermission(it.uriString)
        }
    }
    val folderAccessPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        val target = folderAccessTarget
        folderAccessTarget = null
        if (uri != null) {
            if (target != null && uri.toString() == target) {
                viewModel.restoreFolderAccess(uri)
            } else {
                viewModel.addSyncedFolder(uri)
            }
        }
        folderAccessTick++
    }
    val audiobookPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
            scope.launch {
                audiobookImporter.import(it)
                    .onSuccess { imported -> viewModel.showBanner(context.getString(R.string.audiobooks_imported, imported.book.title ?: imported.book.displayName)) }
                    .onFailure { error -> viewModel.showBanner(error.message ?: context.getString(R.string.audiobooks_import_failed), isError = true) }
            }
        }
    }
    val audiobookMultiplePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) scope.launch {
            val results = audiobookImporter.importAll(uris)
            val imported = results.count { it.isSuccess }
            val failed = results.size - imported
            viewModel.showBanner("Imported $imported audiobook${if (imported == 1) "" else "s"}${if (failed > 0) "; $failed failed" else ""}", isError = imported == 0)
        }
    }
    val audiobookFolderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        uri?.let { folderUri -> scope.launch {
            val results = audiobookImporter.importFolder(folderUri)
            val imported = results.count { it.isSuccess }
            val failed = results.size - imported
            viewModel.showBanner("Imported $imported audiobook${if (imported == 1) "" else "s"}${if (failed > 0) "; $failed failed" else ""}", isError = imported == 0)
        } }
    }
    val saveOriginalLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { folder ->
        val items = pendingSaveOriginalItems
        pendingSaveOriginalItems = emptyList()
        if (folder != null && items.isNotEmpty()) {
            viewModel.saveOriginalFilesToFolder(items, folder)
        }
    }
    val saveMarkdownAnnotationsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(AnnotationExportFormat.MARKDOWN.mimeType)
    ) { destination ->
        val contents = pendingAnnotationExportText
        pendingAnnotationExportText = null
        if (destination != null && contents != null) viewModel.saveAnnotationExport(contents, destination)
    }
    val saveTextAnnotationsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(AnnotationExportFormat.TEXT.mimeType)
    ) { destination ->
        val contents = pendingAnnotationExportText
        pendingAnnotationExportText = null
        if (destination != null && contents != null) viewModel.saveAnnotationExport(contents, destination)
    }
    val saveJsonAnnotationsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(AnnotationExportFormat.JSON.mimeType)
    ) { destination ->
        val contents = pendingAnnotationExportText
        pendingAnnotationExportText = null
        if (destination != null && contents != null) viewModel.saveAnnotationExport(contents, destination)
    }
    val saveCsvAnnotationsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(AnnotationExportFormat.CSV.mimeType)
    ) { destination ->
        val contents = pendingAnnotationExportText
        pendingAnnotationExportText = null
        if (destination != null && contents != null) viewModel.saveAnnotationExport(contents, destination)
    }

    fun launchDocumentPicker(onUnavailable: () -> Unit = {}, launch: () -> Unit) {
        try {
            launch()
        } catch (_: ActivityNotFoundException) {
            onUnavailable()
            viewModel.showBanner(context.getString(R.string.document_picker_unavailable), isError = true)
        }
    }

    // Chapters the background check saved into the app's inbox (no synced folder set): import them now.
    androidx.compose.runtime.LaunchedEffect(Unit) {
        val files = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            com.aryan.reader.opds.OpdsFollowInbox.takePending(context)
        }
        if (files.isNotEmpty()) viewModel.onFilesSelected(files.map { android.net.Uri.fromFile(it) })
    }

    /** Runs the action picked in the "+" FAB menu (the menu has already closed itself). */
    fun handleAddBookOption(option: com.aryan.reader.webimport.AddBookOption) {
        when (option) {
            com.aryan.reader.webimport.AddBookOption.LOCAL_FILE -> launchDocumentPicker {
                filePicker.launch(if (uiState.useStrictFileFilter) MainViewModel.SUPPORTED_MIME_TYPES else arrayOf("*/*"))
            }
            com.aryan.reader.webimport.AddBookOption.DIRECTORY -> launchDocumentPicker { folderPicker.launch(null) }
            com.aryan.reader.webimport.AddBookOption.BROWSER -> showWebSources = true
            com.aryan.reader.webimport.AddBookOption.NOVEL ->
                webImportMode = com.aryan.reader.webimport.WebImportMode.NOVEL
            com.aryan.reader.webimport.AddBookOption.FEED ->
                webImportMode = com.aryan.reader.webimport.WebImportMode.FEED
            com.aryan.reader.webimport.AddBookOption.ONLINE_LIBRARY -> {
                selectedShelfId = null
                viewModel.setUnifiedLibrarySection(UnifiedLibrarySection.CATALOGS.persistedValue)
            }
        }
    }

    fun exportAnnotations(item: RecentFileItem, format: AnnotationExportFormat) {
        viewModel.prepareAnnotationExport(item, format) { prepared ->
            pendingAnnotationExportText = prepared.contents
            when (format) {
                AnnotationExportFormat.MARKDOWN -> launchDocumentPicker(
                    onUnavailable = { pendingAnnotationExportText = null }
                ) { saveMarkdownAnnotationsLauncher.launch(prepared.fileName) }
                AnnotationExportFormat.TEXT -> launchDocumentPicker(
                    onUnavailable = { pendingAnnotationExportText = null }
                ) { saveTextAnnotationsLauncher.launch(prepared.fileName) }
                AnnotationExportFormat.JSON -> launchDocumentPicker(
                    onUnavailable = { pendingAnnotationExportText = null }
                ) { saveJsonAnnotationsLauncher.launch(prepared.fileName) }
                AnnotationExportFormat.CSV -> launchDocumentPicker(
                    onUnavailable = { pendingAnnotationExportText = null }
                ) { saveCsvAnnotationsLauncher.launch(prepared.fileName) }
            }
        }
    }

    fun shareOriginal(item: RecentFileItem) {
        val sourceUri = item.uriString?.toUri() ?: return
        if (!item.canExportOriginalFile()) return
        scope.launch {
            viewModel.shareOriginalFile(
                activityContext = context,
                sourceUri = sourceUri,
                fileType = item.type,
                filename = item.suggestedOriginalFileName()
            )
        }
    }
    val visibleBooks = remember(uiState.rawLibraryFiles, uiState.libraryFilters, filter, debouncedQuery, uiState.sortOrder) {
        sortFiles(
            filterUnifiedLibraryBooks(
                applyLibraryFilters(uiState.rawLibraryFiles, uiState.libraryFilters),
                filter,
                debouncedQuery
            ),
            // "My order" only exists inside shelves; the main list falls back to recent.
            if (uiState.sortOrder == SortOrder.MANUAL) SortOrder.RECENT else uiState.sortOrder
        )
    }
    val section = UnifiedLibrarySection.fromPersisted(uiState.unifiedLibrarySection)
    // Keyed on the list identity: recomputes exactly when the library changes
    // (including position writes, which replace the item), but skips the O(n)
    // scan on unrelated recompositions (scroll, drawer, keystrokes).
    // Uses the unfiltered collection so an active filter never hides resume.
    val continueReading = remember(uiState.rawLibraryFiles) {
        findContinueReadingBook(uiState.rawLibraryFiles)
    }
    val widgetContext = LocalContext.current
    LaunchedEffect(continueReading?.bookId, continueReading?.progressPercentage) { ReaderWidgetProvider.sync(widgetContext, continueReading) }
    val advancedFilterCount = uiState.libraryFilters.activeFilterCount()
    val selectedItems = uiState.contextualActionItems

    // Real shelves plus the virtual author/series shelves derived from metadata.
    val authorsLabel = stringResource(R.string.smart_list_authors)
    val seriesLabel = stringResource(R.string.smart_list_series)
    val virtualShelves = remember(uiState.rawLibraryFiles, authorsLabel, seriesLabel) {
        buildAuthorSeriesShelves(uiState.rawLibraryFiles, authorsLabel, seriesLabel)
    }
    val allShelves = remember(uiState.shelves, virtualShelves) { uiState.shelves + virtualShelves.all }

    // A tag is shown like a shelf of its books; counts are derived so they follow every library change.
    val tagCounts = remember(uiState.rawLibraryFiles) { tagBookCounts(uiState.rawLibraryFiles) }
    val booksWithTagCount = remember(uiState.rawLibraryFiles) { uiState.rawLibraryFiles.count { it.tags.isNotEmpty() } }
    val selectedTag = selectedTagId?.let { id -> uiState.allTags.find { it.id == id } }
    val vellumRepos = rememberVellumRepos()
    val seriesAssignments by remember(vellumRepos) { vellumRepos.tags.observeSeriesAssignments() }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val seriesRows by remember(vellumRepos) { vellumRepos.series.observeSeries() }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val seriesInfoByKey = remember(seriesRows) { seriesRows.associateBy { it.seriesKey } }
    // Volumes of one series are one playlist entry in a tag (unless the tag's own rule says otherwise).
    val tagSeriesView = remember(selectedTag, uiState.rawLibraryFiles, seriesInfoByKey, seriesAssignments) {
        selectedTag?.takeIf { it.groupSeries }?.let { tag ->
            val tagBooks = uiState.rawLibraryFiles.filter { book -> book.tags.any { it.id == tag.id } }
            buildTagSeriesView(tag, tagBooks, uiState.rawLibraryFiles, seriesInfoByKey, seriesAssignments)
        }
    }
    val tagShelf = remember(selectedTag, uiState.rawLibraryFiles, tagSeriesView) {
        tagSeriesView?.root ?: selectedTag?.let { tag ->
            val tagBooks = uiState.rawLibraryFiles.filter { book -> book.tags.any { it.id == tag.id } }
            Shelf(id = "tag_${tag.id}", name = tag.name, type = ShelfType.TAG, books = tagBooks, directBooks = tagBooks)
        }
    }
    // Ignores a stale id (another tag was opened, the series left the tag).
    val openTagSeries = tagSeriesView?.all?.find { it.id == selectedTagSeriesId && isTagSeriesShelfId(it.id) }
    val tagSeriesLabels = remember(tagSeriesView, selectedTag) {
        val finishedView = selectedTag?.id == SYSTEM_TAG_FINISHED
        tagSeriesView?.stats?.mapValues { (_, stats) -> tagSeriesCountLabel(context, stats, finishedView) }.orEmpty()
    }
    val inTagDetail = section == UnifiedLibrarySection.TAGS && tagShelf != null
    val inTrackingSettings = section == UnifiedLibrarySection.TAGS && showTrackingSettings && tagShelf == null

    fun navigateShelfUp() {
        val parentId = selectedShelfId?.let { id -> allShelves.find { it.id == id } }?.parentShelfId
        selectedShelfId = parentId
    }

    BackHandler(enabled = selectedItems.isNotEmpty() || selectedShelfId != null || inTagDetail || inTrackingSettings) {
        if (selectedItems.isNotEmpty()) {
            viewModel.clearContextualAction()
        } else if (inTrackingSettings) {
            showTrackingSettings = false
        } else if (inTagDetail) {
            if (openTagSeries != null) selectedTagSeriesId = null else selectedTagId = null
        } else {
            navigateShelfUp()
        }
    }

    // Material drawers are leading by default. Mirroring only the outer drawer
    // makes this account surface open from the right while the app content stays LTR.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        ModalNavigationDrawer(
            drawerState = accountDrawerState,
            drawerContent = {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    val accountContext = LocalContext.current
                    AppDrawerContent(
                        uiState = uiState,
                        onSignInClick = {
                            accountContext.findActivity()?.let(viewModel::signIn)
                                ?: viewModel.showBanner("Unable to start sign in on this screen.", isError = true)
                            scope.launch { accountDrawerState.close() }
                        },
                        onSignOutClick = { showSignOutConfirmation = true },
                        onSyncToggle = viewModel::setSyncEnabled,
                        onUpgradeClick = {
                            scope.launch { accountDrawerState.close() }
                        },
                        onSyncUpsellClick = {
                            scope.launch { accountDrawerState.close() }
                        },
                        onFontsClick = {
                            scope.launch { accountDrawerState.close() }
                            navController.navigateIfReady(com.aryan.reader.shared.ui.SharedMobileAppDestination.FONTS)
                        },
                        onAiSettingsClick = {
                            scope.launch { accountDrawerState.close() }
                            navController.navigateIfReady(com.aryan.reader.shared.ui.SharedMobileAppDestination.AI_SETTINGS)
                        },
                        onSettingsClick = {
                            scope.launch { accountDrawerState.close() }
                            navController.navigateIfReady(com.aryan.reader.shared.ui.SharedMobileAppDestination.SETTINGS)
                        },
                        onBackupClick = {
                            scope.launch { accountDrawerState.close() }
                            showBackupDialog = true
                        },
                        onServerClick = {
                            scope.launch { accountDrawerState.close() }
                            showServerSheet = true
                        },
                        serverConnected = serverConnected,
                        navController = navController,
                        onFolderSyncSettingsClick = {
                            scope.launch {
                                accountDrawerState.close()
                                navController.navigateIfReady(com.aryan.reader.shared.ui.SharedMobileAppDestination.FOLDER_SYNC_SETTINGS)
                            }
                        },
                        onAboutClick = {
                            scope.launch { accountDrawerState.close() }
                            showAboutDialog = true
                        },
                        showFonts = false,
                        showAiSettings = false,
                        showSupportProject = false
                    )
                }
            }
        ) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            UnifiedLibraryDrawer(
                onRanobeRead = viewModel::onRecentFileClicked,
                currentSection = section,
                library = uiState.rawLibraryFiles,
                tags = uiState.allTags,
                tagCounts = tagCounts,
                selectedTagId = selectedTagId,
                seriesSelected = section == UnifiedLibrarySection.SHELVES && selectedShelfId == SMART_SERIES_ID,
                onSeriesSelected = {
                    selectedShelfId = SMART_SERIES_ID
                    selectedTagId = null
                    showTrackingSettings = false
                    scope.launch {
                        drawerState.close()
                        viewModel.setUnifiedLibrarySection(UnifiedLibrarySection.SHELVES.persistedValue)
                    }
                },
                onTagSelected = { tagId ->
                    selectedShelfId = null
                    selectedTagId = tagId
                    showTrackingSettings = false
                    scope.launch {
                        drawerState.close()
                        viewModel.setUnifiedLibrarySection(UnifiedLibrarySection.TAGS.persistedValue)
                    }
                },
                onSectionSelected = { destination ->
                    selectedShelfId = null
                    selectedTagId = null
                    showTrackingSettings = false
                    scope.launch {
                        drawerState.close()
                        viewModel.setUnifiedLibrarySection(destination.persistedValue)
                    }
                },
                onThemeClick = {
                    scope.launch { drawerState.close() }
                    showThemeSheet = true
                },
                onSettingsClick = {
                    scope.launch { drawerState.close() }
                    navController.navigateIfReady(com.aryan.reader.shared.ui.SharedMobileAppDestination.SETTINGS)
                },
                onFontsClick = {
                    scope.launch { drawerState.close() }
                    navController.navigateIfReady(com.aryan.reader.shared.ui.SharedMobileAppDestination.FONTS)
                },
                onAiSettingsClick = {
                    scope.launch { drawerState.close() }
                    navController.navigateIfReady(com.aryan.reader.shared.ui.SharedMobileAppDestination.AI_SETTINGS)
                },
                onReadingStatsClick = {
                    scope.launch { drawerState.close() }
                    navController.navigateIfReady(com.aryan.reader.shared.ui.SharedMobileAppDestination.READING_STATS)
                },
            )
        }
    ) {
        com.aryan.reader.shared.ui.SharedAndroidUnifiedScaffold(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    appBackgroundBrush(
                        style = AppBackgroundStore.style,
                        scheme = MaterialTheme.colorScheme,
                        appearanceMode = uiState.appThemeMode,
                    ),
                )
                // Lune-style soft colour drifting behind the glass cards (only with the default background).
                .then(
                    if (AppBackgroundStore.style == AppBackgroundStyle.GRADIENT) {
                        Modifier.luneAmbientBlobs(
                            primary = MaterialTheme.colorScheme.primary,
                            secondary = MaterialTheme.colorScheme.secondary,
                            tertiary = MaterialTheme.colorScheme.tertiary,
                        )
                    } else {
                        Modifier
                    },
                ),
            section = section,
            showingShelf = selectedShelfId != null,
            importDescription = stringResource(R.string.unified_library_import),
            addAudiobookDescription = stringResource(R.string.listen_add),
            newShelfLabel = stringResource(R.string.fab_new_shelf),
            onImport = { showAddBookMenu = true },
            homeFloatingActionButton = {
                com.aryan.reader.webimport.LibraryAddFabMenu(
                    expanded = showAddBookMenu,
                    onExpandedChange = { showAddBookMenu = it },
                    onOption = ::handleAddBookOption,
                )
            },
            fabMenuExpanded = showAddBookMenu,
            onFabMenuDismiss = { showAddBookMenu = false },
            onAddAudiobook = { showAudiobookAddSheet = true },
            onNewShelf = viewModel::showCreateShelfDialog,
            canPullToSync = canPullToSync,
            isRefreshing = uiState.isRefreshing,
            onRefresh = viewModel::refreshLibrary,
            bottomBar = {
                val activeTtsBook = ttsPlayback.bookId
                    ?.takeIf { ttsPlayback.playbackSource == "AUDIOBOOK_TTS" }
                    ?.let { id -> uiState.rawLibraryFiles.firstOrNull { it.bookId == id } }
                val activeImported = importedPlayback.bookId
                    ?.let { id -> importedAudiobooks.firstOrNull { it.bookId == id } }
                when {
                    activeTtsBook != null -> {
                        val item = activeTtsBook.toTtsAudiobookUiItem(bookTtsProgress.firstOrNull { it.bookId == activeTtsBook.bookId })
                            .copy(chapter = ttsPlayback.chapterTitle ?: "Listening with TTS")
                        AudiobookMiniPlayer(
                            item = item,
                            isPlaying = ttsPlayback.isPlaying,
                            progress = item.progress,
                            onTogglePlay = {
                                if (
                                    ttsPlayback.isPlaying ||
                                    ttsPlayback.isLoading
                                ) {
                                    viewModel.ttsController.pause()
                                } else {
                                    viewModel.ttsController.resume()
                                }
                            },
                            onExpand = {
                                audiobookPlayerItem = item
                            },
                            onStop = viewModel.ttsController::stop
                        )
                    }
                    activeImported != null -> {
                        val item = activeImported.toUiItem()
                        val liveProgress = if (importedPlayback.durationMs > 0L) {
                            importedPlayback.positionMs.toFloat() /
                                    importedPlayback.durationMs.toFloat()
                        } else {
                            item.progress
                        }
                        AudiobookMiniPlayer(
                            item = item,
                            isPlaying = importedPlayback.isPlaying,
                            progress = liveProgress,
                            onTogglePlay = {
                                globalAudiobookController.togglePlay(
                                    viewModel.ttsController::stop
                                )
                            },
                            onExpand = {
                                audiobookPlayerItem = item
                            },
                            onStop = globalAudiobookController::stop
                        )
                    }
                }
            },
            selectionToolbar = if (selectedItems.isEmpty()) {
                null
            } else {
                {
                    val isViewingShelf = section == UnifiedLibrarySection.SHELVES && selectedShelfId != null
                    SelectionToolbarOverlay(
                        selectedItemCount = selectedItems.size,
                        // The "i" only appears for 2+ selected books and edits their metadata together.
                        // A single book is opened with a tap on its title instead.
                        onInfoClick = if (selectedItems.size >= 2) ({ showBulkMetadata = true }) else null,
                        onTagClick = { viewModel.openTagSelection(selectedItems.map { it.bookId }.toSet()) },
                        onAddToShelfClick = { viewModel.openAddSelectedToShelf(selectedItems.map { it.bookId }.toSet()) },
                        onPinClick = { viewModel.togglePinForContextualItems(isHome = false) },
                        onSelectAllClick = viewModel::selectAllLibraryFiles,
                        onSaveClick = selectedItems
                            .filter { it.canExportOriginalFile() }
                            .takeIf { it.isNotEmpty() }
                            ?.let { exportable ->
                                {
                                    pendingSaveOriginalItems = exportable
                                    launchDocumentPicker(
                                        onUnavailable = { pendingSaveOriginalItems = emptyList() }
                                    ) { saveOriginalLauncher.launch(null) }
                                }
                            },
                        onShareClick = selectedItems.singleOrNull()
                            ?.takeIf { it.canExportOriginalFile() }
                            ?.let { item -> { shareOriginal(item) } },
                        onExportAnnotationsClick = selectedItems.singleOrNull()
                            ?.let { item -> { showAnnotationExportFormatDialogFor = item } },
                        // Inside a shelf, "delete" means remove from that shelf; on the
                        // library surface it stays a destructive permanent delete.
                        onDeleteClick = if (isViewingShelf) {
                            { showRemoveSelectedFromShelfConfirmation = true }
                        } else {
                            { showPermanentDeleteConfirmation = true }
                        },
                        onClearSelectionClick = viewModel::clearContextualAction
                    )
                }
            },
            topBar = {
                if (selectedItems.isNotEmpty()) {
                    SelectionTopBar(
                        selectedItemCount = selectedItems.size,
                        onClose = viewModel::clearContextualAction,
                    )
                } else {
                    UnifiedLibraryTopBar(
                        section = section,
                        selectedShelf = if (inTagDetail) (openTagSeries ?: tagShelf) else selectedShelfId?.let { id -> allShelves.find { it.id == id } },
                        onMenuClick = { scope.launch { drawerState.open() } },
                        onBackFromShelf = {
                            if (inTagDetail) {
                                if (openTagSeries != null) selectedTagSeriesId = null else selectedTagId = null
                            } else {
                                navigateShelfUp()
                            }
                        },
                        uiState = uiState,
                        onAccountClick = { scope.launch { accountDrawerState.open() } },
                        searchQuery = if (section == UnifiedLibrarySection.HOME) query else null,
                        onSearchQueryChange = { query = it },
                        openTabs = openTabs,
                        onOpenTabSelected = viewModel::switchTab,
                        onOpenTabClosed = viewModel::closeTabFromLibrary,
                        onTabOrderCommitted = viewModel::reorderTabs,
                        onCloseAllTabs = if (openTabs.size > 1) {
                            { showCloseAllTabsDialog = true }
                        } else {
                            null
                        },
                    )
                }
            },
            sectionContent = { displayedSection, padding ->
            when (displayedSection) {
                UnifiedLibrarySection.HOME -> androidx.compose.foundation.layout.Column(Modifier.padding(padding)) {
                    // Chapters of followed catalog series that appeared since the user last looked.
                    com.aryan.reader.opds.OpdsHomeUpdatesStrip(onOpenSeries = { follow ->
                        com.aryan.reader.opds.OpdsFollowOpenRequests.open(follow)
                        viewModel.setUnifiedLibrarySection(UnifiedLibrarySection.CATALOGS.persistedValue)
                    })
                    UnifiedLibraryHome(
                    modifier = Modifier.weight(1f),
                    books = visibleBooks,
                    continueReading = continueReading,
                    filter = filter,
                    query = debouncedQuery,
                    sortOrder = uiState.sortOrder,
                    advancedFilterCount = advancedFilterCount,
                    useListView = uiState.unifiedLibraryListView,
                    selectedBookIds = uiState.contextualActionItems.mapTo(mutableSetOf()) { it.bookId },
                    pinnedBookIds = uiState.pinnedLibraryBookIds,
                    downloadingBookIds = uiState.downloadingBookIds,
                    usePdfFileNameAsDisplayName = uiState.usePdfFileNameAsDisplayName,
                    onFilterChange = { filter = it },
                    onControlsClick = { showLibraryControls = true },
                    onAdvancedFiltersClick = { showAdvancedFilters = true },
                    onListViewChange = viewModel::setUnifiedLibraryListView,
                    widthSizeClass = widthSizeClass,
                    onBookClick = { item ->
                        if (item.type == FileType.AUDIOBOOK) {
                            importedAudiobooks.firstOrNull { it.bookId == item.bookId }?.let { audiobookPlayerItem = it.toUiItem() }
                        } else viewModel.onRecentFileClicked(item)
                    },
                    onBookLongClick = viewModel::onRecentItemLongPress,
                    onBookTitleClick = { item ->
                        when {
                            // While selecting, a title tap toggles the book like any other tap.
                            selectedItems.isNotEmpty() || item.type == FileType.AUDIOBOOK -> {
                                if (item.type == FileType.AUDIOBOOK && selectedItems.isEmpty()) {
                                    importedAudiobooks.firstOrNull { it.bookId == item.bookId }
                                        ?.let { audiobookPlayerItem = it.toUiItem() }
                                } else viewModel.onRecentFileClicked(item)
                            }
                            else -> overviewBookId = item.bookId
                        }
                    },
                )
                }
                UnifiedLibrarySection.AUDIOBOOKS -> AudiobooksLibrarySection(
                    modifier = Modifier.padding(padding),
                    audiobooks = importedAudiobooks,
                    libraryBooks = uiState.rawLibraryFiles,
                    ttsProgress = bookTtsProgress,
                    playback = importedPlayback,
                    ttsPlayback = com.aryan.reader.shared.SharedBookTtsListenState(
                        connected = ttsPlayback.playbackSource == "AUDIOBOOK_TTS",
                        bookId = ttsPlayback.bookId,
                        isPlaying = ttsPlayback.isPlaying,
                        isLoading = ttsPlayback.isLoading,
                    ),
                    activeItemId = activeListeningItemId,
                    onAudiobookClick = { item ->
                        val shouldStart = item.isTts &&
                                shouldAutoStartTtsAudiobook(item.sourceBook?.bookId, ttsPlayback)

                        if (shouldStart) {
                            viewModel.ttsController.connect()
                        }

                        audiobookPlayerItem =
                            if (item.isTts && !shouldStart) item.copy(autoStart = false)
                            else item
                    },
                    onListenWithTtsClick = { book ->
                        val shouldStart = shouldAutoStartTtsAudiobook(book.bookId, ttsPlayback)

                        if (shouldStart) {
                            viewModel.ttsController.connect()
                        }

                        audiobookPlayerItem = book
                            .toTtsAudiobookUiItem(
                                bookTtsProgress.firstOrNull { it.bookId == book.bookId }
                            )
                            .copy(autoStart = shouldStart)
                    },
                    onAddAudiobookClick = {
                        showAudiobookAddSheet = true
                    }
                )
                UnifiedLibrarySection.SHELVES -> {
                    val shelfBeingAddedTo = shelfIdAddingBooks?.let { id -> uiState.shelves.find { it.id == id } }
                    if (shelfBeingAddedTo != null) {
                        UnifiedAddBooksSection(
                            modifier = Modifier.padding(padding),
                            shelf = shelfBeingAddedTo,
                            availableBooks = remember(
                                uiState.rawLibraryFiles,
                                uiState.shelves,
                                shelfBeingAddedTo.id,
                                uiState.addBooksSource,
                            ) {
                                androidBooksAvailableForShelfAddition(
                                    allLibraryBooks = uiState.rawLibraryFiles,
                                    shelves = uiState.shelves,
                                    shelfId = shelfBeingAddedTo.id,
                                    source = uiState.addBooksSource,
                                )
                            },
                            selectedBookIds = uiState.booksSelectedForAdding,
                            addBooksSource = uiState.addBooksSource,
                            sortOrder = uiState.sortOrder,
                            downloadingBookIds = uiState.downloadingBookIds,
                            usePdfFileNameAsDisplayName = uiState.usePdfFileNameAsDisplayName,
                            onSortOrderChange = viewModel::setSortOrder,
                            onSourceChange = viewModel::setAddBooksSource,
                            onBookClick = { viewModel.toggleBookSelectionForAdding(it.bookId) },
                            onAddSelectedBooks = { viewModel.addBooksToShelf(shelfBeingAddedTo.id) },
                            onBack = { shelfIdAddingBooks = null }
                        )
                    } else {
                        val notebookCounts by remember {
                            viewModel.notebookData.map { com.aryan.reader.notebook.notebookCounts(it) }
                        }.collectAsStateWithLifecycle(initialValue = 0 to 0)
                        UnifiedShelvesSection(
                            notebookCounts = notebookCounts,
                            modifier = Modifier.padding(padding),
                            shelves = allShelves,
                            smartListRoots = virtualShelves.roots,
                            onManageSeries = { name -> manageSeriesName = name },
                            onOpenNotebook = {
                                navController.navigateIfReady(com.aryan.reader.shared.ui.SharedMobileAppDestination.NOTEBOOK)
                            },
                            selectedShelfId = selectedShelfId,
                            selectedBookIds = uiState.contextualActionItems.mapTo(mutableSetOf()) { it.bookId },
                            downloadingBookIds = uiState.downloadingBookIds,
                            usePdfFileNameAsDisplayName = uiState.usePdfFileNameAsDisplayName,
                            widthSizeClass = widthSizeClass,
                            onShelfSelected = { selectedShelfId = it.id },
                            onBreadcrumbNavigate = { shelfId -> selectedShelfId = shelfId },
                            onRenameShelf = { shelfId -> shelfIdPendingRename = shelfId },
                            onDeleteShelf = { shelfId -> shelfIdPendingDelete = shelfId },
                            onAddBooks = { shelfId -> shelfIdAddingBooks = shelfId },
                            onBookClick = viewModel::onRecentFileClicked,
                            onBookLongClick = viewModel::onRecentItemLongPress,
                            onBookTitleClick = { item ->
                                if (selectedItems.isNotEmpty()) viewModel.onRecentFileClicked(item)
                                else overviewBookId = item.bookId
                            },
                            sortOrder = uiState.sortOrder,
                            onReorderShelf = { shelfId, orderedIds ->
                                if (shelfId.isNotEmpty()) viewModel.reorderShelf(shelfId, orderedIds)
                                viewModel.setSortOrder(SortOrder.MANUAL)
                            },
                            )
                    }
                }
                UnifiedLibrarySection.TAGS -> {
                    val shelfOfTag = tagShelf
                    if (shelfOfTag == null && showTrackingSettings) {
                        TagTrackingSettingsScreen(
                            modifier = Modifier.padding(padding),
                            tags = uiState.allTags,
                            settings = trackingSettings,
                            onBack = { showTrackingSettings = false },
                            onTrackingChanged = viewModel::setTagTrackingEnabled,
                            onVisibilityChanged = viewModel::setTagVisibleInNavigation,
                            onSettingsChanged = viewModel::updateTagTrackingSettings,
                            counts = tagCounts,
                            onEnabledChanged = viewModel::setTagEnabled,
                            onDisplayOptionsChanged = viewModel::setTagDisplayOptions,
                            onSeriesRulesChanged = { tagId, groupSeries, mode ->
                                scope.launch { vellumRepos.tags.setSeriesRules(tagId, groupSeries, mode) }
                            },
                            onEditTag = { tagId ->
                                editingTagId = tagId
                                showTagEditor = true
                            },
                        )
                    } else if (shelfOfTag == null) {
                        UnifiedTagsSection(
                            modifier = Modifier.padding(padding),
                            tags = uiState.allTags,
                            counts = tagCounts,
                            booksWithTagCount = booksWithTagCount,
                            books = uiState.rawLibraryFiles,
                            onTagSelected = { selectedTagId = it },
                            onOpenTrackingSettings = { showTrackingSettings = true },
                            onCreateTag = {
                                editingTagId = null
                                showTagEditor = true
                            },
                            onEditTag = { tagId ->
                                editingTagId = tagId
                                showTagEditor = true
                            },
                            onMoveTag = viewModel::moveCustomTag,
                        )
                    } else {
                      Column(modifier = Modifier.padding(padding)) {
                        if (openTagSeries != null) {
                            TagSeriesHeader(
                                name = tagSeriesView?.names?.get(openTagSeries.id) ?: openTagSeries.name,
                                stats = tagSeriesView?.stats?.get(openTagSeries.id),
                                onManage = { manageSeriesName = tagSeriesView?.names?.get(openTagSeries.id) ?: openTagSeries.name },
                            )
                        } else {
                            selectedTag?.let { openTag ->
                                TagDetailHeader(
                                    tag = openTag,
                                    count = tagCounts[openTag.id] ?: 0,
                                    onEdit = if (openTag.isSystemTag()) null else ({
                                        editingTagId = openTag.id
                                        showTagEditor = true
                                    }),
                                    onAddSeries = if (openTag.groupSeries) ({ showAddSeriesToTag = true }) else null,
                                )
                            }
                        }
                        CompositionLocalProvider(LocalTagSeriesLabels provides tagSeriesLabels) {
                        UnifiedShelvesSection(
                            modifier = Modifier.weight(1f),
                            shelves = tagSeriesView?.all ?: listOf(shelfOfTag),
                            selectedShelfId = openTagSeries?.id ?: shelfOfTag.id,
                            selectedBookIds = uiState.contextualActionItems.mapTo(mutableSetOf()) { it.bookId },
                            downloadingBookIds = uiState.downloadingBookIds,
                            usePdfFileNameAsDisplayName = uiState.usePdfFileNameAsDisplayName,
                            widthSizeClass = widthSizeClass,
                            onShelfSelected = { shelf ->
                                if (isTagSeriesShelfId(shelf.id)) selectedTagSeriesId = shelf.id
                            },
                            onBreadcrumbNavigate = { entryId ->
                                // The tag's own entry shows the tag again; the home entry leaves the tag.
                                selectedTagSeriesId = null
                                if (entryId != shelfOfTag.id) selectedTagId = null
                            },
                            onRenameShelf = {},
                            onDeleteShelf = {},
                            onAddBooks = {},
                            onBookClick = viewModel::onRecentFileClicked,
                            onBookLongClick = viewModel::onRecentItemLongPress,
                            onBookTitleClick = { item ->
                                if (selectedItems.isNotEmpty()) viewModel.onRecentFileClicked(item)
                                else overviewBookId = item.bookId
                            },
                            sortOrder = uiState.sortOrder,
                            onManageSeries = { name -> manageSeriesName = name },
                        )
                        }
                      }
                    }
                }
                UnifiedLibrarySection.FOLDERS -> UnifiedFoldersSection(
                    modifier = Modifier.padding(padding),
                    folders = uiState.syncedFolders,
                    allRecentFiles = uiState.rawLibraryFiles,
                    isLoading = uiState.isLoading,
                    onAddFolder = { launchDocumentPicker { folderPicker.launch(null) } },
                    onScan = viewModel::scanSyncedFolder,
                    onSyncMetadata = viewModel::syncFolderMetadata,
                    onToggleLocalSync = viewModel::setFolderLocalSyncEnabled,
                    onEditFolderFilters = viewModel::updateFolderFilters,
                    onRemove = viewModel::removeSyncedFolder,
                    cloudFolderSelection = cloudFolderSelection.takeIf { canUseCloudFolderSync },
                    cloudSyncEnabled = uiState.isSyncEnabled,
                    isProUser = canUseCloudFolderSync,
                    onCloudFolderSettings = if (canUseCloudFolderSync) {
                        {
                            navController.navigateIfReady(com.aryan.reader.shared.ui.SharedMobileAppDestination.FOLDER_SYNC_SETTINGS)
                        }
                    } else null,
                    onIncomingCloudFolder = if (canUseCloudFolderSync) {
                        { rootId -> viewModel.showIncomingCloudFolderPrompt(rootId) }
                    } else null,
                )
                UnifiedLibrarySection.CATALOGS -> if (true) {
                    Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                        OpdsTab(
                            localLibraryFiles = uiState.rawLibraryFiles,
                            onBookDownloaded = { uri: Uri, title: String ->
                                viewModel.showBanner(context.getString(R.string.banner_downloaded, title))
                                viewModel.onFileSelected(uri, isFromRecent = false)
                            },
                            onReadBook = viewModel::onRecentFileClicked,
                            onStreamBook = { entry, catalog ->
                                viewModel.streamOpdsBook(entry.id, entry.title, entry.pseUrlTemplate!!, entry.pseCount!!, catalog?.id)
                            },
                            onDeleteCatalogStreams = viewModel::deleteStreamedBooksForCatalog,
                            onShowBanner = viewModel::showBanner,
                            syncedFolders = uiState.syncedFolders
                        )
                    }
                }
            }
            },
        )
            }
        }
    }
    }

    if (showLibraryControls) {
        UnifiedLibraryControlsSheet(
            currentFilter = filter,
            currentSortOrder = uiState.sortOrder,
            onFilterChanged = { filter = it },
            onSortChanged = viewModel::setSortOrder,
            onAdvancedFiltersClick = {
                showLibraryControls = false
                showAdvancedFilters = true
            },
            onDismiss = { showLibraryControls = false }
        )
    }
    if (showServerSheet) {
        com.aryan.reader.server.ServerConnectSheet(
            onDismiss = { showServerSheet = false },
            onOpenLibrary = { catalogId ->
                showServerSheet = false
                selectedShelfId = null
                com.aryan.reader.server.ServerOpenRequests.request(catalogId)
                viewModel.setUnifiedLibrarySection(UnifiedLibrarySection.CATALOGS.persistedValue)
            },
        )
    }
    if (showBackupDialog) {
        BackupDialog(onDismiss = { showBackupDialog = false })
    }
    if (showWebSources) {
        com.aryan.reader.webimport.WebSourcesDialog(
            onDismiss = { showWebSources = false },
            onImported = { file ->
                // Keep a durable copy of web-made EPUBs (the cache file is temporary and a
                // clipped page often cannot be fetched again), then import as usual.
                scope.launch {
                    com.aryan.reader.webimport.WebClipStore.keep(context.applicationContext, file)
                    viewModel.onFilesSelected(listOf(android.net.Uri.fromFile(file)))
                }
            },
        )
    }
    webImportMode?.let { mode ->
        com.aryan.reader.webimport.WebImportDialog(
            mode = mode,
            onDismiss = { webImportMode = null },
            onImported = { file ->
                // Keep a durable copy of web-made EPUBs (the cache file is temporary and a
                // clipped page often cannot be fetched again), then import as usual.
                scope.launch {
                    com.aryan.reader.webimport.WebClipStore.keep(context.applicationContext, file)
                    viewModel.onFilesSelected(listOf(android.net.Uri.fromFile(file)))
                }
            },
        )
    }
    if (showAudiobookAddSheet) {
        AudiobookAddSheet(
            onChooseFile = {
                showAudiobookAddSheet = false
                launchDocumentPicker {
                    audiobookPicker.launch(
                        arrayOf(
                            "audio/*",
                            "application/octet-stream"
                        )
                    )
                }
            },
            onChooseMultiple = {
                showAudiobookAddSheet = false
                launchDocumentPicker {
                    audiobookMultiplePicker.launch(
                        arrayOf(
                            "audio/*",
                            "application/octet-stream"
                        )
                    )
                }
            },
            onChooseFolder = {
                showAudiobookAddSheet = false
                launchDocumentPicker { audiobookFolderPicker.launch(null) }
            },
            onChooseTtsBook = {
                showAudiobookAddSheet = false
                showTtsBookPicker = true
            },
            onDismiss = {
                showAudiobookAddSheet = false
            }
        )
    }
    if (showTtsBookPicker) {
        TtsBookPickerSheet(
            books = uiState.rawLibraryFiles,
            onBookSelected = { book ->
                showTtsBookPicker = false

                val shouldStart =
                    shouldAutoStartTtsAudiobook(
                        book.bookId,
                        ttsPlayback
                    )

                if (shouldStart) {
                    viewModel.ttsController.connect()
                }

                audiobookPlayerItem =
                    book.toTtsAudiobookUiItem(
                        bookTtsProgress.firstOrNull {
                            it.bookId == book.bookId
                        }
                    ).copy(
                        autoStart = shouldStart
                    )
            },
            onDismiss = {
                showTtsBookPicker = false
            }
        )
    }
    audiobookPlayerItem?.let { item ->
        AudiobookPlayerSheet(
            item = item,
            onBeforePlay = {
                when (
                    com.aryan.reader.shared.sharedListeningHandoff(
                        com.aryan.reader.shared.SharedListeningTarget.IMPORTED_AUDIOBOOK,
                    )
                ) {
                    com.aryan.reader.shared.SharedListeningHandoff.STOP_TTS -> viewModel.ttsController.stop()
                    com.aryan.reader.shared.SharedListeningHandoff.STOP_AUDIOBOOK -> Unit
                }
            },
            onDismiss = { audiobookPlayerItem = null },
            getAuthToken = viewModel::getAuthToken,
        )
    }
    val editingTag = editingTagId?.let { id -> uiState.allTags.find { it.id == id } }
    // An editor for a tag that no longer exists (or is a system tag) is simply not shown.
    if (showTagEditor && (editingTagId == null || (editingTag != null && !editingTag.isSystemTag()))) {
        run {
            TagEditorDialog(
                existing = editingTag,
                allTags = uiState.allTags,
                books = uiState.rawLibraryFiles,
                onDismiss = {
                    showTagEditor = false
                    editingTagId = null
                },
                onSave = { result ->
                    if (editingTag == null) {
                        viewModel.createCustomTag(
                            name = result.name,
                            description = result.description,
                            icon = result.icon,
                            color = result.color,
                            bookIds = result.addBookIds,
                            visibleInNavigation = result.visibleInNavigation,
                        )
                    } else {
                        viewModel.updateCustomTag(
                            tagId = editingTag.id,
                            name = result.name,
                            description = result.description,
                            icon = result.icon,
                            color = result.color,
                            addBookIds = result.addBookIds,
                            removeBookIds = result.removeBookIds,
                        )
                        viewModel.setTagVisibleInNavigation(editingTag.id, result.visibleInNavigation)
                        viewModel.setTagEnabled(editingTag.id, result.isEnabled)
                        viewModel.setTagDisplayOptions(editingTag.id, editingTag.showIcon, editingTag.showDescription, result.showCount)
                    }
                    showTagEditor = false
                    editingTagId = null
                },
                onDelete = editingTag?.let { tag ->
                    {
                        viewModel.deleteTag(tag.id)
                        if (selectedTagId == tag.id) selectedTagId = null
                        showTagEditor = false
                        editingTagId = null
                    }
                },
            )
        }
    }
    manageSeriesName?.let { name ->
        SeriesManageDialog(seriesName = name, tags = uiState.allTags, onDismiss = { manageSeriesName = null })
    }
    if (showAddSeriesToTag) {
        val tagForSeries = selectedTag
        if (tagForSeries != null) {
            AddSeriesToTagDialog(
                tag = tagForSeries,
                libraryBooks = uiState.rawLibraryFiles,
                onDismiss = { showAddSeriesToTag = false },
            )
        } else {
            showAddSeriesToTag = false
        }
    }
    if (showAdvancedFilters) {
        LibraryFilterSheet(
            filters = uiState.libraryFilters,
            allTags = uiState.allTags,
            syncedFolders = uiState.syncedFolders,
            onApply = { filters ->
                filter = filters.readStatus.toUnifiedLibraryFilter()
                viewModel.updateLibraryFilters(filters)
            },
            onDismiss = { showAdvancedFilters = false }
        )
    }
    if (showThemeSheet) {
        AppThemeBottomSheet(
            uiState = uiState,
            onThemeModeChanged = viewModel::setAppThemeMode,
            onContrastOptionChanged = viewModel::setAppContrastOption,
            onTextDimFactorLightChanged = viewModel::setAppTextDimFactorLight,
            onTextDimFactorDarkChanged = viewModel::setAppTextDimFactorDark,
            onSeedColorChanged = viewModel::setAppSeedColor,
            onCustomThemeAdded = viewModel::addCustomAppTheme,
            onCustomThemeDeleted = viewModel::deleteCustomAppTheme,
            onDismiss = { showThemeSheet = false }
        )
    }
    if (showSignOutConfirmation) {
        SignOutConfirmationDialog(
            onConfirm = {
                showSignOutConfirmation = false
                viewModel.signOut()
            },
            onDismiss = { showSignOutConfirmation = false }
        )
    }
    if (showAboutDialog) {
        AboutDialog(onDismiss = { showAboutDialog = false })
    }
    if (showPermanentDeleteConfirmation) {
        DeleteConfirmationDialog(
            count = selectedItems.size,
            onConfirm = {
                viewModel.deleteContextualItemsPermanently()
                showPermanentDeleteConfirmation = false
            },
            onDismiss = { showPermanentDeleteConfirmation = false },
            isPermanentDelete = true,
            containsFolderItems = selectedItems.any { it.sourceFolderUri != null }
        )
    }
    shelfIdPendingRename?.let { shelfId ->
        val shelf = uiState.shelves.find { it.id == shelfId }
        if (shelf != null) {
            ShelfRenameDialog(
                initialName = shelf.name,
                onConfirm = { newName ->
                    viewModel.renameShelf(shelfId, newName)
                    shelfIdPendingRename = null
                },
                onDismiss = { shelfIdPendingRename = null }
            )
        }
    }
    shelfIdPendingDelete?.let { shelfId ->
        ShelfDeleteDialog(
            shelfName = uiState.shelves.find { it.id == shelfId }?.name ?: "",
            onConfirm = {
                viewModel.deleteShelf(shelfId)
                shelfIdPendingDelete = null
                if (selectedShelfId == shelfId) selectedShelfId = null
            },
            onDismiss = { shelfIdPendingDelete = null }
        )
    }
    if (showCloseAllTabsDialog) {
        LibraryCloseAllTabsDialog(
            onConfirm = {
                viewModel.closeAllTabs()
                showCloseAllTabsDialog = false
            },
            onDismiss = { showCloseAllTabsDialog = false }
        )
    }
    if (showRemoveSelectedFromShelfConfirmation) {
        val shelf = selectedShelfId?.let { id -> allShelves.find { it.id == id } }
        ShelfRemoveSelectedDialog(
            count = selectedItems.size,
            shelfName = shelf?.name ?: "",
            onConfirm = {
                viewModel.removeContextualItemsFromShelf()
                showRemoveSelectedFromShelfConfirmation = false
            },
            onDismiss = { showRemoveSelectedFromShelfConfirmation = false }
        )
    }
    showAnnotationExportFormatDialogFor?.let { item ->
        SharedAnnotationExportFormatDialog(
            title = stringResource(R.string.dialog_export_annotations_title),
            cancelLabel = stringResource(R.string.action_cancel),
            options = sharedAnnotationExportFormatOptions(
                markdownLabel = stringResource(R.string.export_annotations_markdown),
                markdownDescription = stringResource(R.string.export_annotations_markdown_description),
                textLabel = stringResource(R.string.export_annotations_text),
                textDescription = stringResource(R.string.export_annotations_text_description),
                jsonLabel = stringResource(R.string.export_annotations_json),
                jsonDescription = stringResource(R.string.export_annotations_json_description),
                csvLabel = stringResource(R.string.export_annotations_csv),
                csvDescription = stringResource(R.string.export_annotations_csv_description)
            ),
            onDismiss = { showAnnotationExportFormatDialogFor = null },
            onExport = { format ->
                showAnnotationExportFormatDialogFor = null
                exportAnnotations(item, format)
            }
        )
    }
    overviewBookId?.let { bookId ->
        val liveBook = uiState.rawLibraryFiles.firstOrNull { it.bookId == bookId }
        if (liveBook == null) {
            overviewBookId = null
        } else {
            val highlightCount by remember(bookId) {
                viewModel.notebookData.map { data ->
                    com.aryan.reader.notebook.notebookCounts(
                        data.copy(books = data.books.filter { it.bookId == bookId }),
                    ).first
                }
            }.collectAsStateWithLifecycle(initialValue = 0)
            BookOverviewScreen(
                book = liveBook,
                highlightCount = highlightCount,
                shelfNames = uiState.shelves
                    .filter { it.type == ShelfType.MANUAL && it.books.any { shelfBook -> shelfBook.bookId == bookId } }
                    .map { it.name },
                usePdfFileNameAsDisplayName = uiState.usePdfFileNameAsDisplayName,
                onClose = { overviewBookId = null },
                onRead = {
                    overviewBookId = null
                    viewModel.onRecentFileClicked(liveBook)
                },
                onToggleQuickTag = { name ->
                    val tag = uiState.allTags.firstOrNull { it.name.equals(name, ignoreCase = true) }
                    if (tag != null) {
                        val assigned = liveBook.tags.any { it.id == tag.id }
                        viewModel.toggleTagForBooks(tag.id, setOf(bookId), !assigned)
                    } else {
                        viewModel.createAndAssignTag(name, setOf(bookId))
                    }
                },
                // Pickers and confirmations open in the library, so the page closes first.
                onAddToShelf = {
                    overviewBookId = null
                    viewModel.openAddSelectedToShelf(setOf(bookId))
                },
                onShare = if (liveBook.canExportOriginalFile()) ({ shareOriginal(liveBook) }) else null,
                onDelete = {
                    overviewBookId = null
                    viewModel.clearContextualAction()
                    viewModel.onRecentItemLongPress(liveBook)
                    showPermanentDeleteConfirmation = true
                },
                onEditDetails = {
                    selectedBookForInfo = liveBook
                    showSelectedBookInfo = true
                },
                onManageTags = {
                    overviewBookId = null
                    viewModel.openTagSelection(setOf(bookId))
                },
                onExportAnnotations = {
                    overviewBookId = null
                    showAnnotationExportFormatDialogFor = liveBook
                },
                onSaveMetadata = { edit -> viewModel.updateBookMetadata(bookId, edit) },
            )
        }
    }
    if (showBulkMetadata) {
        if (selectedItems.size < 2) {
            showBulkMetadata = false
        } else {
            val orderedIds = selectedItems.map { it.bookId }
            BulkMetadataDialog(
                bookCount = orderedIds.size,
                onDismiss = { showBulkMetadata = false },
                onApply = { author, series, startIndex, coverUri ->
                    viewModel.updateBooksMetadata(orderedIds, author, series, startIndex, coverUri)
                    showBulkMetadata = false
                    viewModel.clearContextualAction()
                },
            )
        }
    }
    HydratedFileInfoDialog(
        item = selectedBookForInfo,
        isVisible = showSelectedBookInfo,
        uiState = uiState,
        viewModel = viewModel,
        onDismiss = {
            showSelectedBookInfo = false
            selectedBookForInfo = null
        },
        onOpenTags = { bookId -> viewModel.openTagSelection(setOf(bookId)) }
    )
    if (uiState.showCreateShelfDialog) {
        UnifiedCreateShelfDialog(viewModel::createShelf, viewModel::dismissCreateShelfDialog)
    }
    if (foldersNeedingAccess.isNotEmpty() && !folderAccessPromptDismissed) {
        val nextFolder = foldersNeedingAccess.first()
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { folderAccessPromptDismissed = true },
            title = { Text(stringResource(R.string.folder_access_restore_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.folder_access_restore_text,
                        nextFolder.name,
                        foldersNeedingAccess.size,
                    )
                )
            },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    folderAccessTarget = nextFolder.uriString
                    folderAccessPicker.launch(runCatching { Uri.parse(nextFolder.uriString) }.getOrNull())
                }) { Text(stringResource(R.string.folder_access_restore_action)) }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { folderAccessPromptDismissed = true }) {
                    Text(stringResource(R.string.folder_access_restore_later))
                }
            },
        )
    }
    CustomTopBanner(bannerMessage = uiState.bannerMessage)
}

@Composable
private fun UnifiedLibraryDrawer(
    onRanobeRead: (RecentFileItem) -> Unit,
    currentSection: UnifiedLibrarySection,
    tags: List<com.aryan.reader.data.TagEntity>,
    tagCounts: Map<String, Int>,
    selectedTagId: String?,
    seriesSelected: Boolean,
    onSeriesSelected: () -> Unit,
    onTagSelected: (String) -> Unit,
    onSectionSelected: (UnifiedLibrarySection) -> Unit,
    onThemeClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onFontsClick: () -> Unit,
    onAiSettingsClick: () -> Unit,
    onReadingStatsClick: () -> Unit,
    library: List<com.aryan.reader.data.RecentFileItem>,
) {
    val drawerScrollState = rememberScrollState()
    ModalDrawerSheet(modifier = Modifier.fillMaxHeight()) {
        Column(modifier = Modifier.fillMaxHeight()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                shape = RoundedCornerShape(bottomEnd = 28.dp)
            ) {
                Row(
                    modifier = Modifier.padding(start = 24.dp, end = 20.dp, top = 28.dp, bottom = 24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    AppIcon(
                        contentDescription = stringResource(R.string.content_desc_app_icon),
                        size = 44.dp,
                        shape = RoundedCornerShape(16.dp),
                        plateColor = MaterialTheme.colorScheme.surface,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(stringResource(R.string.unified_library_drawer_title), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            // Everything below the header scrolls, so no entry (settings, stats, many tags) is ever cut off.
            Column(modifier = Modifier.weight(1f).verticalScroll(drawerScrollState)) {
            Text(
                stringResource(R.string.library_title),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 28.dp, top = 20.dp, bottom = 8.dp)
            )
            val drawerModel = mobileUnifiedLibraryDrawerModel(
                MobileUnifiedLibraryDrawerCapabilities(
                    catalogsAvailable = true,
                    aiSettingsAvailable = !BuildConfig.IS_OFFLINE,
                ),
            )
            drawerModel.destinations.forEach { destination ->
                when (destination) {
                    MobileUnifiedLibraryDrawerDestination.HOME -> UnifiedLibraryDestination(
                        stringResource(R.string.unified_library_home),
                        currentSection == destination.section,
                        { Icon(Icons.Default.Home, null) },
                    ) { onSectionSelected(destination.section) }
                    MobileUnifiedLibraryDrawerDestination.AUDIOBOOKS -> UnifiedLibraryDestination(
                        stringResource(R.string.listen_title),
                        currentSection == destination.section,
                        { Icon(Icons.AutoMirrored.Filled.VolumeUp, null) },
                    ) { onSectionSelected(destination.section) }
                    MobileUnifiedLibraryDrawerDestination.SHELVES -> {
                        UnifiedLibraryDestination(
                            stringResource(R.string.tab_shelves),
                            currentSection == destination.section && !seriesSelected,
                            { Icon(Icons.AutoMirrored.Filled.LibraryBooks, null) },
                        ) { onSectionSelected(destination.section) }
                        androidx.compose.animation.AnimatedVisibility(visible = SeriesViewPrefs.showInDrawer) {
                            UnifiedLibraryDestination(
                                stringResource(R.string.smart_list_series),
                                seriesSelected,
                                { Icon(Icons.Default.Bookmark, null) },
                                onSeriesSelected,
                            )
                        }
                    }
                    MobileUnifiedLibraryDrawerDestination.TAGS -> {
                        UnifiedLibraryDestination(
                            stringResource(R.string.section_tags),
                            currentSection == destination.section && selectedTagId == null,
                            { Icon(Icons.Default.Tag, null) },
                        ) { onSectionSelected(destination.section) }
                        UnifiedLibraryDrawerTagEntries(
                            tags = tags,
                            counts = tagCounts,
                            selectedTagId = if (currentSection == destination.section) selectedTagId else null,
                            onTagSelected = onTagSelected,
                            onShowAll = { onSectionSelected(destination.section) },
                        )
                    }
                    MobileUnifiedLibraryDrawerDestination.FOLDERS -> UnifiedLibraryDestination(
                        stringResource(R.string.tab_folders),
                        currentSection == destination.section,
                        { Icon(Icons.Default.Folder, null) },
                    ) { onSectionSelected(destination.section) }
                    MobileUnifiedLibraryDrawerDestination.CATALOGS -> UnifiedLibraryDestination(
                        stringResource(R.string.tab_catalogs),
                        currentSection == destination.section,
                        { Icon(painterResource(R.drawable.cloud), null) },
                    ) { onSectionSelected(destination.section) }
                }
            }

            HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp))
            Text(stringResource(R.string.unified_library_appearance), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 28.dp, bottom = 8.dp))
            drawerModel.appearance.forEach { appearance ->
                when (appearance) {
                    MobileUnifiedLibraryDrawerAppearance.THEME -> NavigationDrawerItem(
                        icon = { Icon(Icons.Default.Palette, null) },
                        label = { Text(stringResource(R.string.app_theme_title)) },
                        selected = false,
                        onClick = onThemeClick,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
                    )
                    MobileUnifiedLibraryDrawerAppearance.SETTINGS -> NavigationDrawerItem(
                        icon = { Icon(Icons.Default.Settings, null) },
                        label = { Text(stringResource(R.string.settings)) },
                        selected = false,
                        onClick = onSettingsClick,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
                    )
                    MobileUnifiedLibraryDrawerAppearance.FONTS -> NavigationDrawerItem(
                        icon = { Icon(painterResource(R.drawable.fonts), null) },
                        label = { Text(stringResource(R.string.drawer_custom_fonts)) },
                        selected = false,
                        onClick = onFontsClick,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
                    )
                    MobileUnifiedLibraryDrawerAppearance.AI -> NavigationDrawerItem(
                        icon = { Icon(painterResource(R.drawable.ai), null) },
                        label = { Text(stringResource(R.string.ai_settings_title)) },
                        selected = false,
                        onClick = onAiSettingsClick,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
                    )
                }
            }

            NavigationDrawerItem(
                icon = { Icon(com.aryan.reader.stats.ReadingStatsIcon, null) },
                label = { Text(stringResource(R.string.stats_drawer_title)) },
                selected = false,
                onClick = onReadingStatsClick,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
            )
            com.aryan.reader.ranobe.RanobeDrawerEntry(library, onRanobeRead)

            Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun UnifiedLibraryDestination(
    label: String,
    selected: Boolean,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
) {
    NavigationDrawerItem(
        icon = icon,
        label = { Text(label, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal) },
        selected = selected,
        onClick = onClick,
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
    )
}



internal val UnifiedLibraryFilter.labelRes: Int
    get() = when (this) {
        UnifiedLibraryFilter.ALL -> R.string.unified_library_all
        UnifiedLibraryFilter.READING -> R.string.unified_library_reading
        UnifiedLibraryFilter.FINISHED -> R.string.unified_library_finished
        UnifiedLibraryFilter.UNREAD -> R.string.unified_library_unread
    }

internal fun ReadStatusFilter.toUnifiedLibraryFilter(): UnifiedLibraryFilter = when (this) {
    ReadStatusFilter.ALL -> UnifiedLibraryFilter.ALL
    ReadStatusFilter.UNREAD -> UnifiedLibraryFilter.UNREAD
    ReadStatusFilter.IN_PROGRESS -> UnifiedLibraryFilter.READING
    ReadStatusFilter.COMPLETED -> UnifiedLibraryFilter.FINISHED
}

internal fun findContinueReadingBook(books: List<RecentFileItem>): RecentFileItem? {
    if (books.isEmpty()) return null
    val mapper = SharedProjectionBookItemCache(maxEntries = books.size)
    val picked = mobileUnifiedContinueReadingBook(mapper.map(books)) ?: return null
    return books.firstOrNull { it.bookId == picked.id }
}

internal fun filterUnifiedLibraryBooks(books: List<RecentFileItem>, filter: UnifiedLibraryFilter, query: String): List<RecentFileItem> {
    if (books.isEmpty()) return emptyList()
    val normalizedQuery = query.trim()
    val mapper = SharedProjectionBookItemCache(maxEntries = books.size)
    val byId = books.associateBy { it.bookId }
    return mapper.map(books)
        .filter { it.matchesMobileUnifiedLibraryFilter(filter, normalizedQuery) }
        .mapNotNull { byId[it.id] }
}
