package io.github.wkoller.pollenplot.domain.seed

import io.github.wkoller.pollenplot.domain.garden.ZoneKind
import io.github.wkoller.pollenplot.domain.plants.Soil
import io.github.wkoller.pollenplot.domain.plants.Sun
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SeedMergeTest {
    private fun answer(text: String): SeedAnswer = (SeedParser.read("```pollenplot-seed\n$text\n```") as SeedRead.Read).answer

    private val first = answer(
        """{"round": 1, "zones": [{"key": "z1", "name": "Front bed", "kind": "garden_bed", "sun": "part_shade"}, {"key": "z2", "name": "Veggie patch", "kind": "veg_patch"}],
            "plants": [{"key": "p1", "zone": "z1", "scientific": "Grevillea", "cultivar": "Robyn Gordon", "quantity": 3, "seen": [{"photo": 1}]},
                       {"key": "p2", "zone": "z2", "scientific": "Ocimum basilicum", "quantity": 2, "seen": [{"photo": 3}]}],
            "watering": [{"name": "Drip", "method": "drip_line", "zones": ["z2"]}]}""",
    )

    @Test
    fun `a later round names earlier plants by key, adding photos and giving the new total`() {
        val second = answer(
            """{"round": 2, "plants": [{"key": "p1", "quantity": 5, "seen": [{"photo": 11, "box": [0, 0, 500, 500]}]},
                {"key": "p3", "zone": "z1", "scientific": "Lomandra longifolia", "quantity": 4, "seen": [{"photo": 12}]}]}""",
        )
        val draft = SeedMerge.merge(listOf(SeedRound(1, first), SeedRound(2, second)))
        assertEquals(listOf("p1", "p2", "p3"), draft.plants.map { it.key })
        val grevillea = draft.plants.first()
        assertEquals("The later total replaces the earlier one", 5, grevillea.quantity)
        assertEquals(listOf(1, 11), grevillea.seen.map { it.photo })
        assertEquals("Robyn Gordon", grevillea.plant.cultivar)
        assertEquals("z1", draft.plants[2].zone)
    }

    @Test
    fun `a plant listed again without its key is the same plant, with the larger of the two totals`() {
        val second = answer("""{"round": 2, "zones": [{"key": "z1", "name": "Front bed"}], "plants": [{"zone": "z1", "scientific": "grevillea", "cultivar": "'Robyn Gordon'", "quantity": 2, "seen": [{"photo": 11}]}]}""")
        val draft = SeedMerge.merge(listOf(SeedRound(1, first), SeedRound(2, second)))
        assertEquals(2, draft.plants.size)
        assertEquals(3, draft.plants.first().quantity)
        assertEquals(listOf(1, 11), draft.plants.first().seen.map { it.photo })
    }

    @Test
    fun `a new chat that starts its keys again makes new entries, and its zones are found by name`() {
        val second = answer(
            """{"round": 2, "zones": [{"key": "z1", "name": "Back lawn", "kind": "lawn"}, {"key": "z2", "name": "front bed", "sun": "full_sun"}],
                "plants": [{"key": "p1", "zone": "z1", "scientific": "Cynodon dactylon", "quantity": 1}, {"key": "p2", "zone": "z2", "scientific": "Westringia fruticosa", "quantity": 4}]}""",
        )
        val draft = SeedMerge.merge(listOf(SeedRound(1, first), SeedRound(2, second)))
        assertEquals(listOf("z1", "z2", "z1-r2"), draft.zones.map { it.key })
        assertEquals("Back lawn", draft.zone("z1-r2")?.name)
        assertEquals("The later round's sun replaces the earlier one", Sun.FULL_SUN, draft.zone("z1")?.zone?.sun)
        assertEquals(listOf("p1", "p2", "p1-r2", "p2-r2"), draft.plants.map { it.key })
        assertEquals("The lawn grass goes in the new zone", "z1-r2", draft.plants[2].zone)
        assertEquals("The westringia goes in the front bed found by name", "z1", draft.plants[3].zone)
    }

    @Test
    fun `zones the garden has take plants and offer only the sun or soil they lack`() {
        val garden = listOf(GardenZoneRef("g1", "zone-1", "Courtyard", ZoneKind.POTS, Sun.FULL_SHADE, null))
        val round = answer(
            """{"zones": [{"key": "g1", "name": "Renamed", "kind": "lawn", "sun": "full_sun", "soil": "potting_mix"}],
                "plants": [{"key": "p1", "zone": "g1", "scientific": "Citrus limon", "quantity": 1}, {"key": "p2", "zone": "G1", "common": "Fern"}]}""",
        )
        val draft = SeedMerge.merge(listOf(SeedRound(1, round)), garden)
        val zone = draft.zones.single()
        assertEquals("zone-1", zone.existing?.zoneId)
        assertEquals("The garden's name and kind stay", "Courtyard", zone.name)
        assertEquals(ZoneKind.POTS, zone.kind)
        assertNull("The sun the user recorded stays", zone.sun)
        assertEquals("The soil the zone lacks is offered", Soil.POTTING_MIX, zone.soil)
        assertEquals(listOf("g1", "g1"), draft.plants.map { it.zone })
    }

    @Test
    fun `a plant may go in a garden zone the answer does not list`() {
        val garden = listOf(GardenZoneRef("g2", "zone-2", "Side path", ZoneKind.GARDEN_BED, null, null))
        val draft = SeedMerge.merge(listOf(SeedRound(1, answer("""{"plants": [{"key": "p1", "zone": "g2", "common": "Lavender"}]}"""))), garden)
        assertEquals("g2", draft.plants.single().zone)
        assertEquals("zone-2", draft.zone("g2")?.existing?.zoneId)
    }

    @Test
    fun `the summary lists the garden's zones and what the rounds hold, for the next prompt`() {
        val garden = listOf(GardenZoneRef("g1", "zone-1", "Courtyard", ZoneKind.POTS, null, null))
        val draft = SeedMerge.merge(listOf(SeedRound(1, first)), garden)
        val summary = SeedMerge.summary(draft, garden)
        assertEquals(listOf("g1", "z1", "z2"), summary.zones.map { it.key })
        assertEquals(SeedSummary.Plant("p1", "Grevillea 'Robyn Gordon'", "z1", 3), summary.plants.first())
    }

    @Test
    fun `lines, water, hotels and structures given twice are kept once, with zone keys followed`() {
        val second = answer(
            """{"round": 2, "zones": [{"key": "z9", "name": "Veggie patch"}], "watering": [{"name": "drip", "method": "drip_line", "zones": ["z9"]}],
                "structures": [{"kind": "shed", "name": "Shed"}, {"kind": "shed", "name": "Shed"}]}""",
        )
        val draft = SeedMerge.merge(listOf(SeedRound(1, first), SeedRound(2, second)))
        assertEquals(listOf("z2"), draft.watering.single().zones)
        assertEquals(1, draft.structures.size)
    }
}
