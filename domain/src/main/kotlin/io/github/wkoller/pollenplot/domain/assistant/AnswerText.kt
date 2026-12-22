package io.github.wkoller.pollenplot.domain.assistant

/** A run of an answer's text, and whether it is bold or italic. */
data class AnswerRun(val text: String, val bold: Boolean = false, val italic: Boolean = false)

/**
 * Reads the little Markdown the model writes in its answers: bold, italic, bullets and headings, which are shown bold.
 * Anything else stays as it was written, and so does a mark still waiting for its other half while the answer arrives.
 */
object AnswerText {
    fun runs(answer: String): List<AnswerRun> = answer.lines().flatMapIndexed { i, line ->
        val heading = HEADING.find(line)
        val text = when {
            heading != null -> line.substring(heading.range.last + 1).replace("**", "")
            else -> BULLET.replace(line) { it.groupValues[1] + "• " }
        }
        val runs = if (heading != null) listOf(AnswerRun(text, bold = true)) else marked(text)
        if (i == 0) runs else listOf(AnswerRun("\n")) + runs
    }

    private fun marked(line: String): List<AnswerRun> = buildList {
        var from = 0
        for (match in MARKED.findAll(line)) {
            if (match.range.first > from) add(AnswerRun(line.substring(from, match.range.first)))
            val (bold, italic) = match.destructured
            add(if (bold.isNotEmpty()) AnswerRun(bold, bold = true) else AnswerRun(italic, italic = true))
            from = match.range.last + 1
        }
        if (from < line.length) add(AnswerRun(line.substring(from)))
    }

    private val HEADING = Regex("^#{1,6} +")
    private val BULLET = Regex("^(\\s*)[*-] +")
    private val MARKED = Regex("\\*\\*(\\S(?:[^*\n]*\\S)?)\\*\\*|\\*([^*\\s](?:[^*\n]*[^*\\s])?)\\*")
}
