package io.github.wkoller.pollenplot.ui.plants

import io.github.wkoller.pollenplot.ui.components.formField
import io.github.wkoller.pollenplot.ui.components.rememberFormCheck
import io.github.wkoller.pollenplot.ui.review.NamesSaver
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import io.github.wkoller.pollenplot.ui.components.FactGroup
import io.github.wkoller.pollenplot.ui.components.HeroPictureSize
import io.github.wkoller.pollenplot.ui.components.LocalFabClearance
import io.github.wkoller.pollenplot.ui.components.MenuAction
import io.github.wkoller.pollenplot.ui.components.RecordHero
import io.github.wkoller.pollenplot.ui.components.RecordMenu
import io.github.wkoller.pollenplot.ui.components.heroGone
import io.github.wkoller.pollenplot.ui.theme.IconSize
import io.github.wkoller.pollenplot.ui.theme.PollenTheme
import io.github.wkoller.pollenplot.ui.theme.Spacing
import io.github.wkoller.pollenplot.ui.components.readableSides
import io.github.wkoller.pollenplot.ui.components.LevelTag
import io.github.wkoller.pollenplot.ui.components.FactCard
import io.github.wkoller.pollenplot.ui.components.ChipGroup
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.produceState
import io.github.wkoller.pollenplot.data.NamedPlant
import io.github.wkoller.pollenplot.ui.review.SpeciesSearch
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.foundation.layout.imePadding
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.wkoller.pollenplot.R
import io.github.wkoller.pollenplot.ai.Assistant
import io.github.wkoller.pollenplot.data.FloweringRecord
import io.github.wkoller.pollenplot.data.GardenRepository
import io.github.wkoller.pollenplot.data.GardenViews
import io.github.wkoller.pollenplot.data.HarvestViews
import io.github.wkoller.pollenplot.data.Locality
import io.github.wkoller.pollenplot.data.PlantView
import io.github.wkoller.pollenplot.data.PotViews
import io.github.wkoller.pollenplot.data.ProblemViews
import io.github.wkoller.pollenplot.ui.problems.ProblemsCard
import io.github.wkoller.pollenplot.data.kb.KnowledgeRepository
import io.github.wkoller.pollenplot.domain.garden.FloweringSeen
import io.github.wkoller.pollenplot.domain.garden.PlantEvent
import io.github.wkoller.pollenplot.domain.garden.PlantStatus
import io.github.wkoller.pollenplot.domain.plants.CareField
import io.github.wkoller.pollenplot.domain.plants.CareProfile
import io.github.wkoller.pollenplot.domain.plants.CompanionRelation
import io.github.wkoller.pollenplot.domain.plants.Companions
import io.github.wkoller.pollenplot.domain.plants.CompostSafe
import io.github.wkoller.pollenplot.domain.plants.FactLevel
import io.github.wkoller.pollenplot.domain.plants.KnowledgeBase
import io.github.wkoller.pollenplot.domain.plants.ResolvedCare
import io.github.wkoller.pollenplot.domain.plants.Toxicity
import io.github.wkoller.pollenplot.domain.season.Hemisphere
import io.github.wkoller.pollenplot.domain.season.MonthSet
import io.github.wkoller.pollenplot.ui.UiFormat
import io.github.wkoller.pollenplot.ui.assistant.CareDraftCard
import io.github.wkoller.pollenplot.ui.assistant.DraftState
import io.github.wkoller.pollenplot.ui.components.DetailScaffold
import io.github.wkoller.pollenplot.ui.components.Found
import io.github.wkoller.pollenplot.ui.components.MissingRecord
import io.github.wkoller.pollenplot.ui.components.LocalNotices
import io.github.wkoller.pollenplot.ui.components.PastDateDialog
import io.github.wkoller.pollenplot.ui.components.largeText
import io.github.wkoller.pollenplot.ui.components.PlantAvatar
import io.github.wkoller.pollenplot.ui.components.RoleBadges
import io.github.wkoller.pollenplot.ui.listWords
import io.github.wkoller.pollenplot.ui.weeds.NativeAlternatives
import io.github.wkoller.pollenplot.ui.weeds.WeedCard
import io.github.wkoller.pollenplot.ui.weeds.WeedHelp
import io.github.wkoller.pollenplot.ui.wildlife.PlantAnimalsCard
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import java.time.LocalDate
import java.time.Month
import java.time.format.TextStyle

/** A plant's own page: what it is, its badges, everything it needs and offers, and its companions. */
@Composable
fun PlantDetailScreen(
    views: GardenViews,
    garden: GardenRepository,
    knowledge: KnowledgeRepository,
    plantId: String,
    onBack: () -> Unit,
    onCompare: (speciesName: String) -> Unit = {},
    /** Native alternatives for a plant that is a weed, and the wishlist to add them to. */
    help: WeedHelp? = null,
    onOpenAnimal: (String) -> Unit = {},
    onOpenSighting: (String) -> Unit = {},
    onAsk: (() -> Unit)? = null,
    assistant: Assistant? = null,
    onOpenModels: () -> Unit = {},
    /** Opens the user's corrections to the plant's facts, for a plant in the knowledge base. */
    onEditFacts: (() -> Unit)? = null,
    /** The plants the models can name beyond the knowledge base, for the search that changes what this plant is. */
    plantNames: suspend () -> List<NamedPlant> = { emptyList() },
    onOpenPhoto: (photoId: String, detectionId: String) -> Unit = { _, _ -> },
    today: LocalDate = LocalDate.now(),
    /** The plant's pot and the care recorded for it, with the screens that edit them. */
    pots: PotViews? = null,
    onEditPot: () -> Unit = {},
    onRecordCare: () -> Unit = {},
    onRemoveEvent: (PlantEvent) -> Unit = {},
    /** The problems logged for the plant, with the screens that open and log them. */
    problems: ProblemViews? = null,
    onOpenProblem: (String) -> Unit = {},
    onLogProblem: () -> Unit = {},
    /** The plant's harvests and pruning, with the screens that record them. */
    crops: HarvestViews? = null,
    onRecordHarvest: () -> Unit = {},
    onOpenHarvest: (String) -> Unit = {},
    onRecordPruning: () -> Unit = {},
    /** Opens a zone from the hero, or another plant from the companions list. */
    onOpenZone: ((String) -> Unit)? = null,
    onOpenPlant: ((String) -> Unit)? = null,
) {
    val found by remember(plantId) { views.plant(plantId).map { Found(it) } }.collectAsStateWithLifecycle(initialValue = null)
    val view = found?.value
    val finds by remember(plantId) { garden.findsOf(plantId) }.collectAsStateWithLifecycle(initialValue = emptyList())
    val flowered by remember(plantId) { garden.floweringRecords(plantId) }.collectAsStateWithLifecycle(initialValue = emptyList())
    val notices = LocalNotices.current
    val resources = androidx.compose.ui.platform.LocalResources.current
    val pot by remember(plantId, pots) { pots?.plant(plantId) ?: flowOf(null) }.collectAsStateWithLifecycle(initialValue = null)
    val plantProblems by remember(plantId, problems) { problems?.forPlant(plantId) ?: flowOf(emptyList()) }.collectAsStateWithLifecycle(initialValue = emptyList())
    val harvest by remember(plantId, crops) { crops?.harvest(plantId) ?: flowOf(null) }.collectAsStateWithLifecycle(initialValue = null)
    val prune by remember(plantId, crops) { crops?.prune(plantId) ?: flowOf(null) }.collectAsStateWithLifecycle(initialValue = null)
    val draft by remember(plantId) { garden.careDraft(plantId) }.collectAsStateWithLifecycle(initialValue = null)
    var draftState by remember { mutableStateOf(DraftState.IDLE) }
    val sightings by views.sightings.collectAsStateWithLifecycle(initialValue = emptyList())
    val fauna by knowledge.fauna.collectAsStateWithLifecycle()
    val all by views.plants.collectAsStateWithLifecycle(initialValue = emptyList())
    val zones by views.zones.collectAsStateWithLifecycle(initialValue = emptyList())
    val kb by knowledge.knowledge.collectAsStateWithLifecycle()
    val locality by views.locality.collectAsStateWithLifecycle(initialValue = Locality.NONE)
    var editing by rememberSaveable { mutableStateOf(false) }
    var changing by rememberSaveable { mutableStateOf(false) }
    var confirmRemove by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val list = rememberLazyListState()
    val loaded = view

    // Changing what the plant is opens the search over the whole screen.
    val searchKb = kb
    if (changing && searchKb != null) {
        val names by produceState(emptyList<NamedPlant>()) { value = plantNames() }
        BackHandler { changing = false }
        SpeciesSearch(searchKb, locality, onBack = { changing = false }, names = names, title = stringResource(R.string.plant_change_title)) { name ->
            changing = false
            val species = searchKb.species(name)?.name
            scope.launch { garden.changeSpecies(plantId, species, name.takeIf { species == null }) }
        }
        return
    }

    val recordFlowering: (LocalDate) -> Unit = { day ->
        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
        scope.launch {
            val made = garden.recordFlowering(plantId, day)
            val date = UiFormat.longDate(day)
            if (made == null) {
                notices?.show(resources.getString(R.string.flowering_already, date))
            } else {
                notices?.show(resources.getString(R.string.flowering_recorded, date)) { garden.removeFlowering(made.id) }
            }
        }
    }
    val recordedToday = flowered.any { it.day == today }
    val recordActions = if (loaded != null && loaded.isGrowing) {
        buildList {
            if (!recordedToday) {
                add(MenuAction(resources.getString(R.string.flowering_today), R.drawable.ic_local_florist) { recordFlowering(today) })
            }
            if (harvest?.offered == true) {
                add(MenuAction(resources.getString(R.string.harvest_record), R.drawable.ic_restaurant, onRecordHarvest))
            }
            if (problems != null) {
                add(MenuAction(resources.getString(R.string.problem_log), R.drawable.ic_bug_report, onLogProblem))
            }
            if (crops != null && (prune?.schedule != null || prune?.months != null || prune?.lastPruned != null)) {
                add(MenuAction(resources.getString(R.string.prune_record), R.drawable.ic_content_cut, onRecordPruning))
            }
            if (pots != null) {
                if (pot?.potted == true) {
                    add(MenuAction(resources.getString(R.string.pot_record), R.drawable.ic_potted_plant, onRecordCare))
                } else {
                    add(MenuAction(resources.getString(R.string.pot_add), R.drawable.ic_potted_plant, onEditPot))
                }
            }
        }
    } else {
        emptyList()
    }

    DetailScaffold(
        title = loaded?.title.orEmpty(),
        onBack = onBack,
        titleShown = heroGone(list),
        actions = {
            onAsk?.let { ask -> IconButton(onClick = ask) { Icon(painterResource(R.drawable.ic_forum), contentDescription = stringResource(R.string.ask_open)) } }
            IconButton(onClick = { editing = true }) { Icon(painterResource(R.drawable.ic_edit), contentDescription = stringResource(R.string.plant_edit)) }
            IconButton(onClick = { confirmRemove = true }) { Icon(painterResource(R.drawable.ic_delete), contentDescription = stringResource(R.string.plant_remove)) }
        },
        floatingActionButton = if (recordActions.isEmpty()) null else { { RecordMenu(recordActions) } },
    ) { padding ->
        if (loaded == null) {
            if (found != null) MissingRecord(padding)
            return@DetailScaffold
        }
        val resolved = loaded.care
        // In flower now by its months or by a day seen lately, as the Plot judges it, so the picture is a flower.
        val inFlower = loaded.isGrowing && FloweringSeen.inFlowerNow(resolved?.care?.flowering?.fromSouthern(locality.hemisphere), flowered.map { it.day }, today)
        val growing = loaded.isGrowing
        val currentPrune = prune
        val pruneUrgent = currentPrune != null && (currentPrune.due || currentPrune.lastPruned != null)
        LazyColumn(
            Modifier.fillMaxSize(),
            state = list,
            contentPadding = PaddingValues(
                start = Spacing.l + readableSides(),
                end = Spacing.l + readableSides(),
                top = padding.calculateTopPadding(),
                bottom = padding.calculateBottomPadding() + maxOf(Spacing.xl, LocalFabClearance.current),
            ),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            item { Header(loaded, inFlower, onOpenZone) }
            if (!growing) {
                item {
                    GraveyardBanner(loaded) {
                        val before = loaded.plant
                        scope.launch {
                            garden.updatePlant(before.copy(status = PlantStatus.GROWING))
                            notices?.show(resources.getString(R.string.graveyard_brought_back, loaded.title)) { garden.updatePlant(before) }
                        }
                    }
                }
            }
            if (loaded.weed.isWeed) {
                val name = loaded.species?.name ?: loaded.plant.speciesName.orEmpty()
                item { WeedCard(loaded.weed, locality, scientificName = name, onCompare = { onCompare(name) }) }
                help?.let { helper ->
                    item { NativeAlternatives(helper, loaded.species?.let { listOf(it.name) + it.synonyms } ?: listOf(name), kb, locality) }
                }
            }
            // Active tracking cards with records or due tasks stay near the top; empty ones stay in the record menu so
            // the plant's care facts appear right under the hero.
            pot?.let { state ->
                if (state.potted) {
                    item { PotCard(state, today, onEdit = onEditPot, onRecord = onRecordCare) }
                }
                if (state.events.isNotEmpty()) item { PlantEventsCard(state.events, onRemoveEvent) }
            }
            if (problems != null && plantProblems.isNotEmpty()) item { ProblemsCard(plantProblems, onOpenProblem, onLogProblem) }
            if (pruneUrgent) prune?.let { state -> item { PruningCard(state, onRecordPruning) } }
            val unknownName = loaded.unknownName
            if (unknownName != null) {
                // A plant without a record of its own says so, and what the facts below are for, if any.
                item { UnknownPlantNotice(unknownName, loaded.taxon?.genus, loaded.taxon?.family, resolved) }
            }
            if (unknownName != null && assistant != null) {
                // Gemma 4 can draft the care of a plant the knowledge base does not have, kept apart from it.
                item {
                    CareDraftCard(
                        draft = draft,
                        ready = assistant.ready,
                        state = draftState,
                        onDraft = {
                            draftState = DraftState.WORKING
                            scope.launch {
                                val made = runCatching { assistant.draftCare(unknownName) }.getOrNull()
                                if (made != null) garden.saveCareDraft(plantId, made)
                                draftState = if (made != null) DraftState.IDLE else DraftState.FAILED
                            }
                        },
                        onKeep = { scope.launch { garden.keepCareDraft(plantId) } },
                        onRemove = { scope.launch { garden.deleteCareDraft(plantId) } },
                        onOpenModels = onOpenModels,
                    )
                }
            }
            if (resolved != null) {
                facts(
                    resolved,
                    loaded.species,
                    loaded.plant.id,
                    all,
                    kb,
                    locality.hemisphere,
                    onEditFacts?.takeIf { loaded.species != null },
                    onAddPot = null,
                    onOpenPlant = onOpenPlant,
                ) {
                    if (finds.isNotEmpty()) item { PhotoHistoryCard(finds, loaded.plant.speciesName, kb) { onOpenPhoto(it.photoId, it.id) } }
                }
            }
            if (growing || flowered.isNotEmpty()) {
                item {
                    SeenInFlowerCard(
                        records = flowered,
                        today = today,
                        canRecord = growing,
                        onRecord = recordFlowering,
                        onRemove = { record ->
                            scope.launch {
                                garden.removeFlowering(record.id)
                                notices?.show(resources.getString(R.string.flowering_removed, UiFormat.longDate(record.day))) { garden.restoreFlowering(record) }
                            }
                        },
                    )
                }
            }
            harvest?.takeIf { it.harvests.isNotEmpty() }?.let { state -> item { HarvestCard(state, onRecordHarvest, onOpenHarvest) } }
            if (!pruneUrgent) {
                prune?.takeIf { growing && (it.schedule != null || it.months != null) }?.let { state -> item { PruningCard(state, onRecordPruning) } }
            }
            if (resolved == null && finds.isNotEmpty()) {
                item { PhotoHistoryCard(finds, loaded.plant.speciesName, kb) { onOpenPhoto(it.photoId, it.id) } }
            }
            val seen = sightings.filter { plantId in it.sighting.plantIds }
            val users = (loaded.species?.name ?: loaded.plant.speciesName)?.let { fauna?.usersOf(it) }.orEmpty()
            if (seen.isNotEmpty() || users.isNotEmpty()) {
                item { PlantAnimalsCard(seen, users, onOpenSighting, onOpenAnimal) }
            }
            if (loaded.plant.notes.isNotBlank()) {
                item {
                    FactCard(R.drawable.ic_description, stringResource(R.string.plant_notes)) {
                        Text(loaded.plant.notes, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        }
    }

    if (editing && loaded != null) {
        EditPlantSheet(
            view = loaded,
            zones = zones,
            onDismiss = { editing = false },
            onChangeSpecies = {
                editing = false
                changing = true
            },
            onSave = { updated ->
                editing = false
                scope.launch {
                    // The page shows only some of what the sheet edits, so a save always says that it happened.
                    val saved = garden.updatePlant(updated)
                    notices?.show(resources.getString(if (saved) R.string.edit_saved else R.string.edit_not_saved, loaded.title))
                }
            },
        )
    }
    if (confirmRemove && loaded != null) {
        AlertDialog(
            onDismissRequest = { confirmRemove = false },
            title = { Text(stringResource(R.string.plant_remove_title, loaded.title)) },
            text = { Text(stringResource(R.string.plant_remove_body)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmRemove = false
                    scope.launch {
                        garden.deletePlant(loaded.plant.id)
                        // The database finishes on its own thread; going back has to happen on the main one.
                        withContext(Dispatchers.Main) { onBack() }
                    }
                }) { Text(stringResource(R.string.plant_remove_confirm)) }
            },
            dismissButton = { TextButton(onClick = { confirmRemove = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

/**
 * The plant's hero: its cut-out or growth form, a flower while it is [inFlower] and a clover otherwise, its names, what
 * it is, where it grows and its badges.
 */
@Composable
private fun Header(view: PlantView, inFlower: Boolean, onOpenZone: ((String) -> Unit)? = null) {
    val species = view.species
    val planted = view.plant.plantedOn?.let { stringResource(R.string.plant_planted, UiFormat.longDate(it)) }
    val status = view.plant.status.takeIf { it != PlantStatus.GROWING }?.let { stringResource(it.label) }
    val singleZoneId = view.plant.zoneIds.singleOrNull()
    val zoneLine = listOfNotNull(
        if (view.plant.quantity > 1) pluralStringResource(R.plurals.plant_count, view.plant.quantity, view.plant.quantity) else null,
        view.zoneName?.let { stringResource(R.string.plant_zone, it) } ?: stringResource(R.string.plant_no_zone),
    ).joinToString(" · ")
    val clickableZone = singleZoneId != null && view.zoneName != null && onOpenZone != null
    RecordHero(
        title = view.title,
        subtitle = species?.displayName?.takeIf { it != view.title },
        scientific = species?.name,
        details = listOfNotNull(
            species?.let { listOfNotNull(it.form?.let { form -> stringResource(form.label) }, it.family).joinToString(" · ").ifBlank { null } },
            zoneLine.takeUnless { clickableZone },
            listOfNotNull(status, planted).joinToString(" · ").ifBlank { null },
        ),
        tags = if (view.roles.isEmpty() && !clickableZone) {
            null
        } else {
            {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                    if (clickableZone) {
                        AssistChip(
                            onClick = { onOpenZone(singleZoneId) },
                            label = { Text(zoneLine) },
                            leadingIcon = { Icon(painterResource(R.drawable.ic_yard), contentDescription = null, modifier = Modifier.size(IconSize.small)) },
                        )
                    }
                    if (view.roles.isNotEmpty()) RoleBadges(view.roles, centred = true)
                }
            }
        },
    ) {
        PlantAvatar(species?.form, HeroPictureSize, thumbnail = view.plant.thumbnail, inFlower = inFlower)
    }
}

/**
 * Where the facts on one card came from. When every fact on the card came from the genus (or every one from the
 * family), the card carries a single tag; otherwise each borrowed fact carries its own.
 */
private class Levels(private val resolved: ResolvedCare, fields: List<CareField>) {
    private val present = fields.mapNotNull(resolved::levelOf)
    val card: FactLevel? = present.distinct().singleOrNull()?.takeIf { it != FactLevel.SPECIES }
    fun line(field: CareField): FactLevel? = if (card != null) null else resolved.levelOf(field)?.takeIf { it != FactLevel.SPECIES }
}

/**
 * A species' fact cards, from its resolved care: light, water, soil, compost, wildlife, forage, flowering, size, safety
 * and companions. [plantId] is the garden plant they are shown for, left out of its own companions, or null on the
 * plant library's page for a species.
 */
internal fun androidx.compose.foundation.lazy.LazyListScope.facts(
    resolved: ResolvedCare,
    species: io.github.wkoller.pollenplot.domain.plants.Species?,
    plantId: String?,
    all: List<PlantView>,
    kb: KnowledgeBase?,
    hemisphere: Hemisphere,
    onEditFacts: (() -> Unit)?,
    onAddPot: (() -> Unit)?,
    onOpenPlant: ((String) -> Unit)? = null,
    /** The plant's photo history, which goes after its facts and before where they came from. */
    history: androidx.compose.foundation.lazy.LazyListScope.() -> Unit,
) {
    val care = resolved.care
    fun levels(vararg fields: CareField) = Levels(resolved, fields.toList())

    care.description?.let { item { Text(it, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(horizontal = Spacing.xs)) } }
    item {
        FactGroup(
            stringResource(R.string.plant_group_growing),
            listOf<@Composable (Shape) -> Unit>(
                { shape ->
                    val l = levels(CareField.SUN)
                    FactCard(R.drawable.ic_sunny, stringResource(R.string.plant_light), l.card, shape) {
                        Line(care.sun?.let { sun -> sun.sortedBy { it.ordinal }.map { stringResource(it.label) }.joinToString(", ") }, level = l.line(CareField.SUN))
                    }
                },
                { shape ->
                    val l = levels(CareField.WATER, CareField.DROUGHT)
                    FactCard(R.drawable.ic_water_drop, stringResource(R.string.plant_water), l.card, shape) {
                        Line(care.water?.let { stringResource(R.string.plant_water_need, stringResource(it.label)) }, level = l.line(CareField.WATER))
                        care.water?.let { Line(stringResource(R.string.plant_factor, UiFormat.fraction(it.plantFactorBp)), level = l.line(CareField.WATER)) }
                        care.drought?.let { Line(stringResource(R.string.plant_drought, stringResource(toleranceLabel(it))), level = l.line(CareField.DROUGHT)) }
                    }
                },
                { shape ->
                    val l = levels(CareField.SOILS, CareField.PH, CareField.FROST, CareField.SALT, CareField.FERTILISER)
                    FactCard(R.drawable.ic_landscape, stringResource(R.string.plant_soil), l.card, shape) {
                        care.soils?.let { soils -> Line(stringResource(R.string.plant_soils, soils.sortedBy { it.ordinal }.map { stringResource(it.label) }.joinToString(", ")), level = l.line(CareField.SOILS)) }
                        val phMin = care.phMinTenths
                        val phMax = care.phMaxTenths
                        if (phMin != null && phMax != null) Line(stringResource(R.string.plant_ph, UiFormat.ph(phMin), UiFormat.ph(phMax)), level = l.line(CareField.PH))
                        care.frost?.let { Line(stringResource(R.string.plant_frost, stringResource(toleranceLabel(it))), level = l.line(CareField.FROST)) }
                        care.salt?.let { Line(stringResource(R.string.plant_salt, stringResource(toleranceLabel(it))), level = l.line(CareField.SALT)) }
                        care.fertiliser?.let { Line(stringResource(it.label), strong = true, level = l.line(CareField.FERTILISER)) }
                        care.fertiliserNote?.let { Line(it) }
                        if (care.soils == null && phMin == null && care.frost == null && care.salt == null && care.fertiliser == null) Line(null)
                    }
                },
                { shape ->
                    val l = levels(CareField.COMPOST)
                    FactCard(R.drawable.ic_compost, stringResource(R.string.plant_compost), l.card, shape) {
                        care.compostLikes?.let { Line(stringResource(it.label), level = l.line(CareField.COMPOST)) }
                        care.compostSafe?.let { Line(stringResource(it.label), strong = it != CompostSafe.YES, level = l.line(CareField.COMPOST)) }
                        care.compostNote?.let { Line(it) }
                        if (care.compostLikes == null && care.compostSafe == null) Line(null)
                    }
                },
            ),
        )
    }
    item {
        FactGroup(
            stringResource(R.string.plant_group_wildlife),
            listOf<@Composable (Shape) -> Unit>(
                { shape -> WildlifeCard(care, levels(CareField.WILDLIFE).card, shape) },
                { shape -> ForageCard(care, levels(CareField.FORAGE).card, shape) },
                { shape ->
                    val l = levels(CareField.FLOWERING)
                    FactCard(R.drawable.ic_calendar_month, stringResource(R.string.plant_flowering), l.card, shape) {
                        // The knowledge base keeps months for the Southern Hemisphere; a northern garden sees them six months on.
                        val flowering = care.flowering?.fromSouthern(hemisphere)
                        val peak = care.peakFlowering?.fromSouthern(hemisphere)
                        val words = listWords()
                        val locale = LocalConfiguration.current.locales[0]
                        when {
                            flowering == null || flowering.isEmpty -> Line(stringResource(R.string.flowering_unknown))
                            else -> {
                                MonthStrip(flowering, peak ?: MonthSet.NONE)
                                Line(
                                    if (flowering == MonthSet.ALL) stringResource(R.string.flowering_all_year) else stringResource(R.string.flowering_months, UiFormat.months(flowering, words, locale)),
                                    level = l.line(CareField.FLOWERING),
                                )
                                peak?.takeIf { !it.isEmpty && it != flowering }?.let { Line(stringResource(R.string.flowering_peak, UiFormat.months(it, words, locale))) }
                            }
                        }
                    }
                },
            ),
        )
    }
    item {
        FactGroup(
            stringResource(R.string.plant_group_size),
            listOf<@Composable (Shape) -> Unit>(
                { shape ->
                    val l = levels(CareField.HEIGHT, CareField.WIDTH, CareField.GROUND_COVER, CareField.PRUNING)
                    FactCard(R.drawable.ic_straighten, stringResource(R.string.plant_size), l.card, shape) {
                        care.height?.let { Line(stringResource(R.string.plant_height, sizeText(it)), level = l.line(CareField.HEIGHT)) }
                        care.width?.let { Line(stringResource(R.string.plant_width, sizeText(it)), level = l.line(CareField.WIDTH)) }
                        if (care.groundCover == true) Line(stringResource(R.string.role_ground_cover), level = l.line(CareField.GROUND_COVER))
                        care.pruning?.let { Line(stringResource(R.string.plant_pruning, it), level = l.line(CareField.PRUNING)) }
                        if (care.height == null && care.width == null && care.pruning == null) Line(null)
                    }
                },
                { shape ->
                    val l = levels(CareField.TOXICITY, CareField.EDIBLE)
                    FactCard(R.drawable.ic_warning, stringResource(R.string.plant_safety), l.card, shape) {
                        care.toxicPets?.let { Line(stringResource(R.string.safety_pets, stringResource(it.label)), strong = it != Toxicity.NONE, level = l.line(CareField.TOXICITY)) }
                        care.toxicPeople?.let { Line(stringResource(R.string.safety_people, stringResource(it.label)), strong = it != Toxicity.NONE, level = l.line(CareField.TOXICITY)) }
                        care.toxicNote?.let { Line(it) }
                        care.edible?.let {
                            Line(stringResource(R.string.safety_edible, it), level = l.line(CareField.EDIBLE))
                            Line(stringResource(R.string.safety_never_eat))
                        }
                        if (care.toxicPets == null && care.toxicPeople == null && care.edible == null) Line(null)
                    }
                },
            ),
        )
        care.careNote?.let { note -> Text(note, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = Spacing.xs, end = Spacing.xs, top = Spacing.m)) }
    }
    if (species != null && kb != null) {
        item {
            val gardenSpecies = all.filter { it.isGrowing && it.plant.id != plantId }.mapNotNull { it.species }
            val advice = Companions.forSpecies(kb, species, gardenSpecies)
            FactCard(R.drawable.ic_eco, stringResource(R.string.plant_companions)) {
                if (advice.isEmpty()) Line(stringResource(R.string.companion_none))
                advice.forEach { a ->
                    val other = kb.species(a.otherName)?.displayName ?: a.otherName
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s), modifier = Modifier.padding(vertical = Spacing.xs)) {
                        Icon(
                            painterResource(if (a.pair.relation == CompanionRelation.GOOD) R.drawable.ic_check_circle else R.drawable.ic_warning),
                            contentDescription = null,
                            tint = if (a.pair.relation == CompanionRelation.GOOD) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(IconSize.medium),
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
                            Text(
                                stringResource(if (a.pair.relation == CompanionRelation.GOOD) R.string.companion_good else R.string.companion_avoid, other),
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(a.pair.reason, style = MaterialTheme.typography.bodyMedium)
                            if (a.inGarden.isNotEmpty()) {
                                Text(stringResource(R.string.companion_in_garden, a.inGarden.joinToString(", ") { it.displayName }), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                if (onOpenPlant != null) {
                                    val names = a.inGarden.map { it.name }.toSet()
                                    val matching = all.filter { it.isGrowing && it.plant.id != plantId && it.species?.name in names }
                                    if (matching.isNotEmpty()) {
                                        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                                            matching.forEach { plant ->
                                                AssistChip(
                                                    onClick = { onOpenPlant(plant.plant.id) },
                                                    label = { Text(plant.title) },
                                                    leadingIcon = { Icon(painterResource(R.drawable.ic_potted_plant), contentDescription = null, modifier = Modifier.size(IconSize.small)) },
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            Text(stringResource(a.pair.evidence.label), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
    history()
    onEditFacts?.let { edit ->
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                OutlinedButton(onClick = edit) {
                    Icon(painterResource(R.drawable.ic_edit), contentDescription = null, modifier = Modifier.size(IconSize.small))
                    Text(stringResource(R.string.facts_edit), modifier = Modifier.padding(start = Spacing.s))
                }
                // A plant outside a zone of pots can still be in one.
                onAddPot?.let { add ->
                    OutlinedButton(onClick = add) {
                        Icon(painterResource(R.drawable.ic_potted_plant), contentDescription = null, modifier = Modifier.size(IconSize.small))
                        Text(stringResource(R.string.pot_add), modifier = Modifier.padding(start = Spacing.s))
                    }
                }
            }
        }
    }
    item {
        Column(Modifier.padding(horizontal = Spacing.xs), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(stringResource(R.string.source_species), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (resolved.usesFallback && species != null) {
                Text(stringResource(R.string.source_fallback, species.genus, species.family), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun WildlifeCard(care: CareProfile, level: FactLevel?, shape: Shape) {
    FactCard(R.drawable.ic_raven, stringResource(R.string.plant_wildlife), level, shape) {
        val w = care.wildlife
        if (w == null) {
            Line(null)
            return@FactCard
        }
        // Only the wildlife a plant offers something to is listed; a zero score is not shown as a claim.
        listOf(
            R.string.wildlife_pollinators to w.pollinator,
            R.string.wildlife_butterflies to w.butterflies,
            R.string.wildlife_birds to w.birds,
            R.string.wildlife_beneficials to w.beneficials,
            R.string.wildlife_frogs to w.frogs,
        ).filter { it.second > 0 }.forEach { (label, score) -> Line(stringResource(label, stringResource(scoreLabel(score)))) }
        if (w.butterflyHost) Line(stringResource(R.string.wildlife_butterfly_host))
    }
}

@Composable
private fun ForageCard(care: CareProfile, level: FactLevel?, shape: Shape) {
    FactCard(R.drawable.ic_emoji_nature, stringResource(R.string.plant_forage), level, shape) {
        val f = care.forage
        if (f == null) {
            Line(null)
            return@FactCard
        }
        Text(stringResource(R.string.forage_honey), style = MaterialTheme.typography.titleSmall)
        Line(stringResource(R.string.forage_nectar_pollen, stringResource(scoreLabel(f.honeyNectar)), stringResource(scoreLabel(f.honeyPollen))))
        Text(stringResource(R.string.forage_stingless), style = MaterialTheme.typography.titleSmall)
        Line(stringResource(R.string.forage_nectar_pollen_resin, stringResource(scoreLabel(f.stinglessNectar)), stringResource(scoreLabel(f.stinglessPollen)), stringResource(scoreLabel(f.stinglessResin))))
        Text(stringResource(R.string.forage_solitary), style = MaterialTheme.typography.titleSmall)
        Line(stringResource(R.string.forage_nectar_pollen, stringResource(scoreLabel(f.solitaryNectar)), stringResource(scoreLabel(f.solitaryPollen))))
        if (f.buzz) Line(stringResource(R.string.forage_buzz), strong = true)
    }
}


/**
 * One fact, with a tag when it is for the genus or family or the user corrected it. A missing fact says so rather than
 * leaving a gap.
 */
@Composable
private fun Line(text: String?, strong: Boolean = false, level: FactLevel? = null) {
    val content: @Composable (Modifier) -> Unit = { modifier ->
        Text(
            text ?: stringResource(R.string.plant_unknown_fact),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (strong) FontWeight.SemiBold else null,
            color = if (text == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            modifier = modifier,
        )
    }
    if (level != null && level != FactLevel.SPECIES) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing.s),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            content(Modifier)
            LevelTag(level)
        }
    } else {
        content(Modifier)
    }
}


/**
 * The days this plant was seen in flower, in a photo or by the user, with the months of the last year they fall in.
 * A plant that is flowering now is recorded with one press, another day is chosen from the calendar, and a day
 * recorded by mistake is removed. Pollen Rhythms and the check before a spray read the same days.
 */
@Composable
private fun SeenInFlowerCard(
    records: List<FloweringRecord>,
    today: LocalDate,
    /** False for a plant that has died or been removed, whose days stay but take no more. */
    canRecord: Boolean,
    onRecord: (LocalDate) -> Unit,
    onRemove: (FloweringRecord) -> Unit,
) {
    var choosing by rememberSaveable { mutableStateOf(false) }
    val since = today.minusYears(1)
    val recent = records.filter { it.day.isAfter(since) && !it.day.isAfter(today) }
    val seen = FloweringSeen.lastYear(records.map { it.day }, today)
    FactCard(R.drawable.ic_local_florist, stringResource(R.string.flowering_seen)) {
        if (seen.isEmpty) {
            Line(stringResource(R.string.flowering_not_seen))
        } else {
            MonthStrip(seen, MonthSet.NONE)
            Line(stringResource(R.string.flowering_seen_months, UiFormat.months(seen, listWords(), LocalConfiguration.current.locales[0])))
        }
        if (canRecord) {
            val recordedToday = records.any { it.day == today }
            val todayButton: @Composable () -> Unit = {
                if (recordedToday) {
                    Line(stringResource(R.string.flowering_today_done))
                } else {
                    OutlinedButton(onClick = { onRecord(today) }) { Text(stringResource(R.string.flowering_today)) }
                }
            }
            val otherDay: @Composable () -> Unit = { TextButton(onClick = { choosing = true }) { Text(stringResource(R.string.flowering_other_day)) } }
            // With large text the second button goes under the first, rather than both being squeezed.
            if (largeText()) {
                todayButton()
                otherDay()
            } else {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s), itemVerticalAlignment = Alignment.CenterVertically) {
                    todayButton()
                    otherDay()
                }
            }
            Text(stringResource(R.string.flowering_body), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        recent.forEach { record ->
            val date = UiFormat.longDate(record.day)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(if (record.fromPhoto) R.string.flowering_day_photo else R.string.flowering_day, date),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { onRemove(record) }) {
                    Icon(painterResource(R.drawable.ic_delete), contentDescription = stringResource(R.string.flowering_day_remove, date))
                }
            }
        }
    }
    if (choosing) {
        PastDateDialog(
            day = today,
            today = today,
            onDismiss = { choosing = false },
            onChoose = {
                choosing = false
                onRecord(it)
            },
        )
    }
}

/**
 * The twelve months with flowering months filled in, in the flowering colour the Plot uses, the best months strongest and
 * in bold. TalkBack reads the sentence below it instead.
 */
@Composable
private fun MonthStrip(flowering: MonthSet, peak: MonthSet) {
    val locale = LocalConfiguration.current.locales[0]
    val bloom = PollenTheme.colors.bloom
    Row(Modifier.fillMaxWidth().clearAndSetSemantics { }, horizontalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
        Month.entries.forEach { month ->
            val on = month in flowering
            val best = month in peak
            Surface(
                color = when {
                    best -> bloom.colour
                    on -> bloom.container
                    else -> MaterialTheme.colorScheme.surfaceContainerHighest
                },
                contentColor = when {
                    best -> bloom.onColour
                    on -> bloom.onContainer
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.weight(1f).height(MONTH_HEIGHT),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(month.getDisplayName(TextStyle.NARROW, locale), style = MaterialTheme.typography.labelMedium, fontWeight = if (on) FontWeight.Bold else null)
                }
            }
        }
    }
}

/** Edits where a plant grows, how many there are, its name, notes and status. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditPlantSheet(
    view: PlantView,
    zones: List<io.github.wkoller.pollenplot.data.ZoneView>,
    onDismiss: () -> Unit,
    onChangeSpecies: () -> Unit,
    onSave: (io.github.wkoller.pollenplot.domain.garden.GardenPlant) -> Unit,
) {
    val plant = view.plant
    var zoneIds by rememberSaveable(stateSaver = NamesSaver) { mutableStateOf(plant.zoneIds) }
    var count by rememberSaveable(stateSaver = PlantCount.Saver) { mutableStateOf(PlantCount(plant.quantity, plant.counts.isNotEmpty(), plant.counts)) }
    var name by rememberSaveable { mutableStateOf(plant.customName.orEmpty()) }
    var notes by rememberSaveable { mutableStateOf(plant.notes) }
    var status by rememberSaveable { mutableStateOf(plant.status) }
    var plantedOn by rememberSaveable { mutableStateOf(plant.plantedOn) }
    var endedOn by rememberSaveable { mutableStateOf(plant.endedOn) }
    var choosingEnd by rememberSaveable { mutableStateOf(false) }
    var choosingDay by rememberSaveable { mutableStateOf(false) }
    val check = rememberFormCheck()
    val nameProblem = stringResource(R.string.edit_needs_name).takeIf { plant.speciesName == null && name.isBlank() }
    val today = LocalDate.now()
    // Opened at its full height, and kept above the keyboard, so Save changes at the bottom can always be reached.
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        LazyColumn(Modifier.fillMaxWidth().imePadding(), contentPadding = PaddingValues(start = Spacing.xl, end = Spacing.xl, bottom = Spacing.xl), verticalArrangement = Arrangement.spacedBy(Spacing.l)) {
            item { Text(stringResource(R.string.edit_plant_title, view.title), style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() }) }
            item {
                // A plant added under the wrong name is given the right one here; its photos and notes stay with it.
                OutlinedButton(onClick = onChangeSpecies) {
                    Icon(painterResource(R.drawable.ic_search), contentDescription = null, modifier = Modifier.padding(end = Spacing.s).size(IconSize.small))
                    Text(stringResource(R.string.plant_change))
                }
            }
            item { ZonesChooser(zones, zoneIds) { zoneIds = it } }
            item { PlantCounts(zones, zoneIds, each = false, count) { count = it } }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    Text(stringResource(R.string.planted_on), style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { heading() })
                    Text(plantedOn?.let { UiFormat.longDate(it) } ?: stringResource(R.string.planted_unknown), style = MaterialTheme.typography.bodyLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                        TextButton(onClick = { choosingDay = true }) { Text(stringResource(R.string.planted_choose)) }
                        if (plantedOn != null) TextButton(onClick = { plantedOn = null }) { Text(stringResource(R.string.planted_clear)) }
                    }
                }
            }
            item {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.add_sheet_nickname)) },
                    singleLine = true,
                    isError = check.isError(nameProblem),
                    supportingText = check.supporting(nameProblem),
                    modifier = Modifier.fillMaxWidth().formField(check, NICKNAME, nameProblem),
                )
            }
            item {
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(stringResource(R.string.edit_notes)) },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            item { ChipGroup(stringResource(R.string.status_label), PlantStatus.entries, status, { stringResource(it.label) }) { status = it } }
            if (status != PlantStatus.GROWING) {
                // The day it died or was removed, today unless the user chooses another.
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        Text(stringResource(if (status == PlantStatus.DIED) R.string.ended_died else R.string.ended_removed), style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { heading() })
                        Text(UiFormat.longDate(endedOn ?: today), style = MaterialTheme.typography.bodyLarge)
                        TextButton(onClick = { choosingEnd = true }) { Text(stringResource(R.string.planted_choose)) }
                    }
                }
            }
            item {
                Button(
                    onClick = save@{
                        if (!check.passes(NICKNAME to nameProblem)) return@save
                        onSave(plant.copy(zoneIds = zoneIds, quantity = count.totalFor(zoneIds, false), counts = count.countsFor(zoneIds, false).orEmpty(), plantedOn = plantedOn, customName = name.trim().ifBlank { null }, notes = notes.trim(), status = status, endedOn = if (status == PlantStatus.GROWING) null else endedOn ?: today))
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(R.string.edit_save)) }
            }
        }
    }
    if (choosingEnd) {
        PastDateDialog(
            day = endedOn ?: today,
            today = today,
            onDismiss = { choosingEnd = false },
            onChoose = {
                choosingEnd = false
                endedOn = it
            },
        )
    }
    if (choosingDay) {
        PastDateDialog(
            day = plantedOn ?: today,
            today = today,
            onDismiss = { choosingDay = false },
            onChoose = {
                choosingDay = false
                plantedOn = it
            },
        )
    }
}

/** How tall each month of a [MonthStrip] is, enough for its letter at large text. */
private val MONTH_HEIGHT = 32.dp

/** A plant that died or was removed: how it ended, how long it lived, and a way back to the garden. */
@Composable
private fun GraveyardBanner(view: PlantView, onBringBack: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest),
        shape = MaterialTheme.shapes.large,
    ) {
        Column(Modifier.padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s), verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(R.drawable.ic_deceased), contentDescription = null)
                Text(
                    view.plant.endedOn?.let { stringResource(R.string.graveyard_since, UiFormat.longDate(it)) } ?: stringResource(R.string.graveyard_banner),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.semantics { heading() },
                )
            }
            listOfNotNull(endedText(view.plant.status, view.plant.endedOn), view.plant.lived?.let { livedText(it) }).forEach { Text(it, style = MaterialTheme.typography.bodyLarge) }
            OutlinedButton(onClick = onBringBack) { Text(stringResource(R.string.graveyard_bring_back)) }
        }
    }
}

/**
 * What Pollenplot knows of a plant it has no record of: nothing, or the facts its genus or family share, which the
 * cards below then show.
 */
@Composable
internal fun UnknownPlantNotice(name: String, genus: String?, family: String?, resolved: ResolvedCare?) {
    val fromGenus = resolved?.levels?.values?.any { it == FactLevel.GENUS } == true
    val text = when {
        resolved != null && fromGenus && genus != null -> stringResource(R.string.unknown_species_genus, name, genus)
        resolved != null && family != null -> stringResource(R.string.unknown_species_family, name, family)
        else -> stringResource(R.string.unknown_species_none, name)
    }
    Text(text, style = MaterialTheme.typography.bodyLarge)
}

/**
 * A size range in words: "1 to 2 m", or "up to 2 m" when a source gave only the largest, or "about 2 m" when it gave
 * one figure.
 */
@Composable
internal fun sizeText(range: io.github.wkoller.pollenplot.domain.plants.SizeRange): String = when {
    range.minMm == 0 -> stringResource(R.string.plant_up_to_metres, UiFormat.metresFromMm(range.maxMm))
    range.minMm == range.maxMm -> stringResource(R.string.plant_about_metres, UiFormat.metresFromMm(range.maxMm))
    else -> stringResource(R.string.plant_range_metres, UiFormat.metresFromMm(range.minMm), UiFormat.metresFromMm(range.maxMm))
}

private const val NICKNAME = "nickname"
