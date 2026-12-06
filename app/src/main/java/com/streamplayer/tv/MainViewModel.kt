package com.streamplayer.tv

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.streamplayer.tv.data.Category
import com.streamplayer.tv.data.ContentItem
import com.streamplayer.tv.data.Episode
import com.streamplayer.tv.data.NetworkModule
import com.streamplayer.tv.data.Section
import com.streamplayer.tv.data.SeriesDetail
import com.streamplayer.tv.data.SessionStore
import com.streamplayer.tv.data.XtreamApi
import com.streamplayer.tv.player.PlayItem
import com.streamplayer.tv.player.PlayerActivity
import com.streamplayer.tv.player.PlayerQueue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

sealed interface Screen {
    data object Login : Screen
    data object Home : Screen
    data class Browse(val section: Section) : Screen
    data class SeriesDetail(val item: ContentItem) : Screen
}

/** Stato di una sezione (Diretta / Film / Serie). */
class BrowseState {
    var categories by mutableStateOf<List<Category>>(emptyList())
    var selectedCategory by mutableStateOf<Category?>(null)
    var items by mutableStateOf<List<ContentItem>>(emptyList())
    var loadingCategories by mutableStateOf(false)
    var loadingItems by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val session = SessionStore(application)

    // ---------------------------------------------------------------- Navigazione

    private val backStack = mutableStateListOf<Screen>(
        if (session.hasCredentials()) Screen.Home else Screen.Login
    )

    val current: Screen get() = backStack.last()
    val canGoBack: Boolean get() = backStack.size > 1

    fun navigate(screen: Screen) {
        backStack.add(screen)
    }

    fun back(): Boolean {
        if (backStack.size <= 1) return false
        backStack.removeAt(backStack.lastIndex)
        return true
    }

    private fun resetTo(screen: Screen) {
        backStack.clear()
        backStack.add(screen)
    }

    // ---------------------------------------------------------------- Sessione

    var loginLoading by mutableStateOf(false)
        private set
    var loginError by mutableStateOf<String?>(null)
        private set
    var useTor by mutableStateOf(session.useTor)
        private set

    val currentUsername: String get() = session.username.orEmpty()

    private fun api(
        user: String = session.username.orEmpty(),
        pass: String = session.password.orEmpty()
    ): XtreamApi = XtreamApi(NetworkModule.client(getApplication()), user, pass)

    fun login(username: String, password: String) {
        if (username.isBlank() || password.isBlank()) {
            loginError = "Inserisci username e password."
            return
        }
        viewModelScope.launch {
            loginLoading = true
            loginError = null
            try {
                val ok = api(username, password).authenticate()
                if (ok) {
                    session.save(username, password)
                    clearCaches()
                    resetTo(Screen.Home)
                } else {
                    loginError = "Accesso negato: username o password non validi."
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                loginError = e.message ?: "Errore sconosciuto."
            } finally {
                loginLoading = false
            }
        }
    }

    fun logout() {
        session.clearCredentials()
        clearCaches()
        loginError = null
        resetTo(Screen.Login)
    }

    fun setTor(enabled: Boolean) {
        session.useTor = enabled
        useTor = enabled
        App.refreshImageLoader(getApplication())
    }

    // ---------------------------------------------------------------- Sezioni

    private val browseStates = mutableMapOf<Section, BrowseState>()
    private val itemsCache = mutableMapOf<String, List<ContentItem>>()
    private val itemJobs = mutableMapOf<Section, Job>()
    private val itemTokens = mutableMapOf<Section, Int>()

    fun browseState(section: Section): BrowseState = browseStates.getOrPut(section) { BrowseState() }

    fun loadCategories(section: Section, force: Boolean = false) {
        val st = browseState(section)
        if (!force && (st.categories.isNotEmpty() || st.loadingCategories)) return
        viewModelScope.launch {
            st.loadingCategories = true
            st.error = null
            try {
                val categories = api().categories(section)
                st.categories = categories
                if (categories.isEmpty()) {
                    st.error = "Nessuna categoria disponibile."
                } else {
                    val previous = st.selectedCategory
                    val toSelect = categories.firstOrNull { it.id == previous?.id } ?: categories.first()
                    selectCategory(section, toSelect, force = force)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                st.error = e.message ?: "Errore sconosciuto."
            } finally {
                st.loadingCategories = false
            }
        }
    }

    fun selectCategory(section: Section, category: Category, force: Boolean = false) {
        val st = browseState(section)
        st.selectedCategory = category
        st.error = null
        val key = "${section.name}|${category.id}"

        itemJobs[section]?.cancel()
        val token = (itemTokens[section] ?: 0) + 1
        itemTokens[section] = token

        if (!force) {
            itemsCache[key]?.let {
                st.items = it
                st.loadingItems = false
                return
            }
        }

        itemJobs[section] = viewModelScope.launch {
            st.loadingItems = true
            st.items = emptyList()
            try {
                val list = api().items(section, category.id)
                itemsCache[key] = list
                if (itemTokens[section] == token) st.items = list
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (itemTokens[section] == token) st.error = e.message ?: "Errore sconosciuto."
            } finally {
                if (itemTokens[section] == token) st.loadingItems = false
            }
        }
    }

    fun retry(section: Section) {
        val st = browseState(section)
        val selected = st.selectedCategory
        if (st.categories.isEmpty() || selected == null) {
            loadCategories(section, force = true)
        } else {
            selectCategory(section, selected, force = true)
        }
    }

    // ---------------------------------------------------------------- Serie

    var seriesDetail by mutableStateOf<SeriesDetail?>(null)
        private set
    var seriesDetailId by mutableStateOf<String?>(null)
        private set
    var seriesLoading by mutableStateOf(false)
        private set
    var seriesError by mutableStateOf<String?>(null)
        private set
    private var seriesJob: Job? = null
    private var seriesToken = 0

    fun loadSeries(item: ContentItem, force: Boolean = false) {
        if (!force && seriesDetailId == item.id && (seriesDetail != null || seriesLoading)) return
        seriesJob?.cancel()
        val token = ++seriesToken
        seriesDetailId = item.id
        seriesDetail = null
        seriesError = null
        seriesJob = viewModelScope.launch {
            seriesLoading = true
            try {
                val detail = api().seriesInfo(item.id, item.name, item.image)
                if (token == seriesToken) seriesDetail = detail
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (token == seriesToken) seriesError = e.message ?: "Errore sconosciuto."
            } finally {
                if (token == seriesToken) seriesLoading = false
            }
        }
    }

    // ---------------------------------------------------------------- Riproduzione

    /** Diretta: passa l'intera lista della categoria per il cambio canale. Film: singolo titolo. */
    fun playContent(context: Context, section: Section, items: List<ContentItem>, index: Int) {
        val user = session.username.orEmpty()
        val pass = session.password.orEmpty()
        when (section) {
            Section.LIVE -> {
                val playItems = items.map {
                    PlayItem(
                        url = XtreamApi.liveUrl(user, pass, it.id, "ts"),
                        fallbackUrl = XtreamApi.liveUrl(user, pass, it.id, "m3u8"),
                        title = it.name
                    )
                }
                PlayerQueue.set(playItems, index, isLive = true)
            }
            Section.MOVIES -> {
                val movie = items.getOrNull(index) ?: return
                PlayerQueue.set(
                    listOf(
                        PlayItem(
                            url = XtreamApi.movieUrl(user, pass, movie.id, movie.extension ?: "mp4"),
                            fallbackUrl = null,
                            title = movie.name
                        )
                    ),
                    0,
                    isLive = false
                )
            }
            Section.SERIES -> return
        }
        startPlayer(context)
    }

    /** Serie: la coda contiene tutti gli episodi della stagione (episodio successivo automatico). */
    fun playEpisodes(context: Context, seriesName: String, episodes: List<Episode>, index: Int) {
        val user = session.username.orEmpty()
        val pass = session.password.orEmpty()
        val playItems = episodes.map {
            PlayItem(
                url = XtreamApi.episodeUrl(user, pass, it.id, it.extension),
                fallbackUrl = null,
                title = "$seriesName · S${it.season}E${it.number} · ${it.title}"
            )
        }
        PlayerQueue.set(playItems, index, isLive = false)
        startPlayer(context)
    }

    private fun startPlayer(context: Context) {
        val intent = Intent(context, PlayerActivity::class.java)
        if (context !is android.app.Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    private fun clearCaches() {
        itemJobs.values.forEach { it.cancel() }
        itemJobs.clear()
        itemsCache.clear()
        browseStates.clear()
        seriesJob?.cancel()
        seriesDetail = null
        seriesDetailId = null
        seriesError = null
        seriesLoading = false
    }
}
