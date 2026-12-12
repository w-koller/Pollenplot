package io.github.wkoller.pollenplot.domain.seed

import io.github.wkoller.pollenplot.domain.garden.ZoneKind
import io.github.wkoller.pollenplot.domain.plants.Soil
import io.github.wkoller.pollenplot.domain.plants.Sun

/** A zone the garden already has, which the prompt names by a `g` key so the assistant can put plants in it. */
data class GardenZoneRef(val key: String, val zoneId: String, val name: String, val kind: ZoneKind, val sun: Sun?, val soil: Soil?)

/** One round's answer: up to ten photos, one prompt and what the assistant said about them. */
data class SeedRound(val number: Int, val answer: SeedAnswer)

/**
 * A zone in the garden being built: a new one, or one the garden has ([existing]), whose sun and soil the answers may
 * fill in where the user has not.
 */
data class DraftZone(val key: String, val existing: GardenZoneRef?, val zone: SeedZone) {
    val name: String get() = existing?.name ?: zone.name ?: ""
    val kind: ZoneKind get() = existing?.kind ?: zone.kind ?: ZoneKind.GARDEN_BED

    /** The sun the answers offer for a zone the garden has with none recorded, or for a new zone. */
    val sun: Sun? get() = if (existing?.sun != null) null else zone.sun
    val soil: Soil? get() = if (existing?.soil != null) null else zone.soil
}

/** A plant in the garden being built, with every photo it was seen in across the rounds. */
data class DraftPlant(val key: String, val zone: String?, val plant: SeedPlant) {
    val seen: List<SeedSeen> get() = plant.seen
    val quantity: Int get() = plant.quantity ?: 1
}

/** Every round's answers as one garden, ready to be checked, resolved and reviewed. */
data class SeedDraft(
    val zones: List<DraftZone>,
    val plants: List<DraftPlant>,
    val structures: List<SeedStructure>,
    val watering: List<SeedLine>,
    val waterFeatures: List<SeedWater>,
    val beeHotels: List<SeedHotel>,
    val animals: List<SeedAnimal>,
    val notes: List<String>,
    /** What the assistant said each photo shows, by the photo's number. */
    val photoNotes: Map<Int, String>,
) {
    fun zone(key: String?): DraftZone? = key?.let { k -> zones.firstOrNull { it.key == k } }

    companion object {
        val EMPTY = SeedDraft(emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyMap())
    }
}

/**
 * Joins the rounds of one session into one garden. A later round names the zones and plants of the earlier ones by
 * their keys, which the next prompt lists (see [summary]), and gives each plant's count as the total so far, so a plant
 * seen again is not counted twice.
 *
 * - A zone or plant whose key was used before is the same one, unless the later entry gives another name: an assistant
 *   in a new chat may start its keys again from 1, so that entry becomes one of its own.
 * - A zone named as one before, or a plant with the same name in the same zone, is the same one too, which catches an
 *   assistant that forgot the keys. Two counts of a plant met this way are both totals, so the larger is kept.
 * - A later round's values replace the earlier ones it gives, and its photos of a plant are added to the earlier ones.
 * - Zones the garden already has keep their name and kind; the answers can only offer the sun or soil they lack.
 *
 * Which entries count as the same is Pollenplot's choice.
 */
object SeedMerge {
    fun merge(rounds: List<SeedRound>, garden: List<GardenZoneRef> = emptyList()): SeedDraft {
        val zones = LinkedHashMap<String, DraftZone>()
        val plants = LinkedHashMap<String, DraftPlant>()
        val structures = LinkedHashMap<String, SeedStructure>()
        val lines = LinkedHashMap<String, SeedLine>()
        val water = LinkedHashMap<String, SeedWater>()
        val hotels = LinkedHashMap<String, SeedHotel>()
        val animals = LinkedHashMap<String, SeedAnimal>()
        val notes = LinkedHashSet<String>()
        val photoNotes = sortedMapOf<Int, String>()
        val gardenByKey = garden.associateBy { it.key.lowercase() }

        for (round in rounds.sortedBy { it.number }) {
            val answer = round.answer
            // What this round's zone keys stand for among the zones merged so far.
            val zoneKeys = mutableMapOf<String, String>()
            answer.zones.forEach { zone ->
                val ref = gardenByKey[zone.key]
                val key = when {
                    ref != null -> ref.key.lowercase()
                    zones[zone.key]?.let { sameName(it.zone.name, zone.name) } == true -> zone.key
                    else -> zones.values.firstOrNull { it.existing == null && zone.name != null && norm(it.zone.name) == norm(zone.name) }?.key
                        ?: garden.firstOrNull { zone.name != null && norm(it.name) == norm(zone.name) }?.key?.lowercase()
                        ?: unique(zone.key, zones.keys, round.number)
                }
                zoneKeys[zone.key] = key
                val before = zones[key]
                val existing = before?.existing ?: gardenByKey[key]
                zones[key] = DraftZone(key, existing, before?.zone?.let { joinZone(it, zone) } ?: zone.copy(key = key))
            }
            fun zoneOf(answerKey: String?): String? = answerKey?.let { k ->
                zoneKeys[k] ?: k.takeIf { it in zones } ?: gardenByKey[k]?.let { ref ->
                    zones.getOrPut(ref.key.lowercase()) { DraftZone(ref.key.lowercase(), ref, emptyZone(ref.key.lowercase())) }.key
                }
            }

            // What this round's plant keys stand for, so a key given twice in one answer is one plant.
            val plantKeys = mutableMapOf<String, String>()
            answer.plants.forEach { plant ->
                val zone = zoneOf(plant.zone)
                val byKey = plantKeys[plant.key] ?: plant.key.takeIf { plant.keyGiven && plants[it]?.let { before -> !plant.named || sameName(before.plant, plant) } == true }
                val byName = if (byKey == null && plant.named) plants.values.firstOrNull { it.zone == zone && sameName(it.plant, plant) }?.key else null
                val before = (byKey ?: byName)?.let(plants::get)
                if (before == null) {
                    if (!plant.named) return@forEach
                    val key = unique(plant.key, plants.keys, round.number)
                    plantKeys[plant.key] = key
                    plants[key] = DraftPlant(key, zone, plant.copy(key = key, zone = zone))
                } else {
                    plantKeys[plant.key] = before.key
                    val quantity = when {
                        byKey != null -> plant.quantity ?: before.plant.quantity
                        else -> listOfNotNull(before.plant.quantity, plant.quantity).maxOrNull()
                    }
                    val joined = joinPlant(before.plant, plant).copy(key = before.key, zone = zone ?: before.zone, quantity = quantity)
                    plants[before.key] = DraftPlant(before.key, zone ?: before.zone, joined)
                }
            }

            answer.structures.forEach { structures[it.kind.name + "|" + norm(it.name)] = it }
            answer.watering.forEach { line ->
                val remapped = line.copy(zones = line.zones.mapNotNull(::zoneOf).distinct())
                lines[norm(line.name).ifEmpty { line.method.name + "|" + remapped.zones.sorted().joinToString(",") }] = remapped
            }
            answer.waterFeatures.forEach { feature ->
                val remapped = feature.copy(zone = zoneOf(feature.zone))
                water[remapped.zone + "|" + feature.kind.name] = remapped
            }
            answer.beeHotels.forEach { hotel ->
                val remapped = hotel.copy(zone = zoneOf(hotel.zone))
                hotels[remapped.zone + "|" + norm(hotel.name)] = remapped
            }
            answer.animals.forEach { animal ->
                val key = norm(animal.scientific ?: animal.common)
                val before = animals[key]
                val remapped = animal.copy(zone = zoneOf(animal.zone))
                // The first photo with a box keeps its place, since only one is needed for the cut-out.
                animals[key] = if (before?.seen?.box != null) before else remapped
            }
            notes += answer.notes
            answer.photos.forEach { photoNotes[it.number] = it.shows }
        }
        return SeedDraft(
            zones.values.toList(), plants.values.toList(), structures.values.toList(), lines.values.toList(), water.values.toList(),
            hotels.values.toList(), animals.values.toList(), notes.toList(), photoNotes,
        )
    }

    /**
     * What the session holds so far, for the next round's prompt: each zone's key, name and kind, and each plant's
     * key, name, zone and count, so the assistant can name them again rather than add them twice.
     */
    fun summary(draft: SeedDraft, garden: List<GardenZoneRef>): SeedSummary {
        val inDraft = draft.zones.map { it.key }.toSet()
        val zones = garden.filter { it.key.lowercase() !in inDraft }.map { SeedSummary.Zone(it.key.lowercase(), it.name, it.kind) } +
            draft.zones.map { SeedSummary.Zone(it.key, it.name, it.kind) }
        val plants = draft.plants.map { plant ->
            val name = listOfNotNull(plant.plant.scientific, plant.plant.cultivar?.let { "'$it'" }).joinToString(" ").ifEmpty { plant.plant.common.orEmpty() }
            SeedSummary.Plant(plant.key, name, plant.zone, plant.quantity)
        }
        return SeedSummary(zones, plants)
    }

    private fun joinZone(a: SeedZone, b: SeedZone) = a.copy(
        name = b.name ?: a.name, kind = b.kind ?: a.kind, sun = b.sun ?: a.sun, soil = b.soil ?: a.soil, widthCm = b.widthCm ?: a.widthCm,
        lengthCm = b.lengthCm ?: a.lengthCm, xCm = b.xCm ?: a.xCm, yCm = b.yCm ?: a.yCm, mulched = b.mulched ?: a.mulched,
        rocksAndLogs = b.rocksAndLogs ?: a.rocksAndLogs, denseShrubs = b.denseShrubs ?: a.denseShrubs,
        notes = listOf(a.notes, b.notes).filter { it.isNotBlank() }.distinct().joinToString("\n"),
    )

    private fun joinPlant(a: SeedPlant, b: SeedPlant) = a.copy(
        keyGiven = a.keyGiven || b.keyGiven, scientific = b.scientific ?: a.scientific, cultivar = b.cultivar ?: a.cultivar, common = b.common ?: a.common,
        inPot = b.inPot ?: a.inPot, potMaterial = b.potMaterial ?: a.potMaterial, potDiameterMm = b.potDiameterMm ?: a.potDiameterMm,
        sure = b.sure ?: a.sure, notes = listOf(a.notes, b.notes).filter { it.isNotBlank() }.distinct().joinToString("\n"),
        seen = (a.seen + b.seen).distinct(),
    )

    private fun emptyZone(key: String) = SeedZone(key, null, null, null, null, null, null, null, null, null, null, null, "")

    /** Whether two names say the same thing, where a name left out says nothing against it. */
    private fun sameName(a: String?, b: String?): Boolean = a == null || b == null || norm(a) == norm(b)

    private fun sameName(a: SeedPlant, b: SeedPlant): Boolean = nameKey(a) == nameKey(b)

    /** A plant's name as it is compared: its scientific name and cultivar, else its common name. */
    fun nameKey(plant: SeedPlant): String =
        norm(listOfNotNull(plant.scientific, plant.cultivar).joinToString(" ")).ifEmpty { norm(plant.common) }

    private fun norm(text: String?): String = text.orEmpty().lowercase().replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim()

    /** [key], or when it is taken by an entry it is not, the same key marked with its round. */
    private fun unique(key: String, taken: Set<String>, round: Int): String {
        if (key !in taken) return key
        var candidate = "$key-r$round"
        var n = 2
        while (candidate in taken) candidate = "$key-r$round-${n++}"
        return candidate
    }
}

/** What a session holds so far, as the next round's prompt lists it. */
data class SeedSummary(val zones: List<Zone>, val plants: List<Plant>) {
    data class Zone(val key: String, val name: String, val kind: ZoneKind)

    data class Plant(val key: String, val name: String, val zone: String?, val count: Int)

    val isEmpty: Boolean get() = zones.isEmpty() && plants.isEmpty()
}
