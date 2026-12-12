package io.github.wkoller.pollenplot.domain.seed

import io.github.wkoller.pollenplot.domain.garden.PlotLayout
import io.github.wkoller.pollenplot.domain.garden.ZoneRect
import io.github.wkoller.pollenplot.domain.plants.KnowledgeBase
import io.github.wkoller.pollenplot.domain.wildlife.FaunaBase
import io.github.wkoller.pollenplot.domain.wildlife.LifeGroup

/** How a name an assistant gave was found among the plants or animals Pollenplot knows. */
enum class NameMatch {
    /** A species with a record of its own, by its name or a synonym. */
    SPECIES,

    /** A plant the models can name, without a record of its own, which takes its genus's and family's facts. */
    TAXON,

    /** A genus Pollenplot knows, without the species. */
    GENUS,

    /** Nothing Pollenplot knows; it is kept under the name given. */
    NONE,
}

/**
 * A plant's name as it will be stored: the scientific name Pollenplot knows it by, when it knows it, and a name of the
 * user's for a cultivar or a plant it does not know. [genus] is what the check compares a genus-only name by.
 */
data class ResolvedName(
    val speciesName: String?,
    val customName: String?,
    val match: NameMatch,
    val genus: String?,
    /** Whether the assistant named only the genus, so the check compares genera. */
    val genusOnly: Boolean = false,
)

/** An animal's name as a sighting stores it, with the group it belongs to when Pollenplot knows it. */
data class ResolvedAnimal(val speciesName: String?, val label: String, val group: LifeGroup?)

/** Finds the names the assistant gave among the plants and animals Pollenplot knows, and places new zones on the Plot. */
object SeedResolver {
    fun plant(plant: SeedPlant, kb: KnowledgeBase): ResolvedName {
        val scientific = plant.scientific?.let(::withoutMarks)
        val binomial = scientific?.split(' ')?.filter { it.isNotBlank() }?.take(2)?.takeIf { it.size == 2 }?.joinToString(" ")
        val genus = scientific?.substringBefore(' ')?.takeIf { it.isNotBlank() }
        val species = sequenceOf(scientific, binomial).filterNotNull().firstNotNullOfOrNull(kb::species)
        val taxon = if (species == null) sequenceOf(scientific, binomial, plant.common).filterNotNull().firstNotNullOfOrNull(kb::taxon) else null
        val match = when {
            species != null -> NameMatch.SPECIES
            taxon != null -> NameMatch.TAXON
            genus != null && binomial == null && kb.isKnownGenus(genus) -> NameMatch.GENUS
            else -> NameMatch.NONE
        }
        val speciesName = species?.name ?: taxon?.name
        // A cultivar is kept as the plant's own name; so is the name of a plant Pollenplot does not know.
        val base = plant.common ?: species?.common?.firstOrNull() ?: taxon?.common ?: genus ?: scientific
        val custom = when {
            plant.cultivar != null -> listOfNotNull(base, "'${plant.cultivar}'").joinToString(" ")
            speciesName == null -> plant.common ?: scientific
            else -> null
        }
        return ResolvedName(speciesName, custom, match, species?.genus ?: taxon?.genus ?: genus, genusOnly = speciesName == null && binomial == null && genus != null)
    }

    fun animal(animal: SeedAnimal, fauna: FaunaBase): ResolvedAnimal {
        val common = animal.common?.let(KnowledgeBase::normalise)
        val known = sequenceOf(animal.scientific, animal.common).filterNotNull().firstNotNullOfOrNull(fauna::animal)
            ?: common?.let { name -> fauna.all.firstOrNull { known -> known.common.any { KnowledgeBase.normalise(it) == name } } }
        return ResolvedAnimal(known?.name ?: animal.scientific, known?.displayName ?: animal.common ?: animal.scientific.orEmpty(), known?.group)
    }

    /** A scientific name without the marks assistants add, such as "×" for a hybrid kept but "spp." taken out. */
    private fun withoutMarks(name: String): String =
        name.replace(Regex("\\b(spp?|sp)\\.?$", RegexOption.IGNORE_CASE), "").replace(Regex("\\s+"), " ").trim()

    /**
     * Where each new zone and structure goes on the Plot. The assistant's rough positions are used only for a garden
     * with nothing on its Plot yet, since they are measured from a corner the Plot does not know otherwise; a position
     * that would overlap something already placed is given up for the next clear spot, as a zone added by hand gets.
     */
    fun place(zones: List<DraftZone>, structures: List<SeedStructure>, taken: List<ZoneRect>): Placement {
        val usePositions = taken.isEmpty()
        val placed = taken.toMutableList()
        fun put(width: Int, height: Int, x: Int?, y: Int?): ZoneRect {
            val w = side(width)
            val h = side(height)
            val wanted = if (usePositions && x != null && y != null) ZoneRect(PlotLayout.snap(x), PlotLayout.snap(y), w, h) else null
            val rect = wanted?.takeIf { rect -> placed.none { it.overlaps(rect) } } ?: PlotLayout.placeNew(placed, w, h)
            placed += rect
            return rect
        }
        val zoneRects = zones.filter { it.existing == null }.associate { draft ->
            val zone = draft.zone
            draft.key to put(zone.widthCm ?: PlotLayout.DEFAULT_WIDTH_CM, zone.lengthCm ?: PlotLayout.DEFAULT_HEIGHT_CM, zone.xCm, zone.yCm)
        }
        val structureRects = structures.map { put(it.widthCm ?: it.kind.widthCm, it.lengthCm ?: it.kind.heightCm, it.xCm, it.yCm) }
        return Placement(zoneRects, structureRects)
    }

    private fun side(cm: Int): Int = PlotLayout.snap(cm).coerceAtLeast(PlotLayout.MIN_SIDE_CM)

    /** Each new zone's rectangle by its key, and each structure's in order. */
    data class Placement(val zones: Map<String, ZoneRect>, val structures: List<ZoneRect>)
}
