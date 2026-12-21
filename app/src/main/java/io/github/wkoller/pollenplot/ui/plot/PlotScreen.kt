package io.github.wkoller.pollenplot.ui.plot

import io.github.wkoller.pollenplot.ui.components.SegmentedGroup
import io.github.wkoller.pollenplot.ui.components.TwoPane
import io.github.wkoller.pollenplot.ui.components.expandedWindow
import io.github.wkoller.pollenplot.ui.components.listPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import io.github.wkoller.pollenplot.ui.UiFormat
import io.github.wkoller.pollenplot.ui.plants.icon
import io.github.wkoller.pollenplot.ui.plants.label
import androidx.compose.ui.graphics.luminance
import io.github.wkoller.pollenplot.ui.theme.plotBackgroundColour
import io.github.wkoller.pollenplot.data.prefs.SettingsStore
import io.github.wkoller.pollenplot.data.prefs.Settings
import io.github.wkoller.pollenplot.domain.garden.Structure
import io.github.wkoller.pollenplot.ui.components.SectionHeading
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.FabPosition
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import io.github.wkoller.pollenplot.ui.theme.Spacing
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.platform.LocalResources
import io.github.wkoller.pollenplot.ui.components.LocalNotices
import io.github.wkoller.pollenplot.ui.components.MoreItem
import io.github.wkoller.pollenplot.domain.garden.Zone
import io.github.wkoller.pollenplot.domain.garden.ZoneRect
import io.github.wkoller.pollenplot.domain.garden.PlotLayout
import io.github.wkoller.pollenplot.data.TodayItem
import io.github.wkoller.pollenplot.R
import io.github.wkoller.pollenplot.data.GardenRepository
import io.github.wkoller.pollenplot.data.FeedViews
import io.github.wkoller.pollenplot.data.GardenViews
import io.github.wkoller.pollenplot.data.HabitatViews
import io.github.wkoller.pollenplot.data.LastFed
import io.github.wkoller.pollenplot.data.TodayViews
import io.github.wkoller.pollenplot.data.WaterViews
import io.github.wkoller.pollenplot.data.WaterState
import io.github.wkoller.pollenplot.data.TodayState
import io.github.wkoller.pollenplot.data.PlantView
import io.github.wkoller.pollenplot.data.ZoneView
import io.github.wkoller.pollenplot.ui.components.AddMenu
import io.github.wkoller.pollenplot.ui.components.EmptyState
import io.github.wkoller.pollenplot.ui.components.TabScaffold
import io.github.wkoller.pollenplot.ui.nav.AddAction
import io.github.wkoller.pollenplot.ui.plants.PlantRow
import io.github.wkoller.pollenplot.ui.plants.ZoneCard
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.flowOf

/**
 * The home tab: the backyard canvas of zones, or the same garden as a list. Edit layout turns on a floating toolbar for
 * adding, moving, resizing and editing zones.
 */
@Composable
fun PlotScreen(
    garden: GardenRepository,
    views: GardenViews,
    onOpenSettings: () -> Unit,
    onAdd: (AddAction) -> Unit,
    onOpenZone: (String) -> Unit,
    onEditZone: (String) -> Unit,
    onOpenPlant: (String) -> Unit,
    onSearch: () -> Unit,
    /** Opens the calendar of every reminder, or null for no calendar button. */
    onCalendar: (() -> Unit)? = null,
    onReview: () -> Unit,
    onWeeds: () -> Unit,
    onWishlist: () -> Unit = {},
    onLibrary: () -> Unit = {},
    onGraveyard: () -> Unit = {},
    onCompost: () -> Unit = {},
    /** Opens "Add from photos", offered on an empty plot and in the More menu. */
    onSeed: (() -> Unit)? = null,
    today: TodayViews? = null,
    onOpenWater: () -> Unit = {},
    onOpenBees: () -> Unit = {},
    onOpenGuide: (String) -> Unit = {},
    water: WaterViews? = null,
    feeding: FeedViews? = null,
    onOpenProblem: (String) -> Unit = {},
    habitat: HabitatViews? = null,
    todayActions: TodayActions = TodayActions(),
    /** Where the Plot's look is kept: the ground colour and whether the grid shows. Without it the look is the usual one. */
    settings: SettingsStore? = null,
) {
    val zones by views.zones.collectAsStateWithLifecycle(initialValue = null)
    val structures by garden.structureList.collectAsStateWithLifecycle(initialValue = emptyList())
    val look by remember(settings) { settings?.settings ?: flowOf(Settings()) }.collectAsStateWithLifecycle(initialValue = Settings())
    var selectedStructureId by rememberSaveable { mutableStateOf<String?>(null) }
    var addingStructure by rememberSaveable { mutableStateOf(false) }
    var structureDetails by rememberSaveable { mutableStateOf<String?>(null) }
    var choosingLook by rememberSaveable { mutableStateOf(false) }
    var choosingLayers by rememberSaveable { mutableStateOf(false) }
    val fed by remember(feeding) { feeding?.lastFed ?: flowOf(emptyMap()) }.collectAsStateWithLifecycle(initialValue = emptyMap())
    val todayState by remember(today) { today?.state ?: flowOf(null) }.collectAsStateWithLifecycle(initialValue = null)
    val waterState by remember(water) { water?.state ?: flowOf(null) }.collectAsStateWithLifecycle(initialValue = null)
    val habitats by remember(habitat) { habitat?.zones ?: flowOf(emptyMap()) }.collectAsStateWithLifecycle(initialValue = emptyMap())
    val waiting by garden.pendingReviewCount.collectAsStateWithLifecycle(initialValue = 0)
    val plants by views.plants.collectAsStateWithLifecycle(initialValue = null)
    var listMode by rememberSaveable { mutableStateOf(false) }
    var editing by rememberSaveable { mutableStateOf(false) }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var addingZone by rememberSaveable { mutableStateOf(false) }
    var adjusting by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val notices = LocalNotices.current
    val resources = LocalResources.current
    // Where the chosen zone was when Move and resize opened, to say what changed and to put it back.
    var adjustFrom by remember { mutableStateOf<ZoneRect?>(null) }

    /** Says that a zone moved or changed size, with Undo back to [before]. */
    fun changed(zone: Zone, before: ZoneRect, after: ZoneRect) {
        if (before == after) return
        val words = if (before.widthCm != after.widthCm || before.heightCm != after.heightCm) R.string.plot_resized else R.string.plot_moved
        notices?.show(resources.getString(words, zone.name)) { garden.moveZone(zone.id, before) }
    }

    /** The same for a structure. */
    fun changed(structure: Structure, before: ZoneRect, after: ZoneRect) {
        if (before == after) return
        val words = if (before.widthCm != after.widthCm || before.heightCm != after.heightCm) R.string.plot_resized else R.string.plot_moved
        notices?.show(resources.getString(words, structure.name)) { garden.adjustStructure(structure.id) { before } }
    }

    val loadedZones = zones
    val loadedPlants = plants
    val hasZones = !loadedZones.isNullOrEmpty()
    val showCanvas = hasZones && !listMode
    val selectedZone = loadedZones?.firstOrNull { it.zone.id == selectedId }?.zone
    val weeds = loadedPlants.orEmpty().count { it.isGrowing && it.weed.isWeed }
    val selectedStructure = structures.firstOrNull { it.id == selectedStructureId }

    fun finishEditing() {
        editing = false
        selectedId = null
        selectedStructureId = null
        adjusting = false
    }
    BackHandler(editing) { finishEditing() }

    TabScaffold(
        title = stringResource(R.string.plot_title),
        subtitle = stringResource(R.string.plot_subtitle),
        onOpenSettings = onOpenSettings,
        compact = showCanvas,
        search = false,
        actions = {
            // The buttons wait for the zones, because the zone buttons at the end would otherwise arrive after the
            // others and move them along the bar, under a finger about to press one.
            if (!editing && loadedZones != null) {
                // Shown only while plants found in photos are waiting, with how many.
                if (waiting > 0) {
                    val description = pluralStringResource(R.plurals.review_waiting, waiting, waiting)
                    IconButton(onClick = onReview, modifier = Modifier.semantics { contentDescription = description }) {
                        // The number is in the button's description, so the badge is not read out twice.
                        BadgedBox(badge = { Badge { Text(waiting.toString()) } }, modifier = Modifier.clearAndSetSemantics { }) {
                            Icon(painterResource(R.drawable.ic_rate_review), contentDescription = null)
                        }
                    }
                }
                // Shown only while the garden has weeds in it, with how many.
                if (weeds > 0) {
                    val description = pluralStringResource(R.plurals.plot_weeds_found, weeds, weeds)
                    IconButton(onClick = onWeeds, modifier = Modifier.semantics { contentDescription = description }) {
                        BadgedBox(badge = { Badge { Text(weeds.toString()) } }, modifier = Modifier.clearAndSetSemantics { }) {
                            Icon(painterResource(R.drawable.ic_grass), contentDescription = null)
                        }
                    }
                }
                if (onCalendar != null) {
                    IconButton(onClick = onCalendar) {
                        Icon(painterResource(R.drawable.ic_calendar_month), contentDescription = stringResource(R.string.calendar_open))
                    }
                }
                IconButton(onClick = onSearch) {
                    Icon(painterResource(R.drawable.ic_search), contentDescription = stringResource(R.string.search_title))
                }
                if (hasZones) {
                    IconButton(onClick = { listMode = !listMode }) {
                        Icon(
                            painterResource(if (listMode) R.drawable.ic_map else R.drawable.ic_view_list),
                            contentDescription = stringResource(if (listMode) R.string.plot_show_canvas else R.string.plot_show_list),
                        )
                    }
                }
            }
        },
        // What is used less often is in the More menu, where it is always found: the review queue and the weeds are
        // there even with nothing waiting, when their buttons with a count are not on the bar. They do not need the
        // zones, so they are there from the start; the layout's own choices join them once the zones have loaded.
        more = if (editing) {
            emptyList()
        } else {
            listOfNotNull(
                MoreItem(stringResource(R.string.plot_edit_layout), R.drawable.ic_edit) { editing = true }.takeIf { showCanvas },
                MoreItem(stringResource(R.string.plot_add_structure), R.drawable.ic_house) { addingStructure = true }.takeIf { hasZones },
                MoreItem(stringResource(R.string.plot_appearance), R.drawable.ic_palette) { choosingLook = true }.takeIf { showCanvas && settings != null },
                onSeed?.let { MoreItem(stringResource(R.string.seed_title), R.drawable.ic_add_photo_alternate, it) },
                MoreItem(stringResource(R.string.library_title), R.drawable.ic_local_florist, onLibrary),
                MoreItem(stringResource(R.string.wishlist_title), R.drawable.ic_bookmark, onWishlist),
                MoreItem(stringResource(R.string.graveyard_title), R.drawable.ic_deceased, onGraveyard),
                MoreItem(stringResource(R.string.compost_more), R.drawable.ic_compost, onCompost),
                MoreItem(stringResource(R.string.review_title), R.drawable.ic_rate_review, onReview),
                MoreItem(stringResource(R.string.weeds_title), R.drawable.ic_grass, onWeeds),
            )
        },
        omitAppMenu = if (onCalendar != null) setOf(stringResource(R.string.calendar_title)) else emptySet(),
        floatingActionButton = {
            // While Move and resize is open its own Done is the only one on the screen.
            if (editing && adjusting) {
                Unit
            } else if (editing) {
                EditToolbar(
                    hasSelection = selectedZone != null || selectedStructure != null,
                    onAddZone = { addingZone = true },
                    onAddStructure = { addingStructure = true },
                    onAdjust = {
                        adjustFrom = selectedZone?.rect ?: selectedStructure?.rect
                        adjusting = true
                    },
                    onDetails = { selectedZone?.let { onEditZone(it.id) } ?: selectedStructure?.let { structureDetails = it.id } },
                    structure = selectedStructure != null,
                    onDone = ::finishEditing,
                )
            } else if (loadedZones != null) {
                AddMenu(AddAction.PLOT) { action -> if (action == AddAction.ZONE) addingZone = true else onAdd(action) }
            }
        },
        floatingActionButtonPosition = if (editing) FabPosition.Center else FabPosition.End,
    ) { padding ->
        when {
            loadedZones == null || loadedPlants == null -> Unit
            !hasZones && loadedPlants.isEmpty() -> EmptyPlot(padding, onAddZone = { addingZone = true }, onAddPlant = { onAdd(AddAction.PLANT) }, onWeeds = onWeeds, onSeed = onSeed)
            showCanvas -> BoxWithConstraints(Modifier.padding(padding).fillMaxSize()) {
                // With large text the card could fill the screen and push the canvas away, so it takes part of the
                // height at most and scrolls inside.
                val cardLimit = maxHeight * TODAY_SHARE
                Column(Modifier.fillMaxSize()) {
                    if (!editing) {
                        todayState?.let {
                            TodayOnPlot(it, onOpenWater, onOpenBees, onOpenGuide, onReview, onWeeds, onOpenPlant, onOpenZone, { onAdd(AddAction.FEED) }, onOpenProblem, Modifier.padding(horizontal = Spacing.l, vertical = Spacing.s), todayActions, cardLimit)
                        }
                    }
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        PlotCanvas(
                            zones = loadedZones,
                            editing = editing,
                            selectedId = selectedId,
                            onTapZone = { id ->
                                if (editing) {
                                    selectedId = id
                                    selectedStructureId = null
                                } else {
                                    onOpenZone(id)
                                }
                            },
                            structures = structures,
                            selectedStructureId = selectedStructureId,
                            onTapStructure = { id ->
                                selectedStructureId = id
                                selectedId = null
                            },
                            onMoveStructure = { id, rect ->
                                scope.launch {
                                    val structure = structures.firstOrNull { it.id == id }
                                    val before = garden.adjustStructure(id) { rect }
                                    if (structure != null && before != null) changed(structure, before, PlotLayout.snapped(rect))
                                }
                            },
                            background = plotBackgroundColour(look.plotBackground, MaterialTheme.colorScheme.background.luminance() < 0.5f),
                            gridInView = look.gridInView,
                            layer = look.plotLayer,
                            onLayers = { choosingLayers = true }.takeIf { settings != null },
                            north = look.plotNorth,
                            onChangeZone = { id, rect ->
                                scope.launch {
                                    val zone = loadedZones.firstOrNull { it.zone.id == id }?.zone
                                    val before = garden.moveZone(id, rect)
                                    if (zone != null && before != null) changed(zone, before, PlotLayout.snapped(rect))
                                }
                            },
                            water = waterState,
                            habitat = habitats,
                            due = dueByZone(todayState, loadedZones),
                            onOpenZone = onOpenZone,
                            onOpenPlant = onOpenPlant,
                            onArrange = { id ->
                                editing = true
                                selectedId = id
                            },
                            onTapEmpty = {
                                if (editing) {
                                    selectedId = null
                                    selectedStructureId = null
                                }
                            },
                        )
                        if (editing && selectedZone == null && selectedStructure == null) {
                            Surface(
                                color = MaterialTheme.colorScheme.inverseSurface,
                                contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier.align(Alignment.TopCenter).padding(Spacing.m),
                            ) {
                                Text(stringResource(R.string.plot_edit_hint), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(Spacing.m))
                            }
                        }
                    }
                }
            }
            else -> {
                val expanded = expandedWindow() && loadedZones.isNotEmpty()
                var paneZoneId by rememberSaveable { mutableStateOf<String?>(null) }
                val activeZone = loadedZones.firstOrNull { it.zone.id == paneZoneId } ?: loadedZones.firstOrNull()
                val listContent: @Composable () -> Unit = {
                    PlotList(
                        loadedZones, loadedPlants, padding,
                        onOpenZone = { id -> if (expanded) paneZoneId = id else onOpenZone(id) },
                        onOpenPlant = onOpenPlant, onAddZone = { addingZone = true }, onWeeds = onWeeds, water = waterState, fed = fed,
                        structures = structures, onOpenStructure = { structureDetails = it }, onGraveyard = onGraveyard,
                        header = { todayState?.let { TodayOnPlot(it, onOpenWater, onOpenBees, onOpenGuide, onReview, onWeeds, onOpenPlant, onOpenZone, { onAdd(AddAction.FEED) }, onOpenProblem, Modifier.padding(horizontal = Spacing.l, vertical = Spacing.s), todayActions) } },
                    )
                }
                if (expanded && activeZone != null) {
                    TwoPane(
                        primary = listContent,
                        secondary = {
                            Column(
                                Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .padding(top = padding.calculateTopPadding() + Spacing.m, bottom = padding.calculateBottomPadding() + Spacing.xl, start = Spacing.l, end = Spacing.l),
                            ) {
                                Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.extraLarge) {
                                    ZonePreviewCard(
                                        view = activeZone,
                                        water = waterState,
                                        onDismiss = null,
                                        onOpen = { onOpenZone(activeZone.zone.id) },
                                        onOpenPlant = onOpenPlant,
                                    )
                                }
                            }
                        },
                    )
                } else {
                    listContent()
                }
            }
        }
    }

    if (addingZone) {
        AddZoneDialog(
            onDismiss = { addingZone = false },
            onAdd = { name, kind ->
                addingZone = false
                scope.launch {
                    val zone = garden.addZone(name, kind)
                    listMode = false
                    editing = true
                    selectedId = zone.id
                }
            },
        )
    }
    if (addingStructure) {
        AddStructureDialog(
            onDismiss = { addingStructure = false },
            onAdd = { name, kind ->
                addingStructure = false
                scope.launch {
                    val structure = garden.addStructure(name, kind)
                    listMode = false
                    editing = true
                    selectedId = null
                    selectedStructureId = structure.id
                }
            },
        )
    }
    structures.firstOrNull { it.id == structureDetails }?.let { structure ->
        StructureDialog(
            structure = structure,
            onDismiss = { structureDetails = null },
            onSave = { changed ->
                structureDetails = null
                scope.launch { garden.updateStructure(changed) }
            },
            onDelete = {
                structureDetails = null
                selectedStructureId = null
                scope.launch {
                    garden.deleteStructure(structure.id)
                    notices?.show(resources.getString(R.string.structure_deleted, structure.name)) { garden.restoreStructure(structure) }
                }
            },
        )
    }
    if (choosingLook && settings != null) {
        PlotAppearanceSheet(
            background = look.plotBackground,
            gridInView = look.gridInView,
            onDismiss = { choosingLook = false },
            onBackground = { choice -> scope.launch { settings.update { it.copy(plotBackground = choice) } } },
            onGrid = { on -> scope.launch { settings.update { it.copy(gridInView = on) } } },
            north = look.plotNorth,
            onNorth = { side -> scope.launch { settings.update { it.copy(plotNorth = side) } } },
        )
    }
    if (choosingLayers && settings != null) {
        PlotLayersSheet(
            layer = look.plotLayer,
            laterMonths = look.bloomLaterMonths,
            onDismiss = { choosingLayers = false },
            onLayer = { choice -> scope.launch { settings.update { it.copy(plotLayer = choice) } } },
            onLaterMonths = { months -> scope.launch { settings.update { it.copy(bloomLaterMonths = months) } } },
        )
    }
    if (adjusting && selectedZone == null && selectedStructure != null) {
        AdjustZoneSheet(
            name = selectedStructure.name,
            rect = selectedStructure.rect,
            onDismiss = {
                adjusting = false
                adjustFrom?.let { changed(selectedStructure, it, selectedStructure.rect) }
                adjustFrom = null
            },
            onAdjust = { change -> scope.launch { garden.adjustStructure(selectedStructure.id, change) } },
        )
    }
    if (adjusting && selectedZone != null) {
        AdjustZoneSheet(
            name = selectedZone.name,
            rect = selectedZone.rect,
            onDismiss = {
                adjusting = false
                adjustFrom?.let { changed(selectedZone, it, selectedZone.rect) }
                adjustFrom = null
            },
            onAdjust = { change -> scope.launch { garden.adjustZone(selectedZone.id, change) } },
        )
    }
}

@Composable
private fun EmptyPlot(padding: PaddingValues, onAddZone: () -> Unit, onAddPlant: () -> Unit, onWeeds: () -> Unit, onSeed: (() -> Unit)? = null) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = listPadding(padding)) {
        item {
            EmptyState(
                icon = R.drawable.ic_yard,
                title = stringResource(R.string.plot_empty_title),
                body = stringResource(R.string.plot_empty_body),
            )
        }
        item {
            FlowRow(
                Modifier.fillMaxWidth().padding(horizontal = Spacing.xl, vertical = Spacing.s),
                horizontalArrangement = Arrangement.spacedBy(Spacing.m, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(Spacing.s),
            ) {
                Button(onClick = onAddZone) { Text(stringResource(R.string.plot_add_zone)) }
                onSeed?.let { seed ->
                    OutlinedButton(onClick = seed) {
                        Icon(painterResource(R.drawable.ic_add_photo_alternate), contentDescription = null, modifier = Modifier.padding(end = Spacing.s))
                        Text(stringResource(R.string.seed_title))
                    }
                }
            }
        }
        item {
            SegmentedGroup(Modifier.padding(top = Spacing.l)) {
                row { segment ->
                    ListItem(
                        onClick = onAddPlant,
                        leadingContent = { Icon(painterResource(R.drawable.ic_potted_plant), contentDescription = null) },
                        shapes = segment.shapes,
                        colors = segment.colors,
                    ) { Text(stringResource(R.string.add_plant_by_name)) }
                }
                row { segment ->
                    ListItem(
                        onClick = onWeeds,
                        leadingContent = { Icon(painterResource(R.drawable.ic_grass), contentDescription = null) },
                        shapes = segment.shapes,
                        colors = segment.colors,
                    ) { Text(stringResource(R.string.plot_weeds_near)) }
                }
            }
        }
    }
}

@Composable
private fun PlotList(
    zones: List<ZoneView>,
    plants: List<PlantView>,
    padding: PaddingValues,
    onOpenZone: (String) -> Unit,
    onOpenPlant: (String) -> Unit,
    onAddZone: () -> Unit,
    onWeeds: () -> Unit,
    header: @Composable () -> Unit = {},
    water: WaterState? = null,
    fed: Map<String, LastFed> = emptyMap(),
    structures: List<Structure> = emptyList(),
    onOpenStructure: (String) -> Unit = {},
    onGraveyard: () -> Unit = {},
) {
    val unzoned = plants.filter { it.plant.zoneIds.isEmpty() && it.isGrowing }
    val weeds = plants.count { it.isGrowing && it.weed.isWeed }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = listPadding(padding),
    ) {
        item(key = "today") { header() }
        if (zones.isEmpty()) {
            item {
                Column(Modifier.padding(horizontal = Spacing.l, vertical = Spacing.s), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
                    Text(stringResource(R.string.plot_zoned_empty_body), style = MaterialTheme.typography.bodyLarge)
                    Button(onClick = onAddZone) { Text(stringResource(R.string.plot_add_zone)) }
                }
            }
        }
        items(zones, key = { it.zone.id }) { view ->
            // Cards sit 16 dp apart; the rows after them touch as every other list's rows do.
            ZoneCard(view, onClick = { onOpenZone(view.zone.id) }, modifier = Modifier.padding(horizontal = Spacing.l, vertical = Spacing.s), water = water, fed = fed[view.zone.id])
        }
        if (unzoned.isNotEmpty()) {
            item { SectionHeading(stringResource(R.string.plot_unzoned)) }
            items(unzoned, key = { it.plant.id }) { view -> PlantRow(view, onClick = { onOpenPlant(view.plant.id) }) }
        }
        if (structures.isNotEmpty()) {
            item { SectionHeading(stringResource(R.string.plot_structures)) }
            item(key = "structures") {
                SegmentedGroup {
                    structures.forEach { structure ->
                        row { segment ->
                            ListItem(
                                onClick = { onOpenStructure(structure.id) },
                                leadingContent = { Icon(painterResource(structure.kind.icon), contentDescription = null) },
                                supportingContent = {
                                    Text(stringResource(R.string.structure_list_size, stringResource(structure.kind.label), UiFormat.metresFromCm(structure.rect.widthCm), UiFormat.metresFromCm(structure.rect.heightCm)))
                                },
                                shapes = segment.shapes,
                                colors = segment.colors,
                            ) { Text(structure.name) }
                        }
                    }
                }
            }
        }
        item(key = "more") {
            SegmentedGroup(Modifier.padding(top = Spacing.l)) {
                if (plants.any { !it.isGrowing }) {
                    row { segment ->
                        ListItem(
                            onClick = onGraveyard,
                            leadingContent = { Icon(painterResource(R.drawable.ic_deceased), contentDescription = null) },
                            supportingContent = { Text(stringResource(R.string.graveyard_list_body)) },
                            shapes = segment.shapes,
                            colors = segment.colors,
                        ) { Text(stringResource(R.string.graveyard_open)) }
                    }
                }
                row { segment ->
                    ListItem(
                        onClick = onWeeds,
                        leadingContent = { Icon(painterResource(R.drawable.ic_grass), contentDescription = null) },
                        supportingContent = {
                            Text(if (weeds > 0) pluralStringResource(R.plurals.plot_weeds_found, weeds, weeds) else stringResource(R.string.plot_weeds_body))
                        },
                        shapes = segment.shapes,
                        colors = segment.colors,
                    ) { Text(stringResource(R.string.weeds_title)) }
                }
            }
        }
    }
}

/** How many of today's jobs are in each zone: its own watering and feed, and its plants' pruning and pot care. */
private fun dueByZone(today: TodayState?, zones: List<ZoneView>): Map<String, Int> {
    if (today == null) return emptyMap()
    val zoneOf = zones.flatMap { view -> view.plants.map { it.plant.id to view.zone.id } }.toMap()
    return today.items.mapNotNull { item ->
        when (item) {
            is TodayItem.Watering -> item.zoneId
            is TodayItem.Feed -> item.zoneId
            is TodayItem.PotCare -> zoneOf[item.plantId]
            is TodayItem.Prune -> zoneOf[item.plantId]
            else -> null
        }
    }.groupingBy { it }.eachCount()
}

/** The floating toolbar shown while the layout is being edited. */
@Composable
private fun EditToolbar(
    hasSelection: Boolean,
    onAddZone: () -> Unit,
    onAddStructure: () -> Unit,
    onAdjust: () -> Unit,
    onDetails: () -> Unit,
    onDone: () -> Unit,
    /** Whether what is chosen is a structure, which names the details button. */
    structure: Boolean = false,
) {
    HorizontalFloatingToolbar(expanded = true) {
        IconButton(onClick = onAddZone) {
            Icon(painterResource(R.drawable.ic_add), contentDescription = stringResource(R.string.plot_add_zone))
        }
        IconButton(onClick = onAddStructure) {
            Icon(painterResource(R.drawable.ic_house), contentDescription = stringResource(R.string.plot_add_structure))
        }
        IconButton(onClick = onAdjust, enabled = hasSelection) {
            Icon(painterResource(R.drawable.ic_open_with), contentDescription = stringResource(R.string.plot_adjust))
        }
        // Not the pencil, which on the top bar means editing the layout.
        IconButton(onClick = onDetails, enabled = hasSelection) {
            Icon(painterResource(R.drawable.ic_tune), contentDescription = stringResource(if (structure) R.string.structure_details else R.string.plot_details))
        }
        TextButton(onClick = onDone) {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s), verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(R.drawable.ic_check), contentDescription = null)
                Text(stringResource(R.string.plot_done))
            }
        }
    }
}

/** The Today card as the Plot shows it, with a hot day opening the guide's page on cooling a hive. */
@Composable
private fun TodayOnPlot(
    state: TodayState,
    onWater: () -> Unit,
    onBees: () -> Unit,
    onGuide: (String) -> Unit,
    onReview: () -> Unit,
    onWeeds: () -> Unit,
    onPlant: (String) -> Unit,
    onZone: (String) -> Unit,
    onFeed: () -> Unit,
    onProblem: (String) -> Unit,
    modifier: Modifier,
    actions: TodayActions,
    maxHeight: Dp = Dp.Unspecified,
) {
    TodayCard(
        state, modifier, maxHeight,
        onWater = onWater, onBees = onBees, onHeat = { onGuide(HEAT_GUIDE) }, onReview = onReview, onWeeds = onWeeds, onPlant = onPlant, onZone = onZone, onFeed = onFeed, onProblem = onProblem,
        onHive = actions.onHive ?: { onBees() },
        onHotel = actions.onHotel ?: { onBees() },
        onFeedZone = actions.onFeedZone ?: onZone,
        onPrune = actions.onPrune ?: onPlant,
        onCompost = actions.onCompost ?: {},
        onTurned = actions.onTurned,
        onWatered = actions.onWatered,
        onFlushed = actions.onFlushed,
    )
}

/** The most of the Plot's height the Today card takes above the canvas. */
private const val TODAY_SHARE = 0.4f

/** The guide page on caring for a stingless bee hive, which says how to cool one. */
private const val HEAT_GUIDE = "native/hive-care"
