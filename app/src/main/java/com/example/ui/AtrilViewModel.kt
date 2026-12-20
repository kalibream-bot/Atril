package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AtrilRepository
import com.example.data.LiveSession
import com.example.data.RecentSession
import com.example.data.Setlist
import com.example.data.Song
import com.example.data.UiState
import com.example.data.userFriendlyFirestoreMessage
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class AtrilViewModel(
    private val repository: AtrilRepository,
    val currentUserId: String,
    val displayName: String,
    val email: String
) : ViewModel() {

    val songsState: StateFlow<UiState<List<Song>>> = repository.observeSongs(currentUserId)
        .map<List<Song>, UiState<List<Song>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = unwrapFirestoreError(error)
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing songs", firestoreError ?: error)
            emit(UiState.Error(userFriendlyFirestoreMessage(firestoreError ?: error)))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading
        )

    val setlistsState: StateFlow<UiState<List<Setlist>>> = repository.observeSetlists(currentUserId)
        .map<List<Setlist>, UiState<List<Setlist>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = unwrapFirestoreError(error)
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing setlists", firestoreError ?: error)
            emit(UiState.Error(userFriendlyFirestoreMessage(firestoreError ?: error)))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading
        )

    val recentSessionsState: StateFlow<UiState<List<RecentSession>>> = repository.observeRecentSessions(currentUserId)
        .map<List<RecentSession>, UiState<List<RecentSession>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = unwrapFirestoreError(error)
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing recent sessions", firestoreError ?: error)
            emit(UiState.Error(userFriendlyFirestoreMessage(firestoreError ?: error)))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading
        )

    // Active live session code & cached host queue for fast song switching
    private val _activeSessionCode = MutableStateFlow<String?>(null)
    val activeSessionCode: StateFlow<String?> = _activeSessionCode.asStateFlow()

    private val _hostQueue = MutableStateFlow<List<Song>>(emptyList())
    val hostQueue: StateFlow<List<Song>> = _hostQueue.asStateFlow()

    private val _isStageOpen = MutableStateFlow(false)
    val isStageOpen: StateFlow<Boolean> = _isStageOpen.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarEvents = _snackbarEvents.asSharedFlow()

    val liveSessionState: StateFlow<UiState<LiveSession?>> = _activeSessionCode
        .flatMapLatest { code ->
            if (code.isNullOrBlank()) {
                flowOf(UiState.Success<LiveSession?>(null))
            } else {
                repository.observeLiveSession(code)
                    .map<LiveSession?, UiState<LiveSession?>> { UiState.Success(it) }
                    .catch { error ->
                        val firestoreError = unwrapFirestoreError(error)
                        if (firestoreError == null && error is CancellationException) throw error
                        Log.w(TAG, "Error observing live session $code", firestoreError ?: error)
                        emit(UiState.Error(userFriendlyFirestoreMessage(firestoreError ?: error)))
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Success(null)
        )

    private fun unwrapFirestoreError(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()

    private fun emitMessage(message: String) {
        _snackbarEvents.tryEmit(message)
    }

    // --- Songs ---

    fun saveSong(
        existingId: String?,
        title: String,
        artist: String,
        musicalKey: String,
        bpm: Int,
        rawLyrics: String,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.saveSong(existingId, title, artist, musicalKey, bpm, rawLyrics)
            _isBusy.value = false
            result.fold(
                onSuccess = {
                    emitMessage(if (existingId == null) "Canción guardada." else "Canción actualizada.")
                    onSuccess()
                },
                onFailure = { err ->
                    emitMessage(userFriendlyFirestoreMessage(err))
                }
            )
        }
    }

    fun deleteSong(songId: String) {
        viewModelScope.launch {
            val result = repository.deleteSong(songId)
            result.fold(
                onSuccess = { emitMessage("Canción eliminada.") },
                onFailure = { err -> emitMessage(userFriendlyFirestoreMessage(err)) }
            )
        }
    }

    fun loadStarterSongs() {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.loadStarterSongs()
            _isBusy.value = false
            result.fold(
                onSuccess = { emitMessage("Se agregaron 3 canciones de ejemplo.") },
                onFailure = { err -> emitMessage(userFriendlyFirestoreMessage(err)) }
            )
        }
    }

    // --- Setlists ---

    fun saveSetlist(
        existingId: String?,
        title: String,
        dateLabel: String,
        songIds: List<String>,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.saveSetlist(existingId, title, dateLabel, songIds)
            _isBusy.value = false
            result.fold(
                onSuccess = {
                    emitMessage(if (existingId == null) "Lista creada." else "Lista actualizada.")
                    onSuccess()
                },
                onFailure = { err -> emitMessage(userFriendlyFirestoreMessage(err)) }
            )
        }
    }

    fun deleteSetlist(setlistId: String) {
        viewModelScope.launch {
            val result = repository.deleteSetlist(setlistId)
            result.fold(
                onSuccess = { emitMessage("Lista eliminada.") },
                onFailure = { err -> emitMessage(userFriendlyFirestoreMessage(err)) }
            )
        }
    }

    // --- Live Sessions ---

    fun startHostingSession(
        title: String,
        songsQueue: List<Song>
    ) {
        if (songsQueue.isEmpty()) {
            emitMessage("Agrega al menos una canción para iniciar la proyección.")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.createLiveSession(
                title = title,
                hostDisplayName = displayName.ifBlank { "Anfitrión" },
                songsQueue = songsQueue
            )
            _isBusy.value = false
            result.fold(
                onSuccess = { code ->
                    _hostQueue.value = songsQueue.take(50)
                    _activeSessionCode.value = code
                    _isStageOpen.value = true
                },
                onFailure = { err ->
                    emitMessage(userFriendlyFirestoreMessage(err))
                }
            )
        }
    }

    fun joinSession(rawCode: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.joinLiveSession(rawCode)
            _isBusy.value = false
            result.fold(
                onSuccess = { session ->
                    _activeSessionCode.value = session.id.ifBlank { rawCode.trim().uppercase() }
                    _isStageOpen.value = true
                    if (session.hostId == currentUserId && _hostQueue.value.isEmpty()) {
                        val allSongs = (songsState.value as? UiState.Success)?.data.orEmpty()
                        val mapped = session.songTitles.mapNotNull { t -> allSongs.firstOrNull { it.title == t } }
                        if (mapped.isNotEmpty()) _hostQueue.value = mapped
                    }
                },
                onFailure = { err ->
                    emitMessage(userFriendlyFirestoreMessage(err))
                }
            )
        }
    }

    fun reopenActiveStage() {
        if (!_activeSessionCode.value.isNullOrBlank()) {
            _isStageOpen.value = true
        }
    }

    fun closeStageOverlay() {
        _isStageOpen.value = false
    }

    fun leaveViewerSession() {
        _isStageOpen.value = false
        _activeSessionCode.value = null
    }

    fun setHostSlide(sectionIndex: Int) {
        val code = _activeSessionCode.value ?: return
        viewModelScope.launch {
            val result = repository.updateLiveSlide(sessionCode = code, sectionIndex = sectionIndex)
            if (result.isFailure) {
                emitMessage(userFriendlyFirestoreMessage(result.exceptionOrNull()!!))
            }
        }
    }

    fun toggleHostBlackout(currentBlackout: Boolean, currentSectionIndex: Int) {
        val code = _activeSessionCode.value ?: return
        viewModelScope.launch {
            val result = repository.updateLiveSlide(
                sessionCode = code,
                sectionIndex = currentSectionIndex,
                blackout = !currentBlackout
            )
            if (result.isFailure) {
                emitMessage(userFriendlyFirestoreMessage(result.exceptionOrNull()!!))
            }
        }
    }

    fun setHostChordsDefault(showChords: Boolean, currentSectionIndex: Int) {
        val code = _activeSessionCode.value ?: return
        viewModelScope.launch {
            val result = repository.updateLiveSlide(
                sessionCode = code,
                sectionIndex = currentSectionIndex,
                showChordsDefault = showChords
            )
            if (result.isFailure) {
                emitMessage(userFriendlyFirestoreMessage(result.exceptionOrNull()!!))
            }
        }
    }

    fun setHostTranspose(steps: Int, currentSectionIndex: Int) {
        val code = _activeSessionCode.value ?: return
        viewModelScope.launch {
            val result = repository.updateLiveSlide(
                sessionCode = code,
                sectionIndex = currentSectionIndex,
                transposeSteps = steps.coerceIn(-12, 12)
            )
            if (result.isFailure) {
                emitMessage(userFriendlyFirestoreMessage(result.exceptionOrNull()!!))
            }
        }
    }

    fun switchHostSong(index: Int) {
        val code = _activeSessionCode.value ?: return
        val queue = _hostQueue.value
        val target = queue.getOrNull(index) ?: return
        viewModelScope.launch {
            val result = repository.changeLiveSong(
                sessionCode = code,
                songIndex = index,
                song = target,
                queue = queue
            )
            if (result.isFailure) {
                emitMessage(userFriendlyFirestoreMessage(result.exceptionOrNull()!!))
            }
        }
    }

    fun endLiveSession() {
        val code = _activeSessionCode.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.endLiveSession(code)
            _isBusy.value = false
            result.fold(
                onSuccess = {
                    _isStageOpen.value = false
                    _activeSessionCode.value = null
                    _hostQueue.value = emptyList()
                    emitMessage("La sala $code ha finalizado.")
                },
                onFailure = { err ->
                    emitMessage(userFriendlyFirestoreMessage(err))
                }
            )
        }
    }

    fun deleteRecentSession(sessionCode: String) {
        viewModelScope.launch {
            val result = repository.deleteRecentSession(sessionCode)
            if (result.isFailure) {
                emitMessage(userFriendlyFirestoreMessage(result.exceptionOrNull()!!))
            }
        }
    }

    private companion object {
        const val TAG = "AtrilVM"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
