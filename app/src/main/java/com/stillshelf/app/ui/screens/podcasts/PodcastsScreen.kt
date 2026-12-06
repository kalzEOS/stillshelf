package com.stillshelf.app.ui.screens.podcasts

import com.stillshelf.app.ui.theme.ThemedListDivider
import com.stillshelf.app.ui.theme.ThemedCardRow
import com.stillshelf.app.ui.theme.ThemedEmptyStateMessage
import com.stillshelf.app.ui.theme.LocalAppThemeDefinition
import com.stillshelf.app.ui.theme.themedCardContainer
import com.stillshelf.app.ui.theme.ThemedNavigationButton

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.stillshelf.app.core.model.PodcastShow
import com.stillshelf.app.ui.common.FramedCoverImage
import com.stillshelf.app.ui.common.StandardGridCoverHeight
import com.stillshelf.app.ui.components.AppDropdownMenu
import com.stillshelf.app.ui.components.AppDropdownMenuItem
import com.stillshelf.app.ui.theme.ThemedScrollToTopButton
import com.stillshelf.app.ui.theme.ScrollToTopVisibleItemThreshold
import kotlinx.coroutines.launch

private val screenHorizontalPadding = 16.dp

@Composable
internal fun PodcastToolbarActionSlot(content: @Composable BoxScope.() -> Unit) {
    Box(
        modifier = Modifier.size(56.dp),
        contentAlignment = Alignment.Center,
        content = content
    )
}

@Composable
fun PodcastsScreen(
    onBackClick: (() -> Unit)? = null,
    onHomeClick: (() -> Unit)? = null,
    onOpenSettings: () -> Unit = {},
    onShowClick: (showId: String) -> Unit = {},
    viewModel: PodcastsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current
    var searchExpanded by rememberSaveable { mutableStateOf(false) }
    val showSearchField = searchExpanded || uiState.searchQuery.isNotBlank()
    val showsListState = rememberLazyListState()
    val showsGridState = rememberLazyGridState()
    val scrollToTopScope = rememberCoroutineScope()
    val refreshPodcasts = {
        Toast.makeText(context, "Refreshing podcasts...", Toast.LENGTH_SHORT).show()
        viewModel.refresh()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = screenHorizontalPadding, vertical = 14.dp)
    ) {
        PodcastsHeader(
            onBackClick = onBackClick,
            onHomeClick = onHomeClick,
            isLoading = uiState.isLoading,
            onRefresh = if (uiState.podcastLibraryId != null) refreshPodcasts else null,
            showSearchField = showSearchField,
            onToggleSearch = {
                searchExpanded = !showSearchField
                if (showSearchField) viewModel.setSearchQuery("")
            },
            layoutMode = uiState.layoutMode,
            sortKey = uiState.sortKey,
            onSetLayoutMode = viewModel::setLayoutMode,
            onSetSortKey = viewModel::setSortKey
        )

        if (showSearchField) {
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = uiState.searchQuery,
                onValueChange = viewModel::setSearchQuery,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Search shows…") },
                leadingIcon = {
                    Icon(
                        Icons.Outlined.Search,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                },
                trailingIcon = if (uiState.searchQuery.isNotEmpty()) {
                    {
                        IconButton(onClick = { viewModel.setSearchQuery("") }) {
                            Icon(
                                Icons.Outlined.Close,
                                contentDescription = "Clear",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                } else null,
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { keyboardController?.hide() }),
                shape = RoundedCornerShape(12.dp)
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
        when {
            uiState.podcastLibraryId == null -> {
                PodcastsNotConfiguredContent(onOpenSettings = onOpenSettings)
            }
            uiState.isLoading && uiState.shows.isEmpty() && uiState.searchQuery.isBlank() -> {
                PodcastsLoadingContent()
            }
            uiState.errorMessage != null && uiState.shows.isEmpty() && uiState.searchQuery.isBlank() -> {
                PodcastsErrorContent(
                    message = uiState.errorMessage!!,
                    onRetry = viewModel::refresh
                )
            }
            else -> {
                if (uiState.shows.isEmpty() && uiState.searchQuery.isNotBlank()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        ThemedEmptyStateMessage(
                            text = "No shows match \"${uiState.searchQuery}\"",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                } else if (uiState.shows.isEmpty()) {
                    PodcastsEmptyContent()
                } else if (uiState.layoutMode == PodcastsLayoutMode.Grid) {
                    PodcastsShowsGrid(
                        shows = uiState.shows,
                        onShowClick = onShowClick,
                        state = showsGridState
                    )
                } else {
                    PodcastsShowsList(
                        shows = uiState.shows,
                        onShowClick = onShowClick,
                        state = showsListState
                    )
                }
            }
        }
        ThemedScrollToTopButton(
            visible = if (uiState.layoutMode == PodcastsLayoutMode.Grid) {
                showsGridState.firstVisibleItemIndex > ScrollToTopVisibleItemThreshold
            } else {
                showsListState.firstVisibleItemIndex > ScrollToTopVisibleItemThreshold
            },
            onClick = {
                scrollToTopScope.launch {
                    if (uiState.layoutMode == PodcastsLayoutMode.Grid) showsGridState.animateScrollToItem(0)
                    else showsListState.animateScrollToItem(0)
                }
            },
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 16.dp)
        )
        }
    }
}

@Composable
private fun PodcastsHeader(
    onBackClick: (() -> Unit)?,
    onHomeClick: (() -> Unit)?,
    isLoading: Boolean,
    onRefresh: (() -> Unit)?,
    showSearchField: Boolean,
    onToggleSearch: () -> Unit,
    layoutMode: PodcastsLayoutMode,
    sortKey: PodcastsSortKey,
    onSetLayoutMode: (PodcastsLayoutMode) -> Unit,
    onSetSortKey: (PodcastsSortKey) -> Unit
) {
    var optionsMenuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBackClick != null) {
            PodcastCircleButton(icon = Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", onClick = onBackClick)
        }
        if (onHomeClick != null) {
            PodcastCircleButton(icon = Icons.Outlined.Home, contentDescription = "Home", onClick = onHomeClick)
        }
        Text(
            text = "Podcasts",
            style = MaterialTheme.typography.titleLarge,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )

        Row(verticalAlignment = Alignment.CenterVertically) {
            if (onRefresh != null && !isLoading) {
                PodcastToolbarActionSlot {
                    ThemedNavigationButton(
                        icon = Icons.Outlined.Refresh,
                        contentDescription = "Refresh",
                        onClick = onRefresh,
                        buttonSize = 48.dp,
                        iconTint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (isLoading) {
                PodcastToolbarActionSlot {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                }
            }

            PodcastToolbarActionSlot {
                ThemedNavigationButton(
                    icon = Icons.Outlined.Search,
                    contentDescription = if (showSearchField) "Close search" else "Search shows",
                    onClick = onToggleSearch,
                    buttonSize = 48.dp,
                    iconTint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            PodcastToolbarActionSlot {
                Box {
                    ThemedNavigationButton(
                        icon = Icons.Outlined.MoreHoriz,
                        contentDescription = "Options",
                        onClick = { optionsMenuExpanded = true },
                        buttonSize = 48.dp,
                        iconTint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    AppDropdownMenu(
                        expanded = optionsMenuExpanded,
                        onDismissRequest = { optionsMenuExpanded = false }
                    ) {
                        AppDropdownMenuItem(
                            text = { Text("Grid") },
                            leadingIcon = {
                                Icon(imageVector = Icons.Outlined.GridView, contentDescription = null)
                            },
                            trailingIcon = {
                                if (layoutMode == PodcastsLayoutMode.Grid) {
                                    Icon(imageVector = Icons.Filled.Check, contentDescription = null)
                                }
                            },
                            onClick = {
                                onSetLayoutMode(PodcastsLayoutMode.Grid)
                                optionsMenuExpanded = false
                            }
                        )
                        AppDropdownMenuItem(
                            text = { Text("List") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.ViewList,
                                    contentDescription = null
                                )
                            },
                            trailingIcon = {
                                if (layoutMode == PodcastsLayoutMode.List) {
                                    Icon(imageVector = Icons.Filled.Check, contentDescription = null)
                                }
                            },
                            onClick = {
                                onSetLayoutMode(PodcastsLayoutMode.List)
                                optionsMenuExpanded = false
                            }
                        )
                        HorizontalDivider()
                        PodcastsSortKey.entries.forEach { option ->
                            val isSelected = sortKey == option
                            AppDropdownMenuItem(
                                text = {
                                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                        Text(option.label)
                                        if (isSelected) {
                                            Text(
                                                text = option.hint,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                },
                                trailingIcon = {
                                    if (isSelected) {
                                        Icon(imageVector = Icons.Filled.Check, contentDescription = null)
                                    }
                                },
                                onClick = {
                                    onSetSortKey(option)
                                    optionsMenuExpanded = false
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PodcastsNotConfiguredContent(onOpenSettings: () -> Unit) {
    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Mic,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(48.dp)
            )
            ThemedEmptyStateMessage(
                text = "No podcast library selected",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Choose a podcast library in Settings → Podcasts to get started.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 32.dp)
            )
            Spacer(modifier = Modifier.height(4.dp))
            TextButton(onClick = onOpenSettings) {
                Icon(
                    imageVector = Icons.Outlined.Settings,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.size(6.dp))
                Text("Open Settings")
            }
        }
    }
}

@Composable
private fun PodcastsLoadingContent() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
    }
}

@Composable
private fun PodcastsErrorContent(message: String, onRetry: () -> Unit) {
    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 32.dp)
            )
            TextButton(onClick = onRetry) { Text("Retry") }
        }
    }
}

@Composable
private fun PodcastsEmptyContent() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        ThemedEmptyStateMessage(
            text = "No shows found in this library.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun PodcastsShowsGrid(
    shows: List<PodcastShow>,
    onShowClick: (showId: String) -> Unit,
    state: LazyGridState
) {
    LazyVerticalGrid(
        state = state,
        columns = GridCells.Fixed(2),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(bottom = 120.dp)
    ) {
        gridItems(shows, key = { it.id }) { show ->
            PodcastShowCard(show = show, onClick = { onShowClick(show.id) })
        }
    }
}

@Composable
private fun PodcastsShowsList(
    shows: List<PodcastShow>,
    onShowClick: (showId: String) -> Unit,
    state: LazyListState
) {
    LazyColumn(
        state = state,
        verticalArrangement = Arrangement.spacedBy(0.dp),
        contentPadding = PaddingValues(bottom = 120.dp)
    ) {
        items(shows, key = { it.id }) { show ->
            PodcastShowListItem(show = show, onClick = { onShowClick(show.id) })
            ThemedListDivider()
        }
    }
}

@Composable
private fun PodcastShowCard(show: PodcastShow, onClick: () -> Unit) {
    Column(
        modifier = Modifier.clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        FramedCoverImage(
            coverUrl = show.coverUrl,
            contentDescription = show.title,
            modifier = Modifier
                .fillMaxWidth()
                .height(StandardGridCoverHeight),
            shape = RoundedCornerShape(8.dp)
        )
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = show.title,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (!show.author.isNullOrBlank()) {
                Text(
                    text = show.author,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
internal fun PodcastShowListItem(show: PodcastShow, onClick: () -> Unit) {
    ThemedCardRow(
        modifier = Modifier
            .fillMaxWidth()
            .themedCardContainer()
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        backdropArtworkUrl = show.coverUrl,
        contentPadding = PaddingValues(
            horizontal = if (LocalAppThemeDefinition.current.preserveLegacyStyling) 0.dp else 10.dp,
            vertical = 10.dp
        )
    ) {
        FramedCoverImage(
            coverUrl = show.coverUrl,
            contentDescription = show.title,
            modifier = Modifier.size(56.dp),
            shape = RoundedCornerShape(6.dp)
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = show.title,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (!show.author.isNullOrBlank()) {
                Text(
                    text = show.author,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (show.numEpisodes > 0) {
                Text(
                    text = "${show.numEpisodes} episode${if (show.numEpisodes != 1) "s" else ""}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun PodcastCircleButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    if (!LocalAppThemeDefinition.current.preserveLegacyStyling) {
        ThemedNavigationButton(icon, contentDescription, onClick)
        return
    }
    IconButton(
        modifier = Modifier
            .size(42.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surface),
        onClick = onClick
    ) {
        Icon(imageVector = icon, contentDescription = contentDescription)
    }
}
