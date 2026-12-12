package io.github.wkoller.pollenplot.domain.seed

import io.github.wkoller.pollenplot.domain.garden.PlotLayout
import io.github.wkoller.pollenplot.domain.garden.StructureKind
import io.github.wkoller.pollenplot.domain.garden.ZoneRect
import io.github.wkoller.pollenplot.domain.plants.CareProfile
import io.github.wkoller.pollenplot.domain.plants.GroupProfile
import io.github.wkoller.pollenplot.domain.plants.GrowthForm
import io.github.wkoller.pollenplot.domain.plants.KnowledgeBase
import io.github.wkoller.pollenplot.domain.plants.Species
import io.github.wkoller.pollenplot.domain.plants.Taxa
import io.github.wkoller.pollenplot.domain.wildlife.Animal
import io.github.wkoller.pollenplot.domain.wildlife.FaunaBase
import io.github.wkoller.pollenplot.domain.wildlife.LifeGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SeedResolverTest {
    private fun species(name: String, common: String, synonyms: List<String> = emptyList()) =
        Species(name, name.substringBefore(' '), "Proteaceae", listOf(common), GrowthForm.SHRUB, emptySet(), false, synonyms, CareProfile())

    private val kb = KnowledgeBase(
        version = 1,
        species = listOf(species("Grevillea robusta", "Silky oak"), species("Melaleuca citrina", "Crimson bottlebrush", listOf("Callistemon citrinus"))),
        genera = listOf(GroupProfile("Grevillea", "Proteaceae", GrowthForm.SHRUB, CareProfile())),
        families = emptyList(),
        companions = emptyList(),
        taxa = Taxa.parse("Westringia fruticosa\tWestringia\tLamiaceae\tCoastal rosemary\t"),
    )

    private fun plant(scientific: String?, common: String? = null, cultivar: String? = null) =
        SeedPlant("p1", true, "z1", scientific, cultivar, common, 1, null, null, null, null, "", emptyList())

    @Test
    fun `a species is found by its name or a synonym, and keeps no name of its own`() {
        assertEquals(ResolvedName("Grevillea robusta", null, NameMatch.SPECIES, "Grevillea"), SeedResolver.plant(plant("grevillea robusta"), kb))
        assertEquals("Melaleuca citrina", SeedResolver.plant(plant("Callistemon citrinus"), kb).speciesName)
    }

    @Test
    fun `a cultivar is kept as the plant's own name, and a name with extra words is found by its first two`() {
        val name = SeedResolver.plant(plant("Grevillea robusta 'Ned Kelly'", common = "Silky oak", cultivar = "Ned Kelly"), kb)
        assertEquals("Grevillea robusta", name.speciesName)
        assertEquals("Silky oak 'Ned Kelly'", name.customName)
    }

    @Test
    fun `a plant the models can name without a record keeps its name and takes its genus's facts later`() {
        val name = SeedResolver.plant(plant("Westringia fruticosa"), kb)
        assertEquals(NameMatch.TAXON, name.match)
        assertEquals("Westringia fruticosa", name.speciesName)
        assertEquals("Westringia", name.genus)
    }

    @Test
    fun `a genus alone is known as a genus, and a cultivar of it is named after it`() {
        val name = SeedResolver.plant(plant("Grevillea", common = "Grevillea", cultivar = "Robyn Gordon"), kb)
        assertEquals(NameMatch.GENUS, name.match)
        assertNull(name.speciesName)
        assertEquals("Grevillea 'Robyn Gordon'", name.customName)
        assertTrue(name.genusOnly)
        assertTrue("\"spp.\" is taken out", SeedResolver.plant(plant("Grevillea spp."), kb).genusOnly)
    }

    @Test
    fun `a plant Pollenplot does not know is kept under the name given`() {
        val name = SeedResolver.plant(plant("Plantus unknownii", common = "Mystery shrub"), kb)
        assertEquals(NameMatch.NONE, name.match)
        assertEquals("Mystery shrub", name.customName)
        assertFalse(name.genusOnly)
        assertEquals("Only a common name", "Fern", SeedResolver.plant(plant(null, common = "Fern"), kb).customName)
    }

    @Test
    fun `an animal is found in the fauna and takes its group from there`() {
        val bee = Animal("Amegilla cingulata", listOf("Blue-banded bee"), LifeGroup.INSECT, "Apidae", emptySet(), emptySet(), emptyList(), null, null, null, null, emptyList(), "", emptyList())
        val fauna = FaunaBase(listOf(bee))
        assertEquals(ResolvedAnimal("Amegilla cingulata", "Blue-banded bee", LifeGroup.INSECT), SeedResolver.animal(SeedAnimal(null, "blue-banded bee", null, null), fauna))
        assertEquals(ResolvedAnimal("Pteropus alecto", "Black flying-fox", null), SeedResolver.animal(SeedAnimal("Pteropus alecto", "Black flying-fox", null, null), fauna))
    }

    private fun zone(key: String, width: Int?, length: Int?, x: Int? = null, y: Int? = null) =
        DraftZone(key, null, SeedZone(key, key, null, null, null, width, length, x, y, null, null, null, ""))

    @Test
    fun `an empty Plot takes the assistant's positions, snapped to the grid, and a clash goes to the next clear spot`() {
        val placement = SeedResolver.place(
            listOf(zone("z1", 410, 160, 0, 220), zone("z2", 300, 300, 100, 100)),
            listOf(SeedStructure(StructureKind.SHED, "Shed", null, null, 800, 0)),
            taken = emptyList(),
        )
        assertEquals(ZoneRect(0, 200, 400, 150), placement.zones["z1"])
        val z2 = placement.zones.getValue("z2")
        assertFalse("The clash is moved", z2.overlaps(placement.zones.getValue("z1")))
        assertEquals("A structure without a size takes its kind's", ZoneRect(800, 0, StructureKind.SHED.widthCm, StructureKind.SHED.heightCm), placement.structures.single())
    }

    @Test
    fun `a Plot with zones already ignores the positions and places each one clear of the rest`() {
        val taken = listOf(ZoneRect(0, 0, 400, 300))
        val placement = SeedResolver.place(listOf(zone("z1", 20, null, 0, 0)), emptyList(), taken)
        val rect = placement.zones.getValue("z1")
        assertFalse(rect.overlaps(taken.single()))
        assertEquals("A side is never smaller than the grid allows", PlotLayout.MIN_SIDE_CM, rect.widthCm)
        assertEquals(PlotLayout.DEFAULT_HEIGHT_CM, rect.heightCm)
    }
}
