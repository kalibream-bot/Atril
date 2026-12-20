package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

class AtrilRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Debes iniciar sesión con Google para acceder a Atril.")

    private fun generateSessionCode(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return buildString(6) {
            repeat(6) { append(alphabet[Random.nextInt(alphabet.length)]) }
        }
    }

    // --- Real-time Observers ---

    fun observeSongs(userId: String): Flow<List<Song>> = flow {
        val path = "users/$userId/songs"
        emitAll(
            db.collection("users").document(userId).collection("songs")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Song::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfActive(userId, error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeSetlists(userId: String): Flow<List<Setlist>> = flow {
        val path = "users/$userId/setlists"
        emitAll(
            db.collection("users").document(userId).collection("setlists")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Setlist::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfActive(userId, error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeRecentSessions(userId: String): Flow<List<RecentSession>> = flow {
        val path = "users/$userId/recent_sessions"
        emitAll(
            db.collection("users").document(userId).collection("recent_sessions")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(RecentSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                        .take(12)
                }
                .catch { error ->
                    logStreamErrorIfActive(userId, error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeLiveSession(sessionCode: String): Flow<LiveSession?> = flow {
        val cleanCode = sessionCode.trim().uppercase()
        val path = "live_sessions/$cleanCode"
        emitAll(
            db.collection("live_sessions").document(cleanCode)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(LiveSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser != null) {
                        handleFirestoreError(firestoreError ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    private fun logStreamErrorIfActive(
        expectedUid: String,
        error: Throwable,
        op: OperationType,
        path: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        if (auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(firestoreError ?: error, op, path)
        }
    }

    // --- Songs Mutations ---

    suspend fun saveSong(
        existingId: String?,
        title: String,
        artist: String,
        musicalKey: String,
        bpm: Int,
        rawLyrics: String
    ): Result<String> {
        val cleanTitle = title.trim().take(120)
        val cleanArtist = artist.trim().take(100)
        val cleanKey = musicalKey.trim().take(10)
        val cleanLyrics = rawLyrics.trim().take(20000)
        val cleanBpm = bpm.coerceIn(0, 300)

        if (cleanTitle.isEmpty()) {
            return Result.failure(IllegalArgumentException("Escribe el título de la canción."))
        }
        if (cleanLyrics.isEmpty()) {
            return Result.failure(IllegalArgumentException("Escribe la letra de la canción."))
        }

        val sectionsCount = LyricsParser.countSections(cleanLyrics)
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/songs"

        return try {
            val uid = requireUserId()
            val col = db.collection("users").document(uid).collection("songs")
            if (existingId.isNullOrBlank()) {
                val docRef = col.document()
                docPath = docRef.path
                val payload = mapOf(
                    "userId" to uid,
                    "title" to cleanTitle,
                    "artist" to cleanArtist,
                    "musicalKey" to cleanKey,
                    "bpm" to cleanBpm,
                    "rawLyrics" to cleanLyrics,
                    "sectionCount" to sectionsCount,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
                Result.success(docRef.id)
            } else {
                val docRef = col.document(existingId)
                docPath = docRef.path
                val updatePayload = mapOf(
                    "title" to cleanTitle,
                    "artist" to cleanArtist,
                    "musicalKey" to cleanKey,
                    "bpm" to cleanBpm,
                    "rawLyrics" to cleanLyrics,
                    "sectionCount" to sectionsCount,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updatePayload).await()
                Result.success(existingId)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (existingId.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteSong(songId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/songs/$songId"
        return try {
            val uid = requireUserId()
            require(songId.isNotBlank()) { "ID de canción inválido." }
            val docRef = db.collection("users").document(uid).collection("songs").document(songId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun loadStarterSongs(): Result<Unit> {
        return try {
            requireUserId()
            for (song in StarterSongs.buildSamples()) {
                val result = saveSong(
                    existingId = null,
                    title = song.title,
                    artist = song.artist,
                    musicalKey = song.musicalKey,
                    bpm = song.bpm,
                    rawLyrics = song.rawLyrics
                )
                if (result.isFailure) return Result.failure(result.exceptionOrNull()!!)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- Setlists Mutations ---

    suspend fun saveSetlist(
        existingId: String?,
        title: String,
        dateLabel: String,
        songIds: List<String>
    ): Result<String> {
        val cleanTitle = title.trim().take(100)
        val cleanDate = dateLabel.trim().take(40)
        val cleanIds = songIds.filter { it.isNotBlank() }.take(50)

        if (cleanTitle.isEmpty()) {
            return Result.failure(IllegalArgumentException("Escribe el nombre de la lista."))
        }

        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/setlists"
        return try {
            val uid = requireUserId()
            val col = db.collection("users").document(uid).collection("setlists")
            if (existingId.isNullOrBlank()) {
                val docRef = col.document()
                docPath = docRef.path
                val payload = mapOf(
                    "userId" to uid,
                    "title" to cleanTitle,
                    "dateLabel" to cleanDate,
                    "songIds" to cleanIds,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
                Result.success(docRef.id)
            } else {
                val docRef = col.document(existingId)
                docPath = docRef.path
                val updatePayload = mapOf(
                    "title" to cleanTitle,
                    "dateLabel" to cleanDate,
                    "songIds" to cleanIds,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updatePayload).await()
                Result.success(existingId)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (existingId.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteSetlist(setlistId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/setlists/$setlistId"
        return try {
            val uid = requireUserId()
            require(setlistId.isNotBlank()) { "ID de lista inválido." }
            val docRef = db.collection("users").document(uid).collection("setlists").document(setlistId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Live Projection Session Mutations ---

    suspend fun createLiveSession(
        title: String,
        hostDisplayName: String,
        songsQueue: List<Song>
    ): Result<String> {
        val code = generateSessionCode()
        val path = "live_sessions/$code"
        return try {
            val uid = requireUserId()
            val cleanHostName = hostDisplayName.trim().ifEmpty { "Anfitrión" }.take(80)
            val limitedQueue = songsQueue.take(50)
            val firstSong = limitedQueue.firstOrNull()
            val nextSong = limitedQueue.getOrNull(1)
            val cleanTitle = title.trim().ifEmpty { firstSong?.title ?: "Sesión en vivo" }.take(100)

            val payload = mapOf(
                "hostId" to uid,
                "hostName" to cleanHostName,
                "title" to cleanTitle,
                "status" to "active",
                "currentSongIndex" to 0,
                "totalSongs" to limitedQueue.size,
                "currentSongTitle" to (firstSong?.title ?: "Esperando canción").take(120),
                "currentSongArtist" to (firstSong?.artist ?: "").take(100),
                "currentSongKey" to (firstSong?.musicalKey ?: "G").take(10),
                "currentSongBpm" to (firstSong?.bpm ?: 0).coerceIn(0, 300),
                "currentSongLyrics" to (firstSong?.rawLyrics ?: "[Espera]\nEl anfitrión seleccionará una canción en breve.").take(20000),
                "currentSectionIndex" to 0,
                "nextSongTitle" to (nextSong?.title ?: "").take(120),
                "songTitles" to limitedQueue.map { it.title.take(120) },
                "blackout" to false,
                "showChordsDefault" to true,
                "transposeSteps" to 0,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("live_sessions").document(code).set(payload).await()
            recordRecentSession(code, cleanTitle, "host", cleanHostName)
            Result.success(code)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun joinLiveSession(rawCode: String): Result<LiveSession> {
        val code = rawCode.trim().uppercase()
        if (!code.matches(Regex("^[A-Z0-9]{6}$"))) {
            return Result.failure(IllegalArgumentException("El código debe tener exactamente 6 letras o números."))
        }
        val path = "live_sessions/$code"
        return try {
            val uid = requireUserId()
            val snapshot = db.collection("live_sessions").document(code).get().await()
            if (!snapshot.exists()) {
                return Result.failure(IllegalStateException("No existe una sala activa con el código $code."))
            }
            val session = snapshot.toObject(LiveSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(IllegalStateException("No se pudo leer la sesión $code."))
            val role = if (session.hostId == uid) "host" else "viewer"
            recordRecentSession(code, session.title, role, session.hostName)
            Result.success(session)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun updateLiveSlide(
        sessionCode: String,
        sectionIndex: Int,
        blackout: Boolean? = null,
        showChordsDefault: Boolean? = null,
        transposeSteps: Int? = null
    ): Result<Unit> {
        val code = sessionCode.trim().uppercase()
        val path = "live_sessions/$code"
        return try {
            requireUserId()
            val payload = mutableMapOf<String, Any>(
                "currentSectionIndex" to sectionIndex.coerceIn(0, 100),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (blackout != null) payload["blackout"] = blackout
            if (showChordsDefault != null) payload["showChordsDefault"] = showChordsDefault
            if (transposeSteps != null) payload["transposeSteps"] = transposeSteps.coerceIn(-12, 12)

            db.collection("live_sessions").document(code).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun changeLiveSong(
        sessionCode: String,
        songIndex: Int,
        song: Song,
        queue: List<Song>,
        sessionTitle: String? = null
    ): Result<Unit> {
        val code = sessionCode.trim().uppercase()
        val path = "live_sessions/$code"
        return try {
            requireUserId()
            val limitedQueue = queue.take(50)
            val nextSong = limitedQueue.getOrNull(songIndex + 1)
            val payload = mutableMapOf<String, Any>(
                "currentSongIndex" to songIndex.coerceIn(0, 50),
                "totalSongs" to limitedQueue.size,
                "currentSongTitle" to song.title.take(120),
                "currentSongArtist" to song.artist.take(100),
                "currentSongKey" to song.musicalKey.take(10),
                "currentSongBpm" to song.bpm.coerceIn(0, 300),
                "currentSongLyrics" to song.rawLyrics.take(20000),
                "currentSectionIndex" to 0,
                "nextSongTitle" to (nextSong?.title ?: "").take(120),
                "songTitles" to limitedQueue.map { it.title.take(120) },
                "transposeSteps" to 0,
                "blackout" to false,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!sessionTitle.isNullOrBlank()) {
                payload["title"] = sessionTitle.trim().take(100)
            }
            db.collection("live_sessions").document(code).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun endLiveSession(sessionCode: String): Result<Unit> {
        val code = sessionCode.trim().uppercase()
        val path = "live_sessions/$code"
        return try {
            requireUserId()
            db.collection("live_sessions").document(code).update(
                mapOf(
                    "status" to "ended",
                    "blackout" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteRecentSession(sessionCode: String): Result<Unit> {
        val code = sessionCode.trim().uppercase()
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/recent_sessions/$code"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("recent_sessions").document(code)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private suspend fun recordRecentSession(
        sessionCode: String,
        sessionTitle: String,
        role: String,
        hostName: String
    ) {
        val uid = auth.currentUser?.uid ?: return
        val path = "users/$uid/recent_sessions/$sessionCode"
        try {
            val ref = db.collection("users").document(uid).collection("recent_sessions").document(sessionCode)
            val existing = ref.get().await()
            val cleanTitle = sessionTitle.trim().ifEmpty { "Sesión en vivo" }.take(100)
            val cleanHost = hostName.trim().take(80)
            if (existing.exists()) {
                ref.update(
                    mapOf(
                        "sessionTitle" to cleanTitle,
                        "role" to role,
                        "hostName" to cleanHost,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "sessionCode" to sessionCode,
                        "sessionTitle" to cleanTitle,
                        "role" to role,
                        "hostName" to cleanHost,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
        }
    }
}
