package com.streamplayer.tv.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.streamplayer.tv.MainViewModel
import com.streamplayer.tv.Screen
import com.streamplayer.tv.data.Section
import com.streamplayer.tv.ui.components.FocusCard
import com.streamplayer.tv.ui.components.SettingsDialog
import com.streamplayer.tv.ui.components.isTvDevice
import com.streamplayer.tv.ui.theme.JollyColors
import kotlinx.coroutines.delay

@Composable
fun HomeScreen(vm: MainViewModel) {
    val context = LocalContext.current
    val tv = remember { isTvDevice(context) }
    val firstFocus = remember { FocusRequester() }
    var showSettings by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (tv) {
            delay(150)
            runCatching { firstFocus.requestFocus() }
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val compact = maxWidth < 600.dp
        val outerPadding = if (compact) 16.dp else 40.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(outerPadding)
        ) {
            // Intestazione
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("🃏", fontSize = if (compact) 32.sp else 44.sp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        "Benvenuto",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        vm.currentUsername,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                FocusCard(onClick = { showSettings = true }, shape = RoundedCornerShape(50)) {
                    Text(
                        if (vm.useTor) "⚙ Tor: ON" else "⚙ Rete",
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
                Spacer(Modifier.width(12.dp))
                FocusCard(onClick = { vm.logout() }, shape = RoundedCornerShape(50)) {
                    Text(
                        if (compact) "Esci" else "Esci / Cambia account",
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(if (compact) 20.dp else 40.dp))

            // Le 3 sezioni
            val sections = Section.entries
            if (compact) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    sections.forEachIndexed { index, section ->
                        SectionCard(
                            section = section,
                            compact = true,
                            onClick = { vm.navigate(Screen.Browse(section)) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .then(if (index == 0) Modifier.focusRequester(firstFocus) else Modifier)
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(28.dp)
                ) {
                    sections.forEachIndexed { index, section ->
                        SectionCard(
                            section = section,
                            compact = false,
                            onClick = { vm.navigate(Screen.Browse(section)) },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .then(if (index == 0) Modifier.focusRequester(firstFocus) else Modifier)
                        )
                    }
                }
            }
        }
    }

    if (showSettings) {
        SettingsDialog(
            useTor = vm.useTor,
            onTorChange = { vm.setTor(it) },
            onDismiss = { showSettings = false }
        )
    }
}

@Composable
private fun SectionCard(
    section: Section,
    compact: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val suitColor = if (section.redSuit) JollyColors.Crimson else JollyColors.Gold
    FocusCard(onClick = onClick, modifier = modifier, shape = RoundedCornerShape(20.dp)) { focused ->
        // Indici agli angoli, come una carta da gioco
        CardCorner(section.suit, suitColor, compact, Modifier.align(Alignment.TopStart))
        CardCorner(
            section.suit, suitColor, compact,
            Modifier
                .align(Alignment.BottomEnd)
                .rotate(180f)
        )
        if (compact) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Spacer(Modifier.width(28.dp))
                Text(section.suit, fontSize = 40.sp, color = suitColor)
                Spacer(Modifier.width(12.dp))
                Text(section.emoji, fontSize = 30.sp)
                Spacer(Modifier.width(16.dp))
                Text(
                    section.title,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (focused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(section.suit, fontSize = 72.sp, color = suitColor)
                Spacer(Modifier.height(4.dp))
                Text(section.emoji, fontSize = 40.sp)
                Spacer(Modifier.height(12.dp))
                Text(
                    section.title,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (focused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

/** Indice d'angolo della carta: "J" + seme. */
@Composable
private fun CardCorner(suit: String, color: Color, compact: Boolean, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(if (compact) 10.dp else 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            "J",
            fontSize = if (compact) 16.sp else 22.sp,
            fontWeight = FontWeight.Black,
            fontFamily = FontFamily.Serif,
            color = color
        )
        Text(suit, fontSize = if (compact) 14.sp else 20.sp, color = color)
    }
}
