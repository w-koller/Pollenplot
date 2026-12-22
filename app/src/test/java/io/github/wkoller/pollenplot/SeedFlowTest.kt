package io.github.wkoller.pollenplot

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.printToString
import androidx.core.app.ActivityOptionsCompat
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.testing.WorkManagerTestInitHelper
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import coil3.imageDecoderEnabled
import io.github.wkoller.pollenplot.SeedServiceTest.Companion.AGAIN_WIDTH
import io.github.wkoller.pollenplot.SeedServiceTest.Companion.BED_WIDTH
import io.github.wkoller.pollenplot.SeedServiceTest.Companion.MULCH_WIDTH
import io.github.wkoller.pollenplot.SeedServiceTest.Companion.ROUND_ONE
import io.github.wkoller.pollenplot.SeedServiceTest.Companion.ROUND_TWO
import io.github.wkoller.pollenplot.TestPhotos.bottlebrush
import io.github.wkoller.pollenplot.TestPhotos.rosemary
import io.github.wkoller.pollenplot.data.prefs.Settings
import io.github.wkoller.pollenplot.data.prefs.ThemeChoice
import io.github.wkoller.pollenplot.domain.id.LabelScore
import io.github.wkoller.pollenplot.domain.plants.AuState
import io.github.wkoller.pollenplot.ui.nav.AppRoot
import io.github.wkoller.pollenplot.ui.theme.PollenplotTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.Duration
import java.time.Instant

/** "Add from photos" on screen: the rounds sent and pasted, the review, the import and its summary, and the setup step. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = TestApp::class, qualifiers = "en-rAU-w411dp-h891dp-xxhdpi")
class SeedFlowTest {
    @get:Rule
    val compose = createComposeRule()

    private val app: TestApp get() = ApplicationProvider.getApplicationContext()
    private val container get() = app.container

    /** What the photo picker answers with next. */
    private var picked: List<Uri> = emptyList()

    @Before
    fun setUp() {
        WorkManagerTestInitHelper.initializeTestWorkManager(app)
        forgetSharedFolders()
        @OptIn(DelicateCoilApi::class)
        SingletonImageLoader.setUnsafe(ImageLoader.Builder(app).coroutineContext(Dispatchers.Unconfined).imageDecoderEnabled(false).build())
        container.lookAtSeedPhotos = {}
        app.identifier.regionsFor = { photo ->
            when (photo.width) {
                BED_WIDTH -> listOf(
                    TestPhotos.region(bottlebrush, flowering = true, LabelScore("Callistemon citrinus", 7_400)),
                    TestPhotos.region(rosemary, flowering = false, LabelScore("Rosmarinus officinalis", 4_300)),
                )
                AGAIN_WIDTH -> listOf(TestPhotos.region(bottlebrush, flowering = true, LabelScore("Callistemon citrinus", 7_000)))
                MULCH_WIDTH -> emptyList()
                else -> listOf(TestPhotos.region(rosemary, flowering = false, LabelScore("Westringia fruticosa", 6_500)))
            }
        }
        runBlocking {
            container.knowledge.await()
            container.knowledge.awaitFauna()
            container.settingsStore.update { it.copy(gardenState = AuState.QLD) }
        }
    }

    private fun photo(id: Long, bitmap: Bitmap): Uri = app.gallery.add(id, Instant.now().minus(Duration.ofDays(1)), bitmap).uri

    private fun bed() = TestPhotos.gardenPhoto(listOf(bottlebrush, rosemary))

    private fun mulch() = Bitmap.createBitmap(MULCH_WIDTH, 900, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.rgb(104, 80, 58)) }

    private fun show(settings: Settings = Settings(gardenState = AuState.QLD), open: String? = null, setup: Boolean = false) {
        val picker = object : ActivityResultRegistryOwner {
            override val activityResultRegistry = object : ActivityResultRegistry() {
                override fun <I, O> onLaunch(requestCode: Int, contract: ActivityResultContract<I, O>, input: I, options: ActivityOptionsCompat?) {
                    @Suppress("UNCHECKED_CAST")
                    dispatchResult(requestCode, picked as O)
                }
            }
        }
        compose.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides picker) {
                PollenplotTheme(settings) { Surface { AppRoot(app.container, open = open, setup = setup) } }
            }
        }
    }

    private fun clipboard() = app.getSystemService(ClipboardManager::class.java)

    private fun copy(text: String) = clipboard().setPrimaryClip(ClipData.newPlainText("answer", text))

    /** A session of one round, looked at and answered, made before the screen opens. */
    private fun answeredRound() = runBlocking {
        container.seed.startRound(listOf(photo(1, bed()), photo(2, mulch())))
        container.seed.lookAtWaiting()
        container.seed.receive(ROUND_ONE)
    }

    @Test
    fun aGardenIsAddedFromPhotos() {
        picked = listOf(photo(1, bed()), photo(2, mulch()))
        show()
        compose.openSettingsTo(hasText("Add from photos"))
        compose.onNodeWithText("Add from photos").performClick()
        waitFor(hasText("Your garden from photos"))
        shot("seed_intro")

        compose.onNodeWithText("Choose photos").performClick()
        waitFor(hasText("Photos 1 to 2"))
        // Neither Claude nor Gemini is on this phone, so the photos go through the share sheet.
        compose.onNodeWithText("Send to another app").performClick()
        val chooser = waitForStarted()
        assertEquals(Intent.ACTION_CHOOSER, chooser.action)
        val send = chooser.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)!!
        assertEquals(Intent.ACTION_SEND_MULTIPLE, send.action)
        assertEquals(2, send.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)!!.size)
        assertTrue(send.getStringExtra(Intent.EXTRA_TEXT)!!.contains("pollenplot-seed"))
        // The prompt is on the clipboard too, for an app that drops the text.
        assertTrue(clipboard().primaryClip!!.getItemAt(0).text.contains("pollenplot-seed"))

        compose.offMain { container.seed.lookAtWaiting() }
        waitFor(hasText("Pollenplot's models have looked at every photo."))
        shot("seed_send")

        copy(ROUND_ONE)
        compose.onNodeWithText("Paste the answer").performClick()
        waitFor(hasText("Crimson bottlebrush"))
        compose.onAllNodes(hasText("The models agree")).onFirst().assertExists()
        shot("seed_review")
        compose.scrollTo(hasText("Pollenplot also found"))
        shot("seed_review_more")

        compose.onNodeWithText("Add 7 records").performClick()
        waitFor(hasText("Added to your garden"))
        waitFor(hasText("bucket test", substring = true))
        shot("seed_summary")
        compose.onNodeWithText("Done").performClick()
        waitFor(hasText("Today"))
        val zones = runBlocking { container.garden.zoneList.first() }
        assertEquals(listOf("Front bed"), zones.map { it.name })
        assertEquals(null, runBlocking { container.seed.store.read() })
    }

    @Test
    fun aSecondRoundAddsToTheFirstAndCanBeRemoved() {
        answeredRound()
        picked = listOf(photo(3, Bitmap.createScaledBitmap(TestPhotos.gardenPhoto(listOf(bottlebrush)), AGAIN_WIDTH, 1_125, true)))
        show()
        compose.openSettingsTo(hasText("Add from photos"))
        compose.onNodeWithText("Add from photos").performClick()
        waitFor(hasText("2 plants"))
        compose.scrollTo(hasText("Add more photos"))
        compose.onNodeWithText("Add more photos").performClick()
        waitFor(hasText("Photo 3"))
        compose.offMain { container.seed.lookAtWaiting() }
        copy(ROUND_TWO)
        compose.onNodeWithText("Paste the answer").performClick()
        compose.scrollTo(hasText("Round 2"))
        compose.scrollTo(hasText("3 plants"))
        shot("seed_rounds")

        compose.scrollTo(hasText("Round 2"))
        compose.onAllNodes(hasText("Remove round")).fetchSemanticsNodes().size.let { assertEquals(2, it) }
        compose.onAllNodes(hasText("Remove round"))[1].performClick()
        // The dialog's own button says the same, so the last one is pressed.
        waitFor(hasText("Remove round"))
        compose.onAllNodes(hasText("Remove round")).let { it[it.fetchSemanticsNodes().size - 1].performClick() }
        waitFor(hasText("Removed round 2."))
        compose.scrollTo(hasText("2 plants"))
    }

    @Test
    fun selectAllLeavesAPlantInDoubtUnticked() {
        runBlocking {
            container.seed.startRound(listOf(photo(1, bed()), photo(2, mulch())))
            container.seed.lookAtWaiting()
            // The assistant says it is not sure of a third plant, and the models have not seen it.
            val doubted = """             "plants": [
              {"key": "p3", "zone": "z1", "scientific": "Banksia integrifolia", "common": "Coast banksia", "quantity": 1, "sure": "low"},"""
            container.seed.receive(ROUND_ONE.replace(""" "plants": [""", doubted))
        }
        show()
        compose.openSettingsTo(hasText("Add from photos"))
        compose.onNodeWithText("Add from photos").performClick()
        waitFor(hasText("Add 7 records"))
        compose.onNodeWithText("Clear all").performClick()
        waitFor(hasText("Add 0 records"))
        compose.onNodeWithText("Select all").performClick()
        waitFor(hasText("1 plant is in doubt and stays unticked.", substring = true))
        shot("seed_select_all")
        compose.onNodeWithText("Clear all").assertExists()
    }

    @Test
    fun aSharedAnswerOpensTheReview() {
        container.seedInbox.value = ROUND_ONE
        show(open = MainActivity.OPEN_SEED)
        waitFor(hasText("Crimson bottlebrush"))
        // No photos came with it, so the models had nothing to check.
        compose.onAllNodes(hasText("Not checked")).onFirst().assertExists()
        assertLabelled("seed_review")
    }

    @Test
    fun anAnswerThatCannotBeReadSaysWhy() {
        runBlocking { container.seed.startRound(listOf(photo(1, bed()))) }
        show(open = MainActivity.OPEN_SEED)
        waitFor(hasText("Photo 1"))
        copy("Here are your plants: a grevillea and some lomandra.")
        compose.onNodeWithText("Paste the answer").performClick()
        waitFor(hasText("This text holds no pollenplot-seed block", substring = true))
        shot("seed_paste_failed")
    }

    @Test
    fun theSetupPassesOverZonesOnceAGardenIsAdded() {
        runBlocking { container.seed.receive(ROUND_ONE) }
        show(setup = true)
        waitFor(hasText("Welcome to Pollenplot"))
        compose.onNodeWithText("Start").performClick()
        waitFor(hasText("Where is your garden?"))
        compose.onNodeWithText("Skip").performClick()
        waitFor(hasText("Identification models"))
        compose.onNodeWithText("Skip").performClick()
        waitFor(hasText("Set up from photos"))
        compose.onNodeWithText("Set up from photos").performClick()
        waitFor(hasText("Crimson bottlebrush"))
        compose.onNodeWithText("Add 7 records").performClick()
        waitFor(hasText("Added to your garden"))
        compose.onNodeWithText("Done").performClick()
        waitFor(hasText("Notifications and photos"))
    }

    @Test
    fun theReviewInTheDark() {
        answeredRound()
        show(Settings(gardenState = AuState.QLD, theme = ThemeChoice.DARK), open = MainActivity.OPEN_SEED)
        waitFor(hasText("Crimson bottlebrush"))
        shot("seed_review_dark")
    }

    @Test
    @Config(qualifiers = "en-rAU-w900dp-h600dp-xhdpi")
    fun theReviewOnAWideScreen() {
        answeredRound()
        show(open = MainActivity.OPEN_SEED)
        compose.scrollTo(hasText("Crimson bottlebrush"))
        shot("seed_review_wide")
    }

    @Test
    @Config(fontScale = 2.0f)
    fun theReviewWithLargeText() {
        answeredRound()
        show(open = MainActivity.OPEN_SEED)
        compose.scrollTo(hasText("Crimson bottlebrush"))
        shot("large_seed_review")
        compose.scrollTo(hasText("Send"))
        compose.onNodeWithText("Send").performClick()
        compose.scrollTo(hasText("Paste the answer"))
        shot("large_seed_send")
        assertLabelled("seed_send")
    }

    private fun waitForStarted(): Intent {
        var started: Intent? = null
        compose.waitUntil(WAIT_MS) {
            started = shadowOf(app).nextStartedActivity
            started != null
        }
        return started!!
    }

    private fun waitFor(matcher: SemanticsMatcher) {
        try {
            compose.waitUntil(WAIT_MS) { compose.onAllNodes(matcher, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        } catch (e: ComposeTimeoutException) {
            println(compose.onRoot(useUnmergedTree = true).printToString())
            throw e
        }
    }

    /** Fails when a control that can be pressed has no words for a screen reader to say. */
    private fun assertLabelled(screen: String) {
        compose.waitForIdle()
        val unlabelled = mutableListOf<String>()
        fun check(node: SemanticsNode) {
            val config = node.config
            if (SemanticsActions.OnClick in config) {
                val words = listOfNotNull(
                    config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString(" "),
                    config.getOrNull(SemanticsProperties.Text)?.joinToString(" ") { it.text },
                    config.getOrNull(SemanticsProperties.EditableText)?.text,
                ).joinToString(" ").trim()
                if (words.isEmpty()) unlabelled += "${config.getOrNull(SemanticsProperties.Role) ?: "Control"} at ${node.boundsInRoot}"
            }
            node.children.forEach(::check)
        }
        compose.onAllNodes(isRoot()).fetchSemanticsNodes().forEach(::check)
        assertTrue("On $screen, these say nothing to a screen reader: $unlabelled", unlabelled.isEmpty())
    }

    private fun shot(name: String) {
        compose.waitForIdle()
        val dir = File(System.getProperty("screenshots.dir") ?: "build/screenshots").apply { mkdirs() }
        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
