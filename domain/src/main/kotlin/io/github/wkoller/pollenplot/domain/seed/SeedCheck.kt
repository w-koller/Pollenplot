package io.github.wkoller.pollenplot.domain.seed

import io.github.wkoller.pollenplot.domain.id.BoxBp
import io.github.wkoller.pollenplot.domain.id.Candidate
import io.github.wkoller.pollenplot.domain.id.Confidence
import io.github.wkoller.pollenplot.domain.id.FoundMerge
import io.github.wkoller.pollenplot.domain.plants.KnowledgeBase

/** A plant Pollenplot's own models found in a photo of the session, with their suggestions. */
data class SeedFind(val id: String, val photo: Int, val box: BoxBp, val candidates: List<Candidate>)

/**
 * One place the assistant saw a plant: the plant's key, the photo, its box when given, and what it named it. [index]
 * tells apart two looks at one plant in one photo, such as three grevilleas in a row.
 */
data class SeedLook(val plantKey: String, val photo: Int, val box: BoxBp?, val name: ResolvedName, val scientific: String?, val index: Int = 0) {
    /** The keys the suggestions are compared by, as [FoundMerge.key] makes them. */
    val keys: Set<String> = listOfNotNull(name.speciesName, scientific).map(KnowledgeBase::normalise).toSet()
}

/**
 * Pairs the places the assistant saw each plant with the plants Pollenplot's models found in the same photo, so a
 * plant gets the models' cut-out and their check. Each find goes to one look at most.
 *
 * - A look with a box goes to the find whose box covers it, or that it covers, by [FoundMerge.INSIDE_SHARE] or more,
 *   the share at which two finds of one photo may be one plant. A find that also agrees on the name comes first.
 * - A look without a box goes to a find whose first [FoundMerge.LEADING] suggestions hold its name, else to one whose
 *   best suggestion is of its genus.
 */
object SeedMatch {
    fun pair(looks: List<SeedLook>, finds: List<SeedFind>): Map<SeedLook, SeedFind> {
        val paired = mutableMapOf<SeedLook, SeedFind>()
        val used = mutableSetOf<String>()
        for ((photo, inPhoto) in looks.groupBy { it.photo }) {
            val here = finds.filter { it.photo == photo }
            // Looks with boxes, the closest pairs first.
            val pairs = inPhoto.filter { it.box != null }.flatMap { look ->
                here.mapNotNull { find ->
                    val overlap = maxOf(look.box!!.coveredBy(find.box), find.box.coveredBy(look.box))
                    if (overlap < FoundMerge.INSIDE_SHARE) null else Triple(look, find, (if (agrees(look, find)) 1.0 else 0.0) + overlap)
                }
            }.sortedByDescending { it.third }
            for ((look, find) in pairs) {
                if (look in paired || find.id in used) continue
                paired[look] = find
                used += find.id
            }
            for (look in inPhoto.filter { it.box == null }) {
                val open = here.filter { it.id !in used }
                val find = open.filter { find -> find.candidates.take(FoundMerge.LEADING).any { FoundMerge.key(it) in look.keys } }
                    .maxByOrNull { it.candidates.first().scoreBp }
                    ?: open.firstOrNull { find -> look.name.genus != null && find.candidates.firstOrNull()?.genus.equals(look.name.genus, ignoreCase = true) }
                    ?: continue
                paired[look] = find
                used += find.id
            }
        }
        return paired
    }

    private fun agrees(look: SeedLook, find: SeedFind): Boolean = SeedCheck.of(look.name, look.scientific, find.candidates) == SeedVerdict.AGREES
}

/** What Pollenplot's models make of a name the assistant gave. */
enum class SeedVerdict {
    /** The models suggest the same plant too. */
    AGREES,

    /** The models are sure it is a plant of another genus. */
    DIFFERS,

    /** The models are not sure either way. */
    UNSURE,

    /** The models have not looked at it, as for a plant seen in no photo the models could look at. */
    NOT_CHECKED,
}

/**
 * The check of an assistant's name against the models' suggestions for the same part of a photo. The words for how sure
 * the models are come from [Confidence], so a "different plant" is only said when the models would say "Likely".
 */
object SeedCheck {
    fun of(name: ResolvedName, scientific: String?, candidates: List<Candidate>): SeedVerdict {
        if (candidates.isEmpty()) return SeedVerdict.NOT_CHECKED
        val keys = listOfNotNull(name.speciesName, scientific).map(KnowledgeBase::normalise).toSet()
        val top = candidates.first()
        val sameGenus = name.genus != null && top.genus.equals(name.genus, ignoreCase = true)
        return when {
            candidates.any { FoundMerge.key(it) in keys } -> SeedVerdict.AGREES
            name.genusOnly && sameGenus -> SeedVerdict.AGREES
            Confidence.of(top.scoreBp) == Confidence.HIGH && !sameGenus -> SeedVerdict.DIFFERS
            else -> SeedVerdict.UNSURE
        }
    }

    /** The best of a plant's checks across its photos: agreeing first, then a difference, which the user should see. */
    fun best(verdicts: Collection<SeedVerdict>): SeedVerdict = listOf(SeedVerdict.AGREES, SeedVerdict.DIFFERS, SeedVerdict.UNSURE).firstOrNull { it in verdicts }
        ?: SeedVerdict.NOT_CHECKED

    /**
     * Whether an entry starts ticked in the review: when the models agree, or when the assistant was sure of it ("high"
     * or "medium", or saying nothing) and the models do not say it is another plant. This is Pollenplot's choice.
     */
    fun ticked(verdict: SeedVerdict, sure: SeedSure?): Boolean = when (verdict) {
        SeedVerdict.AGREES -> true
        SeedVerdict.DIFFERS -> false
        else -> sure != SeedSure.LOW
    }
}
