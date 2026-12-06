package com.streamplayer.tv.data

/** Ogni sezione ha un seme delle carte; redSuit = seme rosso (cuori/quadri). */
enum class Section(val title: String, val emoji: String, val suit: String, val redSuit: Boolean) {
    LIVE("Diretta", "📺", "♥", true),
    MOVIES("Film", "🎬", "♠", false),
    SERIES("Serie", "🎞️", "♦", true)
}

data class Category(
    val id: String,
    val name: String
)

/** Elemento generico di una griglia: canale, film o serie. */
data class ContentItem(
    val id: String,
    val name: String,
    val image: String?,
    val extension: String?,
    val section: Section
)

data class Episode(
    val id: String,
    val title: String,
    val season: Int,
    val number: Int,
    val extension: String,
    val image: String?
)

data class SeriesDetail(
    val name: String,
    val cover: String?,
    val plot: String?,
    val seasons: Map<Int, List<Episode>>
)

class XtreamException(message: String, cause: Throwable? = null) : Exception(message, cause)
