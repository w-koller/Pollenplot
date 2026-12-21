package io.github.wkoller.pollenplot.domain.seed

import io.github.wkoller.pollenplot.domain.bees.stingless.Facing
import io.github.wkoller.pollenplot.domain.garden.PotMaterial
import io.github.wkoller.pollenplot.domain.garden.StructureKind
import io.github.wkoller.pollenplot.domain.garden.WaterKind
import io.github.wkoller.pollenplot.domain.garden.ZoneKind
import io.github.wkoller.pollenplot.domain.irrigation.WaterMethod
import io.github.wkoller.pollenplot.domain.plants.Soil
import io.github.wkoller.pollenplot.domain.plants.Sun

/**
 * The words an answer may use for each choice, and how a word is read. The prompt lists each choice's own words, the
 * lower-case names of the app's values, and the answer is read leniently: case, spaces and hyphens do not matter, a
 * plural is read as its singular, and a few words an assistant often uses instead are read as the value they mean.
 * Which words those are is Pollenplot's choice.
 */
class SeedWords<T : Enum<T>> private constructor(private val values: List<T>, aliases: Map<String, T>) {
    private val byWord: Map<String, T> = values.associateBy { it.name.lowercase() } + aliases

    /** The words the prompt offers, in the order of the values. */
    val words: List<String> = values.map { it.name.lowercase() }

    fun read(word: String): T? {
        val key = word.trim().lowercase().replace(Regex("[\\s-]+"), "_")
        return byWord[key] ?: byWord[key.removeSuffix("s")] ?: byWord[key.removeSuffix("es")]
    }

    companion object {
        private inline fun <reified T : Enum<T>> of(aliases: Map<String, T> = emptyMap()) = SeedWords(enumValues<T>().toList(), aliases)

        val ZONE_KIND = of(
            mapOf(
                "bed" to ZoneKind.GARDEN_BED, "garden" to ZoneKind.GARDEN_BED, "border" to ZoneKind.GARDEN_BED,
                "vegetable_patch" to ZoneKind.VEG_PATCH, "vegetable_garden" to ZoneKind.VEG_PATCH, "veggie_patch" to ZoneKind.VEG_PATCH,
                "pot" to ZoneKind.POTS, "container" to ZoneKind.POTS, "fruit_tree" to ZoneKind.ORCHARD, "grass" to ZoneKind.LAWN,
                "hive" to ZoneKind.HIVE_CORNER,
            ),
        )
        val SUN = of(
            mapOf(
                "sun" to Sun.FULL_SUN, "full" to Sun.FULL_SUN, "part_sun" to Sun.PART_SHADE, "partial_sun" to Sun.PART_SHADE,
                "partial_shade" to Sun.PART_SHADE, "dappled" to Sun.PART_SHADE, "shade" to Sun.FULL_SHADE,
            ),
        )
        val SOIL = of(mapOf("sandy" to Soil.SAND, "clayey" to Soil.CLAY, "potting" to Soil.POTTING_MIX, "boggy" to Soil.WET))
        val STRUCTURE = of(
            mapOf("tank" to StructureKind.WATER_TANK, "rainwater_tank" to StructureKind.WATER_TANK, "patio" to StructureKind.PAVING, "path" to StructureKind.PAVING, "chicken_coop" to StructureKind.PEN, "coop" to StructureKind.PEN, "compost_bin" to StructureKind.COMPOST, "glasshouse" to StructureKind.GREENHOUSE, "carport" to StructureKind.GARAGE),
        )
        val WATER_METHOD = of(
            mapOf(
                "drip" to WaterMethod.DRIP_LINE, "dripline" to WaterMethod.DRIP_LINE, "drip_irrigation" to WaterMethod.DRIP_LINE,
                "dripper" to WaterMethod.DRIPPERS, "micro_spray" to WaterMethod.MICRO_SPRAYS, "microspray" to WaterMethod.MICRO_SPRAYS,
                "hand" to WaterMethod.HOSE, "hand_watering" to WaterMethod.HOSE, "can" to WaterMethod.WATERING_CAN,
            ),
        )
        val WATER_KIND = of(mapOf("birdbath" to WaterKind.BIRD_BATH, "bee_bath" to WaterKind.BEE_WATER, "water_dish" to WaterKind.BEE_WATER, "fountain" to WaterKind.OTHER))
        val POT_MATERIAL = of(mapOf("terra_cotta" to PotMaterial.TERRACOTTA, "ceramic" to PotMaterial.GLAZED, "wood" to PotMaterial.TIMBER, "wooden" to PotMaterial.TIMBER, "grow_bag" to PotMaterial.FABRIC))
        val FACING = of(
            mapOf(
                "north" to Facing.N, "north_east" to Facing.NE, "northeast" to Facing.NE, "east" to Facing.E, "south_east" to Facing.SE,
                "southeast" to Facing.SE, "south" to Facing.S, "south_west" to Facing.SW, "southwest" to Facing.SW, "west" to Facing.W,
                "north_west" to Facing.NW, "northwest" to Facing.NW,
            ),
        )
        val SURE = of(mapOf("certain" to SeedSure.HIGH, "likely" to SeedSure.MEDIUM, "unsure" to SeedSure.LOW, "possible" to SeedSure.LOW))
    }
}
