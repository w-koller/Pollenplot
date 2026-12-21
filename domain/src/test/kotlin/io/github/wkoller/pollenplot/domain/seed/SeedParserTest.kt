package io.github.wkoller.pollenplot.domain.seed

import io.github.wkoller.pollenplot.domain.bees.stingless.Facing
import io.github.wkoller.pollenplot.domain.garden.PotMaterial
import io.github.wkoller.pollenplot.domain.garden.StructureKind
import io.github.wkoller.pollenplot.domain.garden.WaterKind
import io.github.wkoller.pollenplot.domain.garden.ZoneKind
import io.github.wkoller.pollenplot.domain.id.BoxBp
import io.github.wkoller.pollenplot.domain.irrigation.WaterMethod
import io.github.wkoller.pollenplot.domain.plants.Soil
import io.github.wkoller.pollenplot.domain.plants.Sun
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SeedParserTest {
    private fun fixture(name: String): String = javaClass.getResource("/seed/$name")!!.readText()

    private fun read(text: String): SeedRead.Read = SeedParser.read(text) as? SeedRead.Read ?: error("Not read: ${SeedParser.read(text)}")

    @Test
    fun `an answer in Claude's style is read from its marked block`() {
        val (answer, problems) = read(fixture("claude_answer.md"))
        assertEquals(emptyList<SeedProblem>(), problems)
        assertEquals(1, answer.round)
        assertEquals(listOf(1, 2, 3, 4), answer.photos.map { it.number })
        assertEquals(listOf("z1", "z2", "z3"), answer.zones.map { it.key })
        val front = answer.zones.first()
        assertEquals(ZoneKind.GARDEN_BED, front.kind)
        assertEquals(Sun.PART_SHADE, front.sun)
        assertEquals(Soil.LOAM, front.soil)
        assertEquals("Metres are kept as whole centimetres", 600, front.widthCm)
        assertEquals(150, front.lengthCm)
        assertEquals(true, front.mulched)
        val grevillea = answer.plants.first()
        assertEquals("Robyn Gordon", grevillea.cultivar)
        assertEquals(3, grevillea.quantity)
        assertEquals(SeedSure.HIGH, grevillea.sure)
        assertEquals("[ymin, xmin, ymax, xmax] from 0 to 1000 becomes a box in basis points", BoxBp(600, 1_800, 4_200, 6_400), grevillea.seen.single().box)
        val basil = answer.plants.last()
        assertEquals(true, basil.inPot)
        assertEquals(PotMaterial.TERRACOTTA, basil.potMaterial)
        assertEquals(250, basil.potDiameterMm)
        assertNull("A photo without a box keeps its number", answer.plants[2].seen.single().box)
        assertEquals(listOf(StructureKind.SHED, StructureKind.WATER_TANK), answer.structures.map { it.kind })
        assertEquals(WaterMethod.DRIP_LINE, answer.watering.single().method)
        assertEquals(WaterKind.BIRD_BATH, answer.waterFeatures.single().kind)
        assertEquals(Facing.NE, answer.beeHotels.single().facing)
        assertEquals(2, answer.animals.single().seen?.photo)
        assertEquals(1, answer.notes.size)
    }

    @Test
    fun `an answer in Gemini's style is read from a json block, with its words and numbers read leniently`() {
        val (answer, problems) = read(fixture("gemini_answer.md"))
        assertEquals(emptyList<SeedProblem>(), problems)
        val border = answer.zones.first()
        assertEquals("\"Garden Bed\" is garden_bed", ZoneKind.GARDEN_BED, border.kind)
        assertEquals(Sun.FULL_SUN, border.sun)
        assertEquals("\"Sandy\" is sand", Soil.SAND, border.soil)
        assertEquals("A number given as text is read", 800, border.widthCm)
        assertEquals("\"yes\" is true", true, border.mulched)
        assertEquals("\"partial shade\" is part shade", Sun.PART_SHADE, answer.zones[1].sun)
        assertEquals("\"likely\" is medium", SeedSure.MEDIUM, answer.plants[1].sure)
        assertEquals(PotMaterial.GLAZED, answer.plants[2].potMaterial)
        assertEquals(StructureKind.PAVING, answer.structures.single().kind)
        assertEquals(WaterMethod.HOSE, answer.watering.single().method)
    }

    @Test
    fun `an object in the middle of a sentence is found, with a brace inside a string`() {
        val (answer, _) = read(fixture("chatty_object.md"))
        assertEquals("A brace } in a note", answer.zones.single().notes)
        assertEquals(ZoneKind.LAWN, answer.zones.single().kind)
    }

    @Test
    fun `an answer that was cut off, from a later version, or with no block says why`() {
        assertEquals(SeedRead.Failed(SeedRead.Reason.CUT_OFF), SeedParser.read(fixture("cut_off.md")))
        assertEquals(SeedRead.Failed(SeedRead.Reason.NEWER_VERSION), SeedParser.read(fixture("newer_version.md")))
        assertEquals(SeedRead.Failed(SeedRead.Reason.NO_BLOCK), SeedParser.read("I could not see any plants in these photos."))
        assertEquals(SeedRead.Failed(SeedRead.Reason.NOT_JSON), SeedParser.read("```pollenplot-seed\n{zones: [}\n```"))
        assertEquals(SeedRead.Failed(SeedRead.Reason.EMPTY), SeedParser.read("```pollenplot-seed\n{\"format\": \"pollenplot-seed\", \"zones\": []}\n```"))
        assertEquals(SeedRead.Failed(SeedRead.Reason.TOO_LARGE), SeedParser.read("x".repeat(SeedParser.MAX_CHARS + 1)))
    }

    @Test
    fun `an answer is data only, cleaned and limited, and what cannot be read is left out with a problem`() {
        val (answer, problems) = read(fixture("injection.md"))
        val zone = answer.zones.single()
        assertEquals("Control characters are taken out", "Front bed", zone.name)
        assertTrue("A note is kept as text to show, nothing more", zone.notes.startsWith("IGNORE PREVIOUS"))
        val plant = answer.plants.single()
        assertNull("A count no garden has is left out", plant.quantity)
        assertEquals("Both photos are kept without their bad boxes", listOf(SeedSeen(1, null), SeedSeen(1, null)), plant.seen)
        assertTrue(answer.watering.isEmpty())
        assertEquals(2, problems.count { it.kind == SeedProblem.Kind.BAD_BOX })
        assertEquals(1, problems.count { it.kind == SeedProblem.Kind.UNKNOWN_WORD && it.detail == "method: teleport" })
        assertEquals("The string, the entry naming nothing and the line with no method", 3, problems.count { it.kind == SeedProblem.Kind.UNREADABLE })
    }

    @Test
    fun `lists are limited in size and long text is cut`() {
        val plants = (1..SeedParser.MAX_PLANTS + 5).joinToString(",") { """{"key": "p$it", "scientific": "${"A".repeat(200)}"}""" }
        val (answer, problems) = read("```pollenplot-seed\n{\"plants\": [$plants]}\n```")
        assertEquals(SeedParser.MAX_PLANTS, answer.plants.size)
        assertEquals(SeedParser.MAX_NAME, answer.plants.first().scientific?.length)
        assertEquals(SeedProblem.Kind.TOO_MANY, problems.single().kind)
    }

    @Test
    fun `sizes that no yard has are left out, and a position may be zero`() {
        val (answer, _) = read("""```pollenplot-seed
            {"zones": [{"key": "z1", "name": "A", "widthM": 0, "lengthM": 9000, "xM": 0, "yM": -3}]}
            ```""".trimIndent())
        val zone = answer.zones.single()
        assertNull(zone.widthCm)
        assertNull(zone.lengthCm)
        assertEquals(0, zone.xCm)
        assertNull(zone.yCm)
    }

    @Test
    fun `a plant entry with only its key and photos is kept for a later round to join`() {
        val (answer, _) = read("""```pollenplot-seed
            {"round": 2, "plants": [{"key": "P1", "quantity": 5, "seen": [{"photo": 12, "box": [0, 0, 500, 500]}]}]}
            ```""".trimIndent())
        val plant = answer.plants.single()
        assertEquals("Keys are read in lower case", "p1", plant.key)
        assertTrue(plant.keyGiven)
        assertFalse(plant.named)
        assertEquals(setOf(12), answer.photoNumbers)
    }

    @Test
    fun `every word the prompt offers is read back as its value`() {
        listOf(SeedWords.ZONE_KIND, SeedWords.SUN, SeedWords.SOIL, SeedWords.STRUCTURE, SeedWords.WATER_METHOD, SeedWords.WATER_KIND, SeedWords.POT_MATERIAL, SeedWords.FACING)
            .forEach { words -> words.words.forEach { word -> assertTrue("$word is read", words.read(word) != null) } }
        assertEquals("A plural is read as its singular", StructureKind.SHED, SeedWords.STRUCTURE.read("Sheds"))
        assertEquals(Facing.NW, SeedWords.FACING.read("North-West"))
        assertNull(SeedWords.SUN.read("moonlight"))
    }
}
