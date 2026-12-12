package io.github.wkoller.pollenplot.domain.seed

import io.github.wkoller.pollenplot.domain.bees.stingless.Facing
import io.github.wkoller.pollenplot.domain.garden.PotMaterial
import io.github.wkoller.pollenplot.domain.garden.StructureKind
import io.github.wkoller.pollenplot.domain.garden.WaterKind
import io.github.wkoller.pollenplot.domain.garden.ZoneKind
import io.github.wkoller.pollenplot.domain.id.BoxBp
import io.github.wkoller.pollenplot.domain.irrigation.WaterMethod
import io.github.wkoller.pollenplot.domain.plants.Soil
import io.github.wkoller.pollenplot.domain.plants.Sun

/*
 * An answer from Claude or Gemini to the prompt of "Add from photos", as Pollenplot reads it. The assistant looked at
 * photos of the garden that the user shared with it and said what it saw: zones, plants, what is built, watering,
 * water, bee hotels and animals. Nothing here is saved until the user has reviewed it.
 *
 * Measurements arrive in metres and are kept as whole centimetres or millimetres, as every record is stored.
 */

/** How sure the assistant said it was of a plant's name. */
enum class SeedSure { HIGH, MEDIUM, LOW }

/** What the assistant said one photo shows, so a photo it numbered wrongly is easy to spot. */
data class SeedPhotoNote(val number: Int, val shows: String)

/** One place a plant or animal was seen: a photo's number, and the part of it when the assistant gave one. */
data class SeedSeen(val photo: Int, val box: BoxBp?)

data class SeedZone(
    val key: String,
    val name: String?,
    val kind: ZoneKind?,
    val sun: Sun?,
    val soil: Soil?,
    /** East to west. */
    val widthCm: Int?,
    /** North to south. */
    val lengthCm: Int?,
    /** The zone's top-left corner seen from above with north at the top, from the yard's top-left corner. */
    val xCm: Int?,
    val yCm: Int?,
    val mulched: Boolean?,
    val rocksAndLogs: Boolean?,
    val denseShrubs: Boolean?,
    val notes: String,
)

data class SeedPlant(
    /** The assistant's key, so a later round can name the same plant; one is made up when it gave none. */
    val key: String,
    /** Whether [key] came from the assistant, which a later round may then name. */
    val keyGiven: Boolean,
    val zone: String?,
    val scientific: String?,
    val cultivar: String?,
    val common: String?,
    /** How many grow in the zone, counting every photo so far. */
    val quantity: Int?,
    val inPot: Boolean?,
    val potMaterial: PotMaterial?,
    val potDiameterMm: Int?,
    val sure: SeedSure?,
    val notes: String,
    val seen: List<SeedSeen>,
) {
    /** Whether the entry names the plant at all, rather than only adding photos to one named before. */
    val named: Boolean get() = scientific != null || common != null || cultivar != null
}

data class SeedStructure(val kind: StructureKind, val name: String?, val widthCm: Int?, val lengthCm: Int?, val xCm: Int?, val yCm: Int?)

data class SeedLine(val name: String?, val method: WaterMethod, val zones: List<String>)

data class SeedWater(val zone: String?, val kind: WaterKind)

data class SeedHotel(val zone: String?, val name: String?, val facing: Facing?)

data class SeedAnimal(val scientific: String?, val common: String?, val zone: String?, val seen: SeedSeen?)

/** Everything one answer held that could be read. */
data class SeedAnswer(
    val round: Int?,
    val photos: List<SeedPhotoNote> = emptyList(),
    val zones: List<SeedZone> = emptyList(),
    val plants: List<SeedPlant> = emptyList(),
    val structures: List<SeedStructure> = emptyList(),
    val watering: List<SeedLine> = emptyList(),
    val waterFeatures: List<SeedWater> = emptyList(),
    val beeHotels: List<SeedHotel> = emptyList(),
    val animals: List<SeedAnimal> = emptyList(),
    val notes: List<String> = emptyList(),
) {
    /** The photo numbers the answer refers to anywhere. */
    val photoNumbers: Set<Int>
        get() = (photos.map { it.number } + plants.flatMap { p -> p.seen.map { it.photo } } + animals.mapNotNull { it.seen?.photo }).toSet()

    val isEmpty: Boolean
        get() = zones.isEmpty() && plants.isEmpty() && structures.isEmpty() && watering.isEmpty() && waterFeatures.isEmpty() &&
            beeHotels.isEmpty() && animals.isEmpty()
}

/** Something in an answer that could not be read and was left out, with the list it was in and its place there. */
data class SeedProblem(val kind: Kind, val list: String, val index: Int, val detail: String = "") {
    enum class Kind {
        /** An entry that is not an object, or has nothing that names it. */
        UNREADABLE,

        /** A word that is not one of the allowed ones, such as a zone kind. */
        UNKNOWN_WORD,

        /** A box outside the photo, or with its sides the wrong way round. */
        BAD_BOX,

        /** More entries than an answer may hold; the rest were left out. */
        TOO_MANY,
    }
}

/** What reading an answer gave: the answer with the problems in it, or why nothing could be read. */
sealed interface SeedRead {
    data class Read(val answer: SeedAnswer, val problems: List<SeedProblem>) : SeedRead

    data class Failed(val reason: Reason) : SeedRead

    enum class Reason {
        /** There is no `pollenplot-seed` block in the text. */
        NO_BLOCK,

        /** The block is cut off before its end, as a long answer copied in part is. */
        CUT_OFF,

        /** The block is not JSON that can be read. */
        NOT_JSON,

        /** The block is from a later version of the format than this app reads. */
        NEWER_VERSION,

        /** The text is longer than an answer may be. */
        TOO_LARGE,

        /** The block holds nothing to add. */
        EMPTY,
    }
}
