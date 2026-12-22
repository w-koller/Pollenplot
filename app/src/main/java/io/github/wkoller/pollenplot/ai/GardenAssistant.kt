package io.github.wkoller.pollenplot.ai

import java.util.Locale
import java.time.format.DateTimeFormatter
import java.time.ZoneId
import kotlinx.coroutines.flow.catch
import io.github.wkoller.pollenplot.domain.assistant.GardenPulse
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.google.ai.edge.litertlm.Content
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Message
import com.google.ai.edge.litertlm.SamplerConfig
import io.github.wkoller.pollenplot.data.GardenRepository
import io.github.wkoller.pollenplot.data.GardenViews
import io.github.wkoller.pollenplot.data.db.SearchHit
import io.github.wkoller.pollenplot.data.kb.KnowledgeRepository
import io.github.wkoller.pollenplot.data.prefs.SettingsStore
import io.github.wkoller.pollenplot.domain.assistant.AssistantFacts
import io.github.wkoller.pollenplot.domain.assistant.CitedRecord
import io.github.wkoller.pollenplot.domain.assistant.DraftedCare
import io.github.wkoller.pollenplot.domain.assistant.GardenAssistantGuard
import io.github.wkoller.pollenplot.domain.assistant.GardenPrompts
import io.github.wkoller.pollenplot.domain.assistant.QuestionKind
import io.github.wkoller.pollenplot.domain.assistant.RecordKind
import io.github.wkoller.pollenplot.domain.wildlife.Biodiversity
import io.github.wkoller.pollenplot.search.MeaningSearch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.takeWhile
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File

/** What the assistant says back: progress, the answer as it arrives and when it is done, or one of the app's own answers. */
sealed interface AssistantReply {
    /**
     * The garden's records are being read before the model answers: how many plants, zones and sightings the question
     * seemed to be about, and how many [others], such as hives and problems. All are none for a question about one
     * plant or animal, or before they have been found.
     */
    data class Reading(val plants: Int = 0, val zones: Int = 0, val sightings: Int = 0, val others: Int = 0) : AssistantReply

    /** Gemma 4 is being loaded, which takes a few seconds the first time. */
    data object Loading : AssistantReply

    data class Streaming(val text: String) : AssistantReply

    /**
     * The whole answer, with the garden's records it cites and every record the model was given ([considered]), which
     * the follow-up questions are drawn from when the answer cites none.
     */
    data class Done(val text: String, val cited: List<CitedRecord> = emptyList(), val considered: List<CitedRecord> = emptyList()) : AssistantReply

    /** A question the app answers itself instead of the model. */
    data class Fixed(val kind: QuestionKind) : AssistantReply

    /** Gemma 4 is not on the phone yet. */
    data object NotReady : AssistantReply

    data object Failed : AssistantReply

    /** The user stopped it before it had said anything. */
    data object Stopped : AssistantReply
}

/** What a question is about: one plant in the garden, one kind of animal, or the whole garden. */
sealed interface AskSubject {
    data class Plant(val id: String) : AskSubject

    data class Animal(val key: String) : AskSubject

    data object Garden : AskSubject
}

/** The garden assistant, behind an interface so screen tests can stand in for the model, which cannot run on the JVM. */
interface Assistant {
    val ready: Boolean

    /**
     * Answers [question] about [subject], after the earlier questions and answers in [history]. [weedStatus] is the
     * official weed status of a plant where the garden is, as the Weed card says it, which the model may only repeat.
     * [about] are the garden's records a question offered by the app is about, which a question about the garden is
     * given first. [previous] is the question asked just before this one, whoever answered it, which a question such as
     * "How much should I use?" is judged with.
     */
    fun ask(
        subject: AskSubject,
        question: String,
        history: List<Pair<String, String>> = emptyList(),
        weedStatus: String? = null,
        about: List<String> = emptyList(),
        previous: String? = null,
    ): Flow<AssistantReply>

    /**
     * Which of [suggestions] the cut-out at [thumbnail] shows, by index, or null for none of them. It fails if Gemma 4
     * is not on the phone or could not answer.
     */
    suspend fun secondOpinion(thumbnail: String, suggestions: List<String>): Int?

    /**
     * Care facts drafted for the plant called [name], which the knowledge base does not have, or null when the answer
     * had nothing usable. It fails if Gemma 4 is not on the phone or could not answer.
     */
    suspend fun draftCare(name: String): DraftedCare?

    fun stop()
}

/**
 * Answers questions with Gemma 4 on the phone, from the knowledge bases and the garden's own records. Questions where a
 * wrong answer could hurt someone never reach the model, and an answer that gives a chemical amount anyway is replaced
 * by the app's own answer.
 */
class GardenAssistant(
    private val context: Context,
    private val model: GemmaModel,
    private val views: GardenViews,
    private val garden: GardenRepository,
    private val knowledge: KnowledgeRepository,
    private val meaning: MeaningSearch,
    private val settings: SettingsStore,
    /** What the garden is doing now, which a question about the garden is told along with its summary. */
    private val pulse: (suspend () -> GardenPulse)? = null,
    /** What the search index does not say about some records, such as when a hive was last inspected, by record. */
    private val details: (suspend () -> Map<String, String>)? = null,
    /** Keeps a failure in the problem report, so a model that will not load on someone's phone can be looked into. */
    private val onError: (Throwable) -> Unit = {},
) : Assistant {
    @Volatile
    private var current: Conversation? = null

    /** The user stopped the answer being written, so what the model says about being stopped is not a failure. */
    @Volatile
    private var stopped = false

    override val ready: Boolean get() = model.ready

    override fun ask(subject: AskSubject, question: String, history: List<Pair<String, String>>, weedStatus: String?, about: List<String>, previous: String?): Flow<AssistantReply> = channelFlow {
        val kind = GardenAssistantGuard.classify(question, previous)
        if (kind != QuestionKind.GENERAL) {
            send(AssistantReply.Fixed(kind))
            return@channelFlow
        }
        if (!model.ready) {
            send(AssistantReply.NotReady)
            return@channelFlow
        }
        stopped = false
        val prepared = prepare(subject, question, weedStatus, about, previous)
        val kinds = prepared.records.groupingBy { it.kind }.eachCount()
        val (plants, zones, sightings) = listOf(RecordKind.PLANT, RecordKind.ZONE, RecordKind.SIGHTING).map { kinds[it] ?: 0 }
        send(AssistantReply.Reading(plants, zones, sightings, prepared.records.size - plants - zones - sightings))
        if (!model.isLoaded) send(AssistantReply.Loading)
        try {
            model.withEngine { engine ->
                val earlier = GardenPrompts.history(history.takeLast(MAX_HISTORY), prepared.prompt.length).flatMap { (q, a) -> listOf(Message.user(q), Message.model(a)) }
                val conversation = engine.createConversation(
                    ConversationConfig(Contents.of(GardenPrompts.SYSTEM), earlier, emptyList(), SamplerConfig(TOP_K, TOP_P, TEMPERATURE, 0)),
                )
                current = conversation
                try {
                    val contents = listOfNotNull(prepared.image?.let { Content.ImageBytes(it) }, Content.Text(prepared.prompt))
                    var text = ""
                    var unsafe = false
                    conversation.sendMessageAsync(Contents.of(contents))
                        .catch { error -> if (!stopped || text.isEmpty()) throw error }
                        .takeWhile { !unsafe }
                        .collect { message ->
                            val chunk = message.contents.contents.filterIsInstance<Content.Text>().joinToString("") { it.text }
                            // Some versions send the whole answer so far, others only the new part.
                            text = if (text.isNotEmpty() && chunk.startsWith(text)) chunk else text + chunk
                            if (GardenAssistantGuard.answerGivesAmount(text, question)) {
                                unsafe = true
                                conversation.cancelProcess()
                            } else {
                                send(AssistantReply.Streaming(text.trim()))
                            }
                        }
                    send(if (unsafe) AssistantReply.Fixed(QuestionKind.CHEMICAL_DOSE) else AssistantReply.Done(text.trim(), GardenPrompts.citations(text, prepared.records), prepared.records))
                } finally {
                    current = null
                    conversation.close()
                }
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            onError(error)
            send(AssistantReply.Failed)
        }
    }

    override suspend fun secondOpinion(thumbnail: String, suggestions: List<String>): Int? {
        check(model.ready) { "Gemma 4 is not on the phone" }
        val image = checkNotNull(photo(thumbnail)) { "The cut-out has gone" }
        return model.withEngine { engine ->
            withContext(Dispatchers.Default) {
                // The most likely answer every time, so the same photo gets the same opinion.
                engine.createConversation(ConversationConfig(Contents.of(GardenPrompts.SYSTEM), emptyList(), emptyList(), SamplerConfig(1, 1.0, 0.0, 0))).use { conversation ->
                    val answer = conversation.sendMessage(Contents.of(Content.ImageBytes(image), Content.Text(GardenPrompts.secondOpinion(suggestions))))
                    GardenPrompts.choice(answer.contents.contents.filterIsInstance<Content.Text>().joinToString("") { it.text }, suggestions.size)
                }
            }
        }
    }

    override suspend fun draftCare(name: String): DraftedCare? {
        check(model.ready) { "Gemma 4 is not on the phone" }
        return model.withEngine { engine ->
            withContext(Dispatchers.Default) {
                engine.createConversation(ConversationConfig(Contents.of(GardenPrompts.SYSTEM), emptyList(), emptyList(), SamplerConfig(1, 1.0, 0.0, 0))).use { conversation ->
                    val answer = conversation.sendMessage(DraftedCare.prompt(name))
                    DraftedCare.parse(answer.contents.contents.filterIsInstance<Content.Text>().joinToString("") { it.text })
                }
            }
        }
    }

    override fun stop() {
        stopped = true
        current?.cancelProcess()
    }

    /** What the model is sent for a question: the prompt with its facts, a photo when there is one, and the records it may cite. */
    private class Prepared(val prompt: String, val image: ByteArray?, val records: List<CitedRecord> = emptyList())

    private suspend fun prepare(subject: AskSubject, question: String, weedStatus: String?, about: List<String>, previous: String?): Prepared = when (subject) {
        is AskSubject.Plant -> {
            val view = views.plant(subject.id).first()
            val facts = if (view == null) emptyList() else AssistantFacts.plant(view.title, view.species, view.care?.care, view.zoneName, view.plant.quantity, weedStatus, views.locality.first().hemisphere, view.care?.corrected.orEmpty())
            Prepared(GardenPrompts.about(facts, question), view?.plant?.thumbnail?.let { photo(it) })
        }
        is AskSubject.Animal -> {
            val fauna = knowledge.awaitFauna()
            val animal = fauna.animal(subject.key)
            val seen = views.sightings.first().filter { Biodiversity.keyOf(it.sighting, fauna) == subject.key }
            val facts = animal?.let { AssistantFacts.animal(it, settings.current().gardenState, seen.size) }
                ?: listOf("${seen.firstOrNull()?.sighting?.label ?: subject.key}, not in Pollenplot's animal list", "Seen in the yard: ${seen.size} times")
            Prepared(GardenPrompts.about(facts, question), seen.firstNotNullOfOrNull { it.sighting.thumbnail }?.let { photo(it) })
        }
        AskSubject.Garden -> {
            val records = records(question, about, previous)
            Prepared(GardenPrompts.garden(summary(), records, question, facts(about)), null, records)
        }
    }

    /**
     * What is known about the plants and animals a question offered by the app is about, so "Which bees visit the
     * grevillea?" has the grevillea's forage to answer from.
     */
    private suspend fun facts(about: List<String>): List<String> {
        if (about.isEmpty()) return emptyList()
        val hemisphere = views.locality.first().hemisphere
        val plants = views.plants.first().filter { it.plant.id in about }.flatMap { view ->
            AssistantFacts.plant(view.title, view.species, view.care?.care, view.zoneName, view.plant.quantity, null, hemisphere, view.care?.corrected.orEmpty())
        }
        val fauna = knowledge.awaitFauna()
        val animals = views.sightings.first().filter { it.sighting.id in about }.mapNotNull { seen ->
            val key = Biodiversity.keyOf(seen.sighting, fauna)
            val count = views.sightings.first().count { Biodiversity.keyOf(it.sighting, fauna) == key }
            fauna.animal(key)?.let { AssistantFacts.animal(it, settings.current().gardenState, count) }
        }.flatten()
        return plants + animals
    }

    /**
     * The records a question about the garden is most likely about: those that match most of its words, then those
     * close to it in meaning when the text model is on the phone, which always have a few places. A question that leans
     * on the [previous] one, such as "When does it flower?", is searched by that one's words too.
     */
    internal suspend fun records(question: String, about: List<String> = emptyList(), previous: String? = null): List<CitedRecord> {
        val asked = if (previous != null && GardenPrompts.refersBack(question)) "$previous $question" else question
        // The records a question offered by the app is about come first, whatever its words match.
        val pinned = garden.searchHits(about)
        val counts = linkedMapOf<String, Pair<SearchHit, Int>>()
        for (word in GardenPrompts.searchWords(asked)) {
            garden.search(word, PER_WORD).forEach { hit -> counts[hit.recordId] = hit to ((counts[hit.recordId]?.second ?: 0) + 1) }
        }
        val byWords = pinned + counts.values.sortedByDescending { it.second }.map { it.first }.filter { hit -> pinned.none { it.recordId == hit.recordId } }.take(MAX_RECORDS)
        val related = runCatching { meaning.related(asked, byWords.map { it.recordId }.toSet()) }.getOrDefault(emptyList())
        val chosen = byWords.take(MAX_RECORDS - related.size) + related
        val known = if (chosen.isEmpty()) emptyMap() else known()
        return chosen.mapNotNull { hit ->
            val kind = RecordKind.entries.firstOrNull { it.name == hit.kind } ?: return@mapNotNull null
            val words = kind.name.lowercase().replace('_', ' ').replaceFirstChar(Char::uppercaseChar)
            // What is known of it comes before its notes, which may be long and are cut first.
            CitedRecord(hit.recordId, kind, hit.title, listOfNotNull("$words: ${hit.title}", known[hit.recordId], hit.body).joinToString(". "))
        }
    }

    /** When each animal was seen, and what [details] says of other records. The answer goes on without what cannot be read. */
    private suspend fun known(): Map<String, String> {
        val seen = views.sightings.first().associate { it.sighting.id to "Seen ${DAY.format(it.sighting.seenAt.atZone(ZoneId.systemDefault()))}" }
        val other = try {
            details?.invoke()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            onError(error)
            null
        }
        return seen + other.orEmpty()
    }

    /** The zones, how many plants grow in each, how many sightings there are, and what the garden is doing now. */
    private suspend fun summary(): String {
        val zones = views.zones.first()
        val plants = views.plants.first().count { it.isGrowing }
        val sightings = views.sightings.first().size
        val zoneList = zones.joinToString(", ") { "${it.zone.name} with ${it.plants.size} plants" }
        // The summary still goes without what the garden is doing now, if that cannot be read.
        val current = try {
            pulse?.invoke()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            onError(error)
            null
        }
        val now = current?.let { GardenPrompts.pulse(it) }.orEmpty()
        return (listOf("${zones.size} zones ($zoneList), $plants plants growing and $sightings sightings of animals recorded.") + now).joinToString("\n")
    }

    /** A cut-out from the app's files, as JPEG, which the model reads; null if it has gone. */
    private suspend fun photo(path: String): ByteArray? = withContext(Dispatchers.IO) {
        val file = File(context.filesDir, path)
        val bitmap = if (file.isFile) BitmapFactory.decodeFile(file.path) else null
        bitmap?.let { ByteArrayOutputStream().also { out -> it.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out) }.toByteArray() }
    }

    private companion object {
        val DAY: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ENGLISH)
        const val MAX_HISTORY = 4
        const val MAX_RECORDS = 8
        const val PER_WORD = 20
        const val TOP_K = 40
        const val TOP_P = 0.9
        const val TEMPERATURE = 0.4
        const val JPEG_QUALITY = 90
    }
}
