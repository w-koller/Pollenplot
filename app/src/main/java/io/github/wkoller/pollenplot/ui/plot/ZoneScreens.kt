package io.github.wkoller.pollenplot.ui.plot

import androidx.activity.compose.BackHandler
import io.github.wkoller.pollenplot.ui.components.UnsavedChangesDialog
import io.github.wkoller.pollenplot.ui.components.readableSides
import io.github.wkoller.pollenplot.ui.components.ChipGroup
import io.github.wkoller.pollenplot.ui.components.SectionHeading
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.wkoller.pollenplot.R
import io.github.wkoller.pollenplot.ui.components.ToggleRow
import io.github.wkoller.pollenplot.ui.components.formField
import io.github.wkoller.pollenplot.ui.components.rememberFormCheck
import kotlinx.coroutines.flow.map
import io.github.wkoller.pollenplot.ui.components.MissingRecord
import io.github.wkoller.pollenplot.ui.components.Found
import io.github.wkoller.pollenplot.data.GardenRepository
import io.github.wkoller.pollenplot.data.FeedViews
import io.github.wkoller.pollenplot.data.GardenViews
import io.github.wkoller.pollenplot.data.HabitatViews
import io.github.wkoller.pollenplot.ui.feeding.LastFedLine
import io.github.wkoller.pollenplot.data.WaterViews
import io.github.wkoller.pollenplot.domain.garden.Zone
import io.github.wkoller.pollenplot.domain.garden.ZoneKind
import io.github.wkoller.pollenplot.domain.plants.Soil
import io.github.wkoller.pollenplot.domain.plants.Sun
import io.github.wkoller.pollenplot.ui.UiFormat
import io.github.wkoller.pollenplot.ui.components.Badge
import io.github.wkoller.pollenplot.ui.components.BadgeRow
import io.github.wkoller.pollenplot.ui.components.DetailScaffold
import io.github.wkoller.pollenplot.ui.components.HeroPictureSize
import io.github.wkoller.pollenplot.ui.components.PollenShapes
import io.github.wkoller.pollenplot.ui.components.RecordHero
import io.github.wkoller.pollenplot.ui.components.heroGone
import io.github.wkoller.pollenplot.ui.components.listPadding
import io.github.wkoller.pollenplot.ui.theme.IconSize
import io.github.wkoller.pollenplot.ui.theme.Spacing
import androidx.compose.foundation.lazy.rememberLazyListState
import io.github.wkoller.pollenplot.ui.plants.BadgeTone
import io.github.wkoller.pollenplot.ui.plants.PlantRow
import io.github.wkoller.pollenplot.ui.plants.icon
import io.github.wkoller.pollenplot.ui.plants.label
import io.github.wkoller.pollenplot.ui.plants.tone
import io.github.wkoller.pollenplot.ui.water.NextWateringLine
import io.github.wkoller.pollenplot.ui.water.byHand
import io.github.wkoller.pollenplot.ui.wildlife.SightingRow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** A zone's own page: what kind of area it is, its size and conditions, its badges and its plants. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ZoneDetailScreen(
    views: GardenViews,
    zoneId: String,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onOpenPlant: (String) -> Unit,
    onAddPlant: () -> Unit,
    /** Adds a plant from a photo taken now or chosen from the gallery; without them only the library is offered. */
    onAddByPhoto: (() -> Unit)? = null,
    onAddFromGallery: (() -> Unit)? = null,
    onOpenSighting: (String) -> Unit = {},
    onAddSighting: () -> Unit = {},
    water: WaterViews? = null,
    onOpenWater: () -> Unit = {},
    feeding: FeedViews? = null,
    onRecordFeed: () -> Unit = {},
    habitat: HabitatViews? = null,
    onAddWater: () -> Unit = {},
    onOpenWaterFeature: (String) -> Unit = {},
    onWaterCleaned: (String) -> Unit = {},
    onOpenHive: (String) -> Unit = {},
    onOpenNativeHive: (String) -> Unit = {},
    onOpenHotel: (String) -> Unit = {},
    /** Records a watering for this zone (or its line) today; without it only the Water tab link is shown. */
    onWatered: ((lineId: String?, zoneName: String) -> Unit)? = null,
) {
    val found by remember(zoneId) { views.zone(zoneId).map { Found(it) } }.collectAsStateWithLifecycle(initialValue = null)
    val view = found?.value
    val fed by remember(feeding, zoneId) { feeding?.zoneLastFed(zoneId) ?: flowOf(null) }.collectAsStateWithLifecycle(initialValue = null)
    val schedules by remember(feeding, zoneId) { feeding?.zoneSchedules(zoneId) ?: flowOf(emptyList()) }.collectAsStateWithLifecycle(initialValue = emptyList())
    val habitatView by remember(habitat, zoneId) { habitat?.zone(zoneId) ?: flowOf(null) }.collectAsStateWithLifecycle(initialValue = null)
    val waterState by remember(water) { water?.state ?: flowOf(null) }.collectAsStateWithLifecycle(initialValue = null)
    val loaded = view
    var addingPlant by rememberSaveable { mutableStateOf(false) }
    if (addingPlant && loaded != null) {
        AddPlantToZoneSheet(
            zoneName = loaded.zone.name,
            onDismiss = { addingPlant = false },
            onLibrary = {
                addingPlant = false
                onAddPlant()
            },
            onPhoto = onAddByPhoto?.let { open ->
                {
                    addingPlant = false
                    open()
                }
            },
            onGallery = onAddFromGallery?.let { open ->
                {
                    addingPlant = false
                    open()
                }
            },
        )
    }
    val list = rememberLazyListState()
    val haptics = LocalHapticFeedback.current
    DetailScaffold(
        title = loaded?.zone?.name.orEmpty(),
        onBack = onBack,
        titleShown = heroGone(list),
        actions = {
            IconButton(onClick = onEdit) { Icon(painterResource(R.drawable.ic_edit), contentDescription = stringResource(R.string.zone_edit)) }
        },
    ) { padding ->
        if (loaded == null) {
            if (found != null) MissingRecord(padding)
            return@DetailScaffold
        }
        val zone = loaded.zone
        LazyColumn(Modifier.fillMaxSize(), state = list, contentPadding = listPadding(padding)) {
            item {
                RecordHero(
                    title = zone.name,
                    details = listOf(
                        stringResource(zone.kind.label),
                        stringResource(R.string.zone_area, UiFormat.squareMetres(zone.areaCm2)),
                        stringResource(R.string.zone_size, UiFormat.metresFromCm(zone.rect.widthCm), UiFormat.metresFromCm(zone.rect.heightCm)),
                    ),
                    tags = {
                        BadgeRow(centred = true) {
                            zone.sun?.let { Badge(it.icon, stringResource(it.label), BadgeTone.PLANT) }
                            zone.soil?.let { Badge(R.drawable.ic_landscape, stringResource(it.label), BadgeTone.PLANT) }
                            if (zone.mulched) Badge(R.drawable.ic_compost, stringResource(R.string.zone_mulched), BadgeTone.PLANT)
                            loaded.badges.forEach { Badge(it.icon, stringResource(it.label), it.tone) }
                        }
                    },
                ) {
                    // A zone is a place in the yard, so its picture is its kind on a cookie in wattle gold, as on the Plot.
                    Box(
                        Modifier.size(HeroPictureSize).clip(PollenShapes.cookie()).background(MaterialTheme.colorScheme.secondaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(painterResource(zone.kind.icon), contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(IconSize.large))
                    }
                }
            }
            if (zone.notes.isNotBlank()) {
                item { SectionHeading(stringResource(R.string.zone_notes)) }
                item { Text(zone.notes, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(horizontal = Spacing.l)) }
            }
            item { SectionHeading(stringResource(R.string.zone_plants_heading)) }
            if (loaded.plants.isEmpty()) {
                item { Text(stringResource(R.string.zone_no_plants), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(horizontal = Spacing.l)) }
            }
            items(loaded.plants, key = { it.plant.id }) { plant -> PlantRow(plant, onClick = { onOpenPlant(plant.plant.id) }, showZone = false, zoneId = zoneId) }
            item {
                Button(onClick = { if (onAddByPhoto == null && onAddFromGallery == null) onAddPlant() else addingPlant = true }, modifier = Modifier.padding(Spacing.l)) {
                    Icon(painterResource(R.drawable.ic_add), contentDescription = null, modifier = Modifier.size(IconSize.small))
                    Text(stringResource(R.string.zone_add_plant), modifier = Modifier.padding(start = Spacing.s))
                }
            }
            val plans = waterState
            val watering = plans?.zones?.get(zoneId)
            if (plans != null && (watering != null || loaded.plants.isNotEmpty())) {
                item { SectionHeading(stringResource(R.string.zone_watering)) }
                item {
                    Column(Modifier.padding(horizontal = Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                        Text(watering?.line?.let { stringResource(R.string.zone_on_line, it.name) } ?: stringResource(R.string.zone_by_hand), style = MaterialTheme.typography.bodyLarge)
                        val next = watering?.next
                        if (next != null) {
                            NextWateringLine(next, plans.today, plans.window, watering.byHand)
                        } else {
                            Text(stringResource(R.string.zone_no_watering), style = MaterialTheme.typography.bodyMedium)
                        }
                        watering?.pairing?.forEach { note ->
                            Text(
                                pluralStringResource(R.plurals.water_pairing, note.timesNeeded, note.plant.title, note.thirstiest.title, note.timesNeeded),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                            if (onWatered != null && watering != null && watering.counted && watering.lastWatered != plans.today) {
                                val record = {
                                    haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                                    onWatered(watering.line?.id, watering.line?.name ?: zone.name)
                                }
                                if (watering.due) {
                                    Button(onClick = record) { Text(stringResource(R.string.water_watered)) }
                                } else {
                                    OutlinedButton(onClick = record) { Text(stringResource(R.string.water_watered)) }
                                }
                            }
                            TextButton(onClick = onOpenWater) { Text(stringResource(R.string.zone_open_water)) }
                        }
                    }
                }
            }
            if (feeding != null && loaded.plants.isNotEmpty()) {
                item { SectionHeading(stringResource(R.string.zone_feeding)) }
                item {
                    Column(Modifier.padding(horizontal = Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                        fed?.let { LastFedLine(it) } ?: Text(stringResource(R.string.zone_not_fed), style = MaterialTheme.typography.bodyMedium)
                        schedules.forEach { schedule ->
                            Text(stringResource(R.string.feed_schedule_source, schedule.sourceTitle), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        TextButton(onClick = onRecordFeed) { Text(stringResource(R.string.add_feed)) }
                    }
                }
            }
            habitatView?.let { here ->
                item { SectionHeading(stringResource(R.string.habitat_heading)) }
                item { HabitatCard(here, onAddWater, onOpenWaterFeature, onWaterCleaned) }
                if (here.beeHomes > 0) {
                    item { SectionHeading(stringResource(R.string.zone_bees_heading)) }
                    item { ZoneBees(here, onOpenHive, onOpenNativeHive, onOpenHotel) }
                }
                if (loaded.plants.isNotEmpty()) {
                    item { SectionHeading(stringResource(R.string.zone_bee_food)) }
                    item { ZoneBeeFood(here.food) }
                }
            }
            item { SectionHeading(stringResource(R.string.zone_wildlife_heading)) }
            if (loaded.sightings.isEmpty()) {
                item { Text(stringResource(R.string.zone_no_wildlife), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(horizontal = Spacing.l)) }
            }
            items(loaded.sightings.take(ZONE_SIGHTINGS), key = { "sighting-" + it.sighting.id }) { sighting ->
                SightingRow(sighting, onClick = { onOpenSighting(sighting.sighting.id) }, showZone = false)
            }
            item {
                OutlinedButton(onClick = onAddSighting, modifier = Modifier.padding(Spacing.l)) {
                    Icon(painterResource(R.drawable.ic_add), contentDescription = null, modifier = Modifier.size(IconSize.small))
                    Text(stringResource(R.string.zone_add_sighting), modifier = Modifier.padding(start = Spacing.s))
                }
            }
        }
    }
}

/** The latest sightings a zone's page lists; the rest are on the Wildlife tab. */
private const val ZONE_SIGHTINGS = 8

/** Edits a zone's name, kind, conditions and notes, or removes it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ZoneEditorScreen(garden: GardenRepository, zoneId: String, onBack: () -> Unit, onRemoved: () -> Unit) {
    // The zone as stored. The fields below are saved across configuration changes, so edits survive a turn of the phone.
    var original by remember { mutableStateOf<Zone?>(null) }
    var initialised by rememberSaveable { mutableStateOf(false) }
    var name by rememberSaveable { mutableStateOf("") }
    var kind by rememberSaveable { mutableStateOf(ZoneKind.GARDEN_BED) }
    var sun by rememberSaveable { mutableStateOf<Sun?>(null) }
    var soil by rememberSaveable { mutableStateOf<Soil?>(null) }
    var mulched by rememberSaveable { mutableStateOf(false) }
    var rocksAndLogs by rememberSaveable { mutableStateOf(false) }
    var denseShrubs by rememberSaveable { mutableStateOf(false) }
    var area by rememberSaveable { mutableStateOf("") }
    var notes by rememberSaveable { mutableStateOf("") }
    val check = rememberFormCheck()
    var confirmRemove by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(zoneId) {
        val zone = garden.zone(zoneId) ?: return@LaunchedEffect onBack()
        original = zone
        if (!initialised) {
            name = zone.name
            kind = zone.kind
            sun = zone.sun
            soil = zone.soil
            mulched = zone.mulched
            rocksAndLogs = zone.rocksAndLogs
            denseShrubs = zone.denseShrubs
            area = zone.measuredAreaCm2?.let(UiFormat::squareMetres).orEmpty()
            notes = zone.notes
            initialised = true
        }
    }
    val zone = original ?: return
    var askingToLeave by rememberSaveable { mutableStateOf(false) }
    val storedArea = zone.measuredAreaCm2?.let(UiFormat::squareMetres).orEmpty()
    // What the form holds differs from the zone as stored, so leaving now would lose it.
    val changed = name.trim() != zone.name || kind != zone.kind || sun != zone.sun || soil != zone.soil ||
        mulched != zone.mulched || rocksAndLogs != zone.rocksAndLogs || denseShrubs != zone.denseShrubs ||
        area.trim() != storedArea || notes.trim() != zone.notes

    val nameProblem = stringResource(R.string.zone_name_needed).takeIf { name.isBlank() }
    val areaProblem = stringResource(R.string.zone_area_invalid).takeIf { area.isNotBlank() && UiFormat.parseSquareMetres(area) == null }

    /** Saves the form and goes back, or marks what needs fixing and takes the reader to the first. */
    fun save() {
        if (!check.passes(ZONE_NAME to nameProblem, ZONE_AREA to areaProblem)) return
        val measured = if (area.isBlank()) null else UiFormat.parseSquareMetres(area)
        scope.launch {
            garden.updateZone(zone.copy(name = name.trim(), kind = kind, sun = sun, soil = soil, mulched = mulched, rocksAndLogs = rocksAndLogs, denseShrubs = denseShrubs, measuredAreaCm2 = measured, notes = notes.trim()))
            // The database finishes on its own thread; going back has to happen on the main one.
            withContext(Dispatchers.Main) { onBack() }
        }
    }

    val leave = { if (changed) askingToLeave = true else onBack() }
    // The back gesture asks too, as the top bar's back button does.
    BackHandler(changed) { askingToLeave = true }
    if (askingToLeave) {
        UnsavedChangesDialog(
            onSave = {
                askingToLeave = false
                save()
            },
            onDiscard = {
                askingToLeave = false
                onBack()
            },
            onKeepEditing = { askingToLeave = false },
        )
    }

    DetailScaffold(title = stringResource(R.string.zone_edit_title, zone.name), onBack = leave) { padding ->
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = Spacing.l, end = Spacing.l, top = padding.calculateTopPadding() + 8.dp, bottom = padding.calculateBottomPadding() + 24.dp), verticalArrangement = Arrangement.spacedBy(Spacing.l)) {
            item {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.zone_name_label)) },
                    singleLine = true,
                    isError = check.isError(nameProblem),
                    supportingText = check.supporting(nameProblem),
                    modifier = Modifier.fillMaxWidth().formField(check, ZONE_NAME, nameProblem),
                )
            }
            item { ChipGroup(stringResource(R.string.zone_kind_label), ZoneKind.entries, kind, { stringResource(it.label) }) { kind = it } }
            item { ChipGroup(stringResource(R.string.zone_sun), listOf(null) + Sun.entries, sun, { it?.let { s -> stringResource(s.label) } ?: stringResource(R.string.zone_not_set) }) { sun = it } }
            item { ChipGroup(stringResource(R.string.zone_soil), listOf(null) + Soil.entries, soil, { it?.let { s -> stringResource(s.label) } ?: stringResource(R.string.zone_not_set) }) { soil = it } }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    Text(stringResource(R.string.zone_shelter), style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { heading() })
                    Text(stringResource(R.string.zone_shelter_help), style = MaterialTheme.typography.bodyMedium)
                    ToggleRow(stringResource(R.string.zone_mulched), mulched, { mulched = it })
                    ToggleRow(stringResource(R.string.zone_rocks_logs), rocksAndLogs, { rocksAndLogs = it })
                    ToggleRow(stringResource(R.string.zone_dense_shrubs), denseShrubs, { denseShrubs = it })
                }
            }
            item {
                OutlinedTextField(
                    value = area,
                    onValueChange = { area = it },
                    label = { Text(stringResource(R.string.zone_measured_area)) },
                    supportingText = check.supporting(areaProblem, stringResource(R.string.zone_measured_area_help)),
                    isError = check.isError(areaProblem),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth().formField(check, ZONE_AREA, areaProblem),
                )
            }
            item {
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(stringResource(R.string.zone_notes)) },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            item {
                Button(onClick = ::save, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.zone_save)) }
            }
            item {
                OutlinedButton(onClick = { confirmRemove = true }, modifier = Modifier.fillMaxWidth()) {
                    Icon(painterResource(R.drawable.ic_delete), contentDescription = null)
                    Text(stringResource(R.string.zone_remove), modifier = Modifier.padding(start = Spacing.s))
                }
            }
        }
    }
    if (confirmRemove) {
        AlertDialog(
            onDismissRequest = { confirmRemove = false },
            title = { Text(stringResource(R.string.zone_remove_title, zone.name)) },
            text = { Text(stringResource(R.string.zone_remove_body)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmRemove = false
                    scope.launch {
                        garden.deleteZone(zone.id)
                        withContext(Dispatchers.Main) { onRemoved() }
                    }
                }) { Text(stringResource(R.string.zone_remove)) }
            },
            dismissButton = { TextButton(onClick = { confirmRemove = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}


/** The ways to add a plant to a zone: from the plant library, from a photo taken now, or from photos in the gallery. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun AddPlantToZoneSheet(zoneName: String, onDismiss: () -> Unit, onLibrary: () -> Unit, onPhoto: (() -> Unit)?, onGallery: (() -> Unit)?) {
    androidx.compose.material3.ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().padding(bottom = Spacing.xl)) {
            Text(
                stringResource(R.string.zone_add_plant_title, zoneName),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = Spacing.xl, vertical = Spacing.s).semantics { heading() },
            )
            ListItem(
                onClick = onLibrary,
                leadingContent = { Icon(painterResource(R.drawable.ic_search), contentDescription = null) },
                supportingContent = { Text(stringResource(R.string.zone_add_from_library_body)) },
            ) { Text(stringResource(R.string.zone_add_from_library)) }
            if (onPhoto != null) {
                ListItem(
                    onClick = onPhoto,
                    leadingContent = { Icon(painterResource(R.drawable.ic_photo_camera), contentDescription = null) },
                    supportingContent = { Text(stringResource(R.string.zone_add_by_photo_body)) },
                ) { Text(stringResource(R.string.zone_add_by_photo)) }
            }
            if (onGallery != null) {
                ListItem(
                    onClick = onGallery,
                    leadingContent = { Icon(painterResource(R.drawable.ic_photo_library), contentDescription = null) },
                    supportingContent = { Text(stringResource(R.string.zone_add_from_gallery_body)) },
                ) { Text(stringResource(R.string.zone_add_from_gallery)) }
            }
        }
    }
}

private const val ZONE_NAME = "name"
private const val ZONE_AREA = "area"
