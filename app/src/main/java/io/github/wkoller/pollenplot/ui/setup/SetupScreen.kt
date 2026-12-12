package io.github.wkoller.pollenplot.ui.setup

import io.github.wkoller.pollenplot.ui.components.checkedRowColors
import io.github.wkoller.pollenplot.ui.settings.ManyZonesSetting
import io.github.wkoller.pollenplot.domain.garden.ManyZones
import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.wkoller.pollenplot.R
import io.github.wkoller.pollenplot.ai.GemmaModel
import io.github.wkoller.pollenplot.data.GardenRepository
import io.github.wkoller.pollenplot.data.prefs.SettingsStore
import io.github.wkoller.pollenplot.domain.garden.ZoneKind
import io.github.wkoller.pollenplot.ml.AccuratePacks
import io.github.wkoller.pollenplot.notify.Notifications
import io.github.wkoller.pollenplot.scan.Gallery
import io.github.wkoller.pollenplot.scan.GalleryAccess
import io.github.wkoller.pollenplot.scan.ScanScheduler
import io.github.wkoller.pollenplot.search.MeaningSearch
import io.github.wkoller.pollenplot.ui.components.PollenProgressBar
import io.github.wkoller.pollenplot.ui.components.PollenShapes
import io.github.wkoller.pollenplot.ui.components.GroupedItem
import io.github.wkoller.pollenplot.ui.components.Vignette
import io.github.wkoller.pollenplot.ui.components.readable
import io.github.wkoller.pollenplot.ui.theme.Spacing
import io.github.wkoller.pollenplot.ui.plants.icon
import io.github.wkoller.pollenplot.ui.plants.label
import io.github.wkoller.pollenplot.ui.settings.GardenLocationContent
import io.github.wkoller.pollenplot.ui.settings.GardenLocationModel
import io.github.wkoller.pollenplot.ui.settings.ModelsContent
import io.github.wkoller.pollenplot.ui.settings.galleryPermissions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Clock

/** The steps of the setup, in order. */
private enum class SetupStep { WELCOME, LOCATION, MODELS, START, ZONES, PERMISSIONS }

/** The zones that can be ticked: every kind but "other", which has no name to start from. */
private val SETUP_KINDS = ZoneKind.entries.filter { it != ZoneKind.OTHER }

/** Keeps the ticked zones and their names, as kind and name in turn, so they survive the phone being turned. */
private val TickedSaver = listSaver<Map<ZoneKind, String>, String>(
    save = { map -> map.flatMap { (kind, name) -> listOf(kind.name, name) } },
    restore = { list -> list.chunked(2).associate { (kind, name) -> ZoneKind.valueOf(kind) to name } },
)

/**
 * The setup shown when Pollenplot is first opened, and from Settings › Set up again: a welcome, the garden's location,
 * the models to download, the garden from photos ([onSeed]) or its first zones, then notifications and photo scanning.
 * Every step can be skipped, and finishing or skipping the setup marks it done. When "Add from photos" added something
 * ([seeded]), the zones step is passed over.
 */
@Composable
fun SetupScreen(
    location: GardenLocationModel,
    settings: SettingsStore,
    meaning: MeaningSearch,
    accurate: AccuratePacks,
    gemma: GemmaModel,
    garden: GardenRepository,
    gallery: Gallery,
    notifications: Notifications,
    clock: Clock,
    seeded: Boolean? = null,
    onSeed: () -> Unit = {},
    onSeededSeen: () -> Unit = {},
    onDone: () -> Unit,
) {
    var index by rememberSaveable { mutableIntStateOf(0) }
    val step = SetupStep.entries[index]
    LaunchedEffect(seeded) {
        if (seeded == null) return@LaunchedEffect
        if (seeded && step == SetupStep.START) index = SetupStep.PERMISSIONS.ordinal
        onSeededSeen()
    }
    val scope = rememberCoroutineScope()
    val finish: () -> Unit = {
        scope.launch {
            settings.update { it.copy(setupDone = true) }
            // DataStore may finish on its own thread, and navigation must happen on the main one.
            withContext(Dispatchers.Main) { onDone() }
        }
    }
    val next: () -> Unit = { if (index == SetupStep.entries.lastIndex) finish() else index += 1 }
    val previous: () -> Unit = { index -= 1 }
    BackHandler(index > 0) { previous() }

    when (step) {
        SetupStep.WELCOME -> SetupScaffold(
            index = index,
            title = stringResource(R.string.setup_welcome_title),
            onPrevious = null,
            skipLabel = stringResource(R.string.setup_welcome_skip),
            onSkip = finish,
            nextLabel = stringResource(R.string.setup_welcome_start),
            onNext = next,
        ) { padding -> Welcome(padding) }
        SetupStep.LOCATION -> SetupScaffold(index, stringResource(R.string.setup_location_title), previous, onSkip = next, onNext = next) { padding ->
            GardenLocationContent(location, settings, padding)
        }
        SetupStep.MODELS -> SetupScaffold(index, stringResource(R.string.setup_models_title), previous, onSkip = next, onNext = next) { padding ->
            ModelsContent(meaning, accurate, gemma, padding, setup = true)
        }
        SetupStep.START -> SetupScaffold(index, stringResource(R.string.setup_start_title), previous, onSkip = { index = SetupStep.PERMISSIONS.ordinal }, onNext = next) { padding ->
            StartChoice(padding, onSeed, onZones = next)
        }
        SetupStep.ZONES -> ZonesStep(index, garden, settings, previous, next)
        SetupStep.PERMISSIONS -> SetupScaffold(
            index,
            stringResource(R.string.setup_permissions_title),
            previous,
            onSkip = finish,
            nextLabel = stringResource(R.string.setup_finish),
            onNext = finish,
        ) { padding -> Permissions(padding, settings, gallery, notifications, clock) }
    }
}

/**
 * One step: its title, how far through the setup it is, as words and a bar, and buttons to skip it or go on. The
 * previous step is a button in the top bar and the back gesture.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SetupScaffold(
    index: Int,
    title: String,
    onPrevious: (() -> Unit)?,
    skipLabel: String = stringResource(R.string.setup_skip),
    onSkip: () -> Unit,
    nextLabel: String = stringResource(R.string.setup_next),
    onNext: () -> Unit,
    content: @Composable (PaddingValues) -> Unit,
) {
    val total = SetupStep.entries.size
    Scaffold(
        topBar = {
            // The step and its bar sit on the bar's colour, so the list does not show through them as it scrolls.
            Surface(color = MaterialTheme.colorScheme.surface) {
                Column(Modifier.padding(bottom = Spacing.m)) {
                    TopAppBar(
                        title = { Text(title, modifier = Modifier.semantics { heading() }) },
                        navigationIcon = {
                            if (onPrevious != null) {
                                IconButton(onClick = onPrevious) {
                                    Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = stringResource(R.string.setup_back))
                                }
                            }
                        },
                    )
                    Column(Modifier.padding(horizontal = Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                        Text(stringResource(R.string.setup_step, index + 1, total), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        PollenProgressBar((index + 1).toFloat() / total, Modifier.fillMaxWidth())
                    }
                }
            }
        },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
                // With large text the buttons wrap onto two lines rather than squeezing their words.
                FlowRow(
                    Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = Spacing.l, vertical = Spacing.m),
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
                    verticalArrangement = Arrangement.spacedBy(Spacing.s),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = onSkip) { Text(skipLabel) }
                    Button(onClick = onNext) { Text(nextLabel) }
                }
            }
        },
        content = content,
    )
}

/**
 * The welcome: the app's picture of a flower on a cookie in front of the sun, what Pollenplot does, and the four steps
 * ahead as a grouped list, so they can be taken in at a glance rather than read out of one long sentence.
 */
@Composable
private fun Welcome(padding: PaddingValues) {
    val steps = listOf(
        R.drawable.ic_location_on to R.string.setup_welcome_step_location,
        R.drawable.ic_photo_camera to R.string.setup_welcome_step_models,
        R.drawable.ic_grid_on to R.string.setup_welcome_step_start,
        R.drawable.ic_notifications to R.string.setup_welcome_step_permissions,
    )
    Column(
        Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(vertical = Spacing.xl).readable(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.l),
    ) {
        Vignette(R.drawable.ic_local_florist_filled)
        Text(stringResource(R.string.setup_welcome_body), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(horizontal = Spacing.xl))
        Column(Modifier.fillMaxWidth()) {
            Text(
                stringResource(R.string.setup_welcome_steps),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = Spacing.xl, vertical = Spacing.s).semantics { heading() },
            )
            steps.forEachIndexed { index, (icon, label) ->
                GroupedItem(
                    index = index,
                    count = steps.size,
                    leading = { Icon(painterResource(icon), contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                ) { Text(stringResource(label)) }
            }
        }
        Text(
            stringResource(R.string.setup_welcome_later),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = Spacing.xl),
        )
    }
}

/** The two ways to start the garden: from photos with Claude or Gemini, or by choosing zones. */
@Composable
private fun StartChoice(padding: PaddingValues, onSeed: () -> Unit, onZones: () -> Unit) {
    val choices = listOf(
        Triple(R.drawable.ic_add_photo_alternate, R.string.setup_start_photos to R.string.setup_start_photos_body, onSeed),
        Triple(R.drawable.ic_grid_on, R.string.setup_start_zones to R.string.setup_start_zones_body, onZones),
    )
    LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) {
        item {
            Text(stringResource(R.string.setup_start_body), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(Spacing.l))
        }
        items(choices.size) { i ->
            val (icon, words, onClick) = choices[i]
            GroupedItem(
                index = i,
                count = choices.size,
                onClick = onClick,
                leading = { Icon(painterResource(icon), contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                supporting = { Text(stringResource(words.second)) },
                trailing = { Icon(painterResource(R.drawable.ic_arrow_forward), contentDescription = null) },
            ) { Text(stringResource(words.first), style = MaterialTheme.typography.titleMedium) }
        }
    }
}

/**
 * The kinds of zone to tick, each with a name that starts as the kind's. Going on adds the ticked zones, which
 * Pollenplot sets out on the Plot's grid.
 */
@Composable
private fun ZonesStep(index: Int, garden: GardenRepository, settings: SettingsStore, onPrevious: () -> Unit, onNext: () -> Unit) {
    val existing by garden.zoneList.collectAsStateWithLifecycle(initialValue = emptyList())
    val pets by remember(settings) { settings.settings.map { it.petsAtHome } }.collectAsStateWithLifecycle(initialValue = false)
    val manyZones by remember(settings) { settings.settings.map { it.manyZones } }.collectAsStateWithLifecycle(initialValue = ManyZones.ASK)
    var ticked by rememberSaveable(stateSaver = TickedSaver) { mutableStateOf(emptyMap<ZoneKind, String>()) }
    val scope = rememberCoroutineScope()
    val labels = SETUP_KINDS.associateWith { stringResource(it.label) }
    val add = {
        scope.launch {
            SETUP_KINDS.filter { it in ticked }.forEach { kind ->
                garden.addZone(ticked.getValue(kind).trim().ifBlank { labels.getValue(kind) }, kind)
            }
            withContext(Dispatchers.Main) {
                ticked = emptyMap()
                onNext()
            }
        }
        Unit
    }
    SetupScaffold(
        index,
        stringResource(R.string.setup_zones_title),
        onPrevious,
        onSkip = onNext,
        nextLabel = if (ticked.isEmpty()) stringResource(R.string.setup_next) else pluralStringResource(R.plurals.setup_zones_add, ticked.size, ticked.size),
        onNext = add,
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) {
            item {
                Text(stringResource(R.string.setup_zones_body), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(Spacing.l))
            }
            if (existing.isNotEmpty()) {
                item {
                    Text(
                        stringResource(R.string.setup_zones_have, existing.joinToString(", ") { it.name }),
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(horizontal = Spacing.l).padding(bottom = Spacing.s),
                    )
                }
            }
            items(SETUP_KINDS, key = { it.name }) { kind ->
                val name = ticked[kind]
                Column {
                    ListItem(
                        checked = name != null,
                        colors = checkedRowColors(),
                        onCheckedChange = { on -> ticked = if (on) ticked + (kind to labels.getValue(kind)) else ticked - kind },
                        leadingContent = { Icon(painterResource(kind.icon), contentDescription = null) },
                        trailingContent = { Checkbox(checked = name != null, onCheckedChange = null) },
                    ) { Text(labels.getValue(kind)) }
                    if (name != null) {
                        OutlinedTextField(
                            value = name,
                            onValueChange = { ticked = ticked + (kind to it) },
                            label = { Text(stringResource(R.string.setup_zones_name, labels.getValue(kind).lowercase())) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().padding(start = Spacing.l, end = Spacing.l, bottom = Spacing.m),
                        )
                    }
                }
            }
            // Pets change which plants Pollenplot suggests, so the question is asked with the garden's zones.
            item(key = "pets") {
                ListItem(
                    checked = pets,
                    colors = checkedRowColors(),
                    onCheckedChange = { on -> scope.launch { settings.update { it.copy(petsAtHome = on) } } },
                    leadingContent = { Icon(painterResource(R.drawable.ic_pets), contentDescription = null) },
                    supportingContent = { Text(stringResource(R.string.settings_pets_body)) },
                    trailingContent = { Switch(checked = pets, onCheckedChange = null) },
                ) { Text(stringResource(R.string.settings_pets)) }
            }
            // The same plant often grows in several zones, so how that is kept is asked once here.
            item(key = "many-zones") {
                ManyZonesSetting(manyZones, Modifier.padding(horizontal = Spacing.l, vertical = Spacing.s)) { choice -> scope.launch { settings.update { it.copy(manyZones = choice) } } }
            }
        }
    }
}

/** Notifications and photo scanning, each explained before the phone asks, and each shown with its state in words. */
@Composable
private fun Permissions(padding: PaddingValues, settings: SettingsStore, gallery: Gallery, notifications: Notifications, clock: Clock) {
    val context = LocalContext.current
    val current by settings.settings.collectAsStateWithLifecycle(initialValue = null)
    var notificationsAllowed by remember { mutableStateOf(notifications.allowed) }
    var access by remember { mutableStateOf(gallery.access()) }
    var refused by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    // The user may change permissions in the phone's settings and come back.
    LifecycleResumeEffect(Unit) {
        notificationsAllowed = notifications.allowed
        access = gallery.access()
        onPauseOrDispose { }
    }
    val askForNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        notificationsAllowed = notifications.allowed
    }
    val askForPhotos = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        access = gallery.access()
        refused = access == GalleryAccess.NONE
        if (access != GalleryAccess.NONE) {
            scope.launch {
                settings.update { it.copy(scanLibrary = true, scanSince = it.scanSince ?: clock.millis()) }
                ScanScheduler.update(context, true)
            }
        }
    }
    val scanning = current?.scanLibrary == true && access != GalleryAccess.NONE

    LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) {
        item {
            Text(stringResource(R.string.setup_permissions_body), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(Spacing.l))
        }
        permission(
            icon = R.drawable.ic_notifications,
            title = R.string.setup_notifications,
            body = R.string.setup_notifications_body,
            on = notificationsAllowed,
            onText = R.string.setup_notifications_on,
            action = R.string.setup_notifications_allow,
            note = null,
        ) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) askForNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        item { HorizontalDivider(Modifier.padding(vertical = Spacing.s)) }
        permission(
            icon = R.drawable.ic_photo_library,
            title = R.string.setup_scanning,
            body = R.string.setup_scanning_body,
            on = scanning,
            onText = R.string.setup_scanning_on,
            action = R.string.setup_scanning_allow,
            note = R.string.setup_scanning_denied.takeIf { refused },
        ) {
            if (access == GalleryAccess.NONE) {
                askForPhotos.launch(galleryPermissions())
            } else {
                scope.launch {
                    settings.update { it.copy(scanLibrary = true, scanSince = it.scanSince ?: clock.millis()) }
                    ScanScheduler.update(context, true)
                }
            }
        }
        item { HorizontalDivider(Modifier.padding(vertical = Spacing.s)) }
        // The same choice the plant library asks about, so it is not asked again there.
        permission(
            icon = R.drawable.ic_image,
            title = R.string.setup_plant_photos,
            body = R.string.setup_plant_photos_body,
            on = current?.libraryPhotos == true,
            onText = R.string.setup_plant_photos_on,
            action = R.string.setup_plant_photos_allow,
            note = null,
        ) {
            scope.launch { settings.update { it.copy(libraryPhotos = true) } }
        }
    }
}

private fun LazyListScope.permission(icon: Int, title: Int, body: Int, on: Boolean, onText: Int, action: Int, note: Int?, onAllow: () -> Unit) {
    item {
        Column(Modifier.padding(horizontal = Spacing.l, vertical = Spacing.s), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.m), verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(icon), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(stringResource(title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
            }
            Text(stringResource(body), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (on) {
                Row(
                    Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                    horizontalArrangement = Arrangement.spacedBy(Spacing.s),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(painterResource(R.drawable.ic_check_circle), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(stringResource(onText), style = MaterialTheme.typography.bodyLarge)
                }
            } else {
                OutlinedButton(onClick = onAllow) { Text(stringResource(action)) }
            }
            note?.let { Text(stringResource(it), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error) }
        }
    }
}
