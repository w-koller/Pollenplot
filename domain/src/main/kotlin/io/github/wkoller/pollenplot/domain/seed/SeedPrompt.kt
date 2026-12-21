package io.github.wkoller.pollenplot.domain.seed

import io.github.wkoller.pollenplot.domain.plants.AuState
import io.github.wkoller.pollenplot.domain.season.Hemisphere
import io.github.wkoller.pollenplot.domain.season.Seasons
import java.time.Month
import java.time.format.TextStyle
import java.util.Locale

/** What a round's prompt is written for. */
data class SeedPromptContext(
    val round: Int,
    /** The number drawn on the first photo of this round; the photos of a session are numbered on from round to round. */
    val firstPhoto: Int,
    val photoCount: Int,
    val hemisphere: Hemisphere,
    val state: AuState?,
    val month: Month,
    /** What the session and the garden hold already, which this round adds to. */
    val summary: SeedSummary,
)

/**
 * The prompt the user gives Claude or Gemini with a round of photos. It asks for what can be seen and nothing else,
 * and for the answer as one `pollenplot-seed` block that [SeedParser] reads. The words it offers for each choice come
 * from [SeedWords], so the prompt and the reader cannot drift apart.
 *
 * It asks for no care, amounts or schedules: Pollenplot works those out from its own sourced rules once the zones and
 * plants are recorded.
 */
object SeedPrompt {
    fun build(context: SeedPromptContext): String = buildString {
        val last = context.firstPhoto + context.photoCount - 1
        val numbers = if (context.photoCount == 1) "photo ${context.firstPhoto}" else "photos ${context.firstPhoto} to $last"
        val season = Seasons.of(context.month, context.hemisphere).name.lowercase()
        val monthName = context.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
        val place = context.state?.let { "${STATE_NAMES.getValue(it)}, Australia" } ?: "the ${context.hemisphere.name.lowercase()} hemisphere"

        appendLine("I am setting up Pollenplot, a garden app, from photos of my garden. Please look at the attached $numbers and tell me what is in the garden, as data the app can read.")
        appendLine()
        appendLine("About the garden and the photos:")
        appendLine("- The garden is in $place. It is $monthName, which is ${season} there.")
        appendLine("- Each photo has its number in a white box in its top-left corner. Please refer to photos by those numbers.")
        if (context.round > 1) appendLine("- This is round ${context.round}. Earlier rounds already recorded the zones and plants listed below.")
        appendLine()
        appendLine("Please follow these rules:")
        appendLine("- Only report what you can see in the photos. Leave a field out when you cannot tell.")
        appendLine("- Give each plant its accepted scientific name: the genus and species, or the genus alone when you cannot tell the species. Put a cultivar's name in \"cultivar\", not in \"scientific\".")
        appendLine("- Say how sure you are of each plant's name with \"sure\": high, medium or low.")
        appendLine("- Count how many of each plant grow in each zone.")
        appendLine("- Do not give care advice, amounts of any product, or schedules. The app works those out itself.")
        appendLine("- Sizes and positions are rough, in metres. Seen from above with north at the top, \"widthM\" runs east to west and \"lengthM\" north to south. \"xM\" and \"yM\" are a zone's top-left corner measured from the yard's top-left corner; leave them out unless the photos show how the zones lie.")
        appendLine("- A box is where a plant or animal is in one photo, as [ymin, xmin, ymax, xmax] from 0 to 1000 across the photo. Give one for each photo a plant is clearly in.")
        if (!context.summary.isEmpty) {
            appendLine("- Use the keys below for the zones and plants already recorded. Do not list a recorded plant again. To add photos of it, give an entry with only its \"key\", its \"seen\" photos and its \"quantity\".")
            appendLine("- Give \"quantity\" as the total in the zone, counting every photo so far.")
            appendLine("- New zones and plants need keys that are not used yet.")
            appendLine()
            appendLine("Already recorded:")
            context.summary.zones.forEach { zone -> appendLine("- Zone ${zone.key}: ${zone.name} (${zone.kind.name.lowercase()})") }
            context.summary.plants.forEach { plant -> appendLine("- Plant ${plant.key}: ${plant.name}, ${plant.count} in zone ${plant.zone ?: "none"}") }
        }
        appendLine()
        appendLine("The allowed words:")
        appendLine("- Zone kind: ${SeedWords.ZONE_KIND.words.joinToString(", ")}")
        appendLine("- Sun: ${SeedWords.SUN.words.joinToString(", ")}")
        appendLine("- Soil: ${SeedWords.SOIL.words.joinToString(", ")}")
        appendLine("- Structure kind: ${SeedWords.STRUCTURE.words.joinToString(", ")}")
        appendLine("- Watering method: ${SeedWords.WATER_METHOD.words.joinToString(", ")}")
        appendLine("- Water feature kind: ${SeedWords.WATER_KIND.words.joinToString(", ")}")
        appendLine("- Pot material: ${SeedWords.POT_MATERIAL.words.joinToString(", ")}")
        appendLine("- Facing: ${SeedWords.FACING.words.joinToString(", ")}")
        appendLine()
        appendLine("Please end your answer with exactly one code block marked ${SeedParser.FORMAT}, in this form:")
        appendLine("```${SeedParser.FORMAT}")
        appendLine(example(context))
        appendLine("```")
    }.trimEnd()

    /** The form of an answer, filled with made-up values the reader accepts. */
    fun example(context: SeedPromptContext): String {
        val photo = context.firstPhoto
        val zone = if (context.summary.isEmpty) "z1" else nextKey("z", context.summary.zones.map { it.key })
        val plant = if (context.summary.isEmpty) "p1" else nextKey("p", context.summary.plants.map { it.key })
        return """
            {"format": "${SeedParser.FORMAT}", "version": ${SeedParser.VERSION}, "round": ${context.round},
             "photos": [{"n": $photo, "shows": "Front bed from the driveway"}],
             "zones": [{"key": "$zone", "name": "Front bed", "kind": "garden_bed", "sun": "part_shade", "soil": "loam", "widthM": 4, "lengthM": 1.5, "xM": 0, "yM": 2, "mulched": true, "rocksAndLogs": false, "denseShrubs": false, "notes": ""}],
             "plants": [{"key": "$plant", "zone": "$zone", "scientific": "Grevillea", "cultivar": "Robyn Gordon", "common": "Grevillea", "quantity": 3, "inPot": false, "sure": "high", "notes": "", "seen": [{"photo": $photo, "box": [120, 40, 610, 380]}]}],
             "structures": [{"kind": "shed", "name": "Shed", "widthM": 3, "lengthM": 2.5}],
             "watering": [{"name": "Front drip line", "method": "drip_line", "zones": ["$zone"]}],
             "waterFeatures": [{"zone": "$zone", "kind": "bird_bath"}],
             "beeHotels": [{"zone": "$zone", "name": "Bee hotel", "facing": "ne"}],
             "animals": [{"scientific": "Amegilla cingulata", "common": "Blue-banded bee", "zone": "$zone", "photo": $photo, "box": [200, 500, 260, 560]}],
             "notes": ["Anything else worth knowing that you can see."]}
        """.trimIndent()
    }

    /** The first key with [prefix] after the numbers already used, such as "z4" after z1 to z3. */
    private fun nextKey(prefix: String, used: List<String>): String {
        val highest = used.mapNotNull { key -> key.removePrefix(prefix).takeIf { key.startsWith(prefix) }?.toIntOrNull() }.maxOrNull() ?: 0
        return prefix + (highest + 1)
    }

    private val STATE_NAMES = mapOf(
        AuState.QLD to "Queensland", AuState.NSW to "New South Wales", AuState.VIC to "Victoria", AuState.TAS to "Tasmania",
        AuState.SA to "South Australia", AuState.WA to "Western Australia", AuState.NT to "the Northern Territory",
        AuState.ACT to "the Australian Capital Territory",
    )
}
