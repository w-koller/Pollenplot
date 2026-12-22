package io.github.wkoller.pollenplot

import kotlinx.coroutines.CompletableDeferred
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.net.Uri
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import io.github.wkoller.pollenplot.ai.AskSubject
import io.github.wkoller.pollenplot.ai.Assistant
import io.github.wkoller.pollenplot.ai.AssistantReply
import io.github.wkoller.pollenplot.domain.assistant.CitedRecord
import io.github.wkoller.pollenplot.domain.assistant.DraftedCare
import io.github.wkoller.pollenplot.domain.id.BoxBp
import io.github.wkoller.pollenplot.domain.id.IdSource
import io.github.wkoller.pollenplot.domain.id.LabelScore
import io.github.wkoller.pollenplot.domain.id.PhotoScope
import io.github.wkoller.pollenplot.domain.id.TileResult
import io.github.wkoller.pollenplot.domain.wildlife.LifeGroup
import io.github.wkoller.pollenplot.ml.FoundRegion
import io.github.wkoller.pollenplot.ml.Identification
import io.github.wkoller.pollenplot.ml.Identifier
import io.github.wkoller.pollenplot.ml.text.Embedder
import io.github.wkoller.pollenplot.scan.Album
import io.github.wkoller.pollenplot.scan.Gallery
import io.github.wkoller.pollenplot.scan.GalleryAccess
import io.github.wkoller.pollenplot.scan.GalleryPhoto
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import java.time.Instant

/**
 * The app with a gallery of painted photos and a stand-in for the models, for tests of scanning and review. Tests that
 * need it say `@Config(application = TestApp::class)`. It runs on the same fixed morning as [WildlifeTestApp], so
 * whether a plant is in its flowering months does not depend on the day the tests run.
 */
class TestApp : PollenplotApp() {
    val gallery = FakeGallery()
    val identifier = ScriptedIdentifier()

    override fun createContainer(): AppContainer = AppContainer(this, identifier = identifier, gallery = gallery, fixedClock = DemoWildlife.clock)
}

/** The app on a fixed morning, 28 October 2026 in Brisbane, so the Wildlife tab's year and months stay put. */
class WildlifeTestApp : PollenplotApp() {
    override fun createContainer(): AppContainer = AppContainer(this, fixedClock = DemoWildlife.clock)
}

/** The app with a stand-in for Gemma 4, which cannot run on the JVM, on the same fixed morning as the wildlife tests. */
class AskTestApp : PollenplotApp() {
    val assistant = FakeAssistant()

    override fun createContainer(): AppContainer = AppContainer(this, assistant = assistant, fixedClock = DemoWildlife.clock)
}

/**
 * Stands in for Gemma 4: answers every question with [answer], citing [cited], a word at a time, and gives the second
 * opinion [choose] picks.
 */
class FakeAssistant(
    var answer: String = "",
    var cited: List<CitedRecord> = emptyList(),
    var choose: (List<String>) -> Int? = { null },
) : Assistant {
    /** The suggestions each second opinion was asked about. */
    val opinions = mutableListOf<List<String>>()

    /** The care drafted for every plant asked about, and the plants asked about. */
    var draft: DraftedCare? = null
    val drafted = mutableListOf<String>()

    override suspend fun draftCare(name: String): DraftedCare? {
        drafted += name
        return draft
    }

    override suspend fun secondOpinion(thumbnail: String, suggestions: List<String>): Int? {
        opinions += suggestions
        return choose(suggestions)
    }

    /** The questions asked, with the official weed status the screen passed for each. */
    val asked = mutableListOf<Pair<String, String?>>()

    /** The records each question was about, when the app offered it. */
    val about = mutableListOf<List<String>>()

    /** The records it says it was given, which the follow-ups use when [cited] is empty. */
    var considered: List<CitedRecord> = emptyList()

    /** What it says it is reading before it answers, and, when set, what it waits for before going on. */
    var reading = AssistantReply.Reading()
    var hold: CompletableDeferred<Unit>? = null

    /** When set, what it waits for while it says the model is loading. */
    var holdLoading: CompletableDeferred<Unit>? = null

    override val ready: Boolean = true

    override fun ask(subject: AskSubject, question: String, history: List<Pair<String, String>>, weedStatus: String?, about: List<String>, previous: String?): Flow<AssistantReply> = flow {
        asked += question to weedStatus
        this@FakeAssistant.about += about
        emit(reading)
        hold?.await()
        emit(AssistantReply.Loading)
        val words = answer.split(" ")
        holdLoading?.await()
        for (i in 1 until words.size) emit(AssistantReply.Streaming(words.take(i).joinToString(" ")))
        emit(AssistantReply.Done(answer, cited, considered))
    }

    override fun stop() = Unit
}

/** The app with a stand-in for the text model, for tests of search by meaning. */
class MeaningTestApp : PollenplotApp() {
    override fun createContainer(): AppContainer = AppContainer(this, embedder = ConceptEmbedder())
}

/**
 * Stands in for the text model: each vector has one place for each idea, found by its words, so "poisonous" and
 * "toxic" mean the same. Text with none of the ideas gets a place of its own and matches nothing.
 */
class ConceptEmbedder : Embedder {
    private val concepts = listOf(
        setOf("toxic", "poison", "poisonous"),
        setOf("edible", "fruit", "eat"),
        setOf("bird", "birds"),
        setOf("frog", "frogs"),
        setOf("bee", "bees", "pollinator"),
    )

    override fun embedPassage(text: String) = vector(text)

    override fun embedQuery(text: String) = vector(text)

    private fun vector(text: String): FloatArray {
        val words = text.lowercase().split(Regex("[^a-z]+")).toSet()
        val vector = FloatArray(concepts.size + 1) { i -> if (i < concepts.size && concepts[i].any { it in words }) 1f else 0f }
        if (vector.all { it == 0f }) vector[concepts.size] = 1f
        val length = kotlin.math.sqrt(vector.sumOf { (it * it).toDouble() }).toFloat()
        return FloatArray(vector.size) { vector[it] / length }
    }
}

/**
 * Stands in for the on-device models: it finds whatever [regionsFor] says each photo shows, and [animalFor] says the
 * animal in the middle of the frame is. [groupFor] is what the accurate pack would say a photo shows.
 */
class ScriptedIdentifier(
    var animalFor: (Bitmap, LifeGroup) -> List<FoundRegion> = { _, _ -> emptyList() },
    var groupFor: (Bitmap) -> LifeGroup = { LifeGroup.PLANT },
    var regionsFor: (Bitmap) -> List<FoundRegion> = { emptyList() },
) : Identifier {
    /** The groups the camera asked about, in order. */
    val asked = mutableListOf<LifeGroup>()

    /** Whether each photo was looked at for one plant or several, in order. */
    val scopes = mutableListOf<PhotoScope>()

    override suspend fun identify(photo: Bitmap, group: LifeGroup, scope: PhotoScope): Identification {
        asked += group
        scopes += scope
        // A photo of one plant gives the strongest of the plants it shows, as the middle of the frame would.
        val plants = if (scope == PhotoScope.ONE) regionsFor(photo).take(1) else regionsFor(photo)
        val regions = if (group == LifeGroup.PLANT) plants else animalFor(photo, group)
        return Identification(found = regions.isNotEmpty(), regions = regions)
    }

    /** What the quick model says of each camera frame, for the live suggestions. */
    var glanceFor: (Bitmap, LifeGroup) -> TileResult = { _, _ -> TileResult(BoxBp.WHOLE, emptyList(), backgroundBp = 0) }

    override suspend fun glance(frame: Bitmap, group: LifeGroup) = glanceFor(frame, group)

    override suspend fun groupOf(photo: Bitmap) = groupFor(photo)

    override fun close() = Unit
}

/** A gallery held in memory. Photos in [FakeGallery.CAMERA] count as the camera's own album. */
class FakeGallery : Gallery {
    var access = GalleryAccess.FULL
    private val photos = mutableListOf<Pair<GalleryPhoto, Bitmap>>()

    fun add(id: Long, takenAt: Instant, bitmap: Bitmap, albumId: String = CAMERA): GalleryPhoto {
        val photo = GalleryPhoto(id, Uri.parse("content://media/external/images/media/$id"), takenAt, albumId)
        photos += photo to bitmap
        return photo
    }

    override fun access() = access

    override fun photosSince(since: Instant, albums: Set<String>?): List<GalleryPhoto> = photos.map { it.first }
        .filter { !it.takenAt.isBefore(since) && (if (albums == null) it.albumId == CAMERA else it.albumId in albums) }
        .sortedByDescending { it.takenAt }

    override fun albums(): List<Album> = photos.groupBy { it.first.albumId }.map { (id, list) ->
        Album(id ?: "", if (id == CAMERA) "Camera" else id ?: "", list.size, camera = id == CAMERA)
    }

    override fun load(uri: Uri, maxSide: Int): Bitmap? = photos.firstOrNull { it.first.uri == uri }?.second

    override fun takenAt(uri: Uri): Instant? = photos.firstOrNull { it.first.uri == uri }?.first?.takenAt

    companion object {
        const val CAMERA = "camera"
    }
}

/** Painted garden photos: plants as scattered leaves with round flowers, on mulch. */
object TestPhotos {
    class Painted(val box: BoxBp, val leaf: Int, val flower: Int?)

    val bottlebrush = Painted(BoxBp(0, 3_000, 4_000, 9_000), Color.rgb(64, 110, 52), Color.rgb(200, 30, 45))
    val rosemary = Painted(BoxBp(3_500, 1_000, 6_500, 7_000), Color.rgb(88, 120, 96), Color.rgb(150, 160, 220))
    val vine = Painted(BoxBp(6_000, 3_000, 10_000, 9_000), Color.rgb(70, 130, 40), Color.rgb(245, 200, 30))

    /** What the models "found" in the three-plant photo: a bottlebrush, rosemary, and a yellow flower they are unsure of. */
    fun threePlants() = listOf(
        region(bottlebrush, flowering = true, LabelScore("Callistemon citrinus", 7_400), LabelScore("Hibiscus syriacus", 900)),
        region(rosemary, flowering = false, LabelScore("Rosmarinus officinalis", 4_300), LabelScore("Lavandula stoechas", 2_100)),
        region(vine, flowering = false, LabelScore("Hibiscus trionum", 2_600), LabelScore("Hibiscus rosa-sinensis", 1_400)),
    )

    fun region(plant: Painted, flowering: Boolean, vararg labels: LabelScore) =
        FoundRegion(plant.box, mapOf(IdSource.AIY_PLANTS to labels.toList()), paintedPlant(plant, 512), flowering)

    /** A garden bed with [plants] in their boxes, on mulch. */
    fun gardenPhoto(plants: List<Painted> = listOf(bottlebrush, rosemary, vine)): Bitmap {
        val width = 1_600
        val height = 1_200
        val photo = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(photo)
        canvas.drawColor(Color.rgb(104, 80, 58))
        for (plant in plants) {
            val target = Rect(
                plant.box.left * width / BoxBp.FULL,
                plant.box.top * height / BoxBp.FULL,
                plant.box.right * width / BoxBp.FULL,
                plant.box.bottom * height / BoxBp.FULL,
            )
            canvas.drawBitmap(paintedPlant(plant, 512, mulch = false), null, target, null)
        }
        return photo
    }

    /** Leaves of one colour, scattered, with round flowers of another. */
    fun paintedPlant(plant: Painted, size: Int, mulch: Boolean = true): Bitmap {
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        if (mulch) canvas.drawColor(Color.rgb(104, 80, 58))
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val random = Random(plant.leaf)
        val centre = size / 2f
        repeat(90) {
            val angle = random.nextFloat() * 360f
            val reach = random.nextFloat() * size * 0.42f
            val x = centre + reach * cos(Math.toRadians(angle.toDouble())).toFloat()
            val y = centre + reach * sin(Math.toRadians(angle.toDouble())).toFloat()
            paint.color = shade(plant.leaf, random.nextFloat())
            canvas.save()
            canvas.rotate(angle, x, y)
            canvas.drawOval(x - size * 0.09f, y - size * 0.025f, x + size * 0.09f, y + size * 0.025f, paint)
            canvas.restore()
        }
        plant.flower?.let { colour ->
            repeat(16) {
                paint.color = shade(colour, random.nextFloat())
                canvas.drawCircle(centre + (random.nextFloat() - 0.5f) * size * 0.7f, centre + (random.nextFloat() - 0.5f) * size * 0.7f, size * 0.045f, paint)
            }
        }
        return bitmap
    }

    private fun shade(colour: Int, amount: Float): Int {
        val f = 0.75f + amount * 0.4f
        return Color.rgb((Color.red(colour) * f).toInt().coerceAtMost(255), (Color.green(colour) * f).toInt().coerceAtMost(255), (Color.blue(colour) * f).toInt().coerceAtMost(255))
    }
}

/**
 * How long a screen test waits for something to appear. A wait ends as soon as it is met, so this only matters on a
 * slow machine, such as CI running the tests beside lint and the build.
 */
const val WAIT_MS = 30_000L

/**
 * Scrolls to [matcher] once a screen holding it has opened. Right after a press, the screen it opens may not be there
 * yet on a busy machine, so the scroll is tried again until it works or [WAIT_MS] runs out.
 */
fun ComposeContentTestRule.scrollTo(matcher: SemanticsMatcher) {
    waitUntil(WAIT_MS) {
        val scrollers = onAllNodes(hasScrollToNodeAction())
        (0 until scrollers.fetchSemanticsNodes().size).any { runCatching { scrollers[it].performScrollToNode(matcher) }.isSuccess }
    }
}

/**
 * Opens Settings from the Plot and scrolls to [row]. On a busy machine a press on Settings can land while the Plot is
 * still changing and open nothing, so Settings is pressed again when [row] cannot be reached five seconds after a
 * press. Settings has no button of its own named "Settings", so a press never opens it twice.
 */
fun ComposeContentTestRule.openSettingsTo(row: SemanticsMatcher) {
    var pressedAt = 0L
    waitUntil(WAIT_MS) {
        val scrollers = onAllNodes(hasScrollToNodeAction())
        val reached = (0 until scrollers.fetchSemanticsNodes().size).any { runCatching { scrollers[it].performScrollToNode(row) }.isSuccess }
        val due = System.currentTimeMillis() - pressedAt > 5_000L
        if (!reached && due && onAllNodes(hasContentDescription("Settings")).fetchSemanticsNodes().isNotEmpty()) {
            runCatching { onAllNodes(hasContentDescription("Settings")).onFirst().performClick() }
            waitForIdle()
            pressedAt = System.currentTimeMillis()
        }
        reached
    }
}

/**
 * Presses [matcher] once it is on the screen. Right after a press, what it opened, such as a menu, may still be on its
 * way on a busy machine, and pressing too soon finds nothing.
 */
fun ComposeContentTestRule.pressWhenShown(matcher: SemanticsMatcher) {
    waitUntil(WAIT_MS) { onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }
    onAllNodes(matcher).onFirst().performClick()
}

/**
 * Runs [block] on another thread and waits for it while the screen's coroutines go on. The v2 rule runs the screen's
 * coroutines on the main thread, and only while the test waits through the rule, so a `runBlocking` in the test body
 * that needs one of them never ends. A settings update right after a press that saves settings is one: DataStore runs
 * the press's transform in the screen's context, and the test's update waits behind it. Before `setContent`, and for
 * reads of what is already stored, `runBlocking` is fine.
 */
fun <T> ComposeContentTestRule.offMain(block: suspend CoroutineScope.() -> T): T {
    val result = CoroutineScope(Dispatchers.Default).async(block = block)
    try {
        waitUntil(WAIT_MS) { result.isCompleted }
    } finally {
        result.cancel()
    }
    return runBlocking { result.await() }
}

/** Opens a tab's More menu and presses its [item], each once it is on the screen. */
fun ComposeContentTestRule.fromMore(item: String) {
    openMore(hasText(item))
    pressWhenShown(hasText(item))
}

/**
 * Presses More until [shows] is on the screen. On a busy machine a press can land while the screen beneath is still
 * changing, and the menu it opened is gone; a second press only opens the menu again, so it is safe to repeat.
 */
fun ComposeContentTestRule.openMore(shows: SemanticsMatcher) {
    waitUntil(WAIT_MS) {
        if (onAllNodes(shows, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()) return@waitUntil true
        val more = onAllNodes(hasContentDescription("More")).fetchSemanticsNodes()
        if (more.isNotEmpty()) runCatching { onAllNodes(hasContentDescription("More")).onFirst().performClick() }
        waitForIdle()
        onAllNodes(shows, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    }
}

/** Opens a tab's add menu and presses its [item], each once it is on the screen. */
fun ComposeContentTestRule.addFromMenu(item: String) {
    pressWhenShown(hasContentDescription("Open the add menu"))
    pressWhenShown(hasText(item))
}

/** Opens a hive's or a bee hotel's record menu and presses its [item], each once it is on the screen. */
fun ComposeContentTestRule.recordFromMenu(item: String) {
    pressWhenShown(hasContentDescription("Open the record menu"))
    pressWhenShown(hasText(item))
}


/**
 * Reads every guide page, so the screens that show one find it already kept. A page read while its screen waits comes
 * back from another thread, and under Robolectric that now and then never reached the screen.
 */
suspend fun io.github.wkoller.pollenplot.data.guides.GuideLibrary.readAll() {
    io.github.wkoller.pollenplot.domain.guide.GuideSection.entries.forEach { section(it) }
}

/**
 * Makes FileProvider read its folders again. It keeps them in a static map the first time it shares a file, and each
 * Robolectric test has a cache folder of its own, so a later test's files would lie outside the folders it kept.
 */
fun forgetSharedFolders() {
    val cache = androidx.core.content.FileProvider::class.java.getDeclaredField("sCache").apply { isAccessible = true }
    synchronized(cache.get(null)!!) { (cache.get(null) as MutableMap<*, *>).clear() }
}
