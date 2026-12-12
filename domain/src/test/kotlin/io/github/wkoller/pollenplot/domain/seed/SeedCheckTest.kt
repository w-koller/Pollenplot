package io.github.wkoller.pollenplot.domain.seed

import io.github.wkoller.pollenplot.domain.id.BoxBp
import io.github.wkoller.pollenplot.domain.id.Candidate
import io.github.wkoller.pollenplot.domain.id.IdSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SeedCheckTest {
    private fun candidate(name: String, scoreBp: Int, known: Boolean = true) = Candidate(name, name.takeIf { known }, scoreBp, setOf(IdSource.BIOCAP))

    private val robusta = ResolvedName("Grevillea robusta", null, NameMatch.SPECIES, "Grevillea")
    private val grevilleaOnly = ResolvedName(null, "Grevillea 'Robyn Gordon'", NameMatch.GENUS, "Grevillea", genusOnly = true)

    @Test
    fun `the models agree when the name is among their suggestions, or a genus is their first suggestion's`() {
        assertEquals(SeedVerdict.AGREES, SeedCheck.of(robusta, "Grevillea robusta", listOf(candidate("Hakea salicifolia", 7_000), candidate("Grevillea robusta", 1_000))))
        assertEquals(SeedVerdict.AGREES, SeedCheck.of(grevilleaOnly, "Grevillea", listOf(candidate("Grevillea banksii", 4_000))))
        assertEquals("A name the knowledge base does not have is compared by its label", SeedVerdict.AGREES, SeedCheck.of(ResolvedName(null, null, NameMatch.NONE, "Plantus"), "Plantus rarus", listOf(candidate("Plantus rarus", 2_000, known = false))))
    }

    @Test
    fun `the models differ only when they would say Likely of another genus`() {
        assertEquals(SeedVerdict.DIFFERS, SeedCheck.of(robusta, "Grevillea robusta", listOf(candidate("Hakea salicifolia", 6_000))))
        assertEquals("Not sure enough to say", SeedVerdict.UNSURE, SeedCheck.of(robusta, "Grevillea robusta", listOf(candidate("Hakea salicifolia", 5_999))))
        assertEquals("Another species of the same genus is no difference", SeedVerdict.UNSURE, SeedCheck.of(robusta, "Grevillea robusta", listOf(candidate("Grevillea banksii", 9_000))))
        assertEquals(SeedVerdict.NOT_CHECKED, SeedCheck.of(robusta, "Grevillea robusta", emptyList()))
    }

    @Test
    fun `an entry starts ticked unless the models differ or the assistant was unsure`() {
        assertTrue(SeedCheck.ticked(SeedVerdict.AGREES, SeedSure.LOW))
        assertFalse(SeedCheck.ticked(SeedVerdict.DIFFERS, SeedSure.HIGH))
        assertTrue(SeedCheck.ticked(SeedVerdict.NOT_CHECKED, null))
        assertFalse(SeedCheck.ticked(SeedVerdict.UNSURE, SeedSure.LOW))
        assertEquals(SeedVerdict.AGREES, SeedCheck.best(listOf(SeedVerdict.UNSURE, SeedVerdict.AGREES, SeedVerdict.DIFFERS)))
        assertEquals(SeedVerdict.NOT_CHECKED, SeedCheck.best(emptyList()))
    }

    private fun look(key: String, photo: Int, box: BoxBp?, name: ResolvedName = robusta, index: Int = 0) = SeedLook(key, photo, box, name, name.speciesName, index)

    private fun find(id: String, photo: Int, box: BoxBp, vararg names: String) =
        SeedFind(id, photo, box, names.mapIndexed { i, name -> candidate(name, 6_000 - i * 1_000) })

    @Test
    fun `a look with a box goes to the find it overlaps, preferring one that agrees on the name`() {
        val box = BoxBp(1_000, 1_000, 5_000, 5_000)
        val finds = listOf(
            find("hakea", 1, BoxBp(1_000, 1_000, 5_000, 5_000), "Hakea salicifolia"),
            find("grevillea", 1, BoxBp(1_500, 1_500, 4_500, 4_500), "Grevillea robusta"),
            find("elsewhere", 1, BoxBp(7_000, 7_000, 9_000, 9_000), "Grevillea robusta"),
            find("other photo", 2, box, "Grevillea robusta"),
        )
        val paired = SeedMatch.pair(listOf(look("p1", 1, box)), finds)
        assertEquals("grevillea", paired.values.single().id)
    }

    @Test
    fun `a look without a box goes to a find with its name, and each find is used once`() {
        val finds = listOf(find("a", 1, BoxBp(0, 0, 3_000, 3_000), "Grevillea robusta"), find("b", 1, BoxBp(5_000, 5_000, 9_000, 9_000), "Hakea salicifolia", "Grevillea robusta"))
        val looks = listOf(look("p1", 1, null), look("p1", 1, null, index = 1), look("p1", 1, null, index = 2))
        val paired = SeedMatch.pair(looks, finds)
        assertEquals(setOf("a", "b"), paired.values.map { it.id }.toSet())
        assertEquals("Two finds for three looks", 2, paired.size)
    }

    @Test
    fun `a look whose box is far from every find is not paired`() {
        val paired = SeedMatch.pair(listOf(look("p1", 1, BoxBp(0, 0, 1_000, 1_000))), listOf(find("a", 1, BoxBp(5_000, 5_000, 9_000, 9_000), "Grevillea robusta")))
        assertTrue(paired.isEmpty())
    }
}
