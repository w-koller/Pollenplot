package io.github.wkoller.pollenplot.ui.seed

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import io.github.wkoller.pollenplot.R
import io.github.wkoller.pollenplot.data.CalendarItem
import io.github.wkoller.pollenplot.data.GardenViews
import io.github.wkoller.pollenplot.data.Locality
import io.github.wkoller.pollenplot.data.NamedPlant
import io.github.wkoller.pollenplot.domain.garden.ZoneKind
import io.github.wkoller.pollenplot.domain.plants.KnowledgeBase
import io.github.wkoller.pollenplot.domain.plants.Soil
import io.github.wkoller.pollenplot.domain.plants.Sun
import io.github.wkoller.pollenplot.domain.seed.NameMatch
import io.github.wkoller.pollenplot.domain.seed.SeedFollowUp
import io.github.wkoller.pollenplot.domain.seed.SeedRead
import io.github.wkoller.pollenplot.domain.seed.SeedSure
import io.github.wkoller.pollenplot.domain.seed.SeedVerdict
import io.github.wkoller.pollenplot.seed.PlantChoice
import io.github.wkoller.pollenplot.seed.ReviewPlant
import io.github.wkoller.pollenplot.seed.SeedChoices
import io.github.wkoller.pollenplot.seed.SeedReview
import io.github.wkoller.pollenplot.seed.SeedService
import io.github.wkoller.pollenplot.seed.SeedTarget
import io.github.wkoller.pollenplot.seed.ZoneChoice
import io.github.wkoller.pollenplot.ui.UiFormat
import io.github.wkoller.pollenplot.ui.calendar.CalendarWords
import io.github.wkoller.pollenplot.ui.components.ChipGroup
import io.github.wkoller.pollenplot.ui.components.DetailScaffold
import io.github.wkoller.pollenplot.ui.components.FieldProblem
import io.github.wkoller.pollenplot.ui.components.LocalNotices
import io.github.wkoller.pollenplot.ui.components.PlantAvatar
import io.github.wkoller.pollenplot.ui.components.PollenLoadingIndicator
import io.github.wkoller.pollenplot.ui.components.PollenProgressBar
import io.github.wkoller.pollenplot.ui.components.SectionHeading
import io.github.wkoller.pollenplot.ui.components.checkedRowColors
import io.github.wkoller.pollenplot.ui.components.formField
import io.github.wkoller.pollenplot.ui.components.listPadding
import io.github.wkoller.pollenplot.ui.components.readable
import io.github.wkoller.pollenplot.ui.components.readableSides
import io.github.wkoller.pollenplot.ui.components.rememberFormCheck
import io.github.wkoller.pollenplot.ui.plants.icon
import io.github.wkoller.pollenplot.ui.plants.label
import io.github.wkoller.pollenplot.ui.plot.label as waterLabel
import io.github.wkoller.pollenplot.ui.review.SpeciesSearch
import io.github.wkoller.pollenplot.ui.theme.Spacing
import io.github.wkoller.pollenplot.ui.water.label
import kotlinx.coroutines.launch
import java.io.File

/** Where the screen goes when a record of the summary's is pressed. */
class SeedLinks(
    val zone: (String) -> Unit,
    val line: (String) -> Unit,
    val plant: (String) -> Unit,
    val freshMix: (String) -> Unit,
    val job: (CalendarItem) -> Unit,
    val models: () -> Unit,
)

/**
 * "Add from photos": photos of the garden sent to Claude or Gemini with Pollenplot's prompt in rounds, the answers
 * pasted back, each plant checked by Pollenplot's own models, and a review of everything before it is added. [onDone]
 * is told whether anything was added, so the setup can skip choosing zones.
 */
@Composable
fun SeedScreen(
    model: SeedModel,
    views: GardenViews,
    plantNames: suspend () -> List<NamedPlant>,
    hasAccuratePack: Boolean,
    links: SeedLinks,
    onBack: () -> Unit,
    onDone: (added: Boolean) -> Unit,
) {
    val stage by model.stage.collectAsStateWithLifecycle()
    val note by model.note.collectAsStateWithLifecycle()
    val notices = LocalNotices.current
    val resources = LocalResources.current
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(SeedService.MAX_PER_ROUND)) { uris -> model.startRound(uris) }
    val choosePhotos = { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }

    LaunchedEffect(note) {
        val shown = note ?: return@LaunchedEffect
        model.noteShown()
        when (shown) {
            is SeedNote.Started -> notices?.show(resources.getQuantityString(R.plurals.seed_some_unreadable, shown.unreadable, shown.unreadable))
            SeedNote.Full -> notices?.show(resources.getString(R.string.seed_full))
            SeedNote.Unreadable -> notices?.show(resources.getString(R.string.seed_unreadable))
            is SeedNote.Answered -> notices?.show(
                listOfNotNull(
                    resources.getString(R.string.seed_answer_added, shown.round),
                    shown.problems.takeIf { it > 0 }?.let { resources.getQuantityString(R.plurals.seed_answer_problems, it, it) },
                ).joinToString(" "),
            )
            is SeedNote.Removed -> notices?.show(resources.getString(R.string.seed_round_removed, shown.round))
            is SeedNote.Imported -> notices?.show(resources.getQuantityString(R.plurals.seed_imported, shown.batch.count, shown.batch.count)) {
                model.undo(shown.batch)
            }
            SeedNote.NoApp -> notices?.show(resources.getString(R.string.seed_send_none))
        }
    }

    when (val current = stage) {
        SeedStage.Loading -> Waiting(onBack, null)
        SeedStage.Preparing -> Waiting(onBack, stringResource(R.string.seed_preparing))
        is SeedStage.Checking -> Waiting(onBack, if (current.total > 0) stringResource(R.string.seed_checking, current.done, current.total) else null, current)
        SeedStage.Intro -> Intro(onBack, choosePhotos, onPaste = { text -> model.receive(text, null) }, model)
        is SeedStage.Send -> {
            val back = { if (!model.backFromSend()) onBack() }
            BackHandler { back() }
            SendRound(model, current.round, back)
        }
        is SeedStage.Review -> ReviewStage(model, current.review, views, plantNames, hasAccuratePack, links, onBack, choosePhotos, onDone)
        is SeedStage.Summary -> SummaryStage(model, current, links) { model.end { onDone(true) } }
    }
}

/** A loading page while photos are numbered or the plants are checked, with how far it has got when it knows. */
@Composable
private fun Waiting(onBack: () -> Unit, words: String?, checking: SeedStage.Checking? = null) {
    DetailScaffold(title = stringResource(R.string.seed_title), onBack = onBack) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(Spacing.xl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.l, Alignment.CenterVertically),
        ) {
            PollenLoadingIndicator()
            if (checking != null && checking.total > 0) PollenProgressBar(checking.done.toFloat() / checking.total, Modifier.fillMaxWidth())
            if (words != null) {
                Text(words, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            }
        }
    }
}

/** What "Add from photos" does, how the photos are sent, and the buttons to start. */
@Composable
private fun Intro(onBack: () -> Unit, choosePhotos: () -> Unit, onPaste: (String) -> Unit, model: SeedModel) {
    val failure by model.failure.collectAsStateWithLifecycle()
    var pasting by rememberSaveable { mutableStateOf(false) }
    DetailScaffold(title = stringResource(R.string.seed_title), onBack = onBack) { padding ->
        LazyColumn(Modifier.fillMaxSize(), contentPadding = listPadding(padding)) {
            item {
                Column(Modifier.padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
                    Text(stringResource(R.string.seed_intro_title), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
                    Text(stringResource(R.string.seed_intro_body), style = MaterialTheme.typography.bodyLarge)
                }
            }
            item { SectionHeading(stringResource(R.string.seed_intro_steps)) }
            val steps = listOf(
                R.drawable.ic_photo_library to R.string.seed_intro_step_choose,
                R.drawable.ic_send to R.string.seed_intro_step_send,
                R.drawable.ic_content_paste to R.string.seed_intro_step_paste,
                R.drawable.ic_add_photo_alternate to R.string.seed_intro_step_more,
            )
            items(steps) { (icon, words) ->
                ListItem(leadingContent = { Icon(painterResource(icon), contentDescription = null, tint = MaterialTheme.colorScheme.primary) }) { Text(stringResource(words)) }
            }
            item { SectionHeading(stringResource(R.string.seed_privacy_title)) }
            item {
                Text(stringResource(R.string.seed_privacy), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = Spacing.l))
            }
            item {
                FlowRow(
                    Modifier.fillMaxWidth().padding(Spacing.l),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.m),
                    verticalArrangement = Arrangement.spacedBy(Spacing.s),
                ) {
                    Button(onClick = choosePhotos) {
                        Icon(painterResource(R.drawable.ic_photo_library), contentDescription = null)
                        Text(stringResource(R.string.seed_choose), modifier = Modifier.padding(start = Spacing.s))
                    }
                    OutlinedButton(onClick = { pasting = true }) { Text(stringResource(R.string.seed_paste_only)) }
                }
            }
            if (pasting) {
                item { PasteBox(failure, onRead = onPaste, onEdit = model::clearFailure) }
            }
        }
    }
}

/** A round to send: its photos, the buttons that send them with the prompt, and where to paste the answer. */
@Composable
private fun SendRound(model: SeedModel, round: Int, onBack: () -> Unit) {
    val context = LocalContext.current
    val session by model.session.collectAsStateWithLifecycle()
    val failure by model.failure.collectAsStateWithLifecycle()
    val state = session?.round(round)
    val notices = LocalNotices.current
    val copied = stringResource(R.string.seed_prompt_copied)
    val scope = rememberCoroutineScope()
    var pasting by rememberSaveable(round) { mutableStateOf(false) }
    val installed = remember { SeedTarget.entries.filter { it != SeedTarget.OTHER && it.installed(context) } }
    // The prompt goes on the clipboard too, because an app may take the photos and drop the text sent with them.
    val onSend: (SeedTarget) -> Unit = { target ->
        scope.launch {
            val intent = model.sendIntent(round, target) ?: return@launch
            copyText(context, model.prompt(round))
            try {
                context.startActivity(intent)
            } catch (_: ActivityNotFoundException) {
                model.noApp()
            }
        }
    }
    DetailScaffold(title = stringResource(R.string.seed_round_title, round), onBack = onBack) { padding ->
        LazyColumn(Modifier.fillMaxSize(), contentPadding = listPadding(padding)) {
            if (state != null) {
                item {
                    val first = state.firstPhoto
                    val last = first + state.photos.size - 1
                    Text(
                        if (state.photos.size == 1) stringResource(R.string.seed_round_photo_one, first) else stringResource(R.string.seed_round_photos_range, first, last),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(horizontal = Spacing.l, vertical = Spacing.s),
                    )
                }
                item { RoundPhotos(model, round) }
                item {
                    val photos = session?.photos.orEmpty()
                    val done = photos.count { it.done }
                    Status(
                        if (done == photos.size) R.drawable.ic_check_circle else R.drawable.ic_timer,
                        if (done == photos.size) stringResource(R.string.seed_models_done) else stringResource(R.string.seed_models_looking, done, photos.size),
                        Modifier.padding(horizontal = Spacing.l, vertical = Spacing.s),
                    )
                }
            }
            item { SectionHeading(stringResource(R.string.seed_send_title)) }
            item {
                Column(Modifier.padding(horizontal = Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
                    Text(stringResource(R.string.seed_send_body), style = MaterialTheme.typography.bodyMedium)
                    if (state != null && state.firstPhoto - 1 >= SeedService.PHOTOS_PER_CHAT) {
                        Text(stringResource(R.string.seed_new_chat, state.firstPhoto - 1), style = MaterialTheme.typography.bodyMedium)
                    }
                    Text(stringResource(R.string.seed_privacy), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.m), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                        installed.forEach { target ->
                            Button(onClick = { onSend(target) }) {
                                Icon(painterResource(R.drawable.ic_send), contentDescription = null)
                                Text(
                                    stringResource(if (target == SeedTarget.CLAUDE) R.string.seed_send_claude else R.string.seed_send_gemini),
                                    modifier = Modifier.padding(start = Spacing.s),
                                )
                            }
                        }
                        if (installed.isEmpty()) {
                            Button(onClick = { onSend(SeedTarget.OTHER) }) {
                                Icon(painterResource(R.drawable.ic_share), contentDescription = null)
                                Text(stringResource(R.string.seed_send_other), modifier = Modifier.padding(start = Spacing.s))
                            }
                        } else {
                            OutlinedButton(onClick = { onSend(SeedTarget.OTHER) }) { Text(stringResource(R.string.seed_send_other)) }
                        }
                        TextButton(onClick = {
                            scope.launch {
                                copyText(context, model.prompt(round))
                                notices?.show(copied)
                            }
                        }) {
                            Icon(painterResource(R.drawable.ic_content_copy), contentDescription = null)
                            Text(stringResource(R.string.seed_copy_prompt), modifier = Modifier.padding(start = Spacing.s))
                        }
                    }
                }
            }
            item { SectionHeading(stringResource(R.string.seed_paste_title)) }
            item {
                Column(Modifier.padding(horizontal = Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
                    Text(stringResource(R.string.seed_paste_body), style = MaterialTheme.typography.bodyMedium)
                    Button(onClick = {
                        val text = pastedText(context)
                        if (text.isNullOrBlank()) pasting = true else model.receive(text, round)
                    }) {
                        Icon(painterResource(R.drawable.ic_content_paste), contentDescription = null)
                        Text(stringResource(R.string.seed_paste), modifier = Modifier.padding(start = Spacing.s))
                    }
                    if (!pasting) failure?.let { FailureLine(it) }
                }
            }
            if (pasting) {
                item { PasteBox(failure, emptyClipboard = true, onRead = { model.receive(it, round) }, onEdit = model::clearFailure) }
            }
        }
    }
}

/** A field to paste an answer into, for when the clipboard cannot be read, with why the last one could not be read. */
@Composable
private fun PasteBox(failure: SeedRead.Reason?, emptyClipboard: Boolean = false, onRead: (String) -> Unit, onEdit: () -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val check = rememberFormCheck()
    val needed = stringResource(R.string.seed_paste_needed).takeIf { text.isBlank() }
    Column(Modifier.padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
        if (emptyClipboard) Text(stringResource(R.string.seed_paste_empty), style = MaterialTheme.typography.bodyMedium)
        OutlinedTextField(
            value = text,
            onValueChange = {
                text = it
                onEdit()
            },
            label = { Text(stringResource(R.string.seed_paste_field)) },
            supportingText = check.supporting(needed, stringResource(R.string.seed_paste_field_hint)),
            isError = check.isError(needed),
            minLines = 3,
            maxLines = 8,
            modifier = Modifier.fillMaxWidth().formField(check, "answer", needed),
        )
        failure?.let { FailureLine(it) }
        Button(onClick = {
            if (!check.passes("answer" to needed)) return@Button
            onRead(text)
        }) { Text(stringResource(R.string.seed_paste_read)) }
    }
}

@Composable
private fun FailureLine(reason: SeedRead.Reason) {
    val words = when (reason) {
        SeedRead.Reason.NO_BLOCK -> R.string.seed_failed_no_block
        SeedRead.Reason.CUT_OFF -> R.string.seed_failed_cut_off
        SeedRead.Reason.NOT_JSON -> R.string.seed_failed_not_json
        SeedRead.Reason.NEWER_VERSION -> R.string.seed_failed_newer
        SeedRead.Reason.TOO_LARGE -> R.string.seed_failed_too_large
        SeedRead.Reason.EMPTY -> R.string.seed_failed_empty
    }
    Row(
        Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        Icon(painterResource(R.drawable.ic_warning), contentDescription = null, tint = MaterialTheme.colorScheme.error)
        Text(stringResource(words), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
    }
}

/** A status in an icon and words, so it is never told by colour alone. */
@Composable
private fun Status(icon: Int, words: String, modifier: Modifier = Modifier, error: Boolean = false) {
    Row(
        modifier.semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painterResource(icon),
            contentDescription = null,
            tint = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp),
        )
        Text(words, style = MaterialTheme.typography.bodyMedium)
    }
}

/** The numbered copies of a round's photos, as the assistant sees them. */
@Composable
private fun RoundPhotos(model: SeedModel, round: Int) {
    val session by model.session.collectAsStateWithLifecycle()
    val numbers = session?.round(round)?.photos?.map { it.number }.orEmpty()
    val files = remember(numbers) { numbers.map { model.shareFile(round, it) } }
    LazyRow(contentPadding = PaddingValues(horizontal = Spacing.l), horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
        // Each copy is shown whole, so its number in the corner shows as the assistant will see it.
        items(files) { file ->
            AsyncImage(
                model = file,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(128.dp, 96.dp).clip(RoundedCornerShape(12.dp)),
            )
        }
    }
}

/** The answers' garden, checked by the models, with a tick on each thing to add. */
@Composable
private fun ReviewStage(
    model: SeedModel,
    review: SeedReview,
    views: GardenViews,
    plantNames: suspend () -> List<NamedPlant>,
    hasAccuratePack: Boolean,
    links: SeedLinks,
    onBack: () -> Unit,
    choosePhotos: () -> Unit,
    onDone: (Boolean) -> Unit,
) {
    val choices by model.choices.collectAsStateWithLifecycle()
    val kb by model.kb.collectAsStateWithLifecycle()
    val locality by views.locality.collectAsStateWithLifecycle(initialValue = Locality.NONE)
    var editingZone by rememberSaveable { mutableStateOf<String?>(null) }
    var editingPlant by rememberSaveable { mutableStateOf<String?>(null) }
    var discarding by rememberSaveable { mutableStateOf(false) }
    var removing by rememberSaveable { mutableStateOf<Int?>(null) }
    val loaded = kb

    editingZone?.let { key ->
        val choice = choices.zones[key]
        if (choice != null) {
            BackHandler { editingZone = null }
            ZoneEditor(choice, onBack = { editingZone = null }) { changed ->
                model.setZone(key, changed)
                editingZone = null
            }
            return
        }
    }
    editingPlant?.let { key ->
        val plant = review.plant(key)
        val choice = choices.plants[key]
        if (plant != null && choice != null && loaded != null) {
            BackHandler { editingPlant = null }
            PlantEditor(plant, choice, review, choices, loaded, locality, plantNames, onBack = { editingPlant = null }) { changed ->
                model.setPlant(key, changed)
                editingPlant = null
            }
            return
        }
    }
    if (discarding) {
        AlertDialog(
            onDismissRequest = { discarding = false },
            title = { Text(stringResource(R.string.seed_discard_title)) },
            text = { Text(stringResource(R.string.seed_discard_body)) },
            confirmButton = {
                TextButton(onClick = {
                    discarding = false
                    model.end { onDone(false) }
                }) { Text(stringResource(R.string.seed_discard_confirm)) }
            },
            dismissButton = { TextButton(onClick = { discarding = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    removing?.let { round ->
        AlertDialog(
            onDismissRequest = { removing = null },
            title = { Text(stringResource(R.string.seed_round_remove)) },
            text = { Text(stringResource(R.string.seed_round_title, round)) },
            confirmButton = {
                TextButton(onClick = {
                    removing = null
                    model.removeRound(round)
                }) { Text(stringResource(R.string.seed_round_remove)) }
            },
            dismissButton = { TextButton(onClick = { removing = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }

    val count = choices.count
    val noneChosen = stringResource(R.string.seed_import_none)
    val notices = LocalNotices.current
    val haptics = LocalHapticFeedback.current
    val resources = LocalResources.current
    val hasItems = !review.isEmpty || review.alsoFound.isNotEmpty()
    DetailScaffold(
        title = stringResource(R.string.seed_review_title),
        onBack = onBack,
        actions = {
            IconButton(onClick = { discarding = true }) {
                Icon(painterResource(R.drawable.ic_delete), contentDescription = stringResource(R.string.seed_discard))
            }
        },
        // A docked bottom bar replaces the floating button so "Add N records" never overlaps card actions, and the
        // scaffold places snackbars above it.
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.surfaceContainer, shadowElevation = 3.dp) {
                FlowRow(
                    Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = Spacing.l, vertical = Spacing.m),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.m, Alignment.End),
                    verticalArrangement = Arrangement.spacedBy(Spacing.s),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    if (hasItems) {
                        TextButton(
                            onClick = {
                                val left = model.selectAll(review, count == 0)
                                if (left > 0) notices?.show(resources.getQuantityString(R.plurals.seed_left_unticked, left, left))
                            },
                        ) {
                            Text(stringResource(if (count == 0) R.string.seed_select_all else R.string.seed_select_none))
                        }
                    }
                    Button(
                        onClick = {
                            if (count == 0) {
                                notices?.show(noneChosen)
                            } else {
                                haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                                model.import()
                            }
                        },
                    ) {
                        Icon(painterResource(R.drawable.ic_check), contentDescription = null)
                        Text(pluralStringResource(R.plurals.seed_import_count, count, count), modifier = Modifier.padding(start = Spacing.s))
                    }
                }
            }
        },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = listPadding(padding),
        ) {
            notes(review, hasAccuratePack, links)
            if (loaded != null) {
                zonesAndPlants(review, choices, loaded, model, onEditZone = { editingZone = it }, onEditPlant = { editingPlant = it })
                alsoFound(review, choices, loaded, model)
            }
            others(review, choices, model)
            if (review.isEmpty && review.alsoFound.isEmpty()) {
                item { Text(stringResource(R.string.seed_empty), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(Spacing.l)) }
            }
            photos(review)
            rounds(review, onSend = model::send, onPasteAgain = model::send, onRemove = { removing = it }, onAddMore = choosePhotos)
            if (review.draft.notes.isNotEmpty()) {
                item { SectionHeading(stringResource(R.string.seed_notes)) }
                item {
                    Text(
                        stringResource(R.string.seed_notes_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = Spacing.l),
                    )
                }
                items(review.draft.notes) { line ->
                    Text(line, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = Spacing.l, vertical = Spacing.xs))
                }
            }
        }
    }
}

private fun LazyListScope.rounds(review: SeedReview, onSend: (Int) -> Unit, onPasteAgain: (Int) -> Unit, onRemove: (Int) -> Unit, onAddMore: () -> Unit) {
    item { SectionHeading(stringResource(R.string.seed_rounds)) }
    items(review.rounds, key = { "round-${it.number}" }) { round ->
        Column(Modifier.padding(horizontal = Spacing.l, vertical = Spacing.s), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(stringResource(R.string.seed_round_title, round.number), style = MaterialTheme.typography.titleSmall)
            if (round.photos.isNotEmpty()) {
                val first = round.photos.min()
                val last = round.photos.max()
                Text(
                    if (first == last) stringResource(R.string.seed_round_photo_one, first) else stringResource(R.string.seed_round_photos_range, first, last),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            when {
                round.failure != null -> Status(R.drawable.ic_warning, stringResource(R.string.seed_round_unreadable), error = true)
                round.answered -> Status(R.drawable.ic_check_circle, stringResource(R.string.seed_round_answered))
                else -> Status(R.drawable.ic_timer, stringResource(R.string.seed_round_waiting))
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                if (round.photos.isNotEmpty()) {
                    TextButton(onClick = { onSend(round.number) }) { Text(stringResource(R.string.seed_round_send)) }
                }
                TextButton(onClick = { onPasteAgain(round.number) }) { Text(stringResource(R.string.seed_round_paste_again)) }
                TextButton(onClick = { onRemove(round.number) }) { Text(stringResource(R.string.seed_round_remove)) }
            }
        }
    }
    if (review.photos.size < SeedService.MAX_PHOTOS) {
        item {
            OutlinedButton(onClick = onAddMore, modifier = Modifier.padding(horizontal = Spacing.l, vertical = Spacing.s)) {
                Icon(painterResource(R.drawable.ic_add_photo_alternate), contentDescription = null)
                Text(stringResource(R.string.seed_add_more), modifier = Modifier.padding(start = Spacing.s))
            }
        }
    }
}

private fun LazyListScope.notes(review: SeedReview, hasAccuratePack: Boolean, links: SeedLinks) {
    if (review.photosWaiting > 0) {
        item {
            Status(
                R.drawable.ic_timer,
                pluralStringResource(R.plurals.seed_photos_waiting, review.photosWaiting, review.photosWaiting),
                Modifier.padding(horizontal = Spacing.l, vertical = Spacing.s),
            )
        }
    }
    if (!hasAccuratePack && review.plants.isNotEmpty()) {
        item {
            Column(Modifier.padding(horizontal = Spacing.l, vertical = Spacing.s), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Status(R.drawable.ic_info, stringResource(R.string.seed_no_pack))
                TextButton(onClick = links.models) { Text(stringResource(R.string.seed_get_pack)) }
            }
        }
    }
}

private fun LazyListScope.photos(review: SeedReview) {
    if (review.photos.isEmpty()) return
    item { SectionHeading(stringResource(R.string.seed_photos)) }
    item {
        val context = LocalContext.current
        LazyRow(contentPadding = PaddingValues(horizontal = Spacing.l), horizontalArrangement = Arrangement.spacedBy(Spacing.m)) {
            items(review.photos, key = { it.number }) { photo ->
                Column(Modifier.width(160.dp), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    Box(Modifier.size(160.dp, 120.dp).clip(RoundedCornerShape(12.dp))) {
                        photo.path?.let { path ->
                            AsyncImage(model = File(context.filesDir, path), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        }
                    }
                    Text(
                        if (photo.path == null) stringResource(R.string.seed_photo_waiting, photo.number) else stringResource(R.string.seed_photo_number, photo.number),
                        style = MaterialTheme.typography.labelLarge,
                    )
                    photo.note?.let { Text(it, style = MaterialTheme.typography.bodySmall, maxLines = 3, overflow = TextOverflow.Ellipsis) }
                }
            }
        }
    }
}

private fun LazyListScope.zonesAndPlants(
    review: SeedReview,
    choices: SeedChoices,
    kb: KnowledgeBase,
    model: SeedModel,
    onEditZone: (String) -> Unit,
    onEditPlant: (String) -> Unit,
) {
    if (review.draft.zones.isEmpty() && review.plants.isEmpty()) return
    item { SectionHeading(stringResource(R.string.seed_zones)) }
    review.draft.zones.forEach { zone ->
        val choice = choices.zones[zone.key] ?: return@forEach
        val fills = zone.existing == null || zone.sun != null || zone.soil != null
        item(key = "zone-${zone.key}") {
            val details = listOfNotNull(
                stringResource(choice.kind.label),
                choice.sun?.let { stringResource(it.label) },
                choice.soil?.let { stringResource(it.label) },
            ).joinToString(" · ")
            ListItem(
                checked = choice.add && fills,
                colors = checkedRowColors(),
                onCheckedChange = { on -> if (fills) model.setZone(zone.key, choice.copy(add = on)) },
                leadingContent = { Icon(painterResource(choice.kind.icon), contentDescription = null) },
                supportingContent = {
                    Column {
                        Text(details)
                        Text(
                            stringResource(
                                when {
                                    zone.existing == null -> R.string.seed_zone_add
                                    fills -> R.string.seed_zone_fill
                                    else -> R.string.seed_zone_in_garden
                                },
                            ),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                },
                trailingContent = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (zone.existing == null) {
                            IconButton(onClick = { onEditZone(zone.key) }) {
                                Icon(painterResource(R.drawable.ic_edit), contentDescription = stringResource(R.string.seed_plant_change, choice.name))
                            }
                        }
                        if (fills) Checkbox(checked = choice.add, onCheckedChange = null)
                    }
                },
            ) { Text(choice.name.ifBlank { stringResource(choice.kind.label) }, style = MaterialTheme.typography.titleMedium) }
        }
        val plants = review.plants.filter { (choices.plants[it.key]?.zone ?: it.draft.zone) == zone.key }
        items(plants, key = { "plant-${it.key}" }) { plant -> PlantRow(plant, choices.plants.getValue(plant.key), kb, model, onEditPlant) }
    }
    val zoneKeys = review.draft.zones.map { it.key }.toSet()
    val loose = review.plants.filter { (choices.plants[it.key]?.zone ?: it.draft.zone) !in zoneKeys }
    if (loose.isNotEmpty()) {
        item { SectionHeading(stringResource(R.string.seed_no_zone)) }
        items(loose, key = { "plant-${it.key}" }) { plant -> PlantRow(plant, choices.plants.getValue(plant.key), kb, model, onEditPlant) }
    }
}

/** The title a plant is shown by: the user's or the assistant's own name, else its common name, else its scientific name. */
private fun plantTitle(choice: PlantChoice, kb: KnowledgeBase): String =
    choice.customName ?: choice.speciesName?.let { kb.species(it)?.displayName ?: kb.taxon(it)?.common } ?: choice.speciesName.orEmpty()

@Composable
private fun PlantRow(plant: ReviewPlant, choice: PlantChoice, kb: KnowledgeBase, model: SeedModel, onEdit: (String) -> Unit) {
    val title = plantTitle(choice, kb)
    val species = choice.speciesName?.let(kb::species)
    Column {
        ListItem(
            checked = choice.add,
            colors = checkedRowColors(),
            onCheckedChange = { on -> model.setPlant(plant.key, choice.copy(add = on)) },
            leadingContent = { PlantAvatar(species?.form, 48.dp, thumbnail = plant.thumbnail, inFlower = plant.flowering) },
            supportingContent = {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
                    choice.speciesName?.takeIf { it != title }?.let { Text(it, fontStyle = FontStyle.Italic, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    // A name of the genus alone shows the genus, whose facts Pollenplot may know; any other name it does not know says so.
                    val genus = plant.name.genus?.takeIf { !choice.edited && plant.name.match == NameMatch.GENUS && it != title }
                    when {
                        choice.speciesName != null -> Unit
                        genus != null -> Text(genus, fontStyle = FontStyle.Italic, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        plant.name.match != NameMatch.GENUS || choice.edited -> Text(stringResource(R.string.seed_name_not_known), style = MaterialTheme.typography.labelMedium)
                    }
                    Text(
                        listOfNotNull(
                            pluralStringResource(R.plurals.seed_plant_count, choice.quantity, choice.quantity),
                            stringResource(R.string.seed_plant_in_pot).takeIf { plant.draft.plant.inPot == true },
                        ).joinToString(" · "),
                    )
                    if (!choice.edited) VerdictLine(plant.verdict)
                    if (plant.draft.plant.sure == SeedSure.LOW) Text(stringResource(R.string.seed_assistant_unsure), style = MaterialTheme.typography.labelMedium)
                }
            },
            trailingContent = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { onEdit(plant.key) }) {
                        Icon(painterResource(R.drawable.ic_edit), contentDescription = stringResource(R.string.seed_plant_change, title))
                    }
                    Checkbox(checked = choice.add, onCheckedChange = null)
                }
            },
        ) { Text(title, maxLines = 2, overflow = TextOverflow.Ellipsis) }
        val suggestion = plant.suggestion
        if (!choice.edited && suggestion != null && plant.verdict != SeedVerdict.AGREES) {
            val name = suggestion.common ?: suggestion.speciesName?.let { kb.species(it)?.displayName } ?: suggestion.label
            TextButton(
                onClick = {
                    model.setPlant(plant.key, choice.copy(add = true, speciesName = suggestion.speciesName, customName = if (suggestion.speciesName == null) name else null, edited = true))
                },
                modifier = Modifier.padding(start = 72.dp),
            ) { Text(stringResource(R.string.seed_use_suggestion, name)) }
        }
    }
}

@Composable
private fun VerdictLine(verdict: SeedVerdict) {
    val (icon, words) = when (verdict) {
        SeedVerdict.AGREES -> R.drawable.ic_check_circle to R.string.seed_check_agrees
        SeedVerdict.DIFFERS -> R.drawable.ic_warning to R.string.seed_check_differs
        SeedVerdict.UNSURE -> R.drawable.ic_help to R.string.seed_check_unsure
        SeedVerdict.NOT_CHECKED -> R.drawable.ic_remove to R.string.seed_check_not_checked
    }
    Status(icon, stringResource(words), error = verdict == SeedVerdict.DIFFERS)
}

private fun LazyListScope.alsoFound(review: SeedReview, choices: SeedChoices, kb: KnowledgeBase, model: SeedModel) {
    if (review.alsoFound.isEmpty()) return
    item { SectionHeading(stringResource(R.string.seed_also_found)) }
    item {
        Text(
            stringResource(R.string.seed_also_found_body),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(horizontal = Spacing.l).padding(bottom = Spacing.s),
        )
    }
    items(review.alsoFound, key = { "found-${it.id}" }) { find ->
        val top = find.candidates.firstOrNull()
        val species = top?.speciesName?.let(kb::species)
        val title = top?.common ?: species?.displayName ?: top?.label.orEmpty()
        val on = find.id in choices.alsoFound
        ListItem(
            checked = on,
            colors = checkedRowColors(),
            onCheckedChange = { model.toggleFound(find.id, it) },
            leadingContent = { PlantAvatar(species?.form, 48.dp, thumbnail = find.thumbnail, inFlower = find.flowering) },
            supportingContent = { top?.speciesName?.takeIf { it != title }?.let { Text(it, fontStyle = FontStyle.Italic) } },
            trailingContent = { Checkbox(checked = on, onCheckedChange = null) },
        ) { Text(title) }
    }
}

private fun LazyListScope.others(review: SeedReview, choices: SeedChoices, model: SeedModel) {
    val draft = review.draft
    val zoneNames = draft.zones.associate { it.key to (choices.zones[it.key]?.name ?: it.name) }
    checkList(R.string.seed_built, draft.structures.size, choices.structures, { model.toggle(SeedList.STRUCTURES, it, true) }, { model.toggle(SeedList.STRUCTURES, it, false) }) { i ->
        val structure = draft.structures[i]
        Row(structure.name ?: stringResource(structure.kind.label), stringResource(structure.kind.label).takeIf { structure.name != null }, structure.kind.icon)
    }
    checkList(R.string.seed_watering, draft.watering.size, choices.watering, { model.toggle(SeedList.WATERING, it, true) }, { model.toggle(SeedList.WATERING, it, false) }) { i ->
        val line = draft.watering[i]
        Row(line.name ?: stringResource(line.method.label), line.zones.mapNotNull { zoneNames[it] }.joinToString(", ").ifBlank { null }, R.drawable.ic_water_drop)
    }
    checkList(R.string.seed_water, draft.waterFeatures.size, choices.waterFeatures, { model.toggle(SeedList.WATER, it, true) }, { model.toggle(SeedList.WATER, it, false) }) { i ->
        val feature = draft.waterFeatures[i]
        Row(stringResource(feature.kind.waterLabel), feature.zone?.let { zoneNames[it] }?.let { stringResource(R.string.seed_in_zone, it) }, R.drawable.ic_water)
    }
    checkList(R.string.seed_hotels, draft.beeHotels.size, choices.beeHotels, { model.toggle(SeedList.HOTELS, it, true) }, { model.toggle(SeedList.HOTELS, it, false) }) { i ->
        val hotel = draft.beeHotels[i]
        Row(hotel.name ?: stringResource(R.string.seed_hotel_name), hotel.zone?.let { zoneNames[it] }?.let { stringResource(R.string.seed_in_zone, it) }, R.drawable.ic_native_bee)
    }
    checkList(R.string.seed_animals, review.animals.size, choices.animals, { model.toggle(SeedList.ANIMALS, it, true) }, { model.toggle(SeedList.ANIMALS, it, false) }) { i ->
        val animal = review.animals[i]
        Row(animal.name.label, animal.name.speciesName?.takeIf { it != animal.name.label }, R.drawable.ic_pets)
    }
}

/** What a row of a ticked list shows. */
private data class Row(val title: String, val detail: String?, val icon: Int)

private fun LazyListScope.checkList(heading: Int, size: Int, chosen: Set<Int>, onTick: (Int) -> Unit, onUntick: (Int) -> Unit, row: @Composable (Int) -> Row) {
    if (size == 0) return
    item { SectionHeading(stringResource(heading)) }
    items(size, key = { "$heading-$it" }) { i ->
        val shown = row(i)
        val on = i in chosen
        ListItem(
            checked = on,
            colors = checkedRowColors(),
            onCheckedChange = { if (it) onTick(i) else onUntick(i) },
            leadingContent = { Icon(painterResource(shown.icon), contentDescription = null) },
            supportingContent = shown.detail?.let { { Text(it) } },
            trailingContent = { Checkbox(checked = on, onCheckedChange = null) },
        ) { Text(shown.title) }
    }
}

/** A new zone's name, kind, sun and soil, as the assistant suggested them, to change before it is added. */
@Composable
private fun ZoneEditor(choice: ZoneChoice, onBack: () -> Unit, onSave: (ZoneChoice) -> Unit) {
    var name by rememberSaveable { mutableStateOf(choice.name) }
    var kind by rememberSaveable { mutableStateOf(choice.kind) }
    var sun by rememberSaveable { mutableStateOf(choice.sun) }
    var soil by rememberSaveable { mutableStateOf(choice.soil) }
    val check = rememberFormCheck()
    val nameNeeded = stringResource(R.string.seed_zone_name_needed).takeIf { name.isBlank() }
    DetailScaffold(title = choice.name.ifBlank { stringResource(R.string.seed_zones) }, onBack = onBack) { padding ->
        LazyColumn(Modifier.fillMaxSize(), contentPadding = listPadding(padding)) {
            item {
                Column(Modifier.padding(Spacing.l).readable(), verticalArrangement = Arrangement.spacedBy(Spacing.l)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(stringResource(R.string.seed_zone_name)) },
                        isError = check.isError(nameNeeded),
                        supportingText = check.supporting(nameNeeded),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().formField(check, "name", nameNeeded),
                    )
                    ChipGroup(stringResource(R.string.seed_zone_kind), ZoneKind.entries, kind, { stringResource(it.label) }) { kind = it }
                    ChipGroup(stringResource(R.string.seed_zone_sun), listOf<Sun?>(null) + Sun.entries, sun, { it?.let { s -> stringResource(s.label) } ?: stringResource(R.string.seed_not_recorded) }) { sun = it }
                    ChipGroup(stringResource(R.string.seed_zone_soil), listOf<Soil?>(null) + Soil.entries, soil, { it?.let { s -> stringResource(s.label) } ?: stringResource(R.string.seed_not_recorded) }) { soil = it }
                    Button(onClick = {
                        if (!check.passes("name" to nameNeeded)) return@Button
                        onSave(choice.copy(add = true, name = name.trim(), kind = kind, sun = sun, soil = soil))
                    }) { Text(stringResource(R.string.seed_save)) }
                }
            }
        }
    }
}

/** A plant's name, how many there are and its zone, to change before it is added. */
@Composable
private fun PlantEditor(
    plant: ReviewPlant,
    choice: PlantChoice,
    review: SeedReview,
    choices: SeedChoices,
    kb: KnowledgeBase,
    locality: Locality,
    plantNames: suspend () -> List<NamedPlant>,
    onBack: () -> Unit,
    onSave: (PlantChoice) -> Unit,
) {
    var speciesName by rememberSaveable { mutableStateOf(choice.speciesName) }
    var customName by rememberSaveable { mutableStateOf(choice.customName) }
    var quantity by rememberSaveable { mutableStateOf(choice.quantity.toString()) }
    var zone by rememberSaveable { mutableStateOf(choice.zone) }
    var searching by rememberSaveable { mutableStateOf(false) }
    val names by produceState(emptyList<NamedPlant>()) { value = plantNames() }
    val check = rememberFormCheck()
    val count = quantity.trim().toIntOrNull()?.takeIf { it in 1..MAX_QUANTITY }
    val countProblem = stringResource(R.string.seed_edit_quantity_needed).takeIf { count == null }
    val title = plantTitle(choice.copy(speciesName = speciesName, customName = customName), kb)

    if (searching) {
        BackHandler { searching = false }
        SpeciesSearch(kb, locality, onBack = { searching = false }, names = names, title = stringResource(R.string.seed_edit_choose)) { picked ->
            val known = kb.species(picked) ?: kb.taxon(picked)
            speciesName = known?.let { picked }
            customName = if (known == null) picked else null
            searching = false
        }
        return
    }
    DetailScaffold(title = stringResource(R.string.seed_edit_title), onBack = onBack) { padding ->
        LazyColumn(Modifier.fillMaxSize(), contentPadding = listPadding(padding)) {
            item {
                ListItem(
                    onClick = { searching = true },
                    leadingContent = { PlantAvatar(speciesName?.let(kb::species)?.form, 56.dp, thumbnail = plant.thumbnail) },
                    overlineContent = { Text(stringResource(R.string.seed_edit_name)) },
                    supportingContent = { speciesName?.takeIf { it != title }?.let { Text(it, fontStyle = FontStyle.Italic) } },
                    trailingContent = { Icon(painterResource(R.drawable.ic_edit), contentDescription = stringResource(R.string.seed_edit_choose)) },
                ) { Text(title) }
            }
            item {
                Column(Modifier.padding(Spacing.l).readable(), verticalArrangement = Arrangement.spacedBy(Spacing.l)) {
                    OutlinedTextField(
                        value = quantity,
                        onValueChange = { quantity = it },
                        label = { Text(stringResource(R.string.seed_edit_quantity)) },
                        isError = check.isError(countProblem),
                        supportingText = check.supporting(countProblem),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth().formField(check, "quantity", countProblem),
                    )
                    val zones = listOf<String?>(null) + review.draft.zones.map { it.key }
                    ChipGroup(stringResource(R.string.seed_edit_zone), zones, zone, { key ->
                        key?.let { choices.zones[it]?.name ?: review.draft.zone(it)?.name } ?: stringResource(R.string.seed_edit_no_zone)
                    }) { zone = it }
                    FieldProblem(null)
                    Button(onClick = {
                        if (!check.passes("quantity" to countProblem)) return@Button
                        val renamed = speciesName != choice.speciesName || customName != choice.customName
                        onSave(choice.copy(add = true, speciesName = speciesName, customName = customName, quantity = count!!, zone = zone, edited = choice.edited || renamed))
                    }) { Text(stringResource(R.string.seed_save)) }
                }
            }
        }
    }
}

/** What an import added, the jobs it brings in the next four weeks, and what is left to finish, each with its page. */
@Composable
private fun SummaryStage(model: SeedModel, stage: SeedStage.Summary, links: SeedLinks, onDone: () -> Unit) {
    val summary by remember(stage.batch) { model.summary(stage.batch) }.collectAsStateWithLifecycle(initialValue = null)
    val resources = LocalResources.current
    BackHandler { onDone() }
    DetailScaffold(
        title = stringResource(R.string.seed_summary_title),
        onBack = onDone,
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = onDone) {
                Icon(painterResource(R.drawable.ic_check), contentDescription = null)
                Text(stringResource(R.string.seed_summary_done), modifier = Modifier.padding(start = Spacing.m))
            }
        },
    ) { padding ->
        val shown = summary
        if (shown == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { PollenLoadingIndicator() }
            return@DetailScaffold
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = listPadding(padding)) {
            item {
                Text(
                    listOfNotNull(
                        pluralStringResource(R.plurals.seed_summary_zones, shown.zones, shown.zones).takeIf { shown.zones > 0 },
                        pluralStringResource(R.plurals.seed_summary_plants, shown.plants, shown.plants).takeIf { shown.plants > 0 },
                        pluralStringResource(R.plurals.seed_summary_other, shown.others, shown.others).takeIf { shown.others > 0 },
                    ).let { UiFormat.joinAnd(it) },
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(Spacing.l),
                )
            }
            if (shown.followUps.isNotEmpty()) {
                item { SectionHeading(stringResource(R.string.seed_summary_finish)) }
                item {
                    Text(
                        stringResource(R.string.seed_summary_finish_body),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(horizontal = Spacing.l).padding(bottom = Spacing.s),
                    )
                }
                items(shown.followUps, key = { "${it.kind}-${it.recordId}" }) { follow ->
                    val (icon, words) = when (follow.kind) {
                        SeedFollowUp.Kind.ZONE_SUN -> R.drawable.ic_sunny to R.string.seed_follow_zone_sun
                        SeedFollowUp.Kind.ZONE_SOIL -> R.drawable.ic_landscape to R.string.seed_follow_zone_soil
                        SeedFollowUp.Kind.LINE_FLOW -> R.drawable.ic_water_drop to R.string.seed_follow_line_flow
                        SeedFollowUp.Kind.POT_MIX -> R.drawable.ic_potted_plant to R.string.seed_follow_pot_mix
                        SeedFollowUp.Kind.PLANT_NAME -> R.drawable.ic_search to R.string.seed_follow_plant_name
                    }
                    val open = {
                        when (follow.kind) {
                            SeedFollowUp.Kind.ZONE_SUN, SeedFollowUp.Kind.ZONE_SOIL -> links.zone(follow.recordId)
                            SeedFollowUp.Kind.LINE_FLOW -> links.line(follow.recordId)
                            SeedFollowUp.Kind.POT_MIX -> links.freshMix(follow.recordId)
                            SeedFollowUp.Kind.PLANT_NAME -> links.plant(follow.recordId)
                        }
                    }
                    ListItem(
                        onClick = open,
                        leadingContent = { Icon(painterResource(icon), contentDescription = null) },
                        trailingContent = { Text(stringResource(R.string.seed_summary_open), color = MaterialTheme.colorScheme.primary) },
                    ) { Text(stringResource(words, follow.title)) }
                }
            }
            item { SectionHeading(stringResource(R.string.seed_summary_coming)) }
            if (shown.coming.isEmpty()) {
                item {
                    Text(stringResource(R.string.seed_summary_coming_none), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = Spacing.l))
                }
            } else {
                item {
                    Text(
                        stringResource(R.string.seed_summary_coming_body),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(horizontal = Spacing.l).padding(bottom = Spacing.s),
                    )
                }
                itemsIndexed(shown.coming) { _, item ->
                    ListItem(
                        onClick = { links.job(item) },
                        leadingContent = { Icon(painterResource(CalendarWords.kindIcon(item.kind)), contentDescription = null) },
                        supportingContent = { Text(UiFormat.weekdayDate(item.date)) },
                    ) { Text(CalendarWords.line(resources, item)) }
                }
            }
        }
    }
}

/** Puts [text] on the clipboard, as the prompt for an app that drops the text it is sent. */
private fun copyText(context: Context, text: String) {
    context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("Pollenplot", text))
}

/** The text on the clipboard, if any. */
private fun pastedText(context: Context): String? {
    val clip = context.getSystemService(ClipboardManager::class.java)?.primaryClip ?: return null
    return (0 until clip.itemCount).joinToString("\n") { clip.getItemAt(it).coerceToText(context).toString() }.takeIf { it.isNotBlank() }
}

/** The most plants of one kind a review takes for one record. Pollenplot's choice. */
private const val MAX_QUANTITY = 999
