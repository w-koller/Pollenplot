package io.github.wkoller.pollenplot.domain.assistant

import io.github.wkoller.pollenplot.domain.rhythms.BeeGroup
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/** A record from the garden the assistant was given for a question about the garden, which its answer may cite. */
data class CitedRecord(val id: String, val kind: RecordKind, val title: String, val text: String)

/** The kinds of record an answer may cite: every kind the search index holds, by the same names as `SearchKind`. */
enum class RecordKind { PLANT, ZONE, SIGHTING, HIVE, NATIVE_HIVE, HOTEL, WISH, PROBLEM, WATER_FEATURE, COMPOST_BIN }

/** What the language model is told: its rules, the facts for a question, and how its answer cites them. */
object GardenPrompts {
    /** The rules the model is given before every question. */
    val SYSTEM: String = """
        You are the garden assistant in Pollenplot, an app for backyards in Australia, and you run on the user's phone.
        Answer in plain Australian English, in a few short sentences or a short list.
        Use the facts you are given. If they do not answer the question, say so, and say where the user could find out, such as a local nursery, their council or their state's agriculture department.
        Never say how much of any chemical, pesticide, herbicide or hive treatment to use. Say to follow the product's label.
        Never say whether a plant, fruit, mushroom or animal is safe to eat, touch or handle.
        Never say whether a plant is a weed where the user lives, except by repeating the official status in the facts.
        Do not make up records, names, dates or numbers.
    """.trimIndent()

    /** A question about one plant or animal, with what is known about it. */
    fun about(facts: List<String>, question: String): String =
        "Facts about it:\n" + clipLines(facts, ABOUT_CHARS).joinToString("\n") { "- $it" } + "\n\nQuestion: ${clip(question.trim(), QUESTION_CHARS)}"

    /**
     * The model reads and writes within 4,096 tokens in all. Names and dates take about three and a half characters a
     * token, so the question with its facts and records, and the conversation before it, are kept to this many
     * characters, which leaves room for the rules, a photo and the answer. Each part has a limit of its own, so one hive
     * with years of notes cannot push the question out.
     */
    const val PROMPT_CHARS = 9_500
    const val SUMMARY_CHARS = 2_400
    const val FACTS_CHARS = 3_000
    const val ABOUT_CHARS = 5_000
    const val RECORD_CHARS = 300
    const val QUESTION_CHARS = 1_000
    private const val EARLIER_ANSWER_CHARS = 600

    /** [text] cut at a word to at most [max] characters, with an ellipsis when something was cut. */
    fun clip(text: String, max: Int): String {
        if (text.length <= max) return text
        val cut = text.take(max - 1)
        return cut.substringBeforeLast(' ', cut).trimEnd(',', '.', ' ') + "…"
    }

    /** The first of [lines] that fit in [max] characters together. */
    fun clipLines(lines: List<String>, max: Int): List<String> {
        var left = max
        return lines.takeWhile { line -> (line.length + 3).let { left -= it; left >= 0 } }
    }

    /**
     * The earlier questions and answers that fit beside a prompt of [promptChars] characters, the latest kept first. The
     * numbers an old answer cited are taken out, because the records are numbered afresh for each question.
     */
    fun history(earlier: List<Pair<String, String>>, promptChars: Int): List<Pair<String, String>> {
        var left = PROMPT_CHARS - promptChars
        return earlier.asReversed()
            .map { (question, answer) -> clip(question, QUESTION_CHARS) to clip(answer.replace(CITED, ""), EARLIER_ANSWER_CHARS) }
            .takeWhile { (question, answer) -> left -= question.length + answer.length; left >= 0 }
            .asReversed()
    }

    /** Whether a question leans on the one before it, as "When does it flower?" does. */
    fun refersBack(question: String): Boolean = question.lowercase().split(Regex("[^a-z']+")).any { it in REFERRING }

    private val REFERRING = setOf("it", "it's", "its", "they", "them", "their", "that", "those", "these", "this", "one", "ones", "there")
    private val CITED = Regex(" ?\\[\\d{1,2}(, ?\\d{1,2})*]")

    /**
     * A question about the whole garden, with a [summary] of it and the records that seemed to match, numbered so the
     * answer can cite them. [facts] are what is known about the records the question was asked about.
     */
    fun garden(summary: String, records: List<CitedRecord>, question: String, facts: List<String> = emptyList()): String = buildString {
        appendLine("The garden: ${clipLines(summary.lines().map { clip(it, SUMMARY_CHARS / 2) }, SUMMARY_CHARS).joinToString("\n")}")
        appendLine()
        if (facts.isNotEmpty()) {
            appendLine("Facts about what the question is about:")
            clipLines(facts, FACTS_CHARS).forEach { appendLine("- $it") }
            appendLine()
        }
        if (records.isEmpty()) {
            appendLine("No records in the user's garden matched the question.")
        } else {
            appendLine("Records from the user's garden, each with its number:")
            records.forEachIndexed { i, record -> appendLine("[${i + 1}] ${clip(record.text, RECORD_CHARS)}") }
            appendLine()
            appendLine("When you use a record, cite its number in square brackets, such as [2].")
        }
        append("Question: ${clip(question.trim(), QUESTION_CHARS)}")
    }

    /**
     * What the garden is doing now, as lines for its summary: the day and season, what is in flower, new visitors, the
     * months the bees go without, hot days ahead and problems due a second look.
     */
    fun pulse(pulse: GardenPulse): List<String> = buildList {
        add("Today is ${DAY.format(pulse.today)}, in ${pulse.season.name.lowercase()}.")
        if (pulse.jobs.isNotEmpty()) {
            add("Jobs due now: " + pulse.jobs.take(LISTED).joinToString("; ") + ".")
        } else if (pulse.followUps.isEmpty() && pulse.hotDays.isEmpty()) {
            add("No jobs are due in the garden today.")
        }
        if (pulse.inFlower.isNotEmpty()) {
            add("In flower this month: " + pulse.inFlower.take(LISTED).joinToString(", ") { plant -> plant.name + (plant.zoneName?.let { " in $it" } ?: "") } + ".")
        }
        if (pulse.visitors.isNotEmpty()) {
            add("Seen in the garden for the first time this year, in the last month: " + pulse.visitors.take(LISTED).joinToString(", ") { visitor -> visitor.name + (visitor.plantName?.let { " on $it" } ?: "") } + ".")
        }
        pulse.gaps.forEach { gap ->
            val bees = beeWords(gap.group)
            val lack = if (gap.month == null) "Nothing in the garden flowers for $bees yet." else "Nothing in the garden flowers for $bees in ${gap.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)}."
            add(lack + if (gap.plants.isEmpty()) "" else " Plants that would: ${gap.plants.joinToString(", ")}.")
        }
        if (pulse.hotDays.isNotEmpty()) {
            add("Hot days ahead for the stingless bee hives: " + pulse.hotDays.joinToString(", ") { "${DAY.format(it.date)}, ${it.maxTenthsC / 10} °C" } + ".")
        }
        if (pulse.followUps.isNotEmpty()) {
            add("Problems due a second look: " + pulse.followUps.joinToString(", ") { it.problem + (it.plantName?.let { plant -> " on $plant" } ?: "") } + ".")
        }
        val hives = listOfNotNull(
            pulse.honeyHives.takeIf { it > 0 }?.let { "$it honey bee hive" + if (it == 1) "" else "s" },
            pulse.stinglessHives.takeIf { it > 0 }?.let { "$it stingless bee hive" + if (it == 1) "" else "s" },
        )
        if (hives.isNotEmpty()) add("Hives kept: ${hives.joinToString(" and ")}.")
    }

    private fun beeWords(group: BeeGroup): String = when (group) {
        BeeGroup.HONEY -> "honey bees"
        BeeGroup.STINGLESS -> "stingless bees"
        BeeGroup.SOLITARY -> "solitary native bees"
    }

    private val DAY = DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.ENGLISH)
    private const val LISTED = 12

    /** The records an answer cites, by number, in the order it first cites them; numbers with no record are left out. */
    fun citations(answer: String, records: List<CitedRecord>): List<CitedRecord> = CITE.findAll(answer)
        .mapNotNull { it.groupValues[1].toIntOrNull() }
        .filter { it in 1..records.size }
        .distinct()
        .map { records[it - 1] }
        .toList()

    /** Which of the suggestions the cut-out shows, asked for as a single number, with 0 for none of them. */
    fun secondOpinion(suggestions: List<String>): String = buildString {
        appendLine("The photo shows one plant or animal from a garden in Australia. Which of these is it?")
        suggestions.forEachIndexed { i, name -> appendLine("${i + 1}. $name") }
        append("Answer with the number only, or 0 if it is none of them.")
    }

    /** The suggestion the model chose, by its index from 0, or null for none of them or an answer that is not a number. */
    fun choice(answer: String, count: Int): Int? = Regex("\\d+").find(answer)?.value?.toIntOrNull()?.takeIf { it in 1..count }?.minus(1)

    /** The words of a question worth looking for in the garden's records, without the words every question has. */
    fun searchWords(question: String): List<String> = question.lowercase().split(Regex("[^\\p{L}\\p{N}]+"))
        .filter { it.length >= 3 && it !in STOP_WORDS }
        .distinct()

    private val CITE = Regex("\\[(\\d{1,2})]")

    private val STOP_WORDS = setOf(
        "what", "which", "who", "whom", "whose", "when", "where", "why", "how", "does", "did", "doing", "done", "the",
        "and", "for", "are", "was", "were", "has", "have", "had", "with", "this", "that", "these", "those", "there",
        "their", "they", "them", "from", "into", "onto", "about", "any", "all", "can", "could", "should", "would",
        "will", "shall", "may", "might", "must", "our", "your", "you", "its", "not", "but", "yet", "too", "very",
        "much", "many", "more", "most", "some", "get", "got", "been", "being", "than", "then", "also", "just", "only",
        "here", "out", "off", "over", "under", "yard", "garden", "backyard", "seen", "see", "saw", "grow", "growing",
        "best", "good", "well", "need", "needs", "like", "likes", "lot", "lots", "time", "year", "every", "each", "near",
    )
}
