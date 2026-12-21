package io.github.wkoller.pollenplot.seed

import io.github.wkoller.pollenplot.data.DetectionRecord
import io.github.wkoller.pollenplot.domain.garden.ZoneKind
import io.github.wkoller.pollenplot.domain.id.Candidate
import io.github.wkoller.pollenplot.domain.plants.Soil
import io.github.wkoller.pollenplot.domain.plants.Sun
import io.github.wkoller.pollenplot.domain.seed.DraftPlant
import io.github.wkoller.pollenplot.domain.seed.ResolvedAnimal
import io.github.wkoller.pollenplot.domain.seed.ResolvedName
import io.github.wkoller.pollenplot.domain.seed.SeedAnimal
import io.github.wkoller.pollenplot.domain.seed.SeedDraft
import io.github.wkoller.pollenplot.domain.seed.SeedProblem
import io.github.wkoller.pollenplot.domain.seed.SeedRead
import io.github.wkoller.pollenplot.domain.seed.SeedVerdict

/** A plant of the answers with what the models made of it, ready for the user to keep or leave out. */
data class ReviewPlant(
    val draft: DraftPlant,
    val name: ResolvedName,
    val verdict: SeedVerdict,
    /** What the models suggest instead, when they do not agree. */
    val suggestion: Candidate?,
    /** The finds in the photos that are this plant, the one with the best check first; it gives the plant's picture. */
    val finds: List<DetectionRecord>,
) {
    val key: String get() = draft.key
    val thumbnail: String? get() = finds.firstOrNull()?.thumbnail
    val flowering: Boolean get() = finds.any { it.flowering }
}

/** An animal of the answers, with the find made where the assistant pointed when it did. */
data class ReviewAnimal(val animal: SeedAnimal, val name: ResolvedAnimal, val find: DetectionRecord?)

/** A photo of the session: its number, the kept photo once looked at, and what the assistant said it shows. */
data class ReviewPhoto(val number: Int, val round: Int, val path: String?, val note: String?)

/** A round as the review lists it: its photos, and whether its answer is in and could be read. */
data class ReviewRound(val number: Int, val photos: List<Int>, val answered: Boolean, val failure: SeedRead.Reason?, val problems: List<SeedProblem>)

/** Everything the rounds' answers hold, checked against the models' finds, for the review. */
data class SeedReview(
    val draft: SeedDraft,
    val rounds: List<ReviewRound>,
    val photos: List<ReviewPhoto>,
    val plants: List<ReviewPlant>,
    val animals: List<ReviewAnimal>,
    /** Plants the models found in the photos that no answer named, which the user may add too. */
    val alsoFound: List<DetectionRecord>,
    /** How many photos the models have still to look at. */
    val photosWaiting: Int,
) {
    val isEmpty: Boolean get() = draft.zones.isEmpty() && plants.isEmpty() && draft.structures.isEmpty() && draft.watering.isEmpty() &&
        draft.waterFeatures.isEmpty() && draft.beeHotels.isEmpty() && animals.isEmpty()

    fun plant(key: String): ReviewPlant? = plants.firstOrNull { it.key == key }
}

/** What the user chose for a zone: whether to add it (or fill in what it lacks, for a zone the garden has) and its facts. */
data class ZoneChoice(val add: Boolean, val name: String, val kind: ZoneKind, val sun: Sun?, val soil: Soil?)

/**
 * What the user chose for a plant: whether to add it, its name, how many, and its zone. [edited] says the user named it
 * themselves, which is then recorded as their answer to the models' suggestions; a name of the assistant's that was let
 * stand is not, so its mistakes do not teach the models.
 */
data class PlantChoice(
    val add: Boolean,
    val speciesName: String?,
    val customName: String?,
    val quantity: Int,
    val zone: String?,
    val edited: Boolean = false,
)

/** Everything the user chose in the review. Lists are chosen by their place in the review's lists, finds by their ids. */
data class SeedChoices(
    val zones: Map<String, ZoneChoice>,
    val plants: Map<String, PlantChoice>,
    val structures: Set<Int>,
    val watering: Set<Int>,
    val waterFeatures: Set<Int>,
    val beeHotels: Set<Int>,
    val animals: Set<Int>,
    val alsoFound: Set<String>,
) {
    val count: Int
        get() = zones.values.count { it.add } + plants.values.count { it.add } + structures.size + watering.size + waterFeatures.size + beeHotels.size +
            animals.size + alsoFound.size

    companion object {
        val NONE = SeedChoices(emptyMap(), emptyMap(), emptySet(), emptySet(), emptySet(), emptySet(), emptySet(), emptySet())
    }
}

/** What an import made and changed, so it can be undone. */
data class SeedBatch(
    val zoneIds: List<String>,
    val structureIds: List<String>,
    val plantIds: List<String>,
    val detectionIds: List<String>,
    val sightingIds: List<String>,
    val lineIds: List<String>,
    val waterIds: List<String>,
    val hotelIds: List<String>,
    /** Zones the garden had whose sun or soil was filled in, as they were before. */
    val zonesBefore: List<io.github.wkoller.pollenplot.domain.garden.Zone>,
) {
    val count: Int get() = zoneIds.size + structureIds.size + plantIds.size + sightingIds.size + lineIds.size + waterIds.size + hotelIds.size
}
