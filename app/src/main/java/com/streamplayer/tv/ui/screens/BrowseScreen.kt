package com.streamplayer.tv.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.streamplayer.tv.MainViewModel
import com.streamplayer.tv.Screen
import com.streamplayer.tv.data.ContentItem
import com.streamplayer.tv.data.Section
import com.streamplayer.tv.ui.components.ErrorBox
import com.streamplayer.tv.ui.components.FocusCard
import com.streamplayer.tv.ui.components.isTvDevice
import com.streamplayer.tv.ui.theme.JollyColors
import kotlinx.coroutines.delay

@Composable
fun BrowseScreen(vm: MainViewModel, section: Section) {
    val st = vm.browseState(section)
    val context = LocalContext.current
    val tv = remember { isTvDevice(context) }
    val firstCategoryFocus = remember { FocusRequester() }
    val hasCategories = st.categories.isNotEmpty()

    LaunchedEffect(section) { vm.loadCategories(section) }
    LaunchedEffect(hasCategories) {
        if (tv && hasCategories) {
            delay(150)
            runCatching { firstCategoryFocus.requestFocus() }
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val compact = maxWidth < 600.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(if (compact) 8.dp else 24.dp)
        ) {
            // Intestazione
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FocusCard(onClick = { vm.back() }) {
                    Text("← Indietro", modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
                }
                Spacer(Modifier.width(16.dp))
                Text(
                    section.suit,
                    style = MaterialTheme.typography.headlineSmall,
                    color = if (section.redSuit) JollyColors.Crimson else JollyColors.Gold
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    "${section.emoji}  ${section.title}",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                val selected = st.selectedCategory
                if (selected != null && !compact) {
                    Text(
                        "  ·  ${selected.name}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(Modifier.fillMaxSize()) {
                // Colonna categorie (sinistra)
                Box(
                    modifier = Modifier
                        .width(if (compact) 120.dp else 260.dp)
                        .fillMaxHeight()
                ) {
                    if (st.loadingCategories && st.categories.isEmpty()) {
                        CircularProgressIndicator(Modifier.align(Alignment.Center))
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(6.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            itemsIndexed(st.categories) { index, category ->
                                val isSelected = category.id == st.selectedCategory?.id
                                FocusCard(
                                    onClick = { vm.selectCategory(section, category) },
                                    selected = isSelected,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .then(
                                            if (index == 0) Modifier.focusRequester(firstCategoryFocus)
                                            else Modifier
                                        )
                                ) { focused ->
                                    Text(
                                        category.name,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                        color = if (isSelected || focused) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.width(12.dp))

                // Griglia contenuti (destra)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    val error = st.error
                    when {
                        st.loadingItems -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                        error != null -> ErrorBox(
                            message = error,
                            onRetry = { vm.retry(section) },
                            modifier = Modifier.align(Alignment.Center)
                        )
                        st.items.isEmpty() && !st.loadingCategories -> Text(
                            "Nessun contenuto in questa categoria",
                            modifier = Modifier.align(Alignment.Center),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        else -> {
                            val items = st.items
                            LazyVerticalGrid(
                                columns = GridCells.Adaptive(if (compact) 104.dp else 160.dp),
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(8.dp),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                itemsIndexed(items) { index, item ->
                                    ContentTile(item) {
                                        if (section == Section.SERIES) {
                                            vm.navigate(Screen.SeriesDetail(item))
                                        } else {
                                            vm.playContent(context, section, items, index)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ContentTile(item: ContentItem, onClick: () -> Unit) {
    val isLive = item.section == Section.LIVE
    var imageLoaded by remember(item.image) { mutableStateOf(false) }

    FocusCard(onClick = onClick, modifier = Modifier.fillMaxWidth()) { focused ->
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(if (isLive) 16f / 10f else 2f / 3f)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                if (!imageLoaded) {
                    Text(
                        item.name.trim().take(2).uppercase(),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
                if (!item.image.isNullOrBlank()) {
                    AsyncImage(
                        model = item.image,
                        contentDescription = item.name,
                        contentScale = if (isLive) ContentScale.Fit else ContentScale.Crop,
                        onSuccess = { imageLoaded = true },
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(if (isLive) 10.dp else 0.dp)
                    )
                }
            }
            Text(
                item.name,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                style = MaterialTheme.typography.labelLarge,
                minLines = 2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                color = if (focused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
