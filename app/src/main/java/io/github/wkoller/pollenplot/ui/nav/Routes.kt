package io.github.wkoller.pollenplot.ui.nav

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import io.github.wkoller.pollenplot.R
import kotlinx.serialization.Serializable

@Serializable data object PlotRoute

@Serializable data object RhythmsRoute

@Serializable data object WildlifeRoute

@Serializable data object BeesRoute

@Serializable data object WaterRoute

@Serializable data object SettingsRoute

@Serializable data object AboutRoute

@Serializable data object LicencesRoute

/** One licence file from assets/licences. */
@Serializable data class LicenceTextRoute(val file: String)

@Serializable data class ZoneRoute(val id: String)

@Serializable data class ZoneEditRoute(val id: String)

@Serializable data class PlantRoute(val id: String)

/** The user's corrections to a plant's facts, which apply to every plant of its species. */
@Serializable data class EditFactsRoute(val plantId: String)

/** Records a feed, starting with [zoneId] chosen when it opens from a zone. */
@Serializable data class FeedRoute(val zoneId: String? = null)

/** A fertiliser or conditioner the user adds. */
@Serializable data object OwnProductRoute

/** Logs a problem on a plant. */
@Serializable data class LogProblemRoute(val plantId: String)

/** One problem and its treatments. */
@Serializable data class ProblemRoute(val id: String)

/** Adds water for wildlife to a zone, or with [featureId] opens one. */
@Serializable data class WaterFeatureRoute(val zoneId: String? = null, val featureId: String? = null)

/** Records a treatment of a problem on a plant. */
@Serializable data class TreatmentRoute(val problemId: String, val plantId: String)

/** The pot a plant grows in. */
@Serializable data class PotEditRoute(val plantId: String)

/** Records care done to a plant, such as repotting it, or with [pruning] a prune. */
@Serializable data class PlantEventRoute(val plantId: String, val pruning: Boolean = false)

/** Records a harvest from a plant, or with [harvestId] opens one. */
@Serializable data class HarvestRoute(val plantId: String, val harvestId: String? = null)

/** One photo a plant was found in, with the find outlined. */
@Serializable data class PlantPhotoRoute(val photoId: String, val detectionId: String? = null)

/** Adds a plant, optionally into a zone or starting from a species chosen elsewhere, such as in search. */
@Serializable data class AddPlantRoute(val zoneId: String? = null, val species: String? = null, val wishId: String? = null)

@Serializable data object SearchRoute

/** Plants that died or were removed. */
@Serializable data object GraveyardRoute
@Serializable data object CompostRoute
@Serializable data object CalendarRoute
@Serializable data class CalendarDayRoute(val epochDay: Long)
@Serializable data class CompostBinRoute(val id: String)

/** The plant library, optionally opened from a zone, which is then offered first for what is added. */
@Serializable data class LibraryRoute(val zoneId: String? = null)

/** Identify with the camera, or check whether a plant is a weed. [group] is what the camera starts out looking for. */
@Serializable data class IdentifyRoute(val checkingWeed: Boolean = false, val group: String? = null, val field: Boolean = false)

/** One kind of animal seen in the yard, by its knowledge base name or the name it was recorded under. */
@Serializable data class AnimalRoute(val key: String)

/** One sighting, to see, change or delete. */
@Serializable data class SightingRoute(val id: String)

/** A sighting without a photo, optionally in a zone. */
@Serializable data class AddSightingRoute(val zoneId: String? = null)

/** One honey bee hive. */
@Serializable data class HiveRoute(val id: String)

/** A new honey bee hive, or a hive's details to change. */
@Serializable data class HiveEditRoute(val id: String? = null)

/** A new record for a hive, of a kind named by [HoneyRecordKind]. */
@Serializable data class HoneyRecordRoute(val hiveId: String, val kind: String)

/** One stingless bee hive. */
@Serializable data class NativeHiveRoute(val id: String)

/** A new stingless bee hive, or a hive's details to change. */
@Serializable data class NativeHiveEditRoute(val id: String? = null)

/** A new record for a stingless bee hive, starting on a kind named by `NativeLogKind`. */
@Serializable data class NativeLogRoute(val hiveId: String, val kind: String)

/** One bee hotel. */
@Serializable data class HotelRoute(val id: String)

/** A new bee hotel, or a hotel's details to change. */
@Serializable data class HotelEditRoute(val id: String? = null)

/** A look at a bee hotel. */
@Serializable data class HotelLookRoute(val hotelId: String)

/** Upkeep of a bee hotel. */
@Serializable data class HotelUpkeepRoute(val hotelId: String)

/** Exporting the garden's records as files, with [focus] naming the tab it was opened from. */
@Serializable data class ExportRoute(val focus: String? = null)

/** The report opened from the Bees tab, with the bees' parts chosen. */
const val FOCUS_BEES = "bees"

/** The report opened from the Water tab, with watering chosen. */
const val FOCUS_WATER = "water"

/** Saving a backup of everything, and restoring one. */
@Serializable data object BackupRoute

/** A new watering line, or a line's details to change. */
@Serializable data class LineEditRoute(val id: String? = null)

/** A page of a guide, by its id, such as `honey/varroa`. */
@Serializable data class GuideRoute(val id: String)

@Serializable data object GuidesRoute

/** Questions to Gemma 4 about a plant in the garden, a kind of animal, or, with neither, the whole garden. */
@Serializable data class AskRoute(val plantId: String? = null, val animalKey: String? = null)

/** Plants found in photos, waiting for review. */
@Serializable data object ReviewRoute

/** Settings › Photo scanning. */
@Serializable data object ScanSettingsRoute

/** Settings › Models. */
@Serializable data object ModelsRoute

/** Settings › Garden location. */
@Serializable data object GardenLocationRoute

/** The first-launch setup; [again] when it was opened from Settings, so finishing goes back there. */
@Serializable data class SetupRoute(val again: Boolean = false)

/** "Add from photos" with Claude or Gemini; from the setup, it returns whether anything was added. */
@Serializable data class SeedRoute(val setup: Boolean = false)

/** The setup's saved state key that says whether "Add from photos" added anything. */
const val SEEDED = "seeded"

/** The weeds in the garden and near it. */
@Serializable data object WeedsRoute

/** About › Data sources. */
@Serializable data object DataSourcesRoute

/**
 * A plant compared with photos recorded in Australia: a suggestion for a photo ([detectionId]), a plant in the garden
 * ([plantId]), or a council entry ([botanical]) from the Weed finder.
 */
@Serializable data class CompareRoute(val species: String, val botanical: String? = null, val detectionId: String? = null, val plantId: String? = null)

/** Finds a weed on the council's list by what it looks like. From a photo, its suggestions come first. */
@Serializable data class WeedFinderRoute(val detectionId: String? = null)

/** The wishlist of plants to grow. */
@Serializable data object WishlistRoute

/** One plant on the wishlist. */
@Serializable data class WishRoute(val id: String)

/** The main tabs, in the order they appear in the navigation bar. */
enum class TopLevelTab(
    val route: Any,
    @StringRes val label: Int,
    @DrawableRes val icon: Int,
    @DrawableRes val selectedIcon: Int,
) {
    PLOT(PlotRoute, R.string.tab_plot, R.drawable.ic_yard, R.drawable.ic_yard_filled),
    RHYTHMS(RhythmsRoute, R.string.tab_rhythms, R.drawable.ic_local_florist, R.drawable.ic_local_florist_filled),
    WILDLIFE(WildlifeRoute, R.string.tab_wildlife, R.drawable.ic_raven, R.drawable.ic_raven_filled),
    BEES(BeesRoute, R.string.tab_bees, R.drawable.ic_emoji_nature, R.drawable.ic_emoji_nature_filled),
    WATER(WaterRoute, R.string.tab_water, R.drawable.ic_water_drop, R.drawable.ic_water_drop_filled),
}

/** The choices in the add menus on the Plot, Wildlife and Bees tabs. */
enum class AddAction(@StringRes val label: Int, @DrawableRes val icon: Int) {
    IDENTIFY(R.string.add_identify_camera, R.drawable.ic_photo_camera),
    PHOTOS(R.string.add_photos, R.drawable.ic_add_photo_alternate),
    ANIMAL_PHOTOS(R.string.add_animal_photos, R.drawable.ic_add_photo_alternate),
    WEED(R.string.add_check_weed, R.drawable.ic_grass),
    FIELD(R.string.add_field, R.drawable.ic_travel_explore),
    FEED(R.string.add_feed, R.drawable.ic_compost),
    PLANT(R.string.add_plant_by_name, R.drawable.ic_potted_plant),
    ZONE(R.string.plot_add_zone, R.drawable.ic_yard),
    SIGHTING(R.string.add_sighting_by_name, R.drawable.ic_edit),
    HONEY_HIVE(R.string.add_honey_hive, R.drawable.ic_hive),
    NATIVE_HIVE(R.string.add_native_hive, R.drawable.ic_native_bee),
    HOTEL(R.string.add_hotel, R.drawable.ic_cottage),
    ;

    companion object {
        /** The Plot's add menu. */
        val PLOT = listOf(IDENTIFY, PHOTOS, WEED, FIELD, PLANT, ZONE, FEED)

        /** The Wildlife tab's add menu. Photos from the gallery are looked at for the kind of animal the user chooses. */
        val WILDLIFE = listOf(IDENTIFY, ANIMAL_PHOTOS, SIGHTING, PLANT)

        /** The Bees tab's add menu, the same whichever of its sections is showing. */
        val BEES = listOf(HONEY_HIVE, NATIVE_HIVE, HOTEL)
    }
}
