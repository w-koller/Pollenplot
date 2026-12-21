package io.github.wkoller.pollenplot.ui.wildlife

import io.github.wkoller.pollenplot.ui.components.listPadding
import io.github.wkoller.pollenplot.ui.components.readable
import io.github.wkoller.pollenplot.ui.components.SectionHeading
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChipDefaults
import io.github.wkoller.pollenplot.ui.components.ChoiceChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.wkoller.pollenplot.R
import io.github.wkoller.pollenplot.data.GardenViews
import io.github.wkoller.pollenplot.data.HabitatViews
import io.github.wkoller.pollenplot.data.Locality
import io.github.wkoller.pollenplot.data.kb.KnowledgeRepository
import io.github.wkoller.pollenplot.data.prefs.SettingsStore
import io.github.wkoller.pollenplot.domain.wildlife.Biodiversity
import io.github.wkoller.pollenplot.domain.wildlife.GardenAdvice
import io.github.wkoller.pollenplot.domain.wildlife.LifeGroup
import io.github.wkoller.pollenplot.domain.wildlife.PestAdvice
import io.github.wkoller.pollenplot.ui.components.AddMenu
import io.github.wkoller.pollenplot.ui.components.Badge
import io.github.wkoller.pollenplot.ui.components.EmptyState
import io.github.wkoller.pollenplot.ui.components.TabScaffold
import io.github.wkoller.pollenplot.ui.nav.AddAction
import io.github.wkoller.pollenplot.ui.plants.BadgeTone
import io.github.wkoller.pollenplot.ui.plot.CorridorCard
import kotlinx.coroutines.flow.flowOf
import java.time.Clock
import java.time.LocalDate
import java.time.Month
import io.github.wkoller.pollenplot.ui.theme.IconSize
import io.github.wkoller.pollenplot.ui.theme.Spacing

/**
 * The animals and fungi seen in the yard, a year at a time: how many kinds and how many of them are native, when in
 * the year they were seen, what to know about any that are venomous or that the law asks about, each group's kinds,
 * and the year's sightings, the latest first.
 */
@Composable
fun WildlifeScreen(
    views: GardenViews,
    knowledge: KnowledgeRepository,
    settings: SettingsStore,
    clock: Clock,
    onOpenSettings: () -> Unit,
    onAdd: (AddAction) -> Unit,
    onOpenAnimal: (String) -> Unit,
    onOpenSighting: (String) -> Unit,
    onSetLocation: () -> Unit,
    habitat: HabitatViews? = null,
) {
    val corridorSummary by remember(habitat) { habitat?.summary ?: flowOf(null) }.collectAsStateWithLifecycle(initialValue = null)
    val sightings by views.sightings.collectAsStateWithLifecycle(initialValue = null)
    val fauna by knowledge.fauna.collectAsStateWithLifecycle()
    val locality by views.locality.collectAsStateWithLifecycle(initialValue = Locality.NONE)
    val current by settings.settings.collectAsStateWithLifecycle(initialValue = null)
    val zone = clock.zone
    val today = remember(clock) { LocalDate.now(clock) }
    var year by rememberSaveable { mutableIntStateOf(today.year) }
    var selectedGroupName by rememberSaveable { mutableStateOf<String?>(null) }
    var showAll by rememberSaveable { mutableStateOf(false) }
    var nearbyGroup by rememberSaveable { mutableStateOf<String?>(null) }
    var showAllNearby by rememberSaveable { mutableStateOf(false) }
    val loaded = sightings
    val records = remember(loaded) { loaded?.map { it.sighting }.orEmpty() }
    val yearsSeen = remember(records, zone) { Biodiversity.years(records, zone) }
    val summary = remember(records, fauna, year, zone) { Biodiversity.of(records, fauna, year, zone) }
    val seenKeys = remember(records, fauna) { records.map { Biodiversity.keyOf(it, fauna) }.toSet() }
    val corridor: LazyListScope.() -> Unit = {
        corridorSummary?.let { yard ->
            item(key = "corridor") { SectionHeading(stringResource(R.string.corridor_heading)) }
            item(key = "corridor-card") { CorridorCard(yard) }
        }
    }
    val nearby: LazyListScope.() -> Unit = {
        if (current != null) {
            nearbyAnimals(
                nearby = locality.weeds.nearbyAnimals,
                hasPlace = current?.gardenPlace != null,
                fauna = fauna,
                seenKeys = seenKeys,
                group = nearbyGroup?.let(LifeGroup::of),
                onGroup = {
                    nearbyGroup = it.name
                    showAllNearby = false
                },
                showAll = showAllNearby,
                onShowAll = { showAllNearby = true },
                onOpenAnimal = onOpenAnimal,
                onSetLocation = onSetLocation,
            )
        }
    }

    TabScaffold(
        title = stringResource(R.string.wildlife_title),
        subtitle = stringResource(R.string.wildlife_subtitle),
        onOpenSettings = onOpenSettings,
        floatingActionButton = { if (loaded != null) AddMenu(AddAction.WILDLIFE, onAdd) },
    ) { padding ->
        when {
            loaded == null -> Unit
            loaded.isEmpty() -> LazyColumn(Modifier.fillMaxSize(), contentPadding = listPadding(padding)) {
                item {
                    EmptyState(
                        icon = R.drawable.ic_raven,
                        title = stringResource(R.string.wildlife_empty_title),
                        body = stringResource(R.string.wildlife_empty_body),
                    )
                }
                item {
                    FlowRow(
                        Modifier.fillMaxWidth().padding(horizontal = Spacing.l),
                        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(Spacing.s),
                    ) {
                        Button(onClick = { onAdd(AddAction.IDENTIFY) }) {
                            Icon(painterResource(R.drawable.ic_photo_camera), contentDescription = null, modifier = Modifier.padding(end = Spacing.s))
                            Text(stringResource(R.string.add_identify_camera))
                        }
                        OutlinedButton(onClick = { onAdd(AddAction.ANIMAL_PHOTOS) }) { Text(stringResource(R.string.add_animal_photos)) }
                        OutlinedButton(onClick = { onAdd(AddAction.SIGHTING) }) { Text(stringResource(R.string.add_sighting_by_name)) }
                    }
                }
                corridor()
                // What might visit, before anything has been seen.
                nearby()
            }
            else -> {
                val inYear = loaded.filter { it.sighting.seenAt.atZone(zone).year == year }
                val shown = if (showAll) inYear else inYear.take(RECENT)
                val notices = summary.notices(locality.state)
                val noticed = notices.map { it.species.key }.toSet()
                val pests = fauna?.let { GardenAdvice.pests(summary, it) }.orEmpty().filter { it.pest.key !in noticed }
                // Ideas for groups not seen are about this year, while there is still time to see them.
                val missing = if (year == today.year) GardenAdvice.missing(summary) else emptyList()
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = listPadding(padding, bottom = FAB_ROOM.dp),
                ) {
                    val years = (yearsSeen + today.year).distinct().sortedDescending()
                    if (years.size > 1) {
                        item(key = "years") {
                            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = Spacing.l, vertical = Spacing.s), horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                                years.forEach { y ->
                                    ChoiceChip(selected = y == year, onClick = { year = y; selectedGroupName = null; showAll = false }, label = { Text(y.toString()) })
                                }
                            }
                        }
                    }
                    val selectedGroup = selectedGroupName?.let(LifeGroup::of)?.takeIf { it in summary.byGroup }
                    item(key = "summary") {
                        Summary(
                            summary = summary,
                            isThisYear = year == today.year,
                            firstYear = yearsSeen.lastOrNull(),
                            current = today.month.takeIf { year == today.year },
                            selectedGroup = selectedGroup,
                            onSelectGroup = { group -> selectedGroupName = if (selectedGroup == group) null else group.name },
                        )
                    }
                    if (notices.isNotEmpty()) {
                        item(key = "notices") { SectionHeading(stringResource(R.string.wildlife_notices)) }
                        items(notices, key = { "notice-" + it.species.key }) { notice ->
                            Column {
                                SeenSpeciesRow(notice.species, onClick = { onOpenAnimal(notice.species.key) })
                                notice.species.animal?.let { SafetyNotice(it, locality.state, Modifier.padding(start = Spacing.l, end = Spacing.l, bottom = Spacing.s)) }
                            }
                        }
                    }
                    if (pests.isNotEmpty()) {
                        item(key = "pests") { SectionHeading(stringResource(R.string.wildlife_pests)) }
                        items(pests, key = { "pest-" + it.pest.key }) { advice ->
                            Column {
                                SeenSpeciesRow(advice.pest, onClick = { onOpenAnimal(advice.pest.key) })
                                PestNote(advice, onOpenAnimal, Modifier.padding(start = Spacing.l, end = Spacing.l, bottom = Spacing.s))
                            }
                        }
                    }
                    val visibleGroups = if (selectedGroup != null) summary.byGroup.filterKeys { it == selectedGroup } else summary.byGroup
                    visibleGroups.forEach { (group, kinds) ->
                        item(key = "group-$group") { SectionHeading(pluralStringResource(R.plurals.wildlife_group_heading, kinds.size, stringResource(group.plural), kinds.size)) }
                        items(kinds, key = { "kind-" + it.key }) { seen -> SeenSpeciesRow(seen, onClick = { onOpenAnimal(seen.key) }) }
                    }
                    if (inYear.isNotEmpty()) {
                        item(key = "recent") { SectionHeading(stringResource(R.string.wildlife_recent)) }
                        items(shown, key = { "sighting-" + it.sighting.id }) { view -> SightingRow(view, onClick = { onOpenSighting(view.sighting.id) }) }
                        if (!showAll && inYear.size > RECENT) {
                            item(key = "all") {
                                TextButton(onClick = { showAll = true }, modifier = Modifier.padding(horizontal = Spacing.s)) {
                                    Text(pluralStringResource(R.plurals.wildlife_show_all, inYear.size, inYear.size))
                                }
                            }
                        }
                    }
                    if (missing.isNotEmpty()) {
                        item(key = "ideas") { SectionHeading(stringResource(R.string.wildlife_ideas)) }
                        items(missing, key = { "idea-$it" }) { group -> IdeaRow(group) }
                    }
                    corridor()
                    nearby()
                }
            }
        }
    }
}

/** How many kinds were seen in the year, how many are native or new, each group's filter chip, and the months. */
@Composable
private fun Summary(
    summary: Biodiversity,
    isThisYear: Boolean,
    firstYear: Int?,
    current: Month?,
    selectedGroup: LifeGroup? = null,
    onSelectGroup: ((LifeGroup) -> Unit)? = null,
) {
    val count = summary.species.size
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.extraLarge,
        modifier = Modifier.readable().padding(horizontal = Spacing.l, vertical = Spacing.s),
    ) {
        Column(Modifier.padding(Spacing.l + Spacing.xs), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
            val title = when {
                count == 0 -> stringResource(R.string.wildlife_none_in_year, summary.year)
                isThisYear -> pluralStringResource(R.plurals.wildlife_species_this_year, count, count)
                else -> pluralStringResource(R.plurals.wildlife_species_in_year, count, count, summary.year)
            }
            Text(title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
            if (count > 0) {
                when {
                    summary.nativeCount > 0 -> Text(pluralStringResource(R.plurals.wildlife_native, summary.nativeCount, summary.nativeCount), style = MaterialTheme.typography.bodyLarge)
                    summary.species.none { it.animal != null } -> Text(stringResource(R.string.wildlife_native_unknown), style = MaterialTheme.typography.bodyLarge)
                }
                // In the first year of records everything is new, so this only says something in later years.
                if (summary.newCount > 0 && firstYear != null && summary.year > firstYear) {
                    Text(pluralStringResource(R.plurals.wildlife_new, summary.newCount, summary.newCount), style = MaterialTheme.typography.bodyLarge)
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    val animalChipColors = FilterChipDefaults.filterChipColors(
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
                        labelColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        iconColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        selectedContainerColor = MaterialTheme.colorScheme.tertiary,
                        selectedLabelColor = MaterialTheme.colorScheme.onTertiary,
                        selectedLeadingIconColor = MaterialTheme.colorScheme.onTertiary,
                    )
                    summary.byGroup.forEach { (group, kinds) ->
                        val label = stringResource(R.string.wildlife_group_chip, stringResource(group.plural), kinds.size)
                        if (onSelectGroup != null && summary.byGroup.size > 1) {
                            val on = selectedGroup == group
                            ChoiceChip(
                                selected = on,
                                onClick = { onSelectGroup(group) },
                                label = { Text(label) },
                                leadingIcon = { Icon(painterResource(if (on) R.drawable.ic_check else group.icon), contentDescription = null, modifier = Modifier.size(IconSize.small)) },
                                colors = animalChipColors,
                            )
                        } else {
                            Badge(group.icon, label, BadgeTone.ANIMAL)
                        }
                    }
                    if (selectedGroup != null && onSelectGroup != null) {
                        TextButton(onClick = { onSelectGroup(selectedGroup) }) { Text(stringResource(R.string.wildlife_filter_all)) }
                    }
                }
                Text(stringResource(R.string.wildlife_by_month), style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { heading() })
                MonthStrip(summary.months, current)
            }
        }
    }
}

/** Sightings shown before Show all. */
private const val RECENT = 10

/** Room under the list for the add button, so it never covers the last row. */
private const val FAB_ROOM = 96

/** What a garden pest does and what helps, with the animals in the knowledge base that eat it. */
@Composable
private fun PestNote(advice: PestAdvice, onOpenAnimal: (String) -> Unit, modifier: Modifier = Modifier) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.large, modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            advice.animal.plantNote?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
            if (advice.predators.isNotEmpty()) {
                Text(stringResource(R.string.wildlife_pest_eaten_by), style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { heading() })
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                    advice.predators.forEach { predator ->
                        AssistChip(
                            onClick = { onOpenAnimal(predator.name) },
                            label = { Text(predator.displayName) },
                            leadingIcon = { Icon(painterResource(predator.group.icon), contentDescription = null, modifier = Modifier.size(IconSize.small)) },
                        )
                    }
                }
            }
        }
    }
}

/** An idea for bringing a group not seen this year into the yard. */
@Composable
private fun IdeaRow(group: LifeGroup) {
    val idea = group.idea ?: return
    Row(Modifier.padding(horizontal = Spacing.l, vertical = Spacing.s), horizontalArrangement = Arrangement.spacedBy(Spacing.l)) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.tertiaryContainer), contentAlignment = Alignment.Center) {
            Icon(painterResource(group.icon), contentDescription = null, tint = MaterialTheme.colorScheme.onTertiaryContainer, modifier = Modifier.size(IconSize.medium))
        }
        Text(stringResource(idea), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
    }
}
