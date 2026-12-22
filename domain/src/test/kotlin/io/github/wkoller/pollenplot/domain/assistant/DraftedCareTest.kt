package io.github.wkoller.pollenplot.domain.assistant

import io.github.wkoller.pollenplot.domain.plants.Soil
import io.github.wkoller.pollenplot.domain.plants.Sun
import io.github.wkoller.pollenplot.domain.plants.Toxicity
import io.github.wkoller.pollenplot.domain.plants.WaterNeed
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Month

class DraftedCareTest {
    @Test
    fun `a draft is read from the answer, around whatever the model wrapped it in`() {
        val answer = """
            Here is the care:
            ```json
            {"sun": ["full sun", "Part shade"], "water": "low", "drought": 3, "frost": 1, "soils": ["sand", "loam"],
             "flowering": ["aug", "sep", "October"], "height_m": [1, 2.5], "width_m": [1, 2], "native_to_australia": true,
             "toxic_to_pets": "severe", "note": "Prune lightly after flowering."}
            ```
        """.trimIndent()
        val draft = DraftedCare.parse(answer)!!
        assertEquals(listOf(Sun.FULL_SUN, Sun.PART_SHADE), draft.sun)
        assertEquals(WaterNeed.LOW, draft.water)
        assertEquals(3, draft.drought)
        assertEquals(listOf(Soil.SAND, Soil.LOAM), draft.soils)
        assertEquals(listOf(8, 9, 10), draft.flowering)
        assertEquals(true, Month.OCTOBER in draft.floweringMonths)
        assertEquals(listOf(1_000, 2_500), draft.heightMm)
        assertEquals(Toxicity.SEVERE, draft.toxicToPets)
        assertEquals("It keeps through storage", draft, DraftedCare.fromJson(draft.toJson()))
    }

    @Test
    fun `values outside the allowed ones are left out`() {
        val draft = DraftedCare.parse("""{"sun": ["dappled"], "water": "lots", "drought": 7, "height_m": [3, 1], "width_m": [0, 500], "note": "Water well."}""")!!
        assertEquals(emptyList<Sun>(), draft.sun)
        assertNull(draft.water)
        assertNull("A score runs from 0 to 3", draft.drought)
        assertEquals("Smallest first", emptyList<Int>(), draft.heightMm)
        assertEquals("No plant is 500 m wide", emptyList<Int>(), draft.widthMm)
        assertEquals("Water well.", draft.note)
    }

    @Test
    fun `a draft never promises a plant is safe for pets or says how much of a chemical to use`() {
        val draft = DraftedCare.parse("""{"water": "low", "toxic_to_pets": "none", "note": "Spray with a 2% neem oil solution."}""")!!
        assertNull(draft.toxicToPets)
        assertNull(draft.note)
        assertNull("A safety promise alone is no draft", DraftedCare.parse("""{"toxic_to_pets": "none"}"""))
        assertNull(DraftedCare.parse("""{"water": "low", "note": "The berries are edible."}""")!!.note)
        // One stored before these checks loses them when it is read.
        val stored = DraftedCare.fromJson("""{"water": "LOW", "toxicToPets": "NONE", "note": "Mix one teaspoon of neem oil in water."}""")
        assertEquals(DraftedCare(water = WaterNeed.LOW), stored)
    }

    @Test
    fun `an answer with nothing usable is no draft`() {
        assertNull(DraftedCare.parse("I don't know this plant."))
        assertNull(DraftedCare.parse("""{"colour": "green"}"""))
        assertNull(DraftedCare.parse("{not json}"))
    }
}
