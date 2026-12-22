package io.github.wkoller.pollenplot.domain.assistant

import org.junit.Assert.assertEquals
import org.junit.Test

class AnswerTextTest {
    private fun plain(answer: String) = AnswerText.runs(answer).joinToString("") { it.text }

    @Test
    fun `bold, italic, bullets and headings are read`() {
        val runs = AnswerText.runs("## This month\n* **Prune** the *Grevillea robusta* now.\n- Water it.")
        assertEquals("This month\n• Prune the Grevillea robusta now.\n• Water it.", runs.joinToString("") { it.text })
        assertEquals(listOf("This month", "Prune"), runs.filter { it.bold }.map { it.text })
        assertEquals(listOf("Grevillea robusta"), runs.filter { it.italic }.map { it.text })
    }

    @Test
    fun `anything else stays as it was written`() {
        for (text in listOf("Water it [1].", "A bed of 2 * 3 m, or 3 * 4 m.", "A mark **not closed", "1. First\n2. Second", "")) assertEquals(text, plain(text))
    }
}
