package io.github.wkoller.pollenplot.seed

import io.github.wkoller.pollenplot.domain.seed.SeedParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

/**
 * One "Add from photos" session: its rounds of photos, each with the answer pasted for it, until the user imports what
 * they chose and is done. It is kept in files so it survives while the user is away in Claude or Gemini and Android
 * stops the app meanwhile.
 */
@Serializable
data class SeedSession(
    val startedAt: Long,
    val lastRoundAt: Long,
    val rounds: List<SeedRoundState> = emptyList(),
    /** The garden's zones by the `g` keys the prompts name them by, so a key keeps meaning one zone. */
    val gardenKeys: Map<String, String> = emptyMap(),
    /** Finds made where the assistant pointed and the models had found nothing, by photo number and box. */
    val madeFinds: Map<String, String> = emptyMap(),
    /** When what was chosen was imported; the session ends once the user is done with the summary or undoes it. */
    val importedAt: Long? = null,
) {
    val photos: List<SeedPhotoState> get() = rounds.flatMap { it.photos }

    /** The number the next photo of the session gets: photos are numbered on from round to round. */
    val nextPhoto: Int get() = (photos.maxOfOrNull { it.number } ?: 0) + 1

    val nextRound: Int get() = (rounds.maxOfOrNull { it.number } ?: 0) + 1

    fun round(number: Int): SeedRoundState? = rounds.firstOrNull { it.number == number }

    /** The kept photo of each number that has been looked at. */
    val photoIds: Map<Int, String> get() = photos.mapNotNull { photo -> photo.photoId?.let { photo.number to it } }.toMap()
}

/** A round: its photos, and whether its answer has been pasted. */
@Serializable
data class SeedRoundState(val number: Int, val photos: List<SeedPhotoState>, val startedAt: Long, val answered: Boolean = false) {
    val firstPhoto: Int get() = photos.minOfOrNull { it.number } ?: 0
}

/** A photo of a round: its number, when it was taken, and the kept photo once the models have looked at it. */
@Serializable
data class SeedPhotoState(val number: Int, val takenAt: Long, val photoId: String? = null, val done: Boolean = false)

/**
 * Keeps the session in `filesDir/seed`: the session itself, each round's answer as it was pasted, and the photos
 * waiting to be looked at. The numbered copies shared with the assistant are in `cacheDir/seed`, which the file
 * provider shares and nothing else.
 */
class SeedSessionStore(private val files: File, private val cache: File) {
    private val lock = Mutex()
    private val json = Json { ignoreUnknownKeys = true }
    private val state = MutableStateFlow<SeedSession?>(null)
    private var loaded = false

    /** The session as it is now, after the first [read]. */
    val session: StateFlow<SeedSession?> = state.asStateFlow()

    private val sessionFile get() = File(files, "session.json")

    suspend fun read(): SeedSession? = lock.withLock { load() }

    /** Changes the session; [change] gets the session or null when there is none, and returns it or null to end it. */
    suspend fun update(change: (SeedSession?) -> SeedSession?): SeedSession? = lock.withLock {
        val next = change(load())
        withContext(Dispatchers.IO) {
            if (next == null) {
                files.deleteRecursively()
                cache.deleteRecursively()
            } else {
                files.mkdirs()
                val partial = File(files, "session.json.part")
                partial.writeText(json.encodeToString(SeedSession.serializer(), next))
                check(partial.renameTo(sessionFile)) { "The session could not be saved" }
            }
        }
        state.value = next
        next
    }

    private suspend fun load(): SeedSession? {
        if (!loaded) {
            state.value = withContext(Dispatchers.IO) {
                runCatching { json.decodeFromString(SeedSession.serializer(), sessionFile.readText()) }.getOrNull()
            }
            loaded = true
        }
        return state.value
    }

    /** The answer pasted for a round, as it was pasted. */
    suspend fun answer(round: Int): String? = withContext(Dispatchers.IO) { answerFile(round).takeIf { it.exists() }?.readText() }

    suspend fun saveAnswer(round: Int, text: String) = withContext(Dispatchers.IO) {
        files.mkdirs()
        answerFile(round).writeText(text.take(SeedParser.MAX_CHARS))
    }

    suspend fun deleteAnswer(round: Int) = withContext(Dispatchers.IO) { answerFile(round).delete() }

    private fun answerFile(round: Int) = File(files, "round-$round.txt")

    /** A photo of the session waiting for the models, as it was chosen. */
    fun workFile(number: Int): File = File(files, "work/$number.jpg")

    /** The numbered copy of a photo that is shared with the assistant. */
    fun shareFile(round: Int, number: Int): File = File(cache, "round-$round/photo-$number.jpg")

    /** The numbered copies of a round, in order. */
    fun shareFiles(round: SeedRoundState): List<File> = round.photos.map { shareFile(round.number, it.number) }.filter { it.exists() }

    suspend fun deleteRoundFiles(round: Int, numbers: List<Int>) = withContext(Dispatchers.IO) {
        File(cache, "round-$round").deleteRecursively()
        numbers.forEach { workFile(it).delete() }
        answerFile(round).delete()
    }
}
