package io.github.wkoller.pollenplot.domain.assistant

import java.time.LocalDate
import io.github.wkoller.pollenplot.domain.season.Season
import io.github.wkoller.pollenplot.domain.semantic.SearchKind
import io.github.wkoller.pollenplot.domain.plants.AuState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GardenPromptsTest {
    private val records = listOf(
        CitedRecord("p1", RecordKind.PLANT, "Mum's lemon", "Plant: Mum's lemon, Citrus × limon, in Back Citrus Patch"),
        CitedRecord("z1", RecordKind.ZONE, "Hive Corner", "Zone: Hive Corner, part shade"),
        CitedRecord("s1", RecordKind.SIGHTING, "Noisy miner", "Sighting: Noisy miner feeding on Rosemary"),
    )

    @Test
    fun `garden records are numbered and the answer's citations point back at them`() {
        val prompt = GardenPrompts.garden("4 zones and 16 plants", records, "What feeds on the rosemary?")
        assertTrue(prompt, prompt.startsWith("The garden: 4 zones and 16 plants"))
        assertTrue(prompt, "[3] Sighting: Noisy miner feeding on Rosemary" in prompt)
        val cited = GardenPrompts.citations("Noisy miners feed on it [3], near the hive corner [2][3]. See also [9].", records)
        assertEquals("In the order first cited, each once, and nothing for a number with no record", listOf("s1", "z1"), cited.map { it.id })
    }

    @Test
    fun `a prompt keeps within the model's window however much was recorded`() {
        val long = "looked through the hive and saw eggs ".repeat(500)
        val many = (1..8).map { CitedRecord("h$it", RecordKind.HIVE, "Hive $it", "Hive: Hive $it. $long") }
        val prompt = GardenPrompts.garden((1..200).joinToString("\n") { "Zone $it has many plants growing in it" }, many, "When was Hive 8 inspected? $long", List(200) { "A fact about something" })
        assertTrue("${prompt.length}", prompt.length <= GardenPrompts.PROMPT_CHARS)
        assertTrue("Every record is still there", (1..8).all { "[$it] Hive: Hive $it." in prompt })
        assertTrue("And so is the question", "Question: When was Hive 8 inspected?" in prompt)
        assertTrue(GardenPrompts.about(List(500) { "A fact about something" }, long).length <= GardenPrompts.PROMPT_CHARS)
        assertEquals("A short one is left alone", "Hive 1", GardenPrompts.clip("Hive 1", 300))
        assertEquals("Hive…", GardenPrompts.clip("Hive number one", 8))
    }

    @Test
    fun `earlier answers lose their old record numbers, and the oldest go first when there is no room`() {
        val earlier = listOf("What flowers?" to "The rosemary [2] and the lavender [3, 4].", "Which bees?" to "Blue-banded bees [1].")
        assertEquals(listOf("What flowers?" to "The rosemary and the lavender.", "Which bees?" to "Blue-banded bees."), GardenPrompts.history(earlier, 1_000))
        assertEquals(listOf("Which bees?"), GardenPrompts.history(earlier, GardenPrompts.PROMPT_CHARS - 40).map { it.first })
        assertTrue(GardenPrompts.history(earlier, GardenPrompts.PROMPT_CHARS).isEmpty())
    }

    @Test
    fun `a question that leans on the one before it is told from one that does not`() {
        listOf("When does it flower?", "Do bees like them?", "What about that one?").forEach { assertTrue(it, GardenPrompts.refersBack(it)) }
        listOf("When does the lemon flower?", "How is my compost?").forEach { assertEquals(it, false, GardenPrompts.refersBack(it)) }
    }

    @Test
    fun `every kind of record the search finds can be cited`() =
        assertEquals(SearchKind.entries.map { it.name }.toSet(), RecordKind.entries.map { it.name }.toSet())

    @Test
    fun `the jobs due are in what the garden is doing now`() {
        val pulse = GardenPulse(LocalDate.of(2026, 10, 28), Season.SPRING, jobs = listOf("water Veg Patch", "turn the compost in Big bin"))
        assertTrue("Jobs due now: water Veg Patch; turn the compost in Big bin." in GardenPrompts.pulse(pulse))
        assertTrue("No jobs are due in the garden today." in GardenPrompts.pulse(pulse.copy(jobs = emptyList())))
    }

    @Test
    fun `a question is searched by its own words`() {
        assertEquals(listOf("feeds", "rosemary"), GardenPrompts.searchWords("What feeds on the rosemary in my garden?"))
        assertEquals(listOf("frogs", "pond"), GardenPrompts.searchWords("Have I seen frogs near the pond?"))
    }

    @Test
    fun `the second opinion is a number, or none of them`() {
        assertEquals(1, GardenPrompts.choice("2", 5))
        assertEquals(0, GardenPrompts.choice("It is 1. Callistemon", 5))
        assertNull("0 means none of them", GardenPrompts.choice("0", 5))
        assertNull(GardenPrompts.choice("I am not sure", 5))
        assertNull(GardenPrompts.choice("7", 5))
    }

    @Test
    fun `every state has a rescue service with its official page`() {
        AuState.entries.forEach { state ->
            val contact = WildlifeRescue.forState(state)!!
            assertTrue(contact.source, contact.source.startsWith("https://"))
            assertTrue("Only the Northern Territory lists groups by town instead of a number", contact.phone != null || state == AuState.NT)
        }
        assertNull(WildlifeRescue.forState(null))
    }

    @Test
    fun `the rules keep the model away from doses, eating and weed status`() {
        listOf("label", "safe to eat", "weed").forEach { assertTrue(it, it in GardenPrompts.SYSTEM) }
    }
}
