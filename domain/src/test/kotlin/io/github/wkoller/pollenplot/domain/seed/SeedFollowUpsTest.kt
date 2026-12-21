package io.github.wkoller.pollenplot.domain.seed

import io.github.wkoller.pollenplot.domain.garden.GardenPlant
import io.github.wkoller.pollenplot.domain.garden.PlantEvent
import io.github.wkoller.pollenplot.domain.garden.PlantEventKind
import io.github.wkoller.pollenplot.domain.garden.PlantPot
import io.github.wkoller.pollenplot.domain.garden.Zone
import io.github.wkoller.pollenplot.domain.garden.ZoneKind
import io.github.wkoller.pollenplot.domain.garden.ZoneRect
import io.github.wkoller.pollenplot.domain.irrigation.WaterMethod
import io.github.wkoller.pollenplot.domain.irrigation.WateringLine
import io.github.wkoller.pollenplot.domain.plants.Soil
import io.github.wkoller.pollenplot.domain.plants.Sun
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class SeedFollowUpsTest {
    private val rect = ZoneRect(0, 0, 400, 300)

    @Test
    fun `each record lists what photos cannot show and the reminders need`() {
        val zones = listOf(
            Zone("bed", "Front bed", ZoneKind.GARDEN_BED, rect, sun = Sun.FULL_SUN),
            Zone("pots", "Patio pots", ZoneKind.POTS, rect),
            Zone("pond", "Pond", ZoneKind.POND, rect),
            Zone("done", "Lawn", ZoneKind.LAWN, rect, sun = Sun.FULL_SUN, soil = Soil.LOAM),
        )
        val lines = listOf(
            WateringLine("drip", "Veggie drip", WaterMethod.DRIP_LINE, setOf("bed"), null),
            WateringLine("hose", "Hose", WaterMethod.HOSE, setOf("pots"), null),
            WateringLine("measured", "Sprinkler", WaterMethod.SPRINKLER, setOf("done"), 400_000),
        )
        val lemon = GardenPlant("lemon", "Citrus limon", null, listOf("pots"))
        val basil = GardenPlant("basil", "Ocimum basilicum", null, listOf("pots"))
        val fern = GardenPlant("fern", null, "Fern", listOf("bed"))
        val followUps = SeedFollowUps.of(
            zones,
            lines,
            pots = listOf(lemon to PlantPot("pot1", "lemon"), basil to PlantPot("pot2", "basil")),
            events = listOf(PlantEvent("e1", "basil", PlantEventKind.REPOTTED, LocalDate.of(2026, 10, 1))),
            plants = listOf(lemon, basil, fern),
            known = { it.speciesName != null },
            plantTitle = { it.customName ?: it.speciesName.orEmpty() },
        )
        assertEquals(
            listOf(
                SeedFollowUp(SeedFollowUp.Kind.ZONE_SOIL, "bed", "Front bed"),
                SeedFollowUp(SeedFollowUp.Kind.ZONE_SUN, "pots", "Patio pots"),
                SeedFollowUp(SeedFollowUp.Kind.LINE_FLOW, "drip", "Veggie drip"),
                SeedFollowUp(SeedFollowUp.Kind.POT_MIX, "lemon", "Citrus limon"),
                SeedFollowUp(SeedFollowUp.Kind.PLANT_NAME, "fern", "Fern"),
            ),
            followUps,
        )
    }
}
