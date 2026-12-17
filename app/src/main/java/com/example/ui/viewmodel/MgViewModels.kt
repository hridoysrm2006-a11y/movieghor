package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.remote.ApiConfig
import com.example.data.repository.AuthResult
import com.example.data.repository.ContentDetailBundle
import com.example.data.repository.HomeFeedData
import com.example.domain.model.AppNotification
import com.example.domain.model.AppSettings
import com.example.domain.model.BackendConfigStatus
import com.example.domain.model.ContentType
import com.example.domain.model.DataSourceOrigin
import com.example.domain.model.Episode
import com.example.domain.model.MediaContent
import com.example.domain.model.UiState
import com.example.domain.model.UserProfile
import com.example.domain.model.WatchProgress
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class HomeViewModel(private val container: AppContainer) : ViewModel() {
    private val repo = container.streamingRepository

    private val _feedState = MutableStateFlow<UiState<HomeFeedData>>(UiState.Loading)
    val feedState: StateFlow<UiState<HomeFeedData>> = _feedState.asStateFlow()

    val continueWatching: StateFlow<List<WatchProgress>> = repo.watchHistoryFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val notifications: StateFlow<List<AppNotification>> = repo.notificationsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val currentUser: StateFlow<UserProfile?> = container.authRepository.currentUser
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _feedState.value = UiState.Loading
            runCatching {
                repo.refreshNotifications()
                repo.loadHomeFeed()
            }.onSuccess { data ->
                _feedState.value = UiState.Success(data)
            }.onFailure { err ->
                _feedState.value = UiState.Error(err.localizedMessage ?: "Failed to load catalog")
            }
        }
    }

    fun toggleMyList(content: MediaContent) {
        viewModelScope.launch {
            repo.toggleMyList(content)
        }
    }
}

data class CatalogUiState(
    val items: List<MediaContent> = emptyList(),
    val selectedGenre: String? = null,
    val currentPage: Int = 1,
    val isLoading: Boolean = true,
    val isLoadingMore: Boolean = false,
    val endReached: Boolean = false,
    val errorMessage: String? = null
)

class CatalogViewModel(
    private val container: AppContainer,
    val contentType: ContentType
) : ViewModel() {
    private val repo = container.streamingRepository

    private val _uiState = MutableStateFlow(CatalogUiState())
    val uiState: StateFlow<CatalogUiState> = _uiState.asStateFlow()

    init {
        loadFirstPage()
    }

    fun selectGenre(genre: String?) {
        if (_uiState.value.selectedGenre == genre) return
        _uiState.update { it.copy(selectedGenre = genre) }
        loadFirstPage()
    }

    fun loadFirstPage() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, currentPage = 1, endReached = false) }
            runCatching {
                repo.loadCatalogPage(contentType, _uiState.value.selectedGenre, page = 1)
            }.onSuccess { items ->
                _uiState.update {
                    it.copy(
                        items = items,
                        isLoading = false,
                        endReached = items.isEmpty()
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = err.localizedMessage ?: "Unable to load ${contentType.label}")
                }
            }
        }
    }

    fun loadNextPage() {
        val state = _uiState.value
        if (state.isLoading || state.isLoadingMore || state.endReached) return
        val nextPage = state.currentPage + 1
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMore = true) }
            runCatching {
                repo.loadCatalogPage(contentType, state.selectedGenre, page = nextPage)
            }.onSuccess { more ->
                _uiState.update {
                    it.copy(
                        items = (it.items + more).distinctBy { item -> item.id },
                        currentPage = nextPage,
                        isLoadingMore = false,
                        endReached = more.isEmpty()
                    )
                }
            }.onFailure {
                _uiState.update { it.copy(isLoadingMore = false) }
            }
        }
    }
}

data class SearchUiState(
    val query: String = "",
    val selectedType: ContentType? = null,
    val selectedGenre: String? = null,
    val results: List<MediaContent> = emptyList(),
    val isSearching: Boolean = false,
    val hasSearched: Boolean = false,
    val showSuggestions: Boolean = false,
    val errorMessage: String? = null
)

class SearchViewModel(private val container: AppContainer) : ViewModel() {
    private val repo = container.streamingRepository

    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    val recentSearches: StateFlow<List<String>> = repo.recentSearchesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private var searchJob: Job? = null

    val suggestions = listOf(
        "Solo Leveling",
        "Attack on Titan",
        "Demon Slayer",
        "Inception",
        "Interstellar",
        "Cyberpunk",
        "Jujutsu Kaisen",
        "Dune"
    )

    fun onQueryChange(newQuery: String) {
        _uiState.update {
            it.copy(
                query = newQuery,
                results = emptyList(),
                isSearching = false,
                hasSearched = false,
                showSuggestions = newQuery.trim().length >= 2,
                errorMessage = null
            )
        }
        if (newQuery.trim().length >= 2) scheduleSearch() else searchJob?.cancel()
    }

    fun selectType(type: ContentType?) {
        _uiState.update { it.copy(selectedType = type) }
        executeSearchNow()
    }

    fun selectGenre(genre: String?) {
        val next = if (_uiState.value.selectedGenre == genre) null else genre
        _uiState.update { it.copy(selectedGenre = next) }
        executeSearchNow()
    }

    fun applySuggestion(text: String) {
        _uiState.update { it.copy(query = text, showSuggestions = false) }
        executeSearchNow()
    }

    fun deleteRecent(query: String) {
        viewModelScope.launch { repo.deleteRecentSearch(query) }
    }

    fun clearRecents() {
        viewModelScope.launch { repo.clearRecentSearches() }
    }

    private fun scheduleSearch() {
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(380L)
            executeSearch()
        }
    }

    fun executeSearchNow() {
        searchJob?.cancel()
        _uiState.update { it.copy(showSuggestions = false) }
        searchJob = viewModelScope.launch { executeSearch() }
    }

    private suspend fun executeSearch() {
        val state = _uiState.value
        if (state.query.trim().length < 2 && state.selectedGenre == null && state.selectedType == null) {
            _uiState.update { it.copy(results = emptyList(), isSearching = false, hasSearched = false) }
            return
        }
        _uiState.update { it.copy(isSearching = true, errorMessage = null) }
        runCatching {
            repo.search(state.query, state.selectedType, state.selectedGenre)
        }.onSuccess { list ->
            _uiState.update { it.copy(results = list, isSearching = false, hasSearched = true) }
        }.onFailure { err ->
            _uiState.update {
                it.copy(isSearching = false, hasSearched = true, errorMessage = err.localizedMessage ?: "Search failed")
            }
        }
    }
}

data class DetailUiState(
    val isLoading: Boolean = true,
    val bundle: ContentDetailBundle? = null,
    val selectedSeasonNumber: Int = 1,
    val episodesBySeason: Map<Int, List<Episode>> = emptyMap(),
    val isLoadingSeason: Boolean = false,
    val resumePositionMs: Long = 0L,
    val resumeEpisode: Episode? = null,
    val errorMessage: String? = null
)

class DetailViewModel(
    private val container: AppContainer,
    private val contentId: String,
    private val contentType: ContentType,
    private val origin: DataSourceOrigin
) : ViewModel() {
    private val repo = container.streamingRepository

    private val _uiState = MutableStateFlow(DetailUiState())
    val uiState: StateFlow<DetailUiState> = _uiState.asStateFlow()

    val isInMyList: StateFlow<Boolean> = repo.observeIsInMyList(contentId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val watchHistory: StateFlow<List<WatchProgress>> = repo.watchHistoryFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            runCatching {
                repo.loadContentDetail(contentId, contentType, origin)
            }.onSuccess { bundle ->
                if (bundle == null) {
                    _uiState.update { it.copy(isLoading = false, errorMessage = "Title details could not be loaded.") }
                } else {
                    val savedPos = repo.getSavedPositionMs(contentId, null)
                    val firstSeason = bundle.seasons.firstOrNull()?.seasonNumber ?: 1
                    val allHistory = repo.watchHistoryFlow
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            bundle = bundle,
                            selectedSeasonNumber = firstSeason,
                            episodesBySeason = bundle.episodesBySeason,
                            resumePositionMs = savedPos
                        )
                    }
                    // Resolve latest watched episode if Series/Anime
                    val latest = watchHistory.value.firstOrNull { it.contentId == contentId }
                    if (latest?.episodeId != null) {
                        val matchedEp = bundle.episodesBySeason.values.flatten()
                            .firstOrNull { it.id == latest.episodeId }
                        if (matchedEp != null) {
                            _uiState.update { it.copy(resumeEpisode = matchedEp, resumePositionMs = latest.positionMs) }
                        }
                    }
                }
            }.onFailure { err ->
                _uiState.update { it.copy(isLoading = false, errorMessage = err.localizedMessage ?: "Failed to load details") }
            }
        }
    }

    fun selectSeason(seasonNumber: Int, seasonId: String) {
        _uiState.update { it.copy(selectedSeasonNumber = seasonNumber) }
        if (_uiState.value.episodesBySeason.containsKey(seasonNumber)) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingSeason = true) }
            val eps = repo.loadSeasonEpisodes(contentId, contentType, origin, seasonNumber, seasonId)
            _uiState.update {
                it.copy(
                    isLoadingSeason = false,
                    episodesBySeason = it.episodesBySeason + (seasonNumber to eps)
                )
            }
        }
    }

    fun toggleMyList() {
        val content = _uiState.value.bundle?.content ?: return
        viewModelScope.launch {
            repo.toggleMyList(content)
        }
    }

    fun saveProgress(episode: Episode?, positionMs: Long, durationMs: Long) {
        val content = _uiState.value.bundle?.content ?: return
        viewModelScope.launch {
            repo.savePlaybackProgress(content, episode, positionMs, durationMs)
        }
    }

    suspend fun getEpisodeSavedPositionMs(episodeId: String?): Long =
        repo.getSavedPositionMs(contentId, episodeId)
}

data class AuthUiState(
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null
)

class AccountViewModel(private val container: AppContainer) : ViewModel() {
    private val authRepo = container.authRepository
    private val streamingRepo = container.streamingRepository

    val currentUser: StateFlow<UserProfile?> = authRepo.currentUser
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val myList: StateFlow<List<MediaContent>> = streamingRepo.myListFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val watchHistory: StateFlow<List<WatchProgress>> = streamingRepo.watchHistoryFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val notifications: StateFlow<List<AppNotification>> = streamingRepo.notificationsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val appSettings: StateFlow<AppSettings> = streamingRepo.appSettingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    val configStatus: BackendConfigStatus = BackendConfigStatus(tmdbConfigured = ApiConfig.isTmdbConfigured, aniListAvailable = true, cinePulseConfigured = ApiConfig.isCinePulseConfigured)

    private val _authUiState = MutableStateFlow(AuthUiState())
    val authUiState: StateFlow<AuthUiState> = _authUiState.asStateFlow()

    fun login(email: String, password: String, onSuccess: () -> Unit) {
        if (email.isBlank() || password.length < 6) {
            _authUiState.update { it.copy(errorMessage = "Enter a valid email and password (6+ characters).") }
            return
        }
        viewModelScope.launch {
            _authUiState.update { it.copy(isLoading = true, errorMessage = null, successMessage = null) }
            when (val res = authRepo.login(email, password)) {
                is AuthResult.Success -> {
                    _authUiState.update { it.copy(isLoading = false) }
                    onSuccess()
                }
                is AuthResult.Failure -> {
                    _authUiState.update { it.copy(isLoading = false, errorMessage = res.message) }
                }
            }
        }
    }

    fun register(email: String, password: String, displayName: String, onSuccess: () -> Unit) {
        if (displayName.isBlank() || email.isBlank() || password.length < 6) {
            _authUiState.update { it.copy(errorMessage = "Complete all fields (password 6+ chars).") }
            return
        }
        viewModelScope.launch {
            _authUiState.update { it.copy(isLoading = true, errorMessage = null, successMessage = null) }
            when (val res = authRepo.register(email, password, displayName)) {
                is AuthResult.Success -> {
                    _authUiState.update { it.copy(isLoading = false) }
                    onSuccess()
                }
                is AuthResult.Failure -> {
                    _authUiState.update { it.copy(isLoading = false, errorMessage = res.message) }
                }
            }
        }
    }

    fun continueAsGuest(onSuccess: () -> Unit) {
        viewModelScope.launch {
            authRepo.continueAsGuest()
            onSuccess()
        }
    }

    fun logout() {
        viewModelScope.launch { authRepo.logout() }
    }

    fun clearAuthMessages() {
        _authUiState.update { it.copy(errorMessage = null, successMessage = null) }
    }

    fun removeFromMyList(content: MediaContent) {
        viewModelScope.launch { streamingRepo.toggleMyList(content) }
    }

    fun clearWatchHistory() {
        viewModelScope.launch { streamingRepo.clearWatchHistory() }
    }

    fun markNotificationRead(id: String) {
        viewModelScope.launch { streamingRepo.markNotificationRead(id) }
    }

    fun refreshNotifications() {
        viewModelScope.launch { streamingRepo.refreshNotifications() }
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch { streamingRepo.updateSettings(transform) }
    }
}

class MgViewModelFactory<T : ViewModel>(
    private val creator: () -> T
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <VM : ViewModel> create(modelClass: Class<VM>): VM = creator() as VM
}
