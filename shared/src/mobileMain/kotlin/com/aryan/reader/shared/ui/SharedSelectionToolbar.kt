package com.aryan.reader.shared.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * Selection toolbar in the Episteme look: the count and the way out stay in a top bar
 * ([SharedSelectionTopBar]); the actions float as a pill at the bottom, within thumb reach.
 * The set of actions is unchanged from the previous contextual top bar.
 */
@Composable
fun SharedSelectionToolbar(
    selectedCount: Int,
    labels: SharedMobileContextualActionLabels,
    onDelete: () -> Unit,
    onSelectAll: (() -> Unit)? = null,
    onPin: (() -> Unit)? = null,
    onAddToShelf: (() -> Unit)? = null,
    onTag: (() -> Unit)? = null,
    onInfo: (() -> Unit)? = null,
    onSave: (() -> Unit)? = null,
    onShare: (() -> Unit)? = null,
    onExportAnnotations: (() -> Unit)? = null,
    onClear: (() -> Unit)? = null,
    tagIcon: @Composable (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showMore by remember { mutableStateOf(false) }
    val single = selectedCount == 1

    Surface(
        modifier = modifier.testTag("UnifiedLibrarySelectionToolbar"),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = 3.dp,
        shadowElevation = 6.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        ) {
            onPin?.let {
                IconButton(onClick = it, modifier = Modifier.testTag("SelectionToolbarPin")) {
                    Icon(Icons.Default.PushPin, contentDescription = labels.pin)
                }
            }
            onTag?.let {
                IconButton(onClick = it, modifier = Modifier.testTag("SelectionToolbarTag")) {
                    tagIcon(labels.tag)
                }
            }
            onAddToShelf?.let {
                IconButton(onClick = it, modifier = Modifier.testTag("SelectionToolbarShelf")) {
                    Icon(Icons.Default.Folder, contentDescription = labels.addToShelf)
                }
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("SelectionToolbarDelete"),
                colors = IconButtonDefaults.iconButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) {
                Icon(Icons.Default.Delete, contentDescription = labels.delete)
            }
            Box {
                IconButton(onClick = { showMore = true }, modifier = Modifier.testTag("SelectionToolbarMore")) {
                    Icon(Icons.Default.MoreVert, contentDescription = labels.moreOptions)
                }
                SharedDropdownMenu(expanded = showMore, onDismissRequest = { showMore = false }) {
                    onInfo?.let { action ->
                        DropdownMenuItem(
                            text = { Text(labels.info) },
                            leadingIcon = { Icon(Icons.Default.Info, contentDescription = null) },
                            onClick = { showMore = false; action() },
                        )
                    }
                    onSelectAll?.let { action ->
                        DropdownMenuItem(
                            text = { Text(labels.selectAll) },
                            leadingIcon = { Icon(Icons.Default.SelectAll, contentDescription = null) },
                            onClick = { showMore = false; action() },
                        )
                    }
                    // Saving a copy works for one or many selected books.
                    onSave?.let { action ->
                        DropdownMenuItem(
                            text = { Text(labels.save) },
                            leadingIcon = { Icon(Icons.Default.Save, contentDescription = null) },
                            onClick = { showMore = false; action() },
                        )
                    }
                    if (single) {
                        onShare?.let { action ->
                            DropdownMenuItem(
                                text = { Text(labels.share) },
                                leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
                                onClick = { showMore = false; action() },
                            )
                        }
                        onExportAnnotations?.let { action ->
                            DropdownMenuItem(
                                text = { Text(labels.exportAnnotations) },
                                leadingIcon = { Icon(Icons.Default.Save, contentDescription = null) },
                                onClick = { showMore = false; action() },
                            )
                        }
                    }
                    onClear?.let { action ->
                        DropdownMenuItem(
                            text = { Text(labels.clear) },
                            leadingIcon = { Icon(Icons.Default.Close, contentDescription = null) },
                            onClick = { showMore = false; action() },
                        )
                    }
                }
            }
        }
    }
}

/** Count and exit of the selection mode; the actions live in [SharedSelectionToolbar]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SharedSelectionTopBar(
    selectedLabel: String,
    clearSelectionDescription: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    CenterAlignedTopAppBar(
        modifier = modifier.testTag("UnifiedLibrarySelectionTopBar"),
        title = { Text(selectedLabel, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        navigationIcon = {
            IconButton(onClick = onClose, modifier = Modifier.testTag("SelectionTopBarClose")) {
                Icon(Icons.Default.Close, contentDescription = clearSelectionDescription)
            }
        },
    )
}
