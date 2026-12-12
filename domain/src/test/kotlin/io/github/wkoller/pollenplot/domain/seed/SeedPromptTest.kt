package io.github.wkoller.pollenplot.domain.seed

import io.github.wkoller.pollenplot.domain.garden.ZoneKind
import io.github.wkoller.pollenplot.domain.plants.AuState
import io.github.wkoller.pollenplot.domain.season.Hemisphere
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Month

class SeedPromptTest {
    private val first = SeedPromptContext(1, 1, 8, Hemisphere.SOUTHERN, AuState.QLD, Month.DECEMBER, SeedSummary(emptyList(), emptyList()))

    @Test
    fun `the first round's prompt names the photos, the place and the season, and asks for no care`() {
        val prompt = SeedPrompt.build(first)
        assertTrue(prompt.contains("photos 1 to 8"))
        assertTrue(prompt.contains("Queensland, Australia"))
        assertTrue("December is summer in the south", prompt.contains("December, which is summer"))
        assertTrue(prompt.contains("Do not give care advice, amounts of any product, or schedules."))
        assertFalse("Nothing is recorded yet", prompt.contains("Already recorded"))
        assertTrue(prompt.trimEnd().endsWith("```"))
    }

    @Test
    fun `the example in the prompt is an answer the reader accepts without a problem`() {
        val read = SeedParser.read(SeedPrompt.build(first)) as SeedRead.Read
        assertEquals(emptyList<SeedProblem>(), read.problems)
        assertEquals(1, read.answer.zones.size)
        assertEquals(1, read.answer.plants.size)
        assertEquals(1, read.answer.animals.size)
    }

    @Test
    fun `every allowed word the prompt lists is read back`() {
        val prompt = SeedPrompt.build(first)
        val words = mapOf(
            "Zone kind" to SeedWords.ZONE_KIND, "Sun" to SeedWords.SUN, "Soil" to SeedWords.SOIL, "Structure kind" to SeedWords.STRUCTURE,
            "Watering method" to SeedWords.WATER_METHOD, "Water feature kind" to SeedWords.WATER_KIND, "Pot material" to SeedWords.POT_MATERIAL,
            "Facing" to SeedWords.FACING,
        )
        words.forEach { (label, reader) ->
            val line = prompt.lines().single { it.startsWith("- $label: ") }
            line.removePrefix("- $label: ").split(", ").forEach { word -> assertTrue("$label: $word", reader.read(word) != null) }
        }
    }

    @Test
    fun `a later round's prompt numbers its photos on and lists what is recorded, with the next keys in its example`() {
        val summary = SeedSummary(
            listOf(SeedSummary.Zone("g1", "Lawn", ZoneKind.LAWN), SeedSummary.Zone("z1", "Front bed", ZoneKind.GARDEN_BED), SeedSummary.Zone("z2", "Veggie patch", ZoneKind.VEG_PATCH)),
            listOf(SeedSummary.Plant("p1", "Grevillea 'Robyn Gordon'", "z1", 3), SeedSummary.Plant("p7", "Basil", "z2", 2)),
        )
        val context = first.copy(round = 2, firstPhoto = 9, photoCount = 1, summary = summary)
        val prompt = SeedPrompt.build(context)
        assertTrue(prompt.contains("the attached photo 9 "))
        assertTrue(prompt.contains("This is round 2."))
        assertTrue(prompt.contains("- Zone g1: Lawn (lawn)"))
        assertTrue(prompt.contains("- Plant p1: Grevillea 'Robyn Gordon', 3 in zone z1"))
        assertTrue(prompt.contains("Give \"quantity\" as the total in the zone"))
        val example = SeedPrompt.example(context)
        assertTrue("A new zone takes the next key", example.contains("\"key\": \"z3\""))
        assertTrue("A new plant takes the next key", example.contains("\"key\": \"p8\""))
        assertTrue(example.contains("\"round\": 2"))
    }

    @Test
    fun `a garden with no state is described by its hemisphere`() {
        val prompt = SeedPrompt.build(first.copy(state = null, hemisphere = Hemisphere.NORTHERN, month = Month.JULY))
        assertTrue(prompt.contains("the northern hemisphere"))
        assertTrue(prompt.contains("July, which is summer"))
    }
}
