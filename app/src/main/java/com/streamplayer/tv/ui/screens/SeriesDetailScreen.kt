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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.streamplayer.tv.MainViewModel
import com.streamplayer.tv.data.ContentItem
import com.streamplayer.tv.ui.components.ErrorBox
import com.streamplayer.tv.ui.components.FocusCard
import com.streamplayer.tv.ui.components.isTvDevice
import kotlinx.coroutines.delay

@Composable
fun SeriesDetailScreen(vm: MainViewModel, item: ContentItem) {
    val context = LocalContext.current
    val tv = remember { isTvDevice(context) }
    val firstEpisodeFocus = remember { FocusRequester() }

    LaunchedEffect(item.id) { vm.loadSeries(item) }

    val detail = if (vm.seriesDetailId == item.id) vm.seriesDetail else null
    var selectedSeason by rememberSaveable(item.id) { mutableStateOf<Int?>(null) }
    val seasons = detail?.seasons?.keys?.toList().orEmpty()
    val season = selectedSeason?.takeIf { it in seasons } ?: seasons.firstOrNull()
    val episodes = season?.let { detail?.seasons?.get(it) }.orEmpty()
    val seriesName = detail?.name ?: item.name
    val cover = detail?.cover ?: item.image
    val plot = detail?.plot

    LaunchedEffect(detail != null, season) {
        if (tv && detail != null && episodes.isNotEmpty()) {
            delay(200)
            runCatching { firstEpisodeFocus.requestFocus() }
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val compact = maxWidth < 600.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(if (compact) 12.dp else 28.dp)
        ) {
            // Intestazione
            Row(verticalAlignment = Alignment.CenterVertically) {
                FocusCard(onClick = { vm.back() }) {
                    Text("← Indietro", modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
                }
                Spacer(Modifier.width(16.dp))
                Text(
                    "🎞️  Serie",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Copertina + trama
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(if (compact) 90.dp else 140.dp)
                        .aspectRatio(2f / 3f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    if (!cover.isNullOrBlank()) {
                        AsyncImage(
                            model = cover,
                            contentDescription = seriesName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
                Spacer(Modifier.width(18.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        seriesName,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!plot.isNullOrBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            plot,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = if (compact) 4 else 6,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            val error = vm.seriesError
            when {
                vm.seriesLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                error != null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    ErrorBox(message = error, onRetry = { vm.loadSeries(item, force = true) })
                }
                detail == null -> Unit
                seasons.isEmpty() -> Text(
                    "Nessun episodio disponibile",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                else -> {
                    // Stagioni
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(4.dp)
                    ) {
                        items(seasons) { s ->
                            val isSelected = s == season
                            FocusCard(onClick = { selectedSeason = s }, selected = isSelected) { focused ->
                                Text(
                                    "Stagione $s",
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isSelected || focused) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    // Episodi
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentPadding = PaddingValues(4.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        itemsIndexed(episodes) { index, episode ->
                            FocusCard(
                                onClick = { vm.playEpisodes(context, seriesName, episodes, index) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(
                                        if (index == 0) Modifier.focusRequester(firstEpisodeFocus)
                                        else Modifier
                                    )
                            ) { focused ->
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(if (compact) 110.dp else 160.dp)
                                            .aspectRatio(16f / 9f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(MaterialTheme.colorScheme.surfaceVariant),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("▶ E${episode.number}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        if (!episode.image.isNullOrBlank()) {
                                            AsyncImage(
                                                model = episode.image,
                                                contentDescription = episode.title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                    }
                                    Spacer(Modifier.width(14.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            "Episodio ${episode.number}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            episode.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            color = if (focused) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.onSurface
                                        )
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
