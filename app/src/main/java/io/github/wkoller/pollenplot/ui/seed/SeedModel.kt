package io.github.wkoller.pollenplot.ui.seed

import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.wkoller.pollenplot.data.CalendarItem
import io.github.wkoller.pollenplot.data.CalendarViews
import io.github.wkoller.pollenplot.data.GardenRepository
import io.github.wkoller.pollenplot.data.PotRepository
import io.github.wkoller.pollenplot.data.WaterRepository
import io.github.wkoller.pollenplot.data.kb.KnowledgeRepository
import io.github.wkoller.pollenplot.domain.plants.KnowledgeBase
import io.github.wkoller.pollenplot.domain.seed.SeedCheck
import io.github.wkoller.pollenplot.domain.seed.SeedFollowUp
import io.github.wkoller.pollenplot.domain.seed.SeedFollowUps
import io.github.wkoller.pollenplot.domain.seed.SeedRead
import io.github.wkoller.pollenplot.seed.AnswerReceived
import io.github.wkoller.pollenplot.seed.PlantChoice
import io.github.wkoller.pollenplot.seed.RoundStart
import io.github.wkoller.pollenplot.seed.SeedBatch
import io.github.wkoller.pollenplot.seed.SeedChoices
import io.github.wkoller.pollenplot.seed.SeedReview
import io.github.wkoller.pollenplot.seed.SeedService
import io.github.wkoller.pollenplot.seed.SeedTarget
import io.github.wkoller.pollenplot.seed.ZoneChoice
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate

/** Where "Add from photos" is. */
sealed interface SeedStage {
    data object Loading : SeedStage

    /** No session yet: what it does, and a button to choose photos. */
    data object Intro : SeedStage

    /** The photos chosen are being numbered. */
    data object Preparing : SeedStage

    /** A round's photos and prompt to send, and its answer to paste. */
    data class Send(val round: Int) : SeedStage

    /** The models check the answers' plants, [done] of [total] parts of photos so far. */
    data class Checking(val done: Int, val total: Int) : SeedStage

    data class Review(val review: SeedReview) : SeedStage

    /** What an import added, the jobs it brings and what is left to finish. */
    data class Summary(val batch: SeedBatch) : SeedStage
}

/** A short message for the screen to show once. */
sealed interface SeedNote {
    data class Started(val unreadable: Int) : SeedNote
    data object Full : SeedNote
    data object Unreadable : SeedNote
    data class Answered(val round: Int, val problems: Int) : SeedNote
    data class Removed(val round: Int) : SeedNote
    data class Imported(val batch: SeedBatch) : SeedNote
    data object NoApp : SeedNote
}

/** What the summary lists for an import. */
data class SeedSummary(
    val zones: Int,
    val plants: Int,
    val others: Int,
    val coming: List<CalendarItem>,
    val followUps: List<SeedFollowUp>,
)

/**
 * Holds "Add from photos" while the user goes back and forth to Claude or Gemini: the stage, the answers' review and
 * what the user chose in it. The choices outlive a fresh check, so a round added later keeps what was already decided.
 */
class SeedModel(
    private val seed: SeedService,
    private val knowledge: KnowledgeRepository,
    private val garden: GardenRepository,
    private val water: WaterRepository,
    private val pots: PotRepository,
    private val calendar: CalendarViews,
    private val inbox: MutableStateFlow<String?>,
    private val clock: Clock,
) : ViewModel() {
    private val _stage = MutableStateFlow<SeedStage>(SeedStage.Loading)
    val stage: StateFlow<SeedStage> = _stage.asStateFlow()

    private val _choices = MutableStateFlow(SeedChoices.NONE)
    val choices: StateFlow<SeedChoices> = _choices.asStateFlow()

    private val _note = MutableStateFlow<SeedNote?>(null)
    val note: StateFlow<SeedNote?> = _note.asStateFlow()

    /** Why the last answer pasted could not be read, shown under the paste button until the next try. */
    private val _failure = MutableStateFlow<SeedRead.Reason?>(null)
    val failure: StateFlow<SeedRead.Reason?> = _failure.asStateFlow()

    private val _kb = MutableStateFlow<KnowledgeBase?>(null)
    val kb: StateFlow<KnowledgeBase?> = _kb.asStateFlow()

    /** The session as it is stored, for the rounds and how far the models have got. */
    val session = seed.store.session

    private var checking: Job? = null

    /** The review the choices were last made for, so what a later round adds can start ticked. */
    private var lastReview: SeedReview? = null

    init {
        viewModelScope.launch { _kb.value = knowledge.await() }
        viewModelScope.launch {
            val session = seed.open()
            val waiting = session?.rounds?.lastOrNull()?.takeIf { !it.answered && it.photos.isNotEmpty() }
            when {
                session == null -> _stage.value = SeedStage.Intro
                waiting != null -> _stage.value = SeedStage.Send(waiting.number)
                else -> check()
            }
            // An answer shared with Pollenplot from another app is taken as soon as the screen is open.
            inbox.filterNotNull().collect {
                // Taken and emptied at once, so an answer goes to one screen only.
                inbox.getAndUpdate { null }?.let { text -> receive(text, round = null) }
            }
        }
        // As the models finish looking at photos, the review takes in what they found.
        viewModelScope.launch {
            seed.store.session.map { it?.photos?.count { photo -> photo.done } }.distinctUntilChanged().collect {
                if (_stage.value is SeedStage.Review) check(quietly = true)
            }
        }
    }

    fun noteShown() {
        _note.value = null
    }

    /** Starts a round with the photos chosen, then shows what to send. */
    fun startRound(uris: List<Uri>) {
        if (uris.isEmpty()) return
        val before = _stage.value
        _stage.value = SeedStage.Preparing
        viewModelScope.launch {
            when (val result = seed.startRound(uris)) {
                is RoundStart.Started -> {
                    _stage.value = SeedStage.Send(result.round)
                    if (result.unreadable > 0) _note.value = SeedNote.Started(result.unreadable)
                }
                RoundStart.Full -> {
                    _stage.value = before
                    _note.value = SeedNote.Full
                }
                RoundStart.Unreadable -> {
                    _stage.value = before
                    _note.value = SeedNote.Unreadable
                }
            }
        }
    }

    suspend fun prompt(round: Int): String = seed.prompt(round)

    suspend fun sendIntent(round: Int, target: SeedTarget): Intent? = seed.sendIntent(round, target)

    /** The numbered copy of a photo, as it is sent. */
    fun shareFile(round: Int, number: Int): java.io.File = seed.store.shareFile(round, number)

    fun noApp() {
        _note.value = SeedNote.NoApp
    }

    /** Shows the round to send again, from the review. */
    fun send(round: Int) {
        _failure.value = null
        _stage.value = SeedStage.Send(round)
    }

    /** Back from sending a round: to the review when an answer is in, else out of the screen. */
    fun backFromSend(): Boolean {
        val answered = seed.store.session.value?.rounds?.any { it.answered } == true
        if (!answered) return false
        check()
        return true
    }

    /** Reads an answer pasted or shared for [round], or for the round it names. */
    fun receive(text: String, round: Int?) {
        viewModelScope.launch {
            when (val result = seed.receive(text, round)) {
                is AnswerReceived.Saved -> {
                    _failure.value = null
                    _note.value = SeedNote.Answered(result.round, result.problems)
                    check()
                }
                is AnswerReceived.Failed -> _failure.value = result.reason
            }
        }
    }

    fun clearFailure() {
        _failure.value = null
    }

    fun removeRound(round: Int) {
        viewModelScope.launch {
            seed.removeRound(round)
            _note.value = SeedNote.Removed(round)
            if (seed.store.read() == null) _stage.value = SeedStage.Intro else check(quietly = true)
        }
    }

    /**
     * Builds the review from the answers, with the models' checks. A first check shows its progress; a fresh one keeps
     * the review on screen while it runs.
     */
    fun check(quietly: Boolean = false) {
        checking?.cancel()
        checking = viewModelScope.launch {
            if (!quietly || _stage.value !is SeedStage.Review) _stage.value = SeedStage.Checking(0, 0)
            val review = seed.review { done, total -> if (_stage.value is SeedStage.Checking) _stage.value = SeedStage.Checking(done, total) }
            if (review == null) {
                _stage.value = SeedStage.Intro
                return@launch
            }
            _choices.update { chosen -> defaults(review, chosen) }
            _stage.value = SeedStage.Review(review)
        }
    }

    fun setZone(key: String, choice: ZoneChoice) = _choices.update { it.copy(zones = it.zones + (key to choice)) }

    fun setPlant(key: String, choice: PlantChoice) = _choices.update { it.copy(plants = it.plants + (key to choice)) }

    fun toggle(list: SeedList, index: Int, on: Boolean) = _choices.update { chosen ->
        fun Set<Int>.with() = if (on) this + index else this - index
        when (list) {
            SeedList.STRUCTURES -> chosen.copy(structures = chosen.structures.with())
            SeedList.WATERING -> chosen.copy(watering = chosen.watering.with())
            SeedList.WATER -> chosen.copy(waterFeatures = chosen.waterFeatures.with())
            SeedList.HOTELS -> chosen.copy(beeHotels = chosen.beeHotels.with())
            SeedList.ANIMALS -> chosen.copy(animals = chosen.animals.with())
        }
    }

    fun toggleFound(id: String, on: Boolean) = _choices.update { it.copy(alsoFound = if (on) it.alsoFound + id else it.alsoFound - id) }

    /**
     * Ticks or clears every record in [review] that can be added. A plant in doubt stays unticked for the user to look
     * at, as it starts, unless they have named it themselves. Gives how many plants were left so.
     */
    fun selectAll(review: SeedReview, on: Boolean): Int {
        val doubtful = review.plants.filterNot { SeedCheck.ticked(it.verdict, it.draft.plant.sure) }.map { it.key }.toSet()
        _choices.update { chosen -> chosen.all(review, on, doubtful) }
        return if (on) _choices.value.plants.values.count { !it.add } else 0
    }

    private fun SeedChoices.all(review: SeedReview, on: Boolean, doubtful: Set<String>): SeedChoices {
        val draft = review.draft
        return copy(
            zones = zones.mapValues { (key, c) ->
                val zone = draft.zones.firstOrNull { it.key == key }
                val canAdd = zone == null || zone.existing == null || zone.sun != null || zone.soil != null
                c.copy(add = on && canAdd)
            },
            plants = plants.mapValues { (key, c) -> c.copy(add = on && (c.edited || key !in doubtful)) },
            structures = if (on) draft.structures.indices.toSet() else emptySet(),
            watering = if (on) draft.watering.indices.toSet() else emptySet(),
            waterFeatures = if (on) draft.waterFeatures.indices.toSet() else emptySet(),
            beeHotels = if (on) draft.beeHotels.indices.toSet() else emptySet(),
            animals = if (on) draft.animals.indices.toSet() else emptySet(),
            alsoFound = if (on) review.alsoFound.map { it.id }.toSet() else emptySet(),
        )
    }

    /** Adds what was chosen, then shows the summary. */
    fun import() {
        val review = (_stage.value as? SeedStage.Review)?.review ?: return
        val chosen = _choices.value
        _stage.value = SeedStage.Checking(0, 0)
        viewModelScope.launch {
            val batch = seed.import(review, chosen)
            _stage.value = SeedStage.Summary(batch)
            _note.value = SeedNote.Imported(batch)
        }
    }

    /** Takes the import back and opens the review again. It may run after the screen has gone, so it takes no scope. */
    suspend fun undo(batch: SeedBatch) {
        seed.undo(batch)
        if (_stage.value is SeedStage.Summary) check()
    }

    /** Ends the session once the user is done with the summary, or stops it from the review. */
    fun end(then: () -> Unit) {
        viewModelScope.launch {
            seed.end()
            _choices.value = SeedChoices.NONE
            then()
        }
    }

    /** What the summary shows for [batch], kept up to date as the user finishes each thing. */
    fun summary(batch: SeedBatch): Flow<SeedSummary> {
        val until = LocalDate.now(clock).plusWeeks(4)
        val ids = (batch.zoneIds + batch.plantIds + batch.lineIds + batch.hotelIds).toSet()
        val records = combine(garden.zoneList, garden.plantList, water.lines, pots.pots, pots.events) { zones, plants, lines, potted, events ->
            val kb = knowledge.await()
            val added = plants.filter { it.id in batch.plantIds }
            SeedFollowUps.of(
                zones = zones.filter { it.id in batch.zoneIds },
                lines = lines.filter { it.id in batch.lineIds },
                pots = added.mapNotNull { plant -> potted[plant.id]?.let { plant to it } },
                events = events,
                plants = added,
                known = { plant -> plant.speciesName?.let { kb.species(it) ?: kb.taxon(it) } != null },
                plantTitle = { plant -> plant.customName ?: plant.speciesName?.let { kb.species(it)?.displayName } ?: plant.speciesName.orEmpty() },
            )
        }
        return combine(records, calendar.items(until)) { followUps, items ->
            SeedSummary(
                zones = batch.zoneIds.size,
                plants = batch.plantIds.size,
                others = batch.count - batch.zoneIds.size - batch.plantIds.size,
                coming = items.filter { it.target in ids }.take(MAX_COMING),
                followUps = followUps,
            )
        }
    }

    /** The choices a fresh review starts with, keeping what the user already chose for what is still there. */
    private fun defaults(review: SeedReview, chosen: SeedChoices): SeedChoices {
        val draft = review.draft
        val zones = draft.zones.associate { zone ->
            zone.key to (
                chosen.zones[zone.key] ?: ZoneChoice(
                    add = zone.existing == null || zone.sun != null || zone.soil != null,
                    name = zone.name,
                    kind = zone.kind,
                    sun = zone.sun,
                    soil = zone.soil,
                )
                )
        }
        val plants = review.plants.associate { plant ->
            val before = chosen.plants[plant.key]
            // A plant the user named or counted keeps their choice; otherwise it follows the latest answers.
            plant.key to (
                before?.takeIf { it.edited } ?: PlantChoice(
                    add = before?.add ?: SeedCheck.ticked(plant.verdict, plant.draft.plant.sure),
                    speciesName = plant.name.speciesName,
                    customName = plant.name.customName,
                    quantity = plant.draft.quantity,
                    zone = plant.draft.zone,
                )
                )
        }
        // What a later round adds to a list starts ticked; what the user unticked stays so.
        val last = lastReview
        fun keep(size: Int, before: Set<Int>, sizeBefore: Int?) = before.filter { it < size }.toSet() + ((sizeBefore ?: 0) until size)
        lastReview = review
        return SeedChoices(
            zones = zones,
            plants = plants,
            structures = keep(draft.structures.size, chosen.structures, last?.draft?.structures?.size),
            watering = keep(draft.watering.size, chosen.watering, last?.draft?.watering?.size),
            waterFeatures = keep(draft.waterFeatures.size, chosen.waterFeatures, last?.draft?.waterFeatures?.size),
            beeHotels = keep(draft.beeHotels.size, chosen.beeHotels, last?.draft?.beeHotels?.size),
            animals = keep(review.animals.size, chosen.animals, last?.animals?.size),
            alsoFound = chosen.alsoFound.filter { id -> review.alsoFound.any { it.id == id } }.toSet(),
        )
    }

    companion object {
        /** The summary lists at most this many jobs ahead. */
        private const val MAX_COMING = 12
    }
}

/** The review's lists that are chosen by their place in the list. */
enum class SeedList { STRUCTURES, WATERING, WATER, HOTELS, ANIMALS }
