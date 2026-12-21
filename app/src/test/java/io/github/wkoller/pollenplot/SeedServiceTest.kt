package io.github.wkoller.pollenplot

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.ListenableWorker
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import io.github.wkoller.pollenplot.TestPhotos.bottlebrush
import io.github.wkoller.pollenplot.TestPhotos.rosemary
import io.github.wkoller.pollenplot.domain.bees.stingless.Facing
import io.github.wkoller.pollenplot.domain.garden.PotMaterial
import io.github.wkoller.pollenplot.domain.garden.WaterKind
import io.github.wkoller.pollenplot.domain.id.DetectionStatus
import io.github.wkoller.pollenplot.domain.id.LabelScore
import io.github.wkoller.pollenplot.domain.id.PhotoOrigin
import io.github.wkoller.pollenplot.domain.irrigation.WaterMethod
import io.github.wkoller.pollenplot.domain.plants.AuState
import io.github.wkoller.pollenplot.domain.plants.Soil
import io.github.wkoller.pollenplot.domain.plants.Sun
import io.github.wkoller.pollenplot.domain.seed.SeedRead
import io.github.wkoller.pollenplot.domain.seed.SeedVerdict
import io.github.wkoller.pollenplot.seed.AnswerReceived
import io.github.wkoller.pollenplot.seed.RoundStart
import io.github.wkoller.pollenplot.seed.SeedChoices
import io.github.wkoller.pollenplot.seed.SeedPhotosWorker
import io.github.wkoller.pollenplot.seed.SeedReview
import io.github.wkoller.pollenplot.seed.SeedTarget
import io.github.wkoller.pollenplot.seed.PlantChoice
import io.github.wkoller.pollenplot.seed.ZoneChoice
import android.content.Intent
import android.net.Uri
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Duration
import java.time.Instant

/**
 * "Add from photos" from the photos chosen to what is added: rounds numbered on, the models' look at each photo, the
 * answers read and merged, the check against the models' finds, the import, its undo and the end of the session.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = TestApp::class)
class SeedServiceTest {
    private val app: TestApp get() = ApplicationProvider.getApplicationContext()
    private val container get() = app.container
    private val seed get() = container.seed
    private val garden get() = container.garden

    @Before
    fun setUp() {
        WorkManagerTestInitHelper.initializeTestWorkManager(app)
        forgetSharedFolders()
        // The models are run by the test, so it knows when they are done.
        container.lookAtSeedPhotos = {}
        app.identifier.regionsFor = { photo ->
            when (photo.width) {
                // The first photo, a bed of bottlebrush and rosemary.
                BED_WIDTH -> listOf(
                    TestPhotos.region(bottlebrush, flowering = true, LabelScore("Callistemon citrinus", 7_400)),
                    TestPhotos.region(rosemary, flowering = false, LabelScore("Rosmarinus officinalis", 4_300)),
                )
                // The third photo, the bottlebrush again.
                AGAIN_WIDTH -> listOf(TestPhotos.region(bottlebrush, flowering = true, LabelScore("Callistemon citrinus", 7_000)))
                // The second photo, of mulch, holds nothing the models know.
                MULCH_WIDTH -> emptyList()
                // A part of a photo the assistant pointed to, looked at on its own.
                else -> listOf(TestPhotos.region(rosemary, flowering = false, LabelScore("Westringia fruticosa", 6_500)))
            }
        }
        runBlocking {
            container.knowledge.await()
            container.knowledge.awaitFauna()
            container.settingsStore.update { it.copy(gardenState = AuState.QLD) }
        }
    }

    private fun photos(vararg bitmaps: Bitmap): List<Uri> = bitmaps.mapIndexed { i, bitmap ->
        app.gallery.add(100L + app.gallery.photosSince(Instant.EPOCH, null).size + i, Instant.now().minus(Duration.ofDays(1)), bitmap).uri
    }

    private fun bed() = TestPhotos.gardenPhoto(listOf(bottlebrush, rosemary))

    private fun mulch() = Bitmap.createBitmap(MULCH_WIDTH, 900, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.rgb(104, 80, 58)) }

    private fun bottlebrushAgain() = Bitmap.createScaledBitmap(TestPhotos.gardenPhoto(listOf(bottlebrush)), AGAIN_WIDTH, 1_125, true)

    /** Round 1 of two photos, looked at by the models and answered. */
    private fun firstRound(): SeedReview = runBlocking {
        val started = seed.startRound(photos(bed(), mulch()))
        assertEquals(RoundStart.Started(1, 2, 0), started)
        assertTrue(seed.lookAtWaiting())
        assertEquals(AnswerReceived.Saved(1, 0), seed.receive(ROUND_ONE))
        seed.review()!!
    }

    @Test
    fun aRoundIsNumberedCopiedAndKeptOutOfTheReviewQueue() = runBlocking {
        seed.startRound(photos(bed(), mulch()))
        val session = seed.store.read()!!
        assertEquals(listOf(1, 2), session.photos.map { it.number })
        // The copies sent are no more than 1,600 pixels across, and the models' copies wait for them.
        val copy = seed.store.shareFile(1, 1)
        assertTrue(copy.exists())
        val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }.also { BitmapFactory.decodeFile(copy.path, it) }
        assertTrue(maxOf(size.outWidth, size.outHeight) <= 1_600)
        // Its number sits in a white box in the top-left corner, on a photo of mulch.
        val stamped = BitmapFactory.decodeFile(seed.store.shareFile(1, 2).path)
        val inside = (minOf(stamped.width, stamped.height) / 10 * 0.4f).toInt()
        val corner = stamped.getPixel(inside, inside)
        assertTrue(Color.red(corner) > 230 && Color.green(corner) > 230 && Color.blue(corner) > 230)
        assertTrue(Color.red(stamped.getPixel(stamped.width / 2, stamped.height / 2)) < 140)
        assertTrue(seed.store.workFile(2).exists())

        // The worker keeps each photo, even one with nothing found, as a photo shared with an assistant.
        val result = TestListenableWorkerBuilder<SeedPhotosWorker>(app).build().doWork()
        assertEquals(ListenableWorker.Result.success(), result)
        val looked = seed.store.read()!!
        assertTrue(looked.photos.all { it.done && it.photoId != null })
        assertFalse(seed.store.workFile(1).exists())
        assertTrue(looked.photos.all { garden.photoOrigin(it.photoId!!) == PhotoOrigin.ASSISTANT })
        assertEquals(2, garden.findsInPhoto(looked.photos[0].photoId!!).size)
        assertEquals(0, garden.findsInPhoto(looked.photos[1].photoId!!).size)
        // Their finds wait for the answer, not in the Review queue.
        assertEquals(0, garden.pendingReviewCount.first())
    }

    @Test
    fun theAnswerIsCheckedAgainstTheModels() {
        val review = firstRound()
        val bottlebrush = review.plant("p1")!!
        assertEquals("Melaleuca citrina", bottlebrush.name.speciesName)
        assertEquals(SeedVerdict.AGREES, bottlebrush.verdict)
        assertEquals(1, bottlebrush.finds.size)
        // The models found nothing where the assistant saw Westringia, so they looked at that part on its own.
        val westringia = review.plant("p2")!!
        assertEquals(SeedVerdict.AGREES, westringia.verdict)
        assertEquals(1, westringia.finds.size)
        // The rosemary the answer did not name is offered on its own.
        assertEquals(listOf("Rosmarinus officinalis"), review.alsoFound.map { it.candidates.first().label })
        assertEquals("Front bed from the path", review.photos.first { it.number == 1 }.note)
        assertEquals(1, review.animals.size)

        // A second look makes no second find.
        val again = runBlocking { seed.review()!! }
        assertEquals(westringia.finds.map { it.id }, again.plant("p2")!!.finds.map { it.id })
    }

    @Test
    fun aSecondRoundCarriesOnAndMerges() = runBlocking {
        firstRound()
        val started = seed.startRound(photos(bottlebrushAgain()))
        assertEquals(RoundStart.Started(2, 1, 0), started)
        assertEquals(3, seed.store.read()!!.round(2)!!.firstPhoto)
        val prompt = seed.prompt(2)
        assertTrue(prompt, prompt.contains("p1"))
        assertTrue(prompt, prompt.contains("Front bed"))
        seed.lookAtWaiting()
        // The answer names neither its round nor a known key's name, only the photo and the key.
        assertTrue(seed.receive(ROUND_TWO) is AnswerReceived.Saved)
        val review = seed.review()!!
        val bottlebrush = review.plant("p1")!!
        assertEquals(3, bottlebrush.draft.quantity)
        assertEquals(2, bottlebrush.finds.size)
        assertEquals(2, review.plants.size)
    }

    @Test
    fun anImportAddsWhatWasChosenAndUndoTakesItBack() = runBlocking {
        val review = firstRound()
        val choices = defaults(review)
        val batch = seed.import(review, choices)

        val zone = garden.zoneList.first().single { it.name == "Front bed" }
        assertEquals(Sun.FULL_SUN, zone.sun)
        assertEquals(Soil.LOAM, zone.soil)
        val plants = garden.plantList.first()
        val bottlebrush = plants.single { it.speciesName == "Melaleuca citrina" }
        assertEquals(2, bottlebrush.quantity)
        assertEquals(setOf(zone.id), bottlebrush.zoneIds.toSet())
        val westringia = plants.single { it.speciesName == "Westringia fruticosa" }
        val pot = container.pots.pots.first()[westringia.id]
        assertEquals(300, pot?.diameterMm)
        assertEquals(PotMaterial.TERRACOTTA, pot?.material)
        assertEquals(DetectionStatus.CONFIRMED, garden.detection(review.plant("p1")!!.finds.single().id)!!.status)
        // The assistant's names were let stand, so they are not recorded as the user's answers to the models.
        assertTrue(container.database.detectionDao().decided().all { it.chosenLabel == null })
        val line = container.water.lines.first().single()
        assertEquals("Front drip", line.name)
        assertEquals(WaterMethod.DRIP_LINE, line.method)
        assertEquals(setOf(zone.id), line.zoneIds)
        assertEquals(WaterKind.BIRD_BATH, container.habitat.water.first().single().kind)
        assertEquals(Facing.N, container.hotels.hotels.first().single().facing)
        assertEquals("Rainbow lorikeet", garden.sightingList.first().single().label)
        assertTrue(garden.search("Front bed").any { it.recordId == zone.id })
        assertEquals(7, batch.count)

        seed.undo(batch)
        assertTrue(garden.zoneList.first().isEmpty())
        assertTrue(garden.plantList.first().isEmpty())
        assertTrue(container.water.lines.first().isEmpty())
        assertTrue(container.habitat.water.first().isEmpty())
        assertTrue(container.hotels.hotels.first().isEmpty())
        assertTrue(garden.sightingList.first().isEmpty())
        assertEquals(DetectionStatus.NEEDS_REVIEW, garden.detection(review.plant("p1")!!.finds.single().id)!!.status)
        assertNull(seed.store.read()!!.importedAt)

        // Ending the session lets the finds not used wait in the Review queue.
        seed.end()
        assertNull(seed.store.read())
        assertTrue(garden.pendingReviewCount.first() > 0)
    }

    @Test
    fun anEditedNameIsRecordedAsTheUsersAnswer() = runBlocking {
        val review = firstRound()
        val choices = defaults(review).let { it.copy(plants = it.plants + ("p1" to it.plants.getValue("p1").copy(speciesName = "Melaleuca viminalis", edited = true))) }
        seed.import(review, choices)
        val decided = container.database.detectionDao().decided()
        assertTrue(decided.any { it.chosenSpecies == "Melaleuca viminalis" })
    }

    @Test
    fun removingARoundLetsGoOfItsPhotosAndAnswer() = runBlocking {
        val review = firstRound()
        val photoIds = seed.store.read()!!.photoIds.values.toList()
        seed.removeRound(1)
        assertNull(seed.store.read())
        assertTrue(photoIds.all { garden.photo(it) == null })
        assertFalse(seed.store.shareFile(1, 1).exists())
        assertTrue(review.plants.isNotEmpty())
    }

    @Test
    fun anAnswerWithoutPhotosStartsASession() = runBlocking {
        assertTrue(seed.receive(ROUND_ONE) is AnswerReceived.Saved)
        val review = seed.review()!!
        assertEquals(2, review.plants.size)
        assertTrue(review.plants.all { it.verdict == SeedVerdict.NOT_CHECKED })
    }

    @Test
    fun anAnswerThatCannotBeReadIsNotKept() = runBlocking {
        assertEquals(AnswerReceived.Failed(SeedRead.Reason.NO_BLOCK), seed.receive("Here are your plants: a grevillea."))
        assertNull(seed.store.read())
    }

    @Test
    fun theSendIntentCarriesThePhotosAndThePrompt() = runBlocking {
        seed.startRound(photos(bed(), mulch()))
        val intent = seed.sendIntent(1, SeedTarget.CLAUDE)!!
        assertEquals(Intent.ACTION_SEND_MULTIPLE, intent.action)
        assertEquals("com.anthropic.claude", intent.`package`)
        assertEquals(2, intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)!!.size)
        assertTrue(intent.getStringExtra(Intent.EXTRA_TEXT)!!.contains("pollenplot-seed"))
        assertTrue(intent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
        assertNotNull(seed.sendIntent(1, SeedTarget.OTHER))
    }

    private fun defaults(review: SeedReview) = SeedChoices(
        zones = review.draft.zones.associate { it.key to ZoneChoice(true, it.name, it.kind, it.sun, it.soil) },
        plants = review.plants.associate { it.key to PlantChoice(true, it.name.speciesName, it.name.customName, it.draft.quantity, it.draft.zone) },
        structures = review.draft.structures.indices.toSet(),
        watering = review.draft.watering.indices.toSet(),
        waterFeatures = review.draft.waterFeatures.indices.toSet(),
        beeHotels = review.draft.beeHotels.indices.toSet(),
        animals = review.animals.indices.toSet(),
        alsoFound = emptySet(),
    )

    companion object {
        const val BED_WIDTH = 1_600
        const val AGAIN_WIDTH = 1_500
        const val MULCH_WIDTH = 1_200

        /** A first answer: the bed, a bottlebrush where the models found one, Westringia where they found nothing. */
        val ROUND_ONE = """
            Here is what I can see in your two photos.

            ```pollenplot-seed
            {"format": "pollenplot-seed", "version": 1, "round": 1,
             "photos": [{"n": 1, "shows": "Front bed from the path"}, {"n": 2, "shows": "Mulch by the fence"}],
             "zones": [{"key": "z1", "name": "Front bed", "kind": "garden_bed", "sun": "full_sun", "soil": "loam", "widthM": 4, "lengthM": 1.5, "mulched": true}],
             "plants": [
              {"key": "p1", "zone": "z1", "scientific": "Callistemon citrinus", "common": "Crimson bottlebrush", "quantity": 2, "sure": "high", "seen": [{"photo": 1, "box": [300, 0, 900, 400]}]},
              {"key": "p2", "zone": "z1", "scientific": "Westringia fruticosa", "common": "Coastal rosemary", "quantity": 1, "sure": "medium", "inPot": true, "pot": {"material": "terracotta", "diameterCm": 30}, "seen": [{"photo": 1, "box": [0, 600, 300, 950]}]}
             ],
             "watering": [{"name": "Front drip", "method": "drip_line", "zones": ["z1"]}],
             "waterFeatures": [{"zone": "z1", "kind": "bird_bath"}],
             "beeHotels": [{"zone": "z1", "facing": "north"}],
             "animals": [{"scientific": "Trichoglossus moluccanus", "common": "Rainbow lorikeet", "zone": "z1"}],
             "notes": ["The bed looks dry along the path."]}
            ```
        """.trimIndent()

        /** A second answer, which adds a photo of the bottlebrush and gives the new total by its key. */
        val ROUND_TWO = """
            ```pollenplot-seed
            {"format": "pollenplot-seed", "version": 1,
             "photos": [{"n": 3, "shows": "The bottlebrush from the lawn"}],
             "plants": [{"key": "p1", "zone": "z1", "quantity": 3, "seen": [{"photo": 3, "box": [300, 0, 900, 400]}]}]}
            ```
        """.trimIndent()
    }
}
