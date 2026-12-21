package io.github.wkoller.pollenplot.ui.review

import io.github.wkoller.pollenplot.ui.theme.Spacing
import io.github.wkoller.pollenplot.domain.garden.ManyZones
import io.github.wkoller.pollenplot.ui.components.readable
import androidx.compose.material3.OutlinedButton
import android.util.Log
import androidx.compose.runtime.produceState
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import io.github.wkoller.pollenplot.ui.components.ChoiceChip
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.ui.platform.LocalResources
import io.github.wkoller.pollenplot.ui.components.LocalNotices
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import io.github.wkoller.pollenplot.R
import io.github.wkoller.pollenplot.data.BatchAdd
import io.github.wkoller.pollenplot.data.DetectionRecord
import io.github.wkoller.pollenplot.data.GardenRepository
import io.github.wkoller.pollenplot.data.NamedPlant
import io.github.wkoller.pollenplot.data.PhotoAnalysis
import io.github.wkoller.pollenplot.data.GardenViews
import io.github.wkoller.pollenplot.data.Locality
import io.github.wkoller.pollenplot.data.PhotoReview
import io.github.wkoller.pollenplot.data.WishRepository
import io.github.wkoller.pollenplot.data.ZoneView
import io.github.wkoller.pollenplot.data.kb.KnowledgeRepository
import io.github.wkoller.pollenplot.data.prefs.SettingsStore
import io.github.wkoller.pollenplot.domain.id.BoxBp
import io.github.wkoller.pollenplot.domain.id.DetectionStatus
import io.github.wkoller.pollenplot.domain.id.ZoneSuggestion
import io.github.wkoller.pollenplot.domain.wildlife.Behaviour
import io.github.wkoller.pollenplot.domain.wildlife.LifeGroup
import io.github.wkoller.pollenplot.ui.components.DetailScaffold
import io.github.wkoller.pollenplot.ui.components.PhotoViewer
import io.github.wkoller.pollenplot.ui.components.PollenLoadingIndicator
import io.github.wkoller.pollenplot.ui.theme.IconSize
import io.github.wkoller.pollenplot.ui.theme.PollenTheme
import io.github.wkoller.pollenplot.ui.plants.ZoneChooser
import io.github.wkoller.pollenplot.ui.weeds.WeedHelp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.io.File

/**
 * What the review cards do, for both the Identify results and the Review queue. Work runs in the screen model's scope,
 * so it finishes even if the phone is turned meanwhile. A zone chosen for a plant is remembered and offered next time.
 */
class DetectionActions(
    private val garden: GardenRepository,
    private val settings: SettingsStore,
    private val scope: CoroutineScope,
    private val wishes: WishRepository? = null,
    /** Looks again at a find the user says is of another group; without it, the cards do not offer that. */
    private val analysis: PhotoAnalysis? = null,
) {
    /** Whether a find can be looked at again as an animal or as a plant. */
    val canRegroup: Boolean get() = analysis != null

    /** The plants the models can name beyond the knowledge base, for the search. */
    suspend fun plantNames(): List<NamedPlant> = analysis?.plantNames().orEmpty()

    /** Looks at a find again as something of [group], which gives it that group's suggestions. */
    fun regroup(detection: DetectionRecord, group: LifeGroup) {
        val analysis = analysis ?: return
        scope.launch {
            try {
                analysis.regroup(detection, group)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("Review", "The find could not be looked at again", e)
            }
        }
    }

    /** Saves a plant found away from home to the wishlist, with the zone it might go in. */
    fun save(detection: DetectionRecord, speciesName: String?, customName: String?, zoneId: String?) {
        val wishes = wishes ?: return
        scope.launch { wishes.saveFind(detection.id, speciesName, customName, zoneId) }
    }

    /** Adds a find to the garden as a new plant, and hands the plant to [onAdded]. */
    fun add(
        detection: DetectionRecord,
        speciesName: String?,
        customName: String?,
        zoneIds: List<String>,
        each: Boolean,
        quantity: Int,
        counts: Map<String, Int>?,
        flowering: Boolean,
        onAdded: (plantId: String) -> Unit = {},
    ) {
        scope.launch {
            val plant = garden.confirmDetectionIn(detection.id, speciesName, customName, zoneIds, each, quantity, flowering, counts)
            zoneIds.firstOrNull()?.let { first -> settings.update { it.copy(lastZoneId = first) } }
            onAdded(plant.id)
        }
    }

    fun attach(detection: DetectionRecord, plantId: String, flowering: Boolean) {
        scope.launch { garden.attachDetection(detection.id, plantId, flowering) }
    }

    fun addSighting(detection: DetectionRecord, speciesName: String?, label: String, zoneId: String?, plantIds: List<String>, behaviours: Set<Behaviour>) {
        scope.launch {
            garden.confirmSighting(detection.id, speciesName, label, detection.group, zoneId, plantIds, behaviours)
            if (zoneId != null) settings.update { it.copy(lastZoneId = zoneId) }
        }
    }

    fun reject(detection: DetectionRecord) {
        scope.launch { garden.rejectDetection(detection.id) }
    }

    fun undoReject(detection: DetectionRecord) {
        scope.launch { garden.reopenDetection(detection.id) }
    }

    /** Keeps one find for a photo the user says shows one plant. */
    fun keepOne(photoId: String) {
        scope.launch { garden.keepOne(photoId) }
    }

    /** Puts finds that were dismissed together back in the queue. */
    suspend fun reopenAll(detections: List<DetectionRecord>) = detections.forEach { garden.reopenDetection(it.id) }

    fun rejectAll(detections: List<DetectionRecord>) {
        scope.launch { garden.rejectDetections(detections.map { it.id }) }
    }

    /** Adds several finds to one zone; [growing] holds the plants already growing there, by species. */
    fun addAll(adds: List<BatchAdd>, zoneId: String?, growing: Map<String, String>) {
        scope.launch {
            garden.confirmDetections(adds, zoneId, growing)
            if (zoneId != null) settings.update { it.copy(lastZoneId = zoneId) }
        }
    }
}

/** Keeps the selected finds, so a selection survives the phone being turned. */
private val SelectionSaver = listSaver<Set<String>, String>(save = { it.toList() }, restore = { it.toSet() })

/** Keeps each In flower switch the user changed, so they survive the phone being turned. */
private val FlowersSaver = Saver<Map<String, Boolean>, ArrayList<String>>(
    save = { map -> ArrayList(map.map { (id, on) -> "$id=$on" }) },
    restore = { list -> list.associate { it.substringBeforeLast('=') to it.endsWith("=true") } },
)

/** Keeps each card's choice as text, so the choices survive the phone being turned. */
private val ChoicesSaver = listSaver<Map<String, ReviewChoice>, String>(
    save = { map -> map.flatMap { (id, choice) -> listOf(id, choice.save()) } },
    restore = { list -> list.chunked(2).mapNotNull { (id, text) -> ReviewChoice.restore(text)?.let { id to it } }.toMap() },
)

/**
 * A screen of photos and the plants found in each, one review card per plant. [reviews] is null while they load.
 * [top] and [bottom] add items around the photos, [photoHeading] goes under each photo, and [empty] is shown when there
 * is nothing to review. Choosing another plant opens a search over the whole screen. When [selectable], the finds
 * waiting for review can be selected, all the plants or all the wildlife at once, and dismissed or added to one zone.
 */
@Composable
fun PhotoReviewScreen(
    title: String,
    reviews: List<PhotoReview>?,
    actions: DetectionActions,
    views: GardenViews,
    knowledge: KnowledgeRepository,
    settings: SettingsStore,
    onBack: () -> Unit,
    onOpenPlant: (String) -> Unit,
    top: LazyListScope.() -> Unit = {},
    photoHeading: @Composable (PhotoReview) -> Unit = {},
    bottom: LazyListScope.() -> Unit = {},
    empty: @Composable (PaddingValues) -> Unit = {},
    onCompare: ((detectionId: String, speciesName: String) -> Unit)? = null,
    /** Runs once the user has decided every find here, so the screen can close itself. */
    onAllDone: (() -> Unit)? = null,
    selectable: Boolean = false,
    /** Native alternatives for a find that is a weed, and the wishlist to add them to. */
    help: WeedHelp? = null,
    /** The photos were taken away from home: plants are saved to the wishlist or let go. */
    field: Boolean = false,
    onOpenWishlist: (() -> Unit)? = null,
) {
    val kb by knowledge.knowledge.collectAsStateWithLifecycle()
    val fauna by knowledge.fauna.collectAsStateWithLifecycle()
    val zones by views.zones.collectAsStateWithLifecycle(initialValue = emptyList())
    val plants by views.plants.collectAsStateWithLifecycle(initialValue = emptyList())
    val sightings by views.sightings.collectAsStateWithLifecycle(initialValue = emptyList())
    val current by settings.settings.collectAsStateWithLifecycle(initialValue = null)
    val locality by views.locality.collectAsStateWithLifecycle(initialValue = Locality.NONE)
    val names by produceState(emptyList<NamedPlant>(), actions) { value = actions.plantNames() }
    var choices by rememberSaveable(stateSaver = ChoicesSaver) { mutableStateOf(emptyMap<String, ReviewChoice>()) }
    var choosingFor by rememberSaveable { mutableStateOf<String?>(null) }
    var selecting by rememberSaveable { mutableStateOf(false) }
    var selection by rememberSaveable(stateSaver = SelectionSaver) { mutableStateOf(emptySet<String>()) }
    var choosingZone by rememberSaveable { mutableStateOf(false) }
    // The find being added to a plant chosen from the whole garden, with its species and whether it was in flower.
    var attaching by rememberSaveable { mutableStateOf<String?>(null) }
    var attachingSpecies by rememberSaveable { mutableStateOf<String?>(null) }
    var attachingFlowering by rememberSaveable { mutableStateOf(false) }
    // Each In flower switch the user has changed, for finds added several at once.
    var flowers by rememberSaveable(stateSaver = FlowersSaver) { mutableStateOf(emptyMap<String, Boolean>()) }
    val notices = LocalNotices.current
    val resources = LocalResources.current
    val haptics = LocalHapticFeedback.current
    var enlarging by remember { mutableStateOf<File?>(null) }
    // At home a decided find leaves the screen and a message says what happened, so the next find is at hand. Away
    // from home the cards stay, because a find let go there is deleted with its photo when the screen closes.
    val leaving = !field
    var decided by rememberSaveable { mutableStateOf(false) }
    val zoneNames by rememberUpdatedState(zones.associate { it.zone.id to it.zone.name })
    val plantTitles by rememberUpdatedState(plants.associate { it.plant.id to it.title })
    val openPlant by rememberUpdatedState(onOpenPlant)
    val attach: (DetectionRecord, String, Boolean) -> Unit = { detection, plantId, flowering ->
        decided = true
        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
        actions.attach(detection, plantId, flowering)
        if (leaving) {
            val title = plantTitles[plantId]
            notices?.show(
                if (title != null) resources.getString(R.string.review_attached, title) else resources.getString(R.string.review_added),
                action = resources.getString(R.string.review_open),
            ) { openPlant(plantId) }
        }
    }
    val callbacks = remember(actions, leaving) {
        ReviewCallbacks(
            onAdd = { detection, species, custom, zoneIds, each, quantity, counts, flowering ->
                decided = true
                haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                actions.add(detection, species, custom, zoneIds, each, quantity, counts, flowering) { plantId ->
                    if (leaving) {
                        val zone = zoneIds.mapNotNull { zoneNames[it] }.joinToString(", ").ifEmpty { null }
                        notices?.show(
                            when {
                                quantity > 1 && zone != null -> resources.getQuantityString(R.plurals.review_added_plants_to_zone, quantity, quantity, zone)
                                quantity > 1 -> resources.getQuantityString(R.plurals.review_added_plants, quantity, quantity)
                                zone != null -> resources.getString(R.string.review_added_to_zone, zone)
                                else -> resources.getString(R.string.review_added)
                            },
                            action = resources.getString(R.string.review_open),
                        ) { openPlant(plantId) }
                    }
                }
            },
            onAttach = attach,
            onReject = { detection ->
                decided = true
                actions.reject(detection)
                if (leaving) notices?.show(resources.getQuantityString(R.plurals.review_dismissed, 1, 1)) { actions.reopenAll(listOf(detection)) }
            },
            onUndoReject = actions::undoReject,
            onChooseAnother = { choosingFor = it.id },
            onRegroup = if (field || !actions.canRegroup) {
                null
            } else {
                { detection, group ->
                    // The choice made on the card was among the old suggestions.
                    choices = choices - detection.id
                    actions.regroup(detection, group)
                }
            },
            onOpenPlant = onOpenPlant,
            onCompare = onCompare?.let { compare -> { detection, species -> compare(detection.id, species) } },
            onAddSighting = { detection, species, label, zoneId, plantIds, behaviours ->
                decided = true
                haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                actions.addSighting(detection, species, label, zoneId, plantIds, behaviours)
                if (leaving) {
                    val zone = zoneId?.let { zoneNames[it] }
                    notices?.show(if (zone != null) resources.getString(R.string.review_sighting_added_zone, zone) else resources.getString(R.string.review_sighting_added))
                }
            },
            onSave = actions::save,
            onOpenWishlist = onOpenWishlist,
            onFlowering = { detection, on -> flowers = flowers + (detection.id to on) },
            onChoosePlant = if (field) {
                null
            } else {
                { detection, species, flowering ->
                    attaching = detection.id
                    attachingSpecies = species
                    attachingFlowering = flowering
                }
            },
        )
    }

    val attachingDetection = attaching?.let { id -> reviews?.flatMap { it.detections }?.firstOrNull { it.id == id } }
    if (attachingDetection != null) {
        BackHandler { attaching = null }
        PlantChooser(plants, attachingSpecies, onBack = { attaching = null }) { plantId ->
            attach(attachingDetection, plantId, attachingFlowering)
            attaching = null
        }
        return
    }

    val searchingFor = choosingFor
    val loadedKb = kb
    // An animal is looked for among the animals, a plant among the plants.
    val searchingGroup = searchingFor?.let { id -> reviews?.flatMap { it.detections }?.firstOrNull { it.id == id }?.group }
    val loadedFauna = fauna
    if (searchingFor != null && searchingGroup != null && searchingGroup.isWildlife && loadedFauna != null) {
        BackHandler { choosingFor = null }
        FaunaSearch(loadedFauna, searchingGroup, onBack = { choosingFor = null }) { name ->
            choices = choices + (searchingFor to ReviewChoice.Picked(name))
            choosingFor = null
        }
        return
    }
    if (searchingFor != null && loadedKb != null) {
        BackHandler { choosingFor = null }
        SpeciesSearch(loadedKb, locality, onBack = { choosingFor = null }, names = names) { name ->
            choices = choices + (searchingFor to ReviewChoice.Picked(name))
            choosingFor = null
        }
        return
    }

    val pending = reviews.orEmpty().flatMap { it.detections }.filter { it.status == DetectionStatus.NEEDS_REVIEW }
    // A find decided on its own card leaves the selection.
    val selected = pending.filter { it.id in selection }
    val leaveSelection = {
        selecting = false
        selection = emptySet()
        choosingZone = false
    }
    val nothingLeft = selecting && reviews != null && pending.isEmpty()
    LaunchedEffect(nothingLeft) { if (nothingLeft) leaveSelection() }
    // With every find decided there is nothing more to do here, so the screen closes without another press.
    val allDone = leaving && decided && reviews != null && pending.isEmpty()
    val closes = onAllDone != null
    val close by rememberUpdatedState(onAllDone)
    LaunchedEffect(allDone, closes) { if (allDone) close?.invoke() }
    // A photo whose finds are all decided leaves with them; a photo nothing was found in stays, to say so.
    val shown = if (leaving) reviews?.filter { review -> review.detections.isEmpty() || review.detections.any { it.status == DetectionStatus.NEEDS_REVIEW } } else reviews

    if (choosingZone && selected.isNotEmpty()) {
        BackHandler { choosingZone = false }
        val adds = selected.mapNotNull { detection ->
            val choice = chosen(detection, choices[detection.id])
            if (detection.group.isWildlife) {
                animalPick(detection, choice, fauna)?.let { BatchAdd.Sighting(detection.id, it.speciesName, it.label, detection.group) }
            } else {
                plantPick(detection, choice, kb)?.let { BatchAdd.Plant(detection.id, it.speciesName, it.customName, flowers[detection.id] ?: detection.flowering) }
            }
        }
        val zoneIds = zones.map { it.zone.id }.toSet()
        AddSelectedScreen(
            adds = adds.size,
            skipped = selected.size - adds.size,
            zones = zones,
            startZoneId = current?.lastZoneId?.takeIf { it in zoneIds },
            onBack = { choosingZone = false },
        ) { zoneId ->
            val growing = plants.filter { it.isGrowing && zoneId in it.plant.zoneIds && it.plant.speciesName != null }
                .associate { it.plant.speciesName!! to it.plant.id }
            decided = true
            actions.addAll(adds, zoneId, growing)
            if (leaving && adds.isNotEmpty()) {
                val zone = zoneId?.let { zoneNames[it] }
                notices?.show(
                    if (zone != null) resources.getQuantityString(R.plurals.review_added_many_zone, adds.size, adds.size, zone) else resources.getQuantityString(R.plurals.review_added_many, adds.size, adds.size),
                )
            }
            leaveSelection()
        }
        return
    }
    if (selecting) BackHandler { leaveSelection() }
    // The chips that select all plants or all wildlife come in above the first photo, so the list shows them.
    val listState = rememberLazyListState()
    LaunchedEffect(selecting) { if (selecting) listState.scrollToItem(0) }

    DetailScaffold(
        title = title,
        onBack = onBack,
        actions = {
            if (selectable && pending.isNotEmpty()) {
                if (selecting) {
                    TextButton(onClick = leaveSelection) { Text(stringResource(R.string.cancel)) }
                } else {
                    TextButton(onClick = { selecting = true }) { Text(stringResource(R.string.review_select)) }
                }
            }
        },
        floatingActionButton = {
            if (selecting) {
                SelectionToolbar(
                    count = selected.size,
                    onDismiss = {
                        val dismissed = selected
                        decided = true
                        actions.rejectAll(dismissed)
                        notices?.show(resources.getQuantityString(R.plurals.review_dismissed, dismissed.size, dismissed.size)) { actions.reopenAll(dismissed) }
                        leaveSelection()
                    },
                    onAdd = { choosingZone = true },
                )
            }
        },
    ) { padding ->
        when {
            shown == null || (allDone && closes) -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { PollenLoadingIndicator() }
            shown.isEmpty() -> empty(padding)
            else -> LazyColumn(
                Modifier.fillMaxSize(),
                state = listState,
                // Room below the last card for the selection toolbar.
                contentPadding = PaddingValues(start = Spacing.l, end = Spacing.l, top = padding.calculateTopPadding() + 8.dp, bottom = padding.calculateBottomPadding() + if (selecting) 112.dp else 32.dp),
                verticalArrangement = Arrangement.spacedBy(Spacing.l),
            ) {
                top()
                if (selecting) {
                    item(key = "select-groups") {
                        SelectGroups(pending, selection, Modifier.readable()) { selection = it }
                    }
                }
                val zoneIds = zones.map { it.zone.id }.toSet()
                shown.forEach { review ->
                    item(key = "photo-${review.photo.id}") {
                        Column(Modifier.readable(), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
                            MarkedPhoto(review, onEnlarge = { enlarging = it })
                            photoHeading(review)
                            // Several cards for one plant are made one here, by the person who can see the photo.
                            val waiting = review.detections.count { it.status == DetectionStatus.NEEDS_REVIEW && !it.group.isWildlife }
                            if (waiting > 1 && !selecting) {
                                OutlinedButton(onClick = {
                                    choices = choices - review.detections.map { it.id }.toSet()
                                    actions.keepOne(review.photo.id)
                                }) { Text(stringResource(R.string.review_one_plant)) }
                            }
                        }
                    }
                    // Plants in one photo usually grow together, so the zone the photo's other plants went into comes first.
                    val photoZones = review.detections.filter { it.status == DetectionStatus.CONFIRMED }
                        .flatMap { d -> plants.firstOrNull { it.plant.id == d.plantId }?.plant?.zoneIds.orEmpty() }
                    val suggestedZone = ZoneSuggestion.suggest(photoZones, current?.lastZoneId, zoneIds)
                    // Each card keeps the number its marker has on the photo, whichever cards have left.
                    val cards = review.detections.withIndex().filter { !leaving || it.value.status == DetectionStatus.NEEDS_REVIEW }
                    items(cards, key = { it.value.id }) { (i, detection) ->
                        if (selecting && detection.status == DetectionStatus.NEEDS_REVIEW) {
                            SelectRow(detection, checked = detection.id in selection, Modifier.readable()) { on ->
                                selection = if (on) selection + detection.id else selection - detection.id
                            }
                        }
                        DetectionReviewCard(
                            detection = detection,
                            number = i + 1,
                            total = review.detections.size,
                            kb = kb,
                            locality = locality,
                            zones = zones,
                            plants = plants,
                            choice = choices[detection.id],
                            onChoose = { choices = choices + (detection.id to it) },
                            suggestedZoneId = suggestedZone,
                            callbacks = callbacks,
                            modifier = Modifier.readable(),
                            fauna = fauna,
                            sightings = sightings,
                            field = field,
                            help = help,
                            manyZones = current?.manyZones ?: ManyZones.ASK,
                        )
                    }
                }
                bottom()
            }
        }
    }
    enlarging?.let { file ->
        PhotoViewer(file = file, title = title, credit = null, onDismiss = { enlarging = null })
    }
}


/**
 * The photo, capped in height so the first suggestion card stays visible without scrolling, with a numbered marker in
 * the middle of each plant found. Pressing it opens the photo full screen when [onEnlarge] is given.
 */
@Composable
fun MarkedPhoto(review: PhotoReview, onEnlarge: ((File) -> Unit)? = null) {
    val context = LocalContext.current
    val file = remember(review.photo.path) { File(context.filesDir, review.photo.path) }
    val ratio = if (review.photo.height > 0) review.photo.width.toFloat() / review.photo.height else 4f / 3f
    val enlargeLabel = stringResource(R.string.photo_enlarge)
    Box(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.extraLarge)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .then(if (onEnlarge != null) Modifier.clickable(role = Role.Button, onClickLabel = enlargeLabel) { onEnlarge(file) } else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        BoxWithConstraints(Modifier.heightIn(max = 260.dp).aspectRatio(ratio, matchHeightConstraintsFirst = true)) {
            AsyncImage(model = file, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
            if (review.detections.size > 1) {
                val marker = 32.dp
                review.detections.forEachIndexed { i, detection ->
                    val x = maxWidth * ((detection.box.left + detection.box.right) / 2f / BoxBp.FULL) - marker / 2
                    val y = maxHeight * ((detection.box.top + detection.box.bottom) / 2f / BoxBp.FULL) - marker / 2
                    val number = (i + 1).toString()
                    // An outline keeps each number clear of the leaves behind it.
                    Box(
                        Modifier.offset(x, y).size(marker).clip(CircleShape).background(MaterialTheme.colorScheme.primary)
                            .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape)
                            .clearAndSetSemantics { contentDescription = number },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(number, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimary)
                    }
                }
            }
        }
        if (onEnlarge != null) {
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(Spacing.s)
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(PollenTheme.colors.scrim.copy(alpha = 0.55f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(R.drawable.ic_open_in_full), contentDescription = enlargeLabel, tint = PollenTheme.colors.onScrim, modifier = Modifier.size(IconSize.small))
            }
        }
    }
}

/** Chips that select every plant, or every animal and fungus, waiting for review; choosing one again clears them. */
@Composable
private fun SelectGroups(pending: List<DetectionRecord>, selection: Set<String>, modifier: Modifier, onSelect: (Set<String>) -> Unit) {
    val plants = pending.filter { it.group == LifeGroup.PLANT }.map { it.id }.toSet()
    val wildlife = pending.filter { it.group.isWildlife }.map { it.id }.toSet()
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
        listOf(
            plants to stringResource(R.string.review_select_plants, plants.size),
            wildlife to stringResource(R.string.review_select_wildlife, wildlife.size),
        ).filter { (ids, _) -> ids.isNotEmpty() }.forEach { (ids, label) ->
            val all = selection.containsAll(ids)
            ChoiceChip(
                selected = all,
                onClick = { onSelect(if (all) selection - ids else selection + ids) },
                label = { Text(label) },
                leadingIcon = if (all) {
                    { Icon(painterResource(R.drawable.ic_check), contentDescription = null) }
                } else {
                    null
                },
            )
        }
    }
}

/** A checkbox above a card that waits for review, with words for a screen reader. */
@Composable
private fun SelectRow(detection: DetectionRecord, checked: Boolean, modifier: Modifier, onChange: (Boolean) -> Unit) {
    Row(
        modifier.heightIn(min = 48.dp).toggleable(value = checked, role = Role.Checkbox, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Text(
            stringResource(if (detection.group.isWildlife) R.string.review_select_animal else R.string.review_select_plant),
            style = MaterialTheme.typography.titleSmall,
        )
    }
}

/** What to do with the selected finds: dismiss them, or add them to a zone. */
@Composable
private fun SelectionToolbar(count: Int, onDismiss: () -> Unit, onAdd: () -> Unit) {
    HorizontalFloatingToolbar(expanded = true) {
        TextButton(onClick = onDismiss, enabled = count > 0) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(R.drawable.ic_close), contentDescription = null)
                Text(stringResource(R.string.review_dismiss_selected, count))
            }
        }
        TextButton(onClick = onAdd, enabled = count > 0) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(R.drawable.ic_check), contentDescription = null)
                Text(stringResource(R.string.review_add_selected, count))
            }
        }
    }
}

/**
 * The zone the selected finds go to. Each is added with the suggestion or species shown on its card; finds without
 * one stay in the queue.
 */
@Composable
private fun AddSelectedScreen(adds: Int, skipped: Int, zones: List<ZoneView>, startZoneId: String?, onBack: () -> Unit, onAdd: (String?) -> Unit) {
    var zoneId by rememberSaveable { mutableStateOf(startZoneId) }
    DetailScaffold(title = stringResource(R.string.review_add_selected_title), onBack = onBack) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(Spacing.l).readable(),
            verticalArrangement = Arrangement.spacedBy(Spacing.l),
        ) {
            Text(pluralStringResource(R.plurals.review_add_selected_body, adds, adds), style = MaterialTheme.typography.bodyLarge)
            if (skipped > 0) {
                Text(pluralStringResource(R.plurals.review_add_selected_skipped, skipped, skipped), style = MaterialTheme.typography.bodyLarge)
            }
            ZoneChooser(zones, zoneId) { zoneId = it }
            Button(onClick = { onAdd(zoneId) }, enabled = adds > 0) {
                Text(pluralStringResource(R.plurals.review_add_selected_button, adds, adds))
            }
        }
    }
}
