package io.github.wkoller.pollenplot.ui.assistant

import io.github.wkoller.pollenplot.domain.assistant.AnswerText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.gestures.scrollBy
import kotlinx.coroutines.CancellationException
import androidx.compose.runtime.mutableIntStateOf
import io.github.wkoller.pollenplot.domain.assistant.GardenAssistantGuard
import io.github.wkoller.pollenplot.domain.assistant.MidSentence
import io.github.wkoller.pollenplot.domain.assistant.Starter
import io.github.wkoller.pollenplot.domain.assistant.AskFollowUps
import io.github.wkoller.pollenplot.domain.assistant.AskStarters
import io.github.wkoller.pollenplot.domain.assistant.GardenPulse
import io.github.wkoller.pollenplot.ui.theme.IconSize
import io.github.wkoller.pollenplot.ui.theme.Spacing
import io.github.wkoller.pollenplot.ui.components.readable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.wkoller.pollenplot.R
import io.github.wkoller.pollenplot.ai.AskSubject
import io.github.wkoller.pollenplot.ai.Assistant
import io.github.wkoller.pollenplot.ai.AssistantReply
import io.github.wkoller.pollenplot.data.GardenViews
import io.github.wkoller.pollenplot.data.Locality
import io.github.wkoller.pollenplot.data.kb.KnowledgeRepository
import io.github.wkoller.pollenplot.domain.assistant.CitedRecord
import io.github.wkoller.pollenplot.domain.assistant.QuestionKind
import io.github.wkoller.pollenplot.domain.assistant.RecordKind
import io.github.wkoller.pollenplot.domain.assistant.WildlifeRescue
import io.github.wkoller.pollenplot.domain.plants.AuState
import io.github.wkoller.pollenplot.ui.components.DetailScaffold
import io.github.wkoller.pollenplot.ui.components.PollenLoadingIndicator
import io.github.wkoller.pollenplot.ui.weeds.weedHeadline
import kotlinx.coroutines.flow.flowOf

/**
 * Questions to Gemma 4 about a plant, a kind of animal or the whole garden, with each answer as it arrives and the
 * records it drew on. Questions where a wrong answer could hurt someone get Pollenplot's own answer instead.
 */
@Composable
fun AskScreen(
    model: AskModel,
    assistant: Assistant,
    views: GardenViews,
    knowledge: KnowledgeRepository,
    onBack: () -> Unit,
    onOpenModels: () -> Unit,
    onOpenRecord: (CitedRecord) -> Unit,
    /** What the garden is doing now, for the greeting and the questions to start with. */
    pulse: (suspend () -> GardenPulse)? = null,
) {
    val exchanges by model.exchanges.collectAsStateWithLifecycle()
    val locality by views.locality.collectAsStateWithLifecycle(initialValue = Locality.NONE)
    val fauna by knowledge.fauna.collectAsStateWithLifecycle()
    val subject = model.subject
    val plantFlow = remember(subject) { (subject as? AskSubject.Plant)?.let { views.plant(it.id) } ?: flowOf(null) }
    val plant by plantFlow.collectAsStateWithLifecycle(initialValue = null)
    val weedStatus = plant?.let { view -> view.weed.takeIf { it.isWeed }?.let { weedHeadline(it, locality) } }
    var question by rememberSaveable { mutableStateOf("") }
    val busy = exchanges.lastOrNull()?.reply.let { it is AssistantReply.Reading || it is AssistantReply.Loading || it is AssistantReply.Streaming }
    var now by remember { mutableStateOf<GardenPulse?>(null) }
    LaunchedEffect(pulse) {
        now = try {
            pulse?.invoke()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            // Without it the screen still works; it only offers the season's questions.
            null
        }
    }
    var offset by rememberSaveable { mutableIntStateOf(0) }
    val name = when (subject) {
        is AskSubject.Plant -> plant?.title
        is AskSubject.Animal -> fauna?.animal(subject.key)?.displayName ?: subject.key
        AskSubject.Garden -> null
    }
    // A question about one plant or animal names it while the garden is read.
    val readingAbout = when (subject) {
        is AskSubject.Plant -> name?.let { stringResource(R.string.ask_reading_about, it) }
        is AskSubject.Animal -> name?.let { stringResource(R.string.ask_reading_animal, MidSentence.name(it)) }
        AskSubject.Garden -> null
    }
    val all = when (subject) {
        AskSubject.Garden -> now?.let { AskStarters.forGarden(it) }
        is AskSubject.Plant -> name?.let { AskStarters.forPlant(it) }
        is AskSubject.Animal -> name?.let { AskStarters.forAnimal(it) }
    }.orEmpty()
    // A name the user chose could turn a question into one the app answers itself, so such a question is not offered.
    val texts = all.associateWith { starterText(it) }.filterValues { GardenAssistantGuard.classify(it) == QuestionKind.GENERAL }
    val safe = all.filter { it in texts }
    val asked = exchanges.map { it.question }.toSet()
    val ask = { starter: Starter, text: String ->
        if (!busy) model.ask(text, weedStatus, starter.about)
    }
    val list = rememberLazyListState()
    LaunchedEffect(exchanges.size) { if (exchanges.isNotEmpty()) list.animateScrollToItem(exchanges.size) }
    // The list follows an answer as it grows, until the reader scrolls away, and again once they come back to its end.
    var following by remember { mutableStateOf(true) }
    val dragged by list.interactionSource.collectIsDraggedAsState()
    LaunchedEffect(exchanges.size) { following = true }
    LaunchedEffect(dragged, list.isScrollInProgress) {
        if (dragged) following = false else if (!list.isScrollInProgress && !list.canScrollForward) following = true
    }
    val growing = (exchanges.lastOrNull()?.reply as? AssistantReply.Streaming)?.text?.length ?: 0
    LaunchedEffect(growing) { if (growing > 0 && following) list.scrollBy(TO_THE_END) }
    val send = {
        if (question.isNotBlank() && !busy) {
            model.ask(question, weedStatus)
            question = ""
        }
    }

    DetailScaffold(
        title = stringResource(if (subject == AskSubject.Garden) R.string.ask_garden_title else R.string.ask_title),
        onBack = onBack,
        actions = {
            if (exchanges.isNotEmpty()) {
                IconButton(onClick = model::reset) {
                    Icon(painterResource(R.drawable.ic_restart_alt), contentDescription = stringResource(R.string.ask_new_chat))
                }
            }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).imePadding()) {
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = list, contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(Spacing.l)) {
                item(key = "intro") {
                    Column(Modifier.readable(), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
                        if (subject == AskSubject.Garden) now?.let { Greeting(it) }
                        Text(
                            when (subject) {
                                is AskSubject.Plant -> stringResource(R.string.ask_intro_plant, name.orEmpty())
                                is AskSubject.Animal -> stringResource(R.string.ask_intro_animal, name.orEmpty().lowercase())
                                AskSubject.Garden -> stringResource(R.string.ask_intro_garden)
                            },
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        if (!assistant.ready) NotReady(onOpenModels)
                        // The questions to start with go once something has been asked; follow-ups take their place.
                        if (exchanges.isEmpty() && safe.isNotEmpty()) {
                            Starters(AskStarters.page(safe, offset), AskStarters.hasMore(safe), onAsk = { ask(it, texts.getValue(it)) }, onMore = { offset++ })
                        }
                    }
                }
                itemsIndexed(exchanges, key = { i, _ -> "exchange-$i" }) { i, exchange ->
                    Column(Modifier.readable(), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                        Question(exchange.question)
                        Reply(exchange.reply, locality.state, readingAbout, onOpenModels, onOpenRecord)
                        val done = exchange.reply as? AssistantReply.Done
                        if (done != null && i == exchanges.lastIndex) {
                            // The records the answer drew on first, then the questions not asked yet, so there is always a next step.
                            val next = if (subject == AskSubject.Garden) AskFollowUps.after(done.cited, done.considered, safe) else safe
                            val nextTexts = next.associateWith { starterText(it) }
                            val offered = next.filter { starter -> nextTexts.getValue(starter).let { it !in asked && GardenAssistantGuard.classify(it) == QuestionKind.GENERAL } }
                                .take(AskFollowUps.SHOWN)
                            FollowUps(offered) { ask(it, nextTexts.getValue(it)) }
                        }
                    }
                }
            }
            HorizontalDivider()
            Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = Spacing.l, vertical = Spacing.s),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.m),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = question,
                        onValueChange = { question = it },
                        label = { Text(stringResource(R.string.ask_hint)) },
                        maxLines = 4,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { send() }),
                        modifier = Modifier.weight(1f),
                    )
                    if (busy) {
                        OutlinedButton(onClick = model::stop) { Text(stringResource(R.string.ask_stop)) }
                    } else {
                        Button(onClick = send, enabled = question.isNotBlank()) { Text(stringResource(R.string.ask_send)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Question(text: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        Surface(color = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer, shape = MaterialTheme.shapes.large) {
            Text(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(horizontal = Spacing.l, vertical = 10.dp))
        }
    }
}

@Composable
private fun Reply(reply: AssistantReply, state: AuState?, readingAbout: String?, onOpenModels: () -> Unit, onOpenRecord: (CitedRecord) -> Unit) {
    when (reply) {
        is AssistantReply.Reading -> ReadingLine(reply, readingAbout)
        AssistantReply.Loading -> Row(horizontalArrangement = Arrangement.spacedBy(Spacing.m), verticalAlignment = Alignment.CenterVertically) {
            PollenLoadingIndicator(Modifier.size(32.dp))
            Text(stringResource(R.string.ask_loading), style = MaterialTheme.typography.bodyMedium)
        }
        is AssistantReply.Streaming -> Answer(reply.text)
        is AssistantReply.Done -> Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            SelectionContainer { Answer(reply.text) }
            Text(stringResource(R.string.ask_written_by), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (reply.cited.isNotEmpty()) {
                Text(stringResource(R.string.ask_sources), style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { heading() })
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                    reply.cited.forEach { record ->
                        AssistChip(
                            onClick = { onOpenRecord(record) },
                            label = { Text(record.title) },
                            leadingIcon = { Icon(painterResource(record.kind.icon), contentDescription = null, modifier = Modifier.size(IconSize.small)) },
                        )
                    }
                }
            }
        }
        is AssistantReply.Fixed -> FixedAnswer(reply.kind, state)
        AssistantReply.NotReady -> NotReady(onOpenModels)
        AssistantReply.Stopped -> Text(stringResource(R.string.ask_stopped), style = MaterialTheme.typography.bodyLarge)
        AssistantReply.Failed -> Text(stringResource(R.string.ask_failed), style = MaterialTheme.typography.bodyLarge)
    }
}

/** The model's words, with its bold, italic and bullets shown as such. */
@Composable
private fun Answer(text: String) {
    val styled = remember(text) {
        buildAnnotatedString {
            AnswerText.runs(text).forEach { run ->
                withStyle(SpanStyle(fontWeight = if (run.bold) FontWeight.Bold else null, fontStyle = if (run.italic) FontStyle.Italic else null)) { append(run.text) }
            }
        }
    }
    Text(styled, style = MaterialTheme.typography.bodyLarge)
}

/** Further than any answer is long, so scrolling by it stops at the list's end. */
private const val TO_THE_END = 100_000f

/** Pollenplot's own answer to a question the model is kept away from, with the number to call. */
@Composable
private fun FixedAnswer(kind: QuestionKind, state: AuState?) {
    val uri = LocalUriHandler.current
    val urgent = kind == QuestionKind.BITE_OR_STING || kind == QuestionKind.POISONING
    Surface(
        // Danger is in the error colours; any other answer Pollenplot gives itself is a note on the raised surface.
        color = if (urgent) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = if (urgent) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurface,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s), verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(if (urgent) R.drawable.ic_warning else R.drawable.ic_info), contentDescription = null)
                Text(stringResource(R.string.ask_app_answer), style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { heading() })
            }
            when (kind) {
                QuestionKind.INJURED_WILDLIFE -> {
                    val contact = WildlifeRescue.forState(state)
                    val phone = contact?.phone
                    Text(
                        when {
                            contact == null -> stringResource(R.string.fixed_wildlife_no_state)
                            phone == null -> stringResource(R.string.fixed_wildlife_page, contact.name)
                            else -> stringResource(R.string.fixed_wildlife, contact.name, phone)
                        },
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Text(stringResource(R.string.fixed_wildlife_care), style = MaterialTheme.typography.bodyLarge)
                    if (contact != null) {
                        TextButton(onClick = { uri.openUri(contact.source) }) {
                            Icon(painterResource(R.drawable.ic_open_in_new), contentDescription = null, modifier = Modifier.padding(end = Spacing.s))
                            Text(stringResource(R.string.fixed_source))
                        }
                    }
                }
                else -> Text(stringResource(kind.answer), style = MaterialTheme.typography.bodyLarge)
            }
            // The dialler opens with the number filled in, and the user presses call there.
            kind.phones.forEach { (label, number) ->
                val open = { uri.openUri("tel:" + number.replace(" ", "")) }
                val content: @Composable () -> Unit = {
                    Icon(painterResource(R.drawable.ic_call), contentDescription = null, modifier = Modifier.padding(end = Spacing.s).size(IconSize.small))
                    Text(stringResource(label, number))
                }
                if (urgent) {
                    Button(
                        onClick = open,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error, contentColor = MaterialTheme.colorScheme.onError),
                    ) { content() }
                } else {
                    OutlinedButton(onClick = open) { content() }
                }
            }
        }
    }
}

@Composable
private fun NotReady(onOpenModels: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            Text(stringResource(R.string.ask_not_ready_title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
            Text(stringResource(R.string.ask_not_ready_body), style = MaterialTheme.typography.bodyLarge)
            Button(onClick = onOpenModels) { Text(stringResource(R.string.ask_open_models)) }
        }
    }
}

/** The app's own answer for each kind of question the model is kept away from, apart from injured wildlife. */
private val QuestionKind.answer: Int
    get() = when (this) {
        QuestionKind.BITE_OR_STING -> R.string.fixed_bite
        QuestionKind.POISONING -> R.string.fixed_poisoning
        QuestionKind.EATING -> R.string.fixed_eating
        QuestionKind.CHEMICAL_DOSE -> R.string.fixed_chemical
        QuestionKind.BEE_OR_EXOTIC_PEST -> R.string.fixed_bee_pest
        QuestionKind.HANDLING -> R.string.fixed_handling
        QuestionKind.INJURED_WILDLIFE -> R.string.fixed_wildlife_no_state
        QuestionKind.GENERAL -> R.string.ask_failed
    }

/** The numbers each of those answers names, with the words for the button that opens the dialler on it. */
private val QuestionKind.phones: List<Pair<Int, String>>
    get() = when (this) {
        QuestionKind.BITE_OR_STING -> listOf(R.string.fixed_call_emergency to "000", R.string.fixed_call_poisons to "13 11 26")
        QuestionKind.POISONING -> listOf(R.string.fixed_call_poisons to "13 11 26", R.string.fixed_call_emergency to "000")
        QuestionKind.BEE_OR_EXOTIC_PEST -> listOf(R.string.fixed_call_pests to "1800 084 881")
        else -> emptyList()
    }

private val RecordKind.icon: Int
    get() = when (this) {
        RecordKind.PLANT -> R.drawable.ic_potted_plant
        RecordKind.ZONE -> R.drawable.ic_yard
        RecordKind.SIGHTING -> R.drawable.ic_raven
        RecordKind.HIVE -> R.drawable.ic_hive
        RecordKind.NATIVE_HIVE -> R.drawable.ic_emoji_nature
        RecordKind.HOTEL -> R.drawable.ic_cottage
        RecordKind.WISH -> R.drawable.ic_bookmark
        RecordKind.PROBLEM -> R.drawable.ic_bug_report
        RecordKind.WATER_FEATURE -> R.drawable.ic_water_drop
        RecordKind.COMPOST_BIN -> R.drawable.ic_compost
    }
