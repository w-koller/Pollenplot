package io.github.wkoller.pollenplot.seed

import androidx.room.withTransaction
import io.github.wkoller.pollenplot.data.GardenRepository
import io.github.wkoller.pollenplot.data.HabitatRepository
import io.github.wkoller.pollenplot.data.HotelRepository
import io.github.wkoller.pollenplot.data.PotRepository
import io.github.wkoller.pollenplot.data.WaterRepository
import io.github.wkoller.pollenplot.data.db.PollenplotDatabase
import io.github.wkoller.pollenplot.domain.garden.PlantPot
import io.github.wkoller.pollenplot.domain.garden.Structure
import io.github.wkoller.pollenplot.domain.garden.Zone
import io.github.wkoller.pollenplot.domain.hotels.BeeHotel
import io.github.wkoller.pollenplot.domain.irrigation.WaterMethod
import io.github.wkoller.pollenplot.domain.irrigation.WateringLine
import io.github.wkoller.pollenplot.domain.seed.SeedResolver
import io.github.wkoller.pollenplot.domain.wildlife.LifeGroup
import java.time.Clock
import java.util.UUID

/** The names a record gets when the assistant gave none, in the user's language. */
class SeedNames(val line: (WaterMethod) -> String, val hotel: String)

/**
 * Writes what the user chose in the review, all in one transaction, through the repositories every other screen
 * writes through, so the search index and links follow. Plants the models found in the photos become plants with their
 * cut-outs and the photos in their history; zones and structures are placed together on the Plot. The care, the
 * feeds, the pruning and the watering are then worked out by Pollenplot's own rules, as for any record.
 */
class SeedImporter(
    private val database: PollenplotDatabase,
    private val garden: GardenRepository,
    private val pots: PotRepository,
    private val water: WaterRepository,
    private val habitat: HabitatRepository,
    private val hotels: HotelRepository,
    private val names: SeedNames,
    private val clock: Clock,
) {
    suspend fun import(review: SeedReview, choices: SeedChoices, gardenKeys: Map<String, String>): SeedBatch = database.withTransaction {
        val draft = review.draft
        val newZones = draft.zones.filter { it.existing == null && choices.zones[it.key]?.add == true }
        val structures = draft.structures.filterIndexed { i, _ -> i in choices.structures }
        val (zones, built) = garden.addLayout { taken ->
            val placement = SeedResolver.place(newZones, structures, taken)
            val zones = newZones.map { zone ->
                val choice = choices.zones.getValue(zone.key)
                Zone(
                    UUID.randomUUID().toString(), choice.name.trim(), choice.kind, placement.zones.getValue(zone.key), choice.sun, choice.soil,
                    mulched = zone.zone.mulched == true, rocksAndLogs = zone.zone.rocksAndLogs == true, denseShrubs = zone.zone.denseShrubs == true,
                    notes = zone.zone.notes,
                )
            }
            zones to structures.mapIndexed { i, structure -> Structure(UUID.randomUUID().toString(), structure.name.orEmpty(), structure.kind, rect = placement.structures[i]) }
        }
        val zoneIds = newZones.map { it.key }.zip(zones.map { it.id }).toMap() +
            draft.zones.mapNotNull { zone -> zone.existing?.let { zone.key to it.zoneId } } + gardenKeys

        // A zone the garden has gets only the sun or soil it lacks, and only when the user kept the suggestion.
        val before = draft.zones.mapNotNull { zone ->
            val existing = zone.existing ?: return@mapNotNull null
            val choice = choices.zones[zone.key]?.takeIf { it.add } ?: return@mapNotNull null
            val old = garden.zone(existing.zoneId) ?: return@mapNotNull null
            val updated = old.copy(sun = old.sun ?: choice.sun, soil = old.soil ?: choice.soil)
            if (updated == old) return@mapNotNull null
            garden.updateZone(updated)
            old
        }

        val plantIds = mutableListOf<String>()
        val detectionIds = mutableListOf<String>()
        review.plants.forEach { plant ->
            val choice = choices.plants[plant.key]?.takeIf { it.add } ?: return@forEach
            val zoneId = choice.zone?.let(zoneIds::get)
            val zoneList = listOfNotNull(zoneId)
            val finds = plant.finds
            val added = if (finds.isNotEmpty()) {
                val first = finds.first()
                garden.confirmDetectionIn(first.id, choice.speciesName, choice.customName, zoneList, each = false, choice.quantity, first.flowering, recordChoice = choice.edited)
                    .also { added -> finds.drop(1).forEach { garden.attachDetection(it.id, added.id, it.flowering, recordChoice = choice.edited) } }
            } else {
                garden.addPlants(choice.speciesName, choice.customName, zoneList, each = false, choice.quantity).first()
            }
            detectionIds += finds.map { it.id }
            plantIds += added.id
            val notes = plant.draft.plant.notes.trim()
            if (notes.isNotEmpty()) garden.updatePlant(added.copy(notes = notes))
            val seen = plant.draft.plant
            if (seen.inPot == true || seen.potMaterial != null || seen.potDiameterMm != null) {
                pots.savePot(PlantPot(UUID.randomUUID().toString(), added.id, diameterMm = seen.potDiameterMm, material = seen.potMaterial))
            }
        }
        review.alsoFound.filter { it.id in choices.alsoFound }.forEach { find ->
            val top = find.candidates.firstOrNull()
            val plant = garden.confirmDetectionIn(
                find.id, top?.speciesName, if (top?.speciesName == null) top?.common ?: top?.label else null, emptyList(), each = false, flowering = find.flowering,
            )
            detectionIds += find.id
            plantIds += plant.id
        }

        val lineIds = draft.watering.filterIndexed { i, _ -> i in choices.watering }.map { line ->
            WateringLine(UUID.randomUUID().toString(), line.name ?: names.line(line.method), line.method, line.zones.mapNotNull(zoneIds::get).toSet(), null)
                .also { water.saveLine(it) }.id
        }
        val waterIds = draft.waterFeatures.filterIndexed { i, _ -> i in choices.waterFeatures }.mapNotNull { feature ->
            feature.zone?.let(zoneIds::get)?.let { habitat.addWater(it, feature.kind, "").id }
        }
        val hotelIds = draft.beeHotels.filterIndexed { i, _ -> i in choices.beeHotels }.map { hotel ->
            BeeHotel(UUID.randomUUID().toString(), hotel.name ?: names.hotel, hotel.zone?.let(zoneIds::get), hotel.facing, null, null, emptyList())
                .also { hotels.saveHotel(it) }.id
        }
        val sightingIds = review.animals.filterIndexed { i, _ -> i in choices.animals }.map { animal ->
            val zoneId = animal.animal.zone?.let(zoneIds::get)
            val group = animal.name.group ?: animal.find?.group ?: LifeGroup.OTHER
            val find = animal.find
            if (find != null) {
                detectionIds += find.id
                garden.confirmSighting(find.id, animal.name.speciesName, animal.name.label, group, zoneId, emptyList(), emptySet()).id
            } else {
                garden.recordSighting(animal.name.speciesName, animal.name.label, group, zoneId, emptyList(), emptySet(), 1, clock.instant(), "").id
            }
        }
        SeedBatch(zones.map { it.id }, built.map { it.id }, plantIds, detectionIds, sightingIds, lineIds, waterIds, hotelIds, before)
    }

    /** Takes an import back: every record it made is deleted, its finds wait again, and the zones it filled in are as they were. */
    suspend fun undo(batch: SeedBatch) = database.withTransaction {
        batch.plantIds.forEach { garden.deletePlant(it) }
        batch.sightingIds.forEach { garden.deleteSighting(it) }
        garden.unconfirm(batch.detectionIds)
        batch.lineIds.forEach { water.deleteLine(it) }
        batch.waterIds.forEach { habitat.deleteWater(it) }
        batch.hotelIds.forEach { hotels.deleteHotel(it) }
        batch.structureIds.forEach { garden.deleteStructure(it) }
        batch.zoneIds.forEach { garden.deleteZone(it) }
        batch.zonesBefore.forEach { garden.updateZone(it) }
    }
}
