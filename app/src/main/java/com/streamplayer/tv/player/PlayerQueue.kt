package com.streamplayer.tv.player

/** Un elemento da riprodurre. fallbackUrl viene usato (solo in Diretta) se l'URL principale fallisce. */
data class PlayItem(
    val url: String,
    val fallbackUrl: String?,
    val title: String
)

/**
 * Coda di riproduzione condivisa tra le schermate e PlayerActivity.
 * Evita di passare liste molto lunghe (migliaia di canali) tramite Intent.
 */
object PlayerQueue {
    var items: List<PlayItem> = emptyList()
        private set
    var startIndex: Int = 0
        private set
    var isLive: Boolean = false
        private set

    fun set(items: List<PlayItem>, startIndex: Int, isLive: Boolean) {
        this.items = items
        this.startIndex = startIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0))
        this.isLive = isLive
    }
}
