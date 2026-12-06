package com.streamplayer.tv.ui.components

import android.app.UiModeManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.streamplayer.tv.data.NetworkModule
import com.streamplayer.tv.ui.theme.JollyColors

/** True se l'app gira su Android TV / Google TV. */
fun isTvDevice(context: Context): Boolean {
    val uiModeManager = context.getSystemService(UiModeManager::class.java)
    return uiModeManager?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION ||
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
}

/**
 * Scheda cliccabile (touch) e focalizzabile (D-Pad) con evidenziazione al focus:
 * leggero ingrandimento + bordo colorato.
 */
@Composable
fun FocusCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    shape: Shape = RoundedCornerShape(12.dp),
    content: @Composable BoxScope.(focused: Boolean) -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val scale by animateFloatAsState(if (focused) 1.05f else 1f, label = "focusScale")
    val colors = MaterialTheme.colorScheme

    val background = when {
        focused -> colors.primary.copy(alpha = 0.22f)
        selected -> colors.surfaceVariant
        else -> colors.surface
    }
    val borderColor = when {
        focused -> colors.primary
        selected -> colors.primary.copy(alpha = 0.5f)
        else -> colors.outline.copy(alpha = 0.4f)
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(background)
            .border(if (focused) 3.dp else 1.dp, borderColor, shape)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                onClick = onClick
            )
    ) {
        content(focused)
    }
}

/** Riga decorativa con i quattro semi delle carte (♠ ♥ ♦ ♣). */
@Composable
fun SuitRow(modifier: Modifier = Modifier, size: TextUnit = 20.sp) {
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        listOf("♠" to false, "♥" to true, "♦" to true, "♣" to false).forEach { (suit, red) ->
            Text(
                suit,
                fontSize = size,
                color = if (red) JollyColors.Crimson else JollyColors.Gold
            )
        }
    }
}

@Composable
fun ErrorBox(message: String, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = message,
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center
        )
        FocusCard(onClick = onRetry) {
            Text(
                "Riprova",
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun SettingsDialog(
    useTor: Boolean,
    onTorChange: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Chiudi") }
        },
        title = { Text("Impostazioni di rete") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                FocusCard(
                    onClick = { onTorChange(!useTor) },
                    modifier = Modifier.fillMaxWidth()
                ) { _ ->
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Instrada tramite Tor (Orbot)", fontWeight = FontWeight.SemiBold)
                            Text(
                                "Proxy SOCKS5 ${NetworkModule.TOR_HOST}:${NetworkModule.TOR_PORT}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(checked = useTor, onCheckedChange = null)
                    }
                }
                Text(
                    "Avvia Orbot e attendi la connessione prima di attivare l'opzione. " +
                        "Vale per API, copertine e riproduzione.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    )
}
