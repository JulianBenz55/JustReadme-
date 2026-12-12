package com.aryan.reader.notebook

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aryan.reader.MainViewModel
import com.aryan.reader.R
import com.aryan.reader.ReaderEnd
import com.aryan.reader.shared.EInkMode
import com.aryan.reader.shared.EpubAnnotationSerializer
import com.aryan.reader.shared.UserHighlight
import com.aryan.reader.shared.ui.luneAmbientBlobs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val StringSetSaver = listSaver<MutableState<Set<String>>, String>(
    save = { it.value.toList() },
    restore = { mutableStateOf(it.toSet()) },
)
private val IntSetSaver = listSaver<MutableState<Set<Int>>, Int>(
    save = { it.value.toList() },
    restore = { mutableStateOf(it.toSet()) },
)

/**
 * The notebook: every highlight and note of every book in one searchable, filterable list.
 *
 * - filter by colour, by book and by "has a note"; free-text search over quote, note, title, author
 * - swipe right: share a quote card; swipe left: delete (with undo)
 * - tap a card, or its marked location pill: open the book exactly at that highlight
 * - overflow menu: sort order and Markdown export of what is currently shown
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotebookScreen(
    viewModel: MainViewModel,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val eInk = EInkMode.enabled
    val snackbar = remember { SnackbarHostState() }

    // ---- data -----------------------------------------------------------------------------------
    // Full highlight data: uiState.rawLibraryFiles is a light list without it.
    val data by viewModel.notebookData.collectAsStateWithLifecycle(initialValue = null)
    val books = data?.books.orEmpty()
    val booksById = remember(books) { books.associateBy { it.bookId } }
    // Parsing is keyed on what is stored, not on the list: reading progress re-emits the list all the time.
    val signature = remember(data) {
        books.mapNotNull { book -> book.highlightsJson?.let { book.bookId to it } } to data?.pdfHighlights
    }
    var entries by remember { mutableStateOf<List<NotebookEntry>?>(null) }
    LaunchedEffect(signature) {
        val current = data ?: return@LaunchedEffect
        entries = withContext(Dispatchers.Default) { buildNotebookEntries(current.books, current.pdfHighlights) }
    }
    // Highlights that were just deleted stay hidden until the database has caught up (or the undo ran).
    var hiddenKeys by remember { mutableStateOf(emptySet<String>()) }
    // The JSON last written per book, so several quick deletes in one book build on each other.
    val writtenJson = remember { mutableMapOf<String, String>() }
    LaunchedEffect(signature) { writtenJson.clear() }

    // ---- filter state ---------------------------------------------------------------------------
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var onlyWithNote by rememberSaveable { mutableStateOf(false) }
    var sortOrdinal by rememberSaveable { mutableStateOf(0) }
    var bookIds by rememberSaveable(saver = StringSetSaver) { mutableStateOf(emptySet<String>()) }
    var colors by rememberSaveable(saver = IntSetSaver) { mutableStateOf(emptySet<Int>()) }
    val sort = NotebookSort.entries[sortOrdinal.coerceIn(0, NotebookSort.entries.lastIndex)]

    val allEntries = remember(entries, hiddenKeys) { entries.orEmpty().filter { it.key !in hiddenKeys } }
    val filter = NotebookFilter(query = query, bookIds = bookIds, colors = colors, onlyWithNote = onlyWithNote)
    val visible = remember(allEntries, query, bookIds, colors, onlyWithNote, sort) {
        filterNotebook(allEntries, filter, sort)
    }
    val bookOptions = remember(allEntries) { notebookBookOptions(allEntries) }
    // Colour chips follow the book filter, so they only offer colours that exist in the chosen books.
    val colorOptions = remember(allEntries, bookIds) {
        notebookColorOptions(if (bookIds.isEmpty()) allEntries else allEntries.filter { it.bookId in bookIds })
    }
    val patternIndexByColor = remember(colorOptions) { colorOptions.mapIndexed { i, o -> o.rgb to i }.toMap() }
    // A colour that no longer exists (book filter changed) must not keep filtering.
    LaunchedEffect(colorOptions) {
        val present = colorOptions.map { it.rgb }.toSet()
        if (colors.any { it !in present }) colors = colors.filter { it in present }.toSet()
    }

    // ---- actions --------------------------------------------------------------------------------
    var showBookSheet by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var cardEntry by remember { mutableStateOf<NotebookEntry?>(null) }

    fun open(entry: NotebookEntry) {
        ReaderEnd.openedFromSeries = null
        viewModel.openBookAtHighlight(
            bookId = entry.bookId,
            chapterIndex = entry.chapterIndex,
            cfi = entry.cfi,
            blockIndex = entry.blockIndex,
            charOffset = entry.charOffset,
            pdfPage = entry.chapterIndex.takeIf { entry.isPdf },
        )
    }

    val deletedMessage = stringResource(R.string.notebook_deleted)
    val undoLabel = stringResource(R.string.notebook_undo)
    fun delete(entry: NotebookEntry) {
        val book = booksById[entry.bookId] ?: return
        if (entry.isPdf) {
            hiddenKeys = hiddenKeys + entry.key
            scope.launch {
                val removedPdf = viewModel.deletePdfHighlight(entry.bookId, entry.highlightId) ?: return@launch
                snackbar.currentSnackbarData?.dismiss()
                val result = snackbar.showSnackbar(
                    message = deletedMessage,
                    actionLabel = undoLabel,
                    duration = SnackbarDuration.Long,
                )
                if (result == SnackbarResult.ActionPerformed) {
                    viewModel.restorePdfHighlight(entry.bookId, removedPdf)
                    hiddenKeys = hiddenKeys - entry.key
                }
            }
            return
        }
        val currentJson = writtenJson[book.bookId] ?: book.highlightsJson ?: return
        val all = EpubAnnotationSerializer.parseHighlightsJson(currentJson)
        val removed: UserHighlight = all.firstOrNull { it.id == entry.highlightId } ?: return
        val remaining = all.filterNot { it.id == entry.highlightId }
        val newJson = EpubAnnotationSerializer.highlightsToJson(remaining)
        writtenJson[book.bookId] = newJson
        hiddenKeys = hiddenKeys + entry.key
        viewModel.saveNotebookHighlights(book.bookId, newJson)
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val result = snackbar.showSnackbar(
                message = deletedMessage,
                actionLabel = undoLabel,
                duration = SnackbarDuration.Long,
            )
            if (result == SnackbarResult.ActionPerformed) {
                // Put back only this highlight, on top of whatever was stored since.
                val base = writtenJson[book.bookId] ?: newJson
                val restored = EpubAnnotationSerializer.highlightsToJson(
                    EpubAnnotationSerializer.parseHighlightsJson(base) + removed,
                )
                writtenJson[book.bookId] = restored
                viewModel.saveNotebookHighlights(book.bookId, restored)
                hiddenKeys = hiddenKeys - entry.key
            }
        }
    }

    // ---- export ---------------------------------------------------------------------------------
    val labels = remember(context) {
        NotebookMarkdownLabels(
            title = context.getString(R.string.notebook_md_title),
            summary = { h, b -> context.getString(R.string.notebook_md_summary, h, b) },
            chapter = { context.getString(R.string.notebook_chapter, it) },
            page = { context.getString(R.string.notebook_page, it) },
            note = context.getString(R.string.notebook_note_label),
            colorName = { entry ->
                entry.namedColorId?.let { context.getString(notebookColorNameRes(it)) }
            },
        )
    }
    var pendingMarkdown by remember { mutableStateOf("") }
    val nothingToExport = stringResource(R.string.notebook_export_nothing)
    val savedMessage = stringResource(R.string.notebook_export_saved)
    val failedMessage = stringResource(R.string.notebook_export_failed)
    val saveLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/markdown"),
    ) { uri ->
        if (uri != null) {
            val text = pendingMarkdown
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray(Charsets.UTF_8)) }
                            ?: error("no stream")
                    }.isSuccess
                }
                snackbar.showSnackbar(if (ok) savedMessage else failedMessage)
            }
        }
    }
    fun exportMarkdown(): String = renderNotebookMarkdown(visible, labels)

    // ---- layout ---------------------------------------------------------------------------------
    val searchFocus = remember { FocusRequester() }
    LaunchedEffect(searching) { if (searching) searchFocus.requestFocus() }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .then(
                if (eInk) {
                    Modifier
                } else {
                    Modifier.luneAmbientBlobs(
                        MaterialTheme.colorScheme.primary,
                        MaterialTheme.colorScheme.secondary,
                        MaterialTheme.colorScheme.tertiary,
                    )
                },
            ),
        containerColor = if (eInk) MaterialTheme.colorScheme.background else androidx.compose.ui.graphics.Color.Transparent,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
                navigationIcon = {
                    IconButton(onClick = {
                        if (searching) {
                            searching = false
                            query = ""
                        } else {
                            onBackClick()
                        }
                    }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
                title = {
                    AnimatedContent(
                        targetState = searching,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "notebookTitle",
                    ) { isSearching ->
                        if (isSearching) {
                            TextField(
                                value = query,
                                onValueChange = { query = it },
                                singleLine = true,
                                placeholder = { Text(stringResource(R.string.notebook_search_hint)) },
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = { }),
                                colors = TextFieldDefaults.colors(
                                    focusedContainerColor = androidx.compose.ui.graphics.Color.Transparent,
                                    unfocusedContainerColor = androidx.compose.ui.graphics.Color.Transparent,
                                    focusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
                                    unfocusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
                                ),
                                modifier = Modifier.fillMaxWidth().focusRequester(searchFocus),
                            )
                        } else {
                            Column {
                                Text(stringResource(R.string.notebook_title), style = MaterialTheme.typography.titleLarge)
                                if (allEntries.isNotEmpty()) {
                                    Text(
                                        text = pluralStringResource(
                                            R.plurals.notebook_highlight_count,
                                            allEntries.size,
                                            allEntries.size,
                                        ),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                },
                actions = {
                    if (searching) {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.notebook_close_search))
                            }
                        }
                    } else {
                        IconButton(onClick = { searching = true }) {
                            Icon(Icons.Filled.Search, contentDescription = stringResource(R.string.notebook_search))
                        }
                        Box {
                            IconButton(onClick = { menuOpen = true }) {
                                Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.notebook_more))
                            }
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                SortMenuItem(R.string.notebook_sort_by_book, sort == NotebookSort.BY_BOOK) {
                                    sortOrdinal = NotebookSort.BY_BOOK.ordinal
                                    menuOpen = false
                                }
                                SortMenuItem(R.string.notebook_sort_recent, sort == NotebookSort.RECENTLY_READ) {
                                    sortOrdinal = NotebookSort.RECENTLY_READ.ordinal
                                    menuOpen = false
                                }
                                HorizontalDivider()
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.notebook_export_share)) },
                                    onClick = {
                                        menuOpen = false
                                        val markdown = exportMarkdown()
                                        if (markdown.isBlank()) {
                                            scope.launch { snackbar.showSnackbar(nothingToExport) }
                                        } else {
                                            val send = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(Intent.EXTRA_SUBJECT, labels.title)
                                                putExtra(Intent.EXTRA_TEXT, markdown)
                                            }
                                            context.startActivity(
                                                Intent.createChooser(send, labels.title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                            )
                                        }
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.notebook_export_save)) },
                                    onClick = {
                                        menuOpen = false
                                        val markdown = exportMarkdown()
                                        if (markdown.isBlank()) {
                                            scope.launch { snackbar.showSnackbar(nothingToExport) }
                                        } else {
                                            pendingMarkdown = markdown
                                            saveLauncher.launch(notebookExportFileName())
                                        }
                                    },
                                )
                            }
                        }
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar, modifier = Modifier.navigationBarsPadding()) },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            val loaded = entries
            when {
                loaded == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }

                allEntries.isEmpty() -> EmptyState(
                    title = stringResource(R.string.notebook_empty_title),
                    body = stringResource(R.string.notebook_empty_body),
                    footnote = stringResource(R.string.notebook_pdf_note),
                )

                else -> {
                    FilterRow(
                        bookIds = bookIds,
                        bookOptions = bookOptions,
                        colorOptions = colorOptions,
                        selectedColors = colors,
                        onlyWithNote = onlyWithNote,
                        eInk = eInk,
                        onBookClick = { showBookSheet = true },
                        onClearBooks = { bookIds = emptySet() },
                        onAll = { colors = emptySet() },
                        onColor = { rgb -> colors = if (rgb in colors) colors - rgb else colors + rgb },
                        onToggleNote = { onlyWithNote = !onlyWithNote },
                    )
                    if (visible.isEmpty()) {
                        EmptyState(
                            title = stringResource(R.string.notebook_no_results),
                            body = stringResource(R.string.notebook_no_results_body),
                            footnote = null,
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(visible, key = { it.key }) { entry ->
                                SwipeableEntry(
                                    entry = entry,
                                    patternIndex = patternIndexByColor[entry.rgb] ?: 0,
                                    eInk = eInk,
                                    onOpen = { open(entry) },
                                    onShare = {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        cardEntry = entry
                                    },
                                    onDelete = {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        delete(entry)
                                    },
                                    modifier = Modifier.animateItem(),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showBookSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
        ModalBottomSheet(onDismissRequest = { showBookSheet = false }, sheetState = sheetState) {
            Text(
                text = stringResource(R.string.notebook_pick_book_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
            LazyColumn(Modifier.fillMaxWidth().navigationBarsPadding()) {
                item(key = "all") {
                    BookFilterRow(option = null, book = null, selected = bookIds.isEmpty(), onClick = { bookIds = emptySet() })
                }
                items(bookOptions, key = { it.bookId }) { option ->
                    BookFilterRow(
                        option = option,
                        book = booksById[option.bookId],
                        selected = option.bookId in bookIds,
                        onClick = {
                            bookIds = if (option.bookId in bookIds) bookIds - option.bookId else bookIds + option.bookId
                        },
                    )
                }
            }
        }
    }

    cardEntry?.let { entry ->
        QuoteCardDialog(
            entry = entry,
            coverPath = booksById[entry.bookId]?.coverImagePath,
            onDismiss = { cardEntry = null },
        )
    }
}

@Composable
private fun SortMenuItem(label: Int, selected: Boolean, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(stringResource(label)) },
        leadingIcon = {
            if (selected) Icon(Icons.Filled.Check, contentDescription = null) else Spacer(Modifier.size(24.dp))
        },
        onClick = onClick,
    )
}

@Composable
private fun FilterRow(
    bookIds: Set<String>,
    bookOptions: List<NotebookBookOption>,
    colorOptions: List<NotebookColorOption>,
    selectedColors: Set<Int>,
    onlyWithNote: Boolean,
    eInk: Boolean,
    onBookClick: () -> Unit,
    onClearBooks: () -> Unit,
    onAll: () -> Unit,
    onColor: (Int) -> Unit,
    onToggleNote: () -> Unit,
) {
    val bookLabel = when {
        bookIds.isEmpty() -> stringResource(R.string.notebook_filter_book)
        bookIds.size == 1 -> bookOptions.firstOrNull { it.bookId == bookIds.first() }?.title
            ?: stringResource(R.string.notebook_filter_book)
        else -> stringResource(R.string.notebook_filter_book) + " · ${bookIds.size}"
    }
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "book") {
            FilterChip(
                selected = bookIds.isNotEmpty(),
                onClick = onBookClick,
                label = { Text(bookLabel, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 160.dp)) },
                trailingIcon = {
                    if (bookIds.isEmpty()) {
                        Icon(Icons.Filled.ArrowDropDown, contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize))
                    } else {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = null,
                            modifier = Modifier
                                .size(FilterChipDefaults.IconSize)
                                .clickableNoRipple(onClearBooks),
                        )
                    }
                },
            )
        }
        item(key = "all") {
            FilterChip(
                selected = selectedColors.isEmpty(),
                onClick = onAll,
                label = { Text(stringResource(R.string.notebook_filter_all)) },
            )
        }
        items(colorOptions, key = { "c${it.rgb}" }) { option ->
            val index = colorOptions.indexOf(option)
            FilterChip(
                selected = option.rgb in selectedColors,
                onClick = { onColor(option.rgb) },
                leadingIcon = { ColorSwatch(option.rgb, eInk, index) },
                label = { Text(stringResource(notebookColorNameRes(option.namedColorId))) },
            )
        }
        item(key = "note") {
            FilterChip(
                selected = onlyWithNote,
                onClick = onToggleNote,
                leadingIcon = {
                    Icon(Icons.Filled.NoteLines, contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize))
                },
                label = { Text(stringResource(R.string.notebook_filter_with_note)) },
            )
        }
    }
}

@Composable
private fun Modifier.clickableNoRipple(onClick: () -> Unit): Modifier =
    this.clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
        onClick = onClick,
    )

@Composable
private fun EmptyState(title: String, body: String, footnote: String?) {
    Column(
        Modifier.fillMaxSize().padding(horizontal = 40.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            Icons.Filled.FormatQuote,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
            modifier = Modifier.size(56.dp),
        )
        Spacer(Modifier.height(16.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(
            body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        if (footnote != null) {
            Spacer(Modifier.height(16.dp))
            Text(
                footnote,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                textAlign = TextAlign.Center,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeableEntry(
    entry: NotebookEntry,
    patternIndex: Int,
    eInk: Boolean,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentShare by rememberUpdatedState(onShare)
    val currentDelete by rememberUpdatedState(onDelete)
    val state = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            when (value) {
                // Share opens a dialog: the card springs back.
                SwipeToDismissBoxValue.StartToEnd -> {
                    currentShare()
                    false
                }
                SwipeToDismissBoxValue.EndToStart -> {
                    currentDelete()
                    true
                }
                SwipeToDismissBoxValue.Settled -> false
            }
        },
    )
    val shape = RoundedCornerShape(22.dp)
    SwipeToDismissBox(
        state = state,
        modifier = modifier,
        backgroundContent = {
            val scheme = MaterialTheme.colorScheme
            val direction = state.dismissDirection
            val sharing = direction == SwipeToDismissBoxValue.StartToEnd
            val deleting = direction == SwipeToDismissBoxValue.EndToStart
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        when {
                            sharing -> scheme.primaryContainer
                            deleting -> scheme.errorContainer
                            else -> androidx.compose.ui.graphics.Color.Transparent
                        },
                        shape,
                    )
                    .padding(horizontal = 24.dp),
                contentAlignment = if (sharing) Alignment.CenterStart else Alignment.CenterEnd,
            ) {
                if (sharing) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Share, contentDescription = null, tint = scheme.onPrimaryContainer)
                        Spacer(Modifier.size(8.dp))
                        Text(
                            stringResource(R.string.notebook_swipe_share),
                            color = scheme.onPrimaryContainer,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                } else if (deleting) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            stringResource(R.string.notebook_swipe_delete),
                            color = scheme.onErrorContainer,
                            style = MaterialTheme.typography.labelLarge,
                        )
                        Spacer(Modifier.size(8.dp))
                        Icon(Icons.Filled.Delete, contentDescription = null, tint = scheme.onErrorContainer)
                    }
                }
            }
        },
    ) {
        LuneCard(
            stripeColor = if (eInk) MaterialTheme.colorScheme.onSurface else tonalStripeColor(entry.rgb),
            eInk = eInk,
            patternIndex = patternIndex,
            onClick = onOpen,
            shape = shape,
        ) {
            NotebookEntryContent(entry = entry, onOpen = onOpen)
        }
    }
}
