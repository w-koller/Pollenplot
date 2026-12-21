package io.github.wkoller.pollenplot.seed

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import io.github.wkoller.pollenplot.data.DetectionRecord
import io.github.wkoller.pollenplot.data.GardenRepository
import io.github.wkoller.pollenplot.data.PhotoAnalysis
import io.github.wkoller.pollenplot.data.kb.KnowledgeRepository
import io.github.wkoller.pollenplot.data.photos.PhotoStore
import io.github.wkoller.pollenplot.data.prefs.SettingsStore
import io.github.wkoller.pollenplot.domain.id.BoxBp
import io.github.wkoller.pollenplot.domain.id.DetectionStatus
import io.github.wkoller.pollenplot.domain.id.PhotoOrigin
import io.github.wkoller.pollenplot.domain.id.PhotoScope
import io.github.wkoller.pollenplot.domain.seed.GardenZoneRef
import io.github.wkoller.pollenplot.domain.seed.SeedCheck
import io.github.wkoller.pollenplot.domain.seed.SeedFind
import io.github.wkoller.pollenplot.domain.seed.SeedLook
import io.github.wkoller.pollenplot.domain.seed.SeedMatch
import io.github.wkoller.pollenplot.domain.seed.SeedMerge
import io.github.wkoller.pollenplot.domain.seed.SeedParser
import io.github.wkoller.pollenplot.domain.seed.SeedPrompt
import io.github.wkoller.pollenplot.domain.seed.SeedPromptContext
import io.github.wkoller.pollenplot.domain.seed.SeedRead
import io.github.wkoller.pollenplot.domain.seed.SeedResolver
import io.github.wkoller.pollenplot.domain.seed.SeedRound
import io.github.wkoller.pollenplot.domain.seed.SeedVerdict
import io.github.wkoller.pollenplot.domain.wildlife.LifeGroup
import io.github.wkoller.pollenplot.scan.Gallery
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate

/** What became of the photos chosen for a round. */
sealed interface RoundStart {
    /** The round is ready to send; [unreadable] photos could not be read and were left out. */
    data class Started(val round: Int, val photos: Int, val unreadable: Int) : RoundStart

    /** The session holds as many photos as it may. */
    data object Full : RoundStart

    /** None of the photos could be read. */
    data object Unreadable : RoundStart
}

/** What became of an answer that was pasted or shared. */
sealed interface AnswerReceived {
    data class Saved(val round: Int, val problems: Int) : AnswerReceived

    data class Failed(val reason: SeedRead.Reason) : AnswerReceived
}

/**
 * Runs "Add from photos": rounds of photos shared with Claude or Gemini with a prompt, the answers pasted back, the
 * review of what they hold against the models' own finds, the import and its undo. The photos go to the assistant only
 * when the user sends them, through the share sheet; Pollenplot itself sends nothing anywhere.
 */
class SeedService(
    private val context: Context,
    val store: SeedSessionStore,
    private val garden: GardenRepository,
    private val analysis: PhotoAnalysis,
    private val photos: PhotoStore,
    private val gallery: Gallery,
    private val knowledge: KnowledgeRepository,
    private val settings: SettingsStore,
    private val importer: SeedImporter,
    private val clock: Clock,
    /** Starts the models on the photos waiting; tests run the worker themselves. */
    private val lookAtPhotos: () -> Unit = { SeedPhotosWorker.enqueue(context) },
) {
    /**
     * The session as it stands, after letting go of one that was imported and left, or not touched for
     * [EXPIRES_AFTER]. Its photos then join the rest, and their finds not used wait in the Review queue.
     */
    suspend fun open(): SeedSession? {
        val session = store.read() ?: return null
        val stale = Duration.ofMillis(clock.millis() - session.lastRoundAt) > EXPIRES_AFTER
        if (session.importedAt != null || stale) {
            end()
            return null
        }
        return session
    }

    /**
     * Starts a round with the photos chosen: each is copied for the models to look at and numbered for the assistant,
     * then the models start on them in the background. Photos past [MAX_PER_ROUND] or the session's [MAX_PHOTOS] are
     * left out.
     */
    suspend fun startRound(uris: List<Uri>): RoundStart {
        val current = open()
        val room = MAX_PHOTOS - (current?.photos?.size ?: 0)
        if (room <= 0) return RoundStart.Full
        val first = current?.nextPhoto ?: 1
        val roundNumber = current?.nextRound ?: 1
        val chosen = uris.take(minOf(MAX_PER_ROUND, room))
        val prepared = withContext(Dispatchers.IO) {
            var number = first
            chosen.mapNotNull { uri ->
                val bitmap = gallery.load(uri, PhotoStore.MAX_SIDE) ?: return@mapNotNull null
                val takenAt = gallery.takenAt(uri) ?: clock.instant()
                val state = SeedPhotoState(number, takenAt.toEpochMilli())
                store.workFile(number).also { it.parentFile?.mkdirs() }.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, WORK_QUALITY, it) }
                SeedShare.writeCopy(bitmap, number, store.shareFile(roundNumber, number))
                number++
                state
            }
        }
        if (prepared.isEmpty()) return RoundStart.Unreadable
        val zones = garden.zoneList.first()
        val now = clock.millis()
        store.update { session ->
            val base = session ?: SeedSession(startedAt = now, lastRoundAt = now)
            // Zones made since the last round get keys too, after the ones already given, so a key keeps its zone.
            val keyed = base.gardenKeys.values.toSet()
            var next = (base.gardenKeys.keys.mapNotNull { it.removePrefix("g").toIntOrNull() }.maxOrNull() ?: 0) + 1
            val keys = base.gardenKeys + zones.filter { it.id !in keyed }.associate { "g${next++}" to it.id }
            base.copy(lastRoundAt = now, rounds = base.rounds + SeedRoundState(roundNumber, prepared, now), gardenKeys = keys)
        }
        lookAtPhotos()
        return RoundStart.Started(roundNumber, prepared.size, chosen.size - prepared.size)
    }

    /**
     * Looks at the session's photos waiting for the models, one at a time in the order they were numbered, and keeps
     * each as a photo shared with an assistant, whose finds wait for the answer rather than in the Review queue. A round
     * added meanwhile is looked at in the same run. Returns whether anything was found.
     */
    suspend fun lookAtWaiting(): Boolean {
        var found = false
        while (true) {
            val photo = store.read()?.photos?.firstOrNull { !it.done } ?: break
            val file = store.workFile(photo.number)
            val bitmap = withContext(Dispatchers.IO) { file.takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path) } }
            val photoId = bitmap?.let {
                val result = analysis.analyse(it, PhotoOrigin.ASSISTANT, Instant.ofEpochMilli(photo.takenAt), LifeGroup.PLANT, PhotoScope.SEVERAL, keepEmpty = true)
                found = found || result.detections.isNotEmpty()
                result.photo?.id
            }
            store.update { session ->
                session?.copy(
                    rounds = session.rounds.map { round ->
                        round.copy(photos = round.photos.map { if (it.number == photo.number) it.copy(photoId = photoId, done = true) else it })
                    },
                )
            }
            withContext(Dispatchers.IO) { file.delete() }
        }
        return found
    }

    /** The prompt for [round], which lists what the earlier rounds hold so the assistant can add to it. */
    suspend fun prompt(round: Int): String {
        val session = store.read() ?: return ""
        val state = session.round(round) ?: return ""
        val earlier = answered(session).filter { it.number < round }
        val refs = gardenRefs(session)
        val current = settings.current()
        return SeedPrompt.build(
            SeedPromptContext(
                round = round,
                firstPhoto = state.firstPhoto,
                photoCount = state.photos.size,
                hemisphere = current.hemisphere,
                state = current.gardenState,
                month = LocalDate.now(clock).month,
                summary = SeedMerge.summary(SeedMerge.merge(earlier, refs), refs),
            ),
        )
    }

    /** The intent that sends [round]'s numbered photos and its prompt to [target]. */
    suspend fun sendIntent(round: Int, target: SeedTarget): Intent? {
        val state = store.read()?.round(round) ?: return null
        val files = store.shareFiles(state).ifEmpty { return null }
        return SeedShare.intent(context, files, prompt(round), target)
    }

    /**
     * Reads an answer and keeps it for the round it is about: [round] when the user pasted it for one, else the round
     * the answer names, else the round whose photos it refers to most, else the last round still waiting for one. An
     * answer that comes with no session open starts one with no photos, so an answer made without Pollenplot's prompt
     * can still be reviewed. An answer that cannot be read is not kept.
     */
    suspend fun receive(text: String, round: Int? = null): AnswerReceived {
        val read = SeedParser.read(text)
        if (read !is SeedRead.Read) return AnswerReceived.Failed((read as SeedRead.Failed).reason)
        val now = clock.millis()
        var target = 0
        store.update { current ->
            val session = current?.takeIf { it.importedAt == null } ?: SeedSession(startedAt = now, lastRoundAt = now)
            val numbers = read.answer.photoNumbers
            target = round?.takeIf { session.round(it) != null }
                ?: read.answer.round?.takeIf { session.round(it) != null }
                ?: session.rounds.maxByOrNull { r -> r.photos.count { it.number in numbers } }?.takeIf { r -> r.photos.any { it.number in numbers } }?.number
                ?: session.rounds.lastOrNull { !it.answered }?.number
                ?: session.rounds.lastOrNull()?.number
                ?: 1
            val rounds = if (session.round(target) == null) session.rounds + SeedRoundState(target, emptyList(), now) else session.rounds
            session.copy(lastRoundAt = now, rounds = rounds.map { if (it.number == target) it.copy(answered = true) else it })
        }
        store.saveAnswer(target, text)
        return AnswerReceived.Saved(target, read.problems.size)
    }

    /** Removes a round, its answer and its photos, with their finds, as if it had never been started. */
    suspend fun removeRound(round: Int) {
        val state = store.read()?.round(round) ?: return
        state.photos.mapNotNull { it.photoId }.forEach { id -> garden.discardAssistantPhoto(id).forEach { photos.delete(it) } }
        store.deleteRoundFiles(round, state.photos.map { it.number })
        store.update { session ->
            session?.copy(rounds = session.rounds.filter { it.number != round }, madeFinds = session.madeFinds.filterKeys { key -> state.photos.none { key.startsWith("${it.number}|") } })
                ?.takeIf { it.rounds.isNotEmpty() }
        }
    }

    /**
     * Everything the answers hold, checked against the models: each plant the assistant saw is paired with a find of
     * the models in the same photo, and where it pointed to a part of a photo the models found nothing in, the models
     * look at that part on its own. [onProgress] is told how many of those parts are done.
     */
    suspend fun review(onProgress: (done: Int, total: Int) -> Unit = { _, _ -> }): SeedReview? {
        val session = open() ?: return null
        val reads = session.rounds.associate { it.number to store.answer(it.number)?.let(SeedParser::read) }
        val rounds = reads.mapNotNull { (number, read) -> (read as? SeedRead.Read)?.let { SeedRound(number, it.answer) } }
        val refs = gardenRefs(session)
        val draft = SeedMerge.merge(rounds, refs)
        val kb = knowledge.await()
        val fauna = knowledge.awaitFauna()
        val names = draft.plants.associate { it.key to SeedResolver.plant(it.plant, kb) }
        val photoIds = session.photoIds
        val looks = draft.plants.flatMap { plant ->
            plant.seen.mapIndexedNotNull { i, seen ->
                if (seen.photo !in photoIds) null else SeedLook(plant.key, seen.photo, seen.box, names.getValue(plant.key), plant.plant.scientific, i)
            }
        }

        // Where the assistant pointed and the models found nothing, the models look at that part on its own, once.
        var finds = findsIn(photoIds)
        val unpaired = SeedMatch.pair(looks, finds.keys.toList()).let { paired -> looks.filter { it.box != null && it !in paired } }
        val animals = draft.animals.map { it to SeedResolver.animal(it, fauna) }
        val animalParts = animals.mapNotNull { (animal, name) -> animal.seen?.takeIf { it.box != null && it.photo in photoIds }?.let { Triple(it.photo, it.box!!, name.group ?: LifeGroup.OTHER) } }
        val parts = unpaired.map { Triple(it.photo, it.box!!, LifeGroup.PLANT) }.distinct() + animalParts
        val made = session.madeFinds.toMutableMap()
        parts.forEachIndexed { i, (photo, box, group) ->
            onProgress(i, parts.size)
            val key = madeKey(photo, box, group)
            if (made[key]?.let { garden.detection(it) } == null) {
                analysis.findAt(photoIds.getValue(photo), box, group)?.let { made[key] = it.id }
            }
        }
        onProgress(parts.size, parts.size)
        if (made != session.madeFinds) store.update { it?.copy(madeFinds = made) }
        if (unpaired.isNotEmpty()) finds = findsIn(photoIds)
        val paired = SeedMatch.pair(looks, finds.keys.toList())

        val plants = draft.plants.map { plant ->
            val name = names.getValue(plant.key)
            val checked = paired.filterKeys { it.plantKey == plant.key }.values.distinct().map { find ->
                find to SeedCheck.of(name, plant.plant.scientific, find.candidates)
            }.sortedBy { (_, verdict) -> verdict.ordinal }
            val verdict = SeedCheck.best(checked.map { it.second })
            val suggestion = if (verdict == SeedVerdict.AGREES) null else checked.firstOrNull()?.first?.candidates?.firstOrNull()
            ReviewPlant(plant, name, verdict, suggestion, checked.map { finds.getValue(it.first) })
        }
        val used = paired.values.map { it.id }.toSet() + made.values
        val alsoFound = finds.filterKeys { it.id !in used }.values.toList()
        val reviewAnimals = animals.map { (animal, name) ->
            val seen = animal.seen
            val find = seen?.box?.let { box -> made[madeKey(seen.photo, box, name.group ?: LifeGroup.OTHER)] }?.let { garden.detection(it) }
            ReviewAnimal(animal, name, find?.takeIf { it.status == DetectionStatus.NEEDS_REVIEW })
        }
        val reviewPhotos = session.rounds.flatMap { round ->
            round.photos.map { photo -> ReviewPhoto(photo.number, round.number, photo.photoId?.let { garden.photo(it)?.path }, draft.photoNotes[photo.number]) }
        }
        val reviewRounds = session.rounds.map { round ->
            val read = reads[round.number]
            ReviewRound(round.number, round.photos.map { it.number }, round.answered, (read as? SeedRead.Failed)?.reason, (read as? SeedRead.Read)?.problems.orEmpty())
        }
        return SeedReview(draft, reviewRounds, reviewPhotos, plants, reviewAnimals, alsoFound, session.photos.count { !it.done })
    }

    /** Adds what the user chose, and marks the session imported so it ends when the user is done. */
    suspend fun import(review: SeedReview, choices: SeedChoices): SeedBatch {
        val session = store.read()
        val batch = importer.import(review, choices, session?.gardenKeys.orEmpty())
        store.update { it?.copy(importedAt = clock.millis()) }
        return batch
    }

    /** Takes an import back, and opens the session again for another look. */
    suspend fun undo(batch: SeedBatch) {
        importer.undo(batch)
        store.update { it?.copy(importedAt = null) }
    }

    /**
     * Ends the session: its photos join the rest of the garden's, so finds not used wait in the Review queue, and its
     * answers and copies are deleted.
     */
    suspend fun end() {
        val session = store.read() ?: return
        garden.setPhotoOrigin(session.photoIds.values.toList(), PhotoOrigin.IMPORT)
        store.update { null }
    }

    private suspend fun answered(session: SeedSession): List<SeedRound> = session.rounds.filter { it.answered }.mapNotNull { round ->
        (store.answer(round.number)?.let(SeedParser::read) as? SeedRead.Read)?.let { SeedRound(round.number, it.answer) }
    }

    private suspend fun gardenRefs(session: SeedSession): List<GardenZoneRef> {
        val zones = garden.zoneList.first().associateBy { it.id }
        return session.gardenKeys.mapNotNull { (key, id) -> zones[id]?.let { GardenZoneRef(key, id, it.name, it.kind, it.sun, it.soil) } }
            .sortedBy { it.key.removePrefix("g").toIntOrNull() ?: Int.MAX_VALUE }
    }

    /** The models' plant finds still waiting in the session's photos, by the find the match reads. */
    private suspend fun findsIn(photoIds: Map<Int, String>): Map<SeedFind, DetectionRecord> = buildMap {
        photoIds.forEach { (number, id) ->
            garden.findsInPhoto(id).filter { it.status == DetectionStatus.NEEDS_REVIEW && it.group == LifeGroup.PLANT }.forEach { record ->
                put(SeedFind(record.id, number, record.box, record.candidates), record)
            }
        }
    }

    private fun madeKey(photo: Int, box: BoxBp, group: LifeGroup) = "$photo|${box.left},${box.top},${box.right},${box.bottom}|${group.name}"

    companion object {
        /** The most photos in one round: what the Gemini app takes in one message. */
        const val MAX_PER_ROUND = 10

        /** The most photos in one session, which bounds the models' work and what is kept. Pollenplot's choice. */
        const val MAX_PHOTOS = 100

        /** A session not touched for this long is let go. Pollenplot's choice. */
        val EXPIRES_AFTER: Duration = Duration.ofDays(7)

        /** After this many photos in one chat, the screen suggests a new chat for the next round. Pollenplot's choice. */
        const val PHOTOS_PER_CHAT = 20

        private const val WORK_QUALITY = 95
    }
}
