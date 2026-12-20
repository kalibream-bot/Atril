package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class Song(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val artist: String = "",
    val musicalKey: String = "G",
    val bpm: Int = 72,
    val rawLyrics: String = "",
    val sectionCount: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Setlist(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val dateLabel: String = "",
    val songIds: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RecentSession(
    @DocumentId val id: String = "",
    val userId: String = "",
    val sessionCode: String = "",
    val sessionTitle: String = "",
    val role: String = "viewer",
    val hostName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LiveSession(
    @DocumentId val id: String = "",
    val hostId: String = "",
    val hostName: String = "",
    val title: String = "",
    val status: String = "active",
    val currentSongIndex: Int = 0,
    val totalSongs: Int = 0,
    val currentSongTitle: String = "",
    val currentSongArtist: String = "",
    val currentSongKey: String = "G",
    val currentSongBpm: Int = 0,
    val currentSongLyrics: String = "",
    val currentSectionIndex: Int = 0,
    val nextSongTitle: String = "",
    val songTitles: List<String> = emptyList(),
    val blackout: Boolean = false,
    val showChordsDefault: Boolean = true,
    val transposeSteps: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

object StarterSongs {
    fun buildSamples(): List<Song> = listOf(
        Song(
            title = "Luz de la mañana",
            artist = "Repertorio Atril",
            musicalKey = "G",
            bpm = 74,
            rawLyrics = """
                [Estrofa 1]
                [G]Cuando cae la noche y [D]no puedo ver
                [Em]Tu palabra es lámpara a [C]mi caminar
                [G]En medio del viento [D]me sostendrás
                [Em]Mi esperanza firme [C]siempre serás

                [Coro]
                [G]Brilla hoy Tu [D]luz sobre mí
                [Em]Toda sombra se [C]va al cantar
                [G]Tu fidelidad [D]no cambiará
                [Em]Por siempre [C]te alabaré[G]

                [Estrofa 2]
                [G]Cada nuevo día [D]trae Tu bondad
                [Em]Gracia suficiente [C]para avanzar
                [G]Con el corazón [D]dispuesto a escuchar
                [Em]Todo lo que soy [C]quiero entregar

                [Puente]
                [C]Eres mi refugio, [D]mi canción
                [Em]Eres la paz en [Bm]mi interior
                [C]No temeré, Tú [D]estás aquí
                [Em]Tu mano fiel me [G]guiará hasta el fin
            """.trimIndent()
        ),
        Song(
            title = "Canto de esperanza",
            artist = "Repertorio Atril",
            musicalKey = "D",
            bpm = 118,
            rawLyrics = """
                [Estrofa 1]
                [D]Levantamos hoy [A]una sola voz
                [Bm]Celebrando juntos [G]Tu gran amor
                [D]Lo que antes era [A]silencio y temor
                [Bm]Hoy se vuelve canto [G]de redención

                [Pre-Coro]
                [Em]No hay distancia que [G]nos separe
                [Em]Tu promesa [A]viva está

                [Coro]
                [D]Cantaré con todo [A]el corazón
                [Bm]Digno eres de [G]adoración
                [D]Mi alegría nace [A]en Tu presencia
                [Bm]Eres mi vida, [G]mi salvación[D]

                [Final]
                [G]Tu presencia [A]llena este lugar
                [Bm]Tu presencia [D]nos renovará
            """.trimIndent()
        ),
        Song(
            title = "Río de paz",
            artist = "Repertorio Atril",
            musicalKey = "C",
            bpm = 68,
            rawLyrics = """
                [Estrofa 1]
                [C]En la quietud de [G/B]este momento
                [Am]Descanso en Ti sin [F]nada que temer
                [C]Como un río manso [G/B]fluye Tu consuelo
                [Am]Renueva hoy mi [F]alma y todo mi ser

                [Coro]
                [F]Ven, llena este [C]lugar de paz
                [G]Ven, hazme [Am]descansar
                [F]Solo en Ti en[C]cuentro hogar
                [G]Tu amor me [F]sostendrá[C]

                [Puente]
                [F]Respira paz, [G]suelta el afán
                [Am]En sus brazos [Em]descansarás
                [F]Respira paz, [G]vuelve a creer
                [Am]Su fidelidad [C]permanecerá
            """.trimIndent()
        )
    )
}
