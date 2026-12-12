package io.github.wkoller.pollenplot.domain.seed

import io.github.wkoller.pollenplot.domain.garden.GardenPlant
import io.github.wkoller.pollenplot.domain.garden.PlantEvent
import io.github.wkoller.pollenplot.domain.garden.PlantPot
import io.github.wkoller.pollenplot.domain.garden.Zone
import io.github.wkoller.pollenplot.domain.garden.ZoneKind
import io.github.wkoller.pollenplot.domain.irrigation.WateringLine

/** Something the photos could not tell that Pollenplot needs for its reminders, with the record it is about. */
data class SeedFollowUp(val kind: Kind, val recordId: String, val title: String) {
    enum class Kind {
        /** A zone with no sun recorded, which watering and the plant suggestions read. */
        ZONE_SUN,

        /** A zone with no soil recorded, which watering reads. */
        ZONE_SOIL,

        /** A watering line with no flow measured, which the watering plan needs for how long to water. */
        LINE_FLOW,

        /** A pot with no day it last had fresh mix, which the flush and repot reminders count from. */
        POT_MIX,

        /** A plant Pollenplot has no record for, which gets no care facts until it is named. */
        PLANT_NAME,
    }
}

/**
 * What to finish after an import, for each record it made: the facts that photos cannot show but Pollenplot's own
 * rules need before they can remind the user, such as a watering line's flow.
 */
object SeedFollowUps {
    fun of(
        zones: List<Zone>,
        lines: List<WateringLine>,
        pots: List<Pair<GardenPlant, PlantPot>>,
        events: List<PlantEvent>,
        plants: List<GardenPlant>,
        known: (GardenPlant) -> Boolean,
        plantTitle: (GardenPlant) -> String,
    ): List<SeedFollowUp> = buildList {
        zones.forEach { zone ->
            // A pond's or a lawn's soil is no part of a plant's care, and the zone kinds that hold no plants need neither.
            if (zone.kind == ZoneKind.POND) return@forEach
            if (zone.sun == null) add(SeedFollowUp(SeedFollowUp.Kind.ZONE_SUN, zone.id, zone.name))
            if (zone.soil == null && zone.kind != ZoneKind.POTS) add(SeedFollowUp(SeedFollowUp.Kind.ZONE_SOIL, zone.id, zone.name))
        }
        lines.filter { !it.method.byHand && it.flowMlPerHour == null }.forEach { add(SeedFollowUp(SeedFollowUp.Kind.LINE_FLOW, it.id, it.name)) }
        val mixed = events.filter { it.kind.freshMix }.map { it.plantId }.toSet()
        pots.filter { (plant, _) -> plant.id !in mixed }.forEach { (plant, _) -> add(SeedFollowUp(SeedFollowUp.Kind.POT_MIX, plant.id, plantTitle(plant))) }
        plants.filter { !known(it) }.forEach { add(SeedFollowUp(SeedFollowUp.Kind.PLANT_NAME, it.id, plantTitle(it))) }
    }
}
