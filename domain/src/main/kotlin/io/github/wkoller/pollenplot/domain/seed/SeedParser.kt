package io.github.wkoller.pollenplot.domain.seed

import io.github.wkoller.pollenplot.domain.id.BoxBp
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * Reads an assistant's answer: finds the `pollenplot-seed` block in whatever was copied or shared, and reads each entry
 * in it on its own, so one entry that cannot be read is left out with a [SeedProblem] while the rest are kept.
 *
 * The answer comes from outside the app and is treated as data only: every string is cut to a length, control
 * characters are taken out, the lists are limited in size, and nothing in it is followed as an instruction. Nothing is
 * saved until the user has reviewed it.
 */
object SeedParser {
    const val FORMAT = "pollenplot-seed"
    const val VERSION = 1

    /** The longest answer read, in characters. */
    const val MAX_CHARS = 512 * 1024
    const val MAX_ZONES = 40
    const val MAX_PLANTS = 300
    const val MAX_OTHERS = 40
    const val MAX_PHOTO_NOTES = 10
    const val MAX_NAME = 80
    const val MAX_NOTE = 500

    /** The longest side of a zone, structure or yard read, in metres; a bigger number is a mistake. */
    private const val MAX_METRES = 500.0

    /** The most plants of one kind read in a zone. */
    private const val MAX_QUANTITY = 10_000

    /** Assistants give boxes as `[ymin, xmin, ymax, xmax]` on a scale of 0 to 1000, the way Gemini gives them. */
    const val BOX_SCALE = 1_000

    private val json = Json { isLenient = true }

    fun read(text: String): SeedRead {
        if (text.length > MAX_CHARS) return SeedRead.Failed(SeedRead.Reason.TOO_LARGE)
        val block = when (val found = block(text)) {
            is Block.Found -> found.text
            Block.CutOff -> return SeedRead.Failed(SeedRead.Reason.CUT_OFF)
            Block.None -> return SeedRead.Failed(SeedRead.Reason.NO_BLOCK)
        }
        val root = runCatching { json.parseToJsonElement(block) }.getOrNull() as? JsonObject
            ?: return SeedRead.Failed(SeedRead.Reason.NOT_JSON)
        val version = root.number("version")?.roundToInt()
        if (version != null && version > VERSION) return SeedRead.Failed(SeedRead.Reason.NEWER_VERSION)
        val problems = mutableListOf<SeedProblem>()
        val answer = Reader(problems).answer(root)
        if (answer.isEmpty) return SeedRead.Failed(SeedRead.Reason.EMPTY)
        return SeedRead.Read(answer, problems)
    }

    private sealed interface Block {
        data class Found(val text: String) : Block
        data object CutOff : Block
        data object None : Block
    }

    /**
     * The block: a fence marked `pollenplot-seed`, else any fence whose text names the format, else the first object
     * in the text that names it. A fence or object that starts but never ends was cut off.
     */
    private fun block(text: String): Block {
        val fences = Regex("```([A-Za-z0-9_-]*)[^\\n]*\\n").findAll(text).toList()
        val marked = fences.firstOrNull { it.groupValues[1].equals(FORMAT, ignoreCase = true) }
        val fenced = marked ?: fences.firstOrNull { fence -> text.indexOf("```", fence.range.last + 1).let { end -> text.substring(fence.range.last + 1, if (end < 0) text.length else end).contains(FORMAT) } }
        if (fenced != null) {
            val start = fenced.range.last + 1
            val end = text.indexOf("```", start)
            val inside = if (end < 0) text.substring(start) else text.substring(start, end)
            return objectIn(inside) ?: Block.CutOff
        }
        val named = text.indexOf(FORMAT).takeIf { it >= 0 } ?: return Block.None
        val open = text.lastIndexOf('{', named).takeIf { it >= 0 } ?: return Block.None
        return objectIn(text.substring(open)) ?: Block.CutOff
    }

    /** The first whole object in [text], counting braces outside strings, or null when it does not close. */
    private fun objectIn(text: String): Block.Found? {
        val start = text.indexOf('{').takeIf { it >= 0 } ?: return null
        var depth = 0
        var inString = false
        var escaped = false
        for (i in start until text.length) {
            val c = text[i]
            when {
                escaped -> escaped = false
                inString && c == '\\' -> escaped = true
                c == '"' -> inString = !inString
                inString -> Unit
                c == '{' -> depth++
                c == '}' -> if (--depth == 0) return Block.Found(text.substring(start, i + 1))
            }
        }
        return null
    }

    private class Reader(val problems: MutableList<SeedProblem>) {
        fun answer(root: JsonObject) = SeedAnswer(
            round = root.number("round")?.roundToInt()?.takeIf { it > 0 },
            photos = entries(root, "photos", MAX_PHOTO_NOTES) { obj, _ ->
                val number = obj.number("n")?.roundToInt() ?: obj.number("photo")?.roundToInt() ?: return@entries null
                SeedPhotoNote(number, obj.text("shows", MAX_NOTE) ?: "").takeIf { number > 0 }
            },
            zones = entries(root, "zones", MAX_ZONES) { obj, i ->
                val name = obj.text("name", MAX_NAME)
                val key = obj.key("key") ?: name?.let { "name:" + it.lowercase() } ?: return@entries null
                SeedZone(
                    key = key,
                    name = name,
                    kind = obj.word("kind", SeedWords.ZONE_KIND, "zones", i),
                    sun = obj.word("sun", SeedWords.SUN, "zones", i),
                    soil = obj.word("soil", SeedWords.SOIL, "zones", i),
                    widthCm = obj.centimetres("widthM"),
                    lengthCm = obj.centimetres("lengthM"),
                    xCm = obj.position("xM"),
                    yCm = obj.position("yM"),
                    mulched = obj.flag("mulched"),
                    rocksAndLogs = obj.flag("rocksAndLogs"),
                    denseShrubs = obj.flag("denseShrubs"),
                    notes = obj.text("notes", MAX_NOTE) ?: "",
                )
            },
            plants = entries(root, "plants", MAX_PLANTS) { obj, i ->
                val given = obj.key("key")
                val pot = obj["pot"] as? JsonObject
                val plant = SeedPlant(
                    key = given ?: "#plant-$i",
                    keyGiven = given != null,
                    zone = obj.key("zone"),
                    scientific = obj.text("scientific", MAX_NAME),
                    cultivar = obj.text("cultivar", MAX_NAME)?.trim('\'', '‘', '’', '"', ' ')?.ifEmpty { null },
                    common = obj.text("common", MAX_NAME),
                    quantity = obj.number("quantity")?.roundToInt()?.takeIf { it in 1..MAX_QUANTITY },
                    inPot = obj.flag("inPot"),
                    potMaterial = pot?.word("material", SeedWords.POT_MATERIAL, "plants", i),
                    potDiameterMm = pot?.number("diameterCm")?.takeIf { it > 0 && it <= 500 }?.let { (it * 10).roundToInt() },
                    sure = obj.word("sure", SeedWords.SURE, "plants", i),
                    notes = obj.text("notes", MAX_NOTE) ?: "",
                    seen = (obj["seen"] as? JsonArray).orEmpty().mapNotNull { seen(it, "plants", i) },
                )
                // An entry with neither a name nor a key of a plant named before says nothing that can be used.
                plant.takeIf { it.named || it.keyGiven }
            },
            structures = entries(root, "structures", MAX_OTHERS) { obj, i ->
                val kind = obj.word("kind", SeedWords.STRUCTURE, "structures", i) ?: return@entries null
                SeedStructure(kind, obj.text("name", MAX_NAME), obj.centimetres("widthM"), obj.centimetres("lengthM"), obj.position("xM"), obj.position("yM"))
            },
            watering = entries(root, "watering", MAX_OTHERS) { obj, i ->
                val method = obj.word("method", SeedWords.WATER_METHOD, "watering", i) ?: return@entries null
                SeedLine(obj.text("name", MAX_NAME), method, (obj["zones"] as? JsonArray).orEmpty().mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.let(::clean)?.take(MAX_NAME) })
            },
            waterFeatures = entries(root, "waterFeatures", MAX_OTHERS) { obj, i ->
                val kind = obj.word("kind", SeedWords.WATER_KIND, "waterFeatures", i) ?: return@entries null
                SeedWater(obj.key("zone"), kind)
            },
            beeHotels = entries(root, "beeHotels", MAX_OTHERS) { obj, i ->
                SeedHotel(obj.key("zone"), obj.text("name", MAX_NAME), obj.word("facing", SeedWords.FACING, "beeHotels", i))
            },
            animals = entries(root, "animals", MAX_OTHERS) { obj, i ->
                val scientific = obj.text("scientific", MAX_NAME)
                val common = obj.text("common", MAX_NAME)
                if (scientific == null && common == null) return@entries null
                val photo = obj.number("photo")?.roundToInt()?.takeIf { it > 0 }
                val box = obj["box"]?.let { box(it, "animals", i) }
                SeedAnimal(scientific, common, obj.key("zone"), photo?.let { SeedSeen(it, box) })
            },
            notes = (root["notes"] as? JsonArray).orEmpty().mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.let(::clean)?.take(MAX_NOTE)?.ifBlank { null } }
                .take(MAX_OTHERS),
        )

        /** Each entry of the list [name] read by [read], which gives null for one that cannot be used. */
        private fun <T> entries(root: JsonObject, name: String, max: Int, read: (JsonObject, Int) -> T?): List<T> {
            val list = root[name] as? JsonArray ?: return emptyList()
            if (list.size > max) problems += SeedProblem(SeedProblem.Kind.TOO_MANY, name, max, list.size.toString())
            return list.take(max).mapIndexedNotNull { i, element ->
                val obj = element as? JsonObject
                val value = obj?.let { read(it, i) }
                if (value == null) problems += SeedProblem(SeedProblem.Kind.UNREADABLE, name, i)
                value
            }
        }

        private fun <T : Enum<T>> JsonObject.word(key: String, words: SeedWords<T>, list: String, index: Int): T? {
            val word = text(key, MAX_NAME) ?: return null
            return words.read(word) ?: null.also { problems += SeedProblem(SeedProblem.Kind.UNKNOWN_WORD, list, index, "$key: $word") }
        }

        private fun seen(element: JsonElement, list: String, index: Int): SeedSeen? {
            val obj = element as? JsonObject
            val photo = (obj?.number("photo") ?: (element as? JsonPrimitive)?.doubleOrNull)?.roundToInt()?.takeIf { it > 0 } ?: return null
            return SeedSeen(photo, obj?.get("box")?.let { box(it, list, index) })
        }

        /** A box given as `[ymin, xmin, ymax, xmax]` from 0 to 1000, as the part of the photo in basis points. */
        private fun box(element: JsonElement, list: String, index: Int): BoxBp? {
            if (element is JsonNull) return null
            val values = (element as? JsonArray)?.map { (it as? JsonPrimitive)?.doubleOrNull }
            val ok = values != null && values.size == 4 && values.all { it != null && it in 0.0..BOX_SCALE.toDouble() }
            if (!ok) {
                problems += SeedProblem(SeedProblem.Kind.BAD_BOX, list, index)
                return null
            }
            val scale = BoxBp.FULL.toDouble() / BOX_SCALE
            val (top, left, bottom, right) = values!!.map { (it!! * scale).roundToLong().toInt() }
            if (left >= right || top >= bottom) {
                problems += SeedProblem(SeedProblem.Kind.BAD_BOX, list, index)
                return null
            }
            return BoxBp(left, top, right, bottom)
        }
    }

    private fun JsonObject.number(key: String): Double? = (this[key] as? JsonPrimitive)?.let { it.doubleOrNull ?: it.contentOrNull?.trim()?.toDoubleOrNull() }
        ?.takeIf { it.isFinite() }

    private fun JsonObject.text(key: String, max: Int): String? = (this[key] as? JsonPrimitive)?.takeUnless { it is JsonNull }?.contentOrNull
        ?.let(::clean)?.take(max)?.trim()?.ifEmpty { null }

    /** A key such as "z1" or "p12": what a later round and the other entries name an entry by. */
    private fun JsonObject.key(key: String): String? = text(key, MAX_NAME)?.lowercase()

    private fun JsonObject.flag(key: String): Boolean? = (this[key] as? JsonPrimitive)?.let { value ->
        value.booleanOrNull ?: when (value.contentOrNull?.trim()?.lowercase()) {
            "yes" -> true
            "no" -> false
            else -> null
        }
    }

    /** A length in metres as whole centimetres, when it is a length a yard could have. */
    private fun JsonObject.centimetres(key: String): Int? = number(key)?.takeIf { it > 0 && it <= MAX_METRES }?.let { (it * 100).roundToInt() }

    /** A position in metres as whole centimetres, which may be zero. */
    private fun JsonObject.position(key: String): Int? = number(key)?.takeIf { it >= 0 && it <= MAX_METRES }?.let { (it * 100).roundToInt() }

    /** [text] without control characters, apart from line breaks. */
    private fun clean(text: String): String = text.filter { it == '\n' || !it.isISOControl() }
}
