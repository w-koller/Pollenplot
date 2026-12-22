package io.github.wkoller.pollenplot.ui.plot

import java.time.Month
import io.github.wkoller.pollenplot.domain.garden.BloomGrade
import io.github.wkoller.pollenplot.data.prefs.PlotLayer
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.draw.shadow
import io.github.wkoller.pollenplot.domain.plants.Sun
import io.github.wkoller.pollenplot.data.prefs.NorthSide
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.draw.rotate
import androidx.compose.foundation.layout.BoxScope
import io.github.wkoller.pollenplot.domain.garden.Corner
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.luminance
import io.github.wkoller.pollenplot.domain.garden.StructureShape
import io.github.wkoller.pollenplot.domain.garden.StructureKind
import io.github.wkoller.pollenplot.domain.garden.Structure
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.material3.IconButton
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.liveRegion
import io.github.wkoller.pollenplot.ui.UiFormat
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.wkoller.pollenplot.R
import io.github.wkoller.pollenplot.data.WaterState
import io.github.wkoller.pollenplot.data.ZoneHabitatView
import io.github.wkoller.pollenplot.data.ZoneView
import io.github.wkoller.pollenplot.domain.garden.PlotLayout
import io.github.wkoller.pollenplot.domain.garden.ZoneKind
import io.github.wkoller.pollenplot.domain.garden.ZoneRect
import io.github.wkoller.pollenplot.domain.irrigation.PlannedWatering
import io.github.wkoller.pollenplot.ui.components.BadgeItem
import io.github.wkoller.pollenplot.ui.components.IconBadges
import io.github.wkoller.pollenplot.ui.components.PlantAvatar
import io.github.wkoller.pollenplot.ui.plants.icon
import io.github.wkoller.pollenplot.ui.plants.label
import io.github.wkoller.pollenplot.ui.plants.tone
import io.github.wkoller.pollenplot.ui.components.largeText
import io.github.wkoller.pollenplot.ui.theme.PollenTheme
import io.github.wkoller.pollenplot.ui.theme.Spacing
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.ui.unit.sp
import io.github.wkoller.pollenplot.ui.water.byHand
import io.github.wkoller.pollenplot.ui.water.icon
import io.github.wkoller.pollenplot.ui.water.nextWateringSentence
import io.github.wkoller.pollenplot.ui.water.nextWateringShort
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.semantics.clearAndSetSemantics
import io.github.wkoller.pollenplot.ui.listWords
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

/** The zoom limits, in density-independent pixels per centimetre of yard. */
private const val MIN_DP_PER_CM = 0.04f
private const val MAX_DP_PER_CM = 3f

/** Each zoom button press scales the view by this much. */
private const val ZOOM_STEP = 1.5f

/** A zone dragged this close to the canvas's edge pans the view, in density-independent pixels. */
private const val EDGE_DP = 48f

/** How fast the view pans at the very edge, in density-independent pixels a second. */
private const val EDGE_SPEED_DP = 600f

/** What is being dragged: the body of a zone or structure, which moves it, or one of its four corner handles. */
private sealed interface DragPart {
    data object Move : DragPart

    data class Resize(val corner: Corner) : DragPart
}

/**
 * A drag in progress on one zone or structure (their ids never clash), in centimetres of yard so it stays under the finger while the view pans, with where
 * the finger is on the canvas.
 */
private data class ZoneDrag(val id: String, val part: DragPart, val cm: Offset, val finger: Offset)

/**
 * The backyard canvas: zones laid out in centimetres of real yard on a grid with no edges. Pinch to zoom and drag to
 * pan, or use the buttons in the corner. Holding a zone shows a preview of it until the finger lifts. In edit mode any
 * zone or structure can be dragged, and the chosen one's four corner handles resize it, with the place it will snap
 * to drawn as it moves; the screen's toolbar does the same with buttons.
 */
@Composable
fun PlotCanvas(
    zones: List<ZoneView>,
    editing: Boolean,
    selectedId: String?,
    onTapZone: (String) -> Unit,
    onChangeZone: (String, ZoneRect) -> Unit,
    modifier: Modifier = Modifier,
    water: WaterState? = null,
    /** Each zone's habitat, for the hives and hotels kept in it. */
    habitat: Map<String, ZoneHabitatView> = emptyMap(),
    /** How many of today's jobs are in each zone, by its id. */
    due: Map<String, Int> = emptyMap(),
    /** Opens a zone or one of its plants from the preview, or starts moving and resizing the zone. */
    onOpenZone: (String) -> Unit = {},
    onOpenPlant: (String) -> Unit = {},
    onArrange: (String) -> Unit = {},
    /** A press on the canvas where there is no zone. */
    onTapEmpty: () -> Unit = {},
    /** What is built in the yard, drawn under the zones. While editing, one can be chosen and dragged. */
    structures: List<Structure> = emptyList(),
    selectedStructureId: String? = null,
    onTapStructure: (String) -> Unit = {},
    onMoveStructure: (String, ZoneRect) -> Unit = { _, _ -> },
    /** The colour the user chose for the ground, or null for the theme's background. */
    background: Color? = null,
    /** Whether the grid shows while the layout is only looked at. It always shows while editing. */
    gridInView: Boolean = true,
    /** Whether the sun and shade layer lies over the zones, with a key in the corner. */
    /** The layer over the zones, with its key in the corner, or null for none. */
    layer: PlotLayer? = null,
    /** Opens the Plot's layers, or null for no Layers button. */
    onLayers: (() -> Unit)? = null,
    /** Which side of the plot faces north, for the north arrow. */
    north: NorthSide = NorthSide.TOP,
) {
    BoxWithConstraints(modifier.fillMaxSize().clipToBounds()) {
        val density = LocalDensity.current.density
        val viewWidth = constraints.maxWidth.toFloat()
        val viewHeight = constraints.maxHeight.toFloat()
        val minScale = MIN_DP_PER_CM * density
        val maxScale = MAX_DP_PER_CM * density
        // The view transform: a point at (x, y) cm is drawn at (offset + cm × scale) pixels.
        var scale by rememberSaveable { mutableFloatStateOf(0f) }
        var offsetX by rememberSaveable { mutableFloatStateOf(0f) }
        var offsetY by rememberSaveable { mutableFloatStateOf(0f) }
        var drag by remember { mutableStateOf<ZoneDrag?>(null) }
        // Where a dropped zone landed, shown until the saved zone comes back, so it does not jump back for a frame.
        var landed by remember { mutableStateOf<Pair<String, ZoneRect>?>(null) }
        LaunchedEffect(zones, structures) { landed = null }
        // The zone being previewed, and whether a finger holds the preview open rather than a screen reader.
        var previewId by remember { mutableStateOf<String?>(null) }
        var previewHeld by remember { mutableStateOf(false) }
        var fingerDown by remember { mutableStateOf(false) }
        val hasZones = zones.isNotEmpty()

        fun fit() {
            val bounds = PlotLayout.bounds(zones.map { it.zone.rect } + structures.map { it.rect }) ?: return
            // Room is left for what floats over the canvas: the north arrow and layers button on the top-right, the
            // zoom buttons, and the add button or the editing toolbar along the bottom.
            val start = FIT_MARGIN_DP * density
            val end = (if (editing) FIT_MARGIN_DP else FIT_END_CONTROLS_DP) * density
            val top = (if (editing) FIT_CONTROLS_DP else FIT_MARGIN_DP) * density
            val bottom = FIT_CONTROLS_DP * density
            val width = (viewWidth - start - end).coerceAtLeast(start)
            val height = (viewHeight - top - bottom).coerceAtLeast(start)
            scale = min(width / bounds.widthCm, height / bounds.heightCm).coerceIn(minScale, maxScale)
            offsetX = start + (width - bounds.widthCm * scale) / 2 - bounds.xCm * scale
            offsetY = top + (height - bounds.heightCm * scale) / 2 - bounds.yCm * scale
        }

        fun onScreen(rect: ZoneRect): Boolean =
            offsetX + rect.rightCm * scale > 0 && offsetX + rect.xCm * scale < viewWidth && offsetY + rect.bottomCm * scale > 0 && offsetY + rect.yCm * scale < viewHeight

        /** Pans just far enough to bring a zone wholly into view, or shows the whole plot when it is too big to fit. */
        fun reveal(rect: ZoneRect) {
            val pad = FIT_MARGIN_DP * density
            val left = offsetX + rect.xCm * scale
            val top = offsetY + rect.yCm * scale
            val right = offsetX + rect.rightCm * scale
            val bottom = offsetY + rect.bottomCm * scale
            if (right - left > viewWidth - 2 * pad || bottom - top > viewHeight - 2 * pad) {
                fit()
                return
            }
            if (left < pad) offsetX += pad - left else if (right > viewWidth - pad) offsetX -= right - (viewWidth - pad)
            if (top < pad) offsetY += pad - top else if (bottom > viewHeight - pad) offsetY -= bottom - (viewHeight - pad)
        }

        fun zoomBy(factor: Float) {
            val newScale = (scale * factor).coerceIn(minScale, maxScale)
            val applied = newScale / scale
            offsetX = (offsetX - viewWidth / 2) * applied + viewWidth / 2
            offsetY = (offsetY - viewHeight / 2) * applied + viewHeight / 2
            scale = newScale
        }

        // Fit the whole plot on screen the first time it has zones.
        LaunchedEffect(hasZones, viewWidth, viewHeight) {
            // After the phone is turned, or the Today card comes or goes, the zones may all have left the view.
            if (hasZones && (scale == 0f || zones.none { onScreen(it.zone.rect) })) fit()
        }
        // The view follows the zone being edited: a new zone placed out of sight, or one moved there with the buttons.
        val selectedRect = zones.firstOrNull { it.zone.id == selectedId }?.zone?.rect ?: structures.firstOrNull { it.id == selectedStructureId }?.rect
        LaunchedEffect(editing, selectedId, selectedStructureId, selectedRect) {
            if (editing && scale != 0f && drag == null) selectedRect?.let { reveal(it) }
        }
        // A zone dragged near an edge pans the view towards it, and the drag keeps up so the zone stays under the finger.
        val dragging = drag != null
        LaunchedEffect(dragging) {
            if (!dragging) return@LaunchedEffect
            var last = withFrameNanos { it }
            while (true) {
                val now = withFrameNanos { it }
                val seconds = (now - last) / 1e9f
                last = now
                val current = drag ?: break
                val edge = EDGE_DP * density
                val speed = EDGE_SPEED_DP * density * seconds
                val dx = edgePush(current.finger.x, viewWidth, edge) * speed
                val dy = edgePush(current.finger.y, viewHeight, edge) * speed
                if (dx != 0f || dy != 0f) {
                    offsetX -= dx
                    offsetY -= dy
                    drag = current.copy(cm = current.cm + Offset(dx / scale, dy / scale))
                }
            }
        }
        if (scale == 0f) return@BoxWithConstraints

        // On a ground colour the grid is drawn in black or white, whichever shows on it, faintly.
        val onGround = background?.let { if (it.luminance() > 0.5f) Color.Black else Color.White }
        val gridColour = onGround?.copy(alpha = 0.16f) ?: MaterialTheme.colorScheme.outlineVariant
        val majorColour = onGround?.copy(alpha = 0.38f) ?: MaterialTheme.colorScheme.outline
        val extentColour = MaterialTheme.colorScheme.primary
        val bounds = PlotLayout.bounds(zones.map { it.zone.rect } + structures.map { it.rect })
        val currentZones by rememberUpdatedState(zones)
        val tapEmpty by rememberUpdatedState(onTapEmpty)
        Box(
            Modifier
                .fillMaxSize()
                .then(if (background != null) Modifier.background(background) else Modifier)
                // Watches every touch before the zones do, so a preview closes when the finger lifts and follows it
                // from zone to zone.
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            fingerDown = event.changes.any { it.pressed }
                            // The preview stays when the finger lifts, so its buttons can be pressed.
                            if (!fingerDown) previewHeld = false
                            if (previewId == null || !previewHeld) continue
                            val at = event.changes.first().position
                            zoneAt(currentZones, (at.x - offsetX) / scale, (at.y - offsetY) / scale)?.let { previewId = it }
                        }
                    }
                }
                .pointerInput(Unit) {
                    detectTransformGestures { centroid, pan, zoom, _ ->
                        val newScale = (scale * zoom).coerceIn(minScale, maxScale)
                        val factor = newScale / scale
                        offsetX = (offsetX - centroid.x) * factor + centroid.x + pan.x
                        offsetY = (offsetY - centroid.y) * factor + centroid.y + pan.y
                        scale = newScale
                    }
                }
                // A press where there is no zone closes a preview and, while editing, lets go of the chosen zone.
                .pointerInput(Unit) {
                    detectTapGestures {
                        previewId = null
                        tapEmpty()
                    }
                }
                .drawBehind {
                    if (editing || gridInView) drawGrid(scale, offsetX, offsetY, gridColour, majorColour)
                    if (editing && bounds != null) drawExtent(bounds, scale, offsetX, offsetY, extentColour)
                },
        ) {
            structures.forEach { structure ->
                key(structure.id) {
                    val id = structure.id
                    val shown = landed?.takeIf { it.first == id }?.let { structure.copy(rect = it.second) } ?: structure
                    StructureTile(
                        structure = shown,
                        scale = scale,
                        offsetX = offsetX,
                        offsetY = offsetY,
                        editing = editing,
                        selected = editing && id == selectedStructureId,
                        drag = drag?.takeIf { it.id == id },
                        onTap = { onTapStructure(id) },
                        onDrag = { part, amount, finger ->
                            // Dragging a structure that is not chosen yet chooses it first.
                            if (drag == null && id != selectedStructureId) onTapStructure(id)
                            val cm = (drag?.takeIf { it.id == id && it.part == part }?.cm ?: Offset.Zero) + amount / scale
                            drag = ZoneDrag(id, part, cm, finger)
                        },
                        onDragEnd = {
                            drag?.takeIf { it.id == id }?.let { current ->
                                val to = landing(structure.rect, current)
                                landed = id to to
                                onMoveStructure(id, to)
                            }
                            drag = null
                        },
                        onNudge = { right, down -> onMoveStructure(id, PlotLayout.nudged(structure.rect, right, down)) },
                    )
                }
            }
            zones.forEach { view ->
                key(view.zone.id) {
                    val id = view.zone.id
                    val shownView = landed?.takeIf { it.first == id }?.let { view.copy(zone = view.zone.copy(rect = it.second)) } ?: view
                    ZoneTile(
                        view = shownView,
                        habitat = habitat[id],
                        scale = scale,
                        offsetX = offsetX,
                        offsetY = offsetY,
                        editing = editing,
                        selected = editing && id == selectedId,
                        drag = drag?.takeIf { it.id == id },
                        onTap = { onTapZone(id) },
                        onPreview = {
                            previewId = id
                            previewHeld = fingerDown
                        },
                        onDrag = { part, amount, finger ->
                            // Dragging a zone that is not chosen yet chooses it first.
                            if (drag == null && id != selectedId) onTapZone(id)
                            val cm = (drag?.takeIf { it.id == id && it.part == part }?.cm ?: Offset.Zero) + amount / scale
                            drag = ZoneDrag(id, part, cm, finger)
                        },
                        onDragEnd = {
                            drag?.takeIf { it.id == id }?.let { current ->
                                val to = landing(view.zone.rect, current)
                                landed = id to to
                                onChangeZone(id, to)
                            }
                            drag = null
                        },
                        onNudge = { right, down -> onChangeZone(id, PlotLayout.nudged(view.zone.rect, right, down)) },
                        water = water,
                        due = due[id] ?: 0,
                        layer = layer,
                    )
                }
            }
            drag?.let { current ->
                val from = zones.firstOrNull { it.zone.id == current.id }?.zone?.rect ?: structures.firstOrNull { it.id == current.id }?.rect
                if (from != null) {
                    val to = landing(from, current)
                    val under = zones.filter { it.zone.id != current.id && it.zone.rect.overlaps(to) }.map { it.zone.name } +
                        structures.filter { it.id != current.id && it.rect.overlaps(to) }.map { it.name }
                    DragReadout(from, to, current.part, under, Modifier.align(Alignment.TopCenter).padding(12.dp))
                }
            }
            // The scale bar sits on the canvas side of the zoom buttons: under them while editing, above them otherwise.
            Column(Modifier.align(if (editing) Alignment.TopStart else Alignment.BottomStart).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!editing && layer != null) LayerKey(layer, zones.firstNotNullOfOrNull { it.laterMonth }, Modifier.padding(start = 12.dp))
                if (!editing) ScaleBar(scale, Modifier.padding(start = 12.dp))
                CanvasControls(onFit = ::fit, onZoomIn = { zoomBy(ZOOM_STEP) }, onZoomOut = { zoomBy(1 / ZOOM_STEP) }, modifier = Modifier)
                if (editing) ScaleBar(scale, Modifier.padding(start = 12.dp))
            }
            if (editing) {
                NorthArrow(north, Modifier.align(Alignment.BottomStart).padding(12.dp))
            } else {
                Column(Modifier.align(Alignment.TopEnd).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    NorthArrow(north, Modifier)
                    if (onLayers != null) LayersButton(layer != null, onLayers, Modifier)
                }
            }
            previewId?.let { id ->
                zones.firstOrNull { it.zone.id == id }?.let { view ->
                    val rect = view.zone.rect
                    val tile = Rect(offsetX + rect.xCm * scale, offsetY + rect.yCm * scale, offsetX + rect.rightCm * scale, offsetY + rect.bottomCm * scale)
                    ZonePreview(
                        view, tile, viewWidth, viewHeight, water,
                        onDismiss = { previewId = null },
                        onOpen = {
                            previewId = null
                            onOpenZone(id)
                        },
                        onArrange = {
                            previewId = null
                            onArrange(id)
                        },
                        onOpenPlant = { plantId ->
                            previewId = null
                            onOpenPlant(plantId)
                        },
                    )
                }
            }
        }
    }
}

/** The zone whose rectangle holds the point at [xCm], [yCm], the one drawn on top when they overlap. */
private fun zoneAt(zones: List<ZoneView>, xCm: Float, yCm: Float): String? =
    zones.lastOrNull { val r = it.zone.rect; xCm >= r.xCm && xCm < r.rightCm && yCm >= r.yCm && yCm < r.bottomCm }?.zone?.id

/** How hard a finger at [position] along a side of [length] pushes the view: from -1 at one edge to 1 at the other. */
private fun edgePush(position: Float, length: Float, edge: Float): Float = when {
    position < edge -> -((edge - position) / edge).coerceAtMost(1f)
    position > length - edge -> ((position - (length - edge)) / edge).coerceAtMost(1f)
    else -> 0f
}

/** The rectangle with a drag applied, following the finger, before it lands on the grid. */
private fun dragged(rect: ZoneRect, drag: ZoneDrag): ZoneRect = when (val part = drag.part) {
    DragPart.Move -> rect.copy(xCm = rect.xCm + drag.cm.x.roundToInt(), yCm = rect.yCm + drag.cm.y.roundToInt())
    is DragPart.Resize -> PlotLayout.resizedFrom(rect, part.corner, drag.cm.x.roundToInt(), drag.cm.y.roundToInt())
}

/** Where the rectangle lands when the drag ends: moved and snapped whole, or with only the dragged edges on the grid. */
private fun landing(rect: ZoneRect, drag: ZoneDrag): ZoneRect = when (val part = drag.part) {
    DragPart.Move -> PlotLayout.snapped(dragged(rect, drag))
    is DragPart.Resize -> PlotLayout.resizedFrom(rect, part.corner, drag.cm.x.roundToInt(), drag.cm.y.roundToInt(), snap = true)
}

/**
 * Grid lines every metre, with a stronger line every five, so distances can be read at any zoom. Zoomed in far enough
 * to tell them apart, the half metres that zones snap to are drawn too, fainter.
 */
private fun DrawScope.drawGrid(scale: Float, offsetX: Float, offsetY: Float, minor: Color, major: Color) {
    for (step in listOf(PlotLayout.GRID_CM, 100, 500)) {
        val spacing = step * scale
        if (spacing < if (step == PlotLayout.GRID_CM) HALF_METRE_MIN_PX else 8f) continue
        val colour = when (step) {
            PlotLayout.GRID_CM -> minor.copy(alpha = 0.45f)
            100 -> minor
            else -> major
        }
        val firstX = kotlin.math.floor(-offsetX / spacing).toInt()
        val firstY = kotlin.math.floor(-offsetY / spacing).toInt()
        var x = offsetX + firstX * spacing
        while (x < size.width) {
            drawLine(colour, Offset(x, 0f), Offset(x, size.height), strokeWidth = if (step == 500) 2f else 1f)
            x += spacing
        }
        var y = offsetY + firstY * spacing
        while (y < size.height) {
            drawLine(colour, Offset(0f, y), Offset(size.width, y), strokeWidth = if (step == 500) 2f else 1f)
            y += spacing
        }
    }
}

/** A dashed outline one grid step around every zone, the part of the yard laid out so far, while editing. */
private fun DrawScope.drawExtent(bounds: ZoneRect, scale: Float, offsetX: Float, offsetY: Float, colour: Color) {
    val pad = PlotLayout.GRID_CM
    drawRect(
        colour,
        topLeft = Offset(offsetX + (bounds.xCm - pad) * scale, offsetY + (bounds.yCm - pad) * scale),
        size = Size((bounds.widthCm + 2 * pad) * scale, (bounds.heightCm + 2 * pad) * scale),
        style = Stroke(width = 2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 12f))),
    )
}

/** Zoom in, zoom out and the whole plot, for anyone who cannot pinch and for finding the zones again. */
@Composable
private fun CanvasControls(onFit: () -> Unit, onZoomIn: () -> Unit, onZoomOut: () -> Unit, modifier: Modifier) {
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerHigh, tonalElevation = 2.dp, modifier = modifier) {
        Row {
            IconButton(onClick = onZoomOut) { Icon(painterResource(R.drawable.ic_zoom_out), contentDescription = stringResource(R.string.plot_zoom_out)) }
            IconButton(onClick = onZoomIn) { Icon(painterResource(R.drawable.ic_zoom_in), contentDescription = stringResource(R.string.plot_zoom_in)) }
            IconButton(onClick = onFit) { Icon(painterResource(R.drawable.ic_fit_screen), contentDescription = stringResource(R.string.plot_show_all)) }
        }
    }
}

/** A length of yard drawn to the canvas's scale, with how long it is, so sizes can be judged at any zoom. */
@Composable
private fun ScaleBar(scale: Float, modifier: Modifier) {
    val density = LocalDensity.current
    val longest = with(density) { SCALE_BAR_MAX_DP.dp.toPx() }
    val cm = SCALE_STEPS_CM.lastOrNull { it * scale <= longest } ?: SCALE_STEPS_CM.first()
    val length = UiFormat.metresFromCm(cm)
    val description = stringResource(R.string.plot_scale_description, length)
    val colour = MaterialTheme.colorScheme.onSurface
    Column(modifier.clearAndSetSemantics { contentDescription = description }, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(stringResource(R.string.plot_scale, length), style = MaterialTheme.typography.labelMedium, color = colour)
        Canvas(Modifier.size(with(density) { (cm * scale).toDp() }, 6.dp)) {
            val y = size.height - 1f
            drawLine(colour, Offset(0f, y), Offset(size.width, y), strokeWidth = 2f)
            drawLine(colour, Offset(1f, 0f), Offset(1f, size.height), strokeWidth = 2f)
            drawLine(colour, Offset(size.width - 1f, 0f), Offset(size.width - 1f, size.height), strokeWidth = 2f)
        }
    }
}

/** Where a dragged zone will land: how far it moves, or its new size, and the zones it would lie over. */
@Composable
private fun DragReadout(from: ZoneRect, to: ZoneRect, part: DragPart, under: List<String>, modifier: Modifier) {
    val place = when (part) {
        is DragPart.Resize -> stringResource(R.string.plot_drag_size, UiFormat.metresFromCm(to.widthCm), UiFormat.metresFromCm(to.heightCm))
        DragPart.Move -> {
            val across = to.xCm - from.xCm
            val down = to.yCm - from.yCm
            listOfNotNull(
                across.takeIf { it != 0 }?.let { stringResource(if (it > 0) R.string.plot_drag_right else R.string.plot_drag_left, UiFormat.metresFromCm(abs(it))) },
                down.takeIf { it != 0 }?.let { stringResource(if (it > 0) R.string.plot_drag_down else R.string.plot_drag_up, UiFormat.metresFromCm(abs(it))) },
            ).joinToString(", ").ifEmpty { stringResource(R.string.plot_drag_none) }
        }
    }
    // Zones may lie over each other, as a pot zone on a deck does, so an overlap is said rather than refused.
    val text = if (under.isEmpty()) place else place + " · " + stringResource(R.string.plot_drag_overlaps, UiFormat.joinAnd(under, listWords()))
    Surface(
        color = MaterialTheme.colorScheme.inverseSurface,
        contentColor = MaterialTheme.colorScheme.inverseOnSurface,
        shape = CircleShape,
        modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ZoneTile(
    view: ZoneView,
    habitat: ZoneHabitatView?,
    scale: Float,
    offsetX: Float,
    offsetY: Float,
    editing: Boolean,
    selected: Boolean,
    drag: ZoneDrag?,
    onTap: () -> Unit,
    onPreview: () -> Unit,
    onDrag: (DragPart, Offset, Offset) -> Unit,
    onDragEnd: () -> Unit,
    onNudge: (right: Int, down: Int) -> Unit,
    water: WaterState?,
    due: Int,
    layer: PlotLayer? = null,
) {
    val rect = view.zone.rect
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val shown = drag?.let { dragged(rect, it) } ?: rect
    val left = offsetX + shown.xCm * scale
    val top = offsetY + shown.yCm * scale
    val widthDp = with(density) { (shown.widthCm * scale).toDp() }
    val heightDp = with(density) { (shown.heightCm * scale).toDp() }
    val (kindContainer, kindContent) = kindColours(view.zone.kind)
    val sun = view.zone.sun.takeIf { layer == PlotLayer.SUN }
    val bloom = view.bloom(layer)
    // While a layer is on, the tiles step back to one plain colour, as a map greys its streets under a layer, so the
    // layer's colours are the only ones on the plot. The kind's icon still says what each zone is.
    val container = if (layer != null) MaterialTheme.colorScheme.surfaceContainerHigh else kindContainer
    val content = if (layer != null) MaterialTheme.colorScheme.onSurface else kindContent
    val bloomLine = bloomLine(view, layer)
    val kinds = view.sightings.map { it.key }.distinct().size
    val hives = habitat?.let { it.hives.size + it.nativeHives.size } ?: 0
    val hotels = habitat?.hotels?.size ?: 0
    val watering = water?.zones?.get(view.zone.id)
    val next = watering?.next
    val description = stringResource(
        R.string.zone_tile_description,
        view.zone.name,
        stringResource(view.zone.kind.label),
        pluralStringResource(R.plurals.plant_count, view.plants.size, view.plants.size),
    ) + (if (kinds > 0) ", " + pluralStringResource(R.plurals.zone_tile_wildlife, kinds, kinds) else "") +
        (if (hives > 0) ", " + pluralStringResource(R.plurals.zone_tile_hives, hives, hives) else "") +
        (if (hotels > 0) ", " + pluralStringResource(R.plurals.zone_tile_hotels, hotels, hotels) else "") +
        (if (due > 0) ", " + pluralStringResource(R.plurals.zone_tile_due, due, due) else "") +
        (if (view.inFlower > 0) ", " + pluralStringResource(R.plurals.zone_tile_in_flower, view.inFlower, view.inFlower) else "") +
        (sun?.let { ", " + stringResource(it.label) } ?: "") +
        (bloomLine?.let { ", $it" } ?: "") +
        (next?.let { ". " + nextWateringSentence(it, water.today, water.window, watering.byHand) } ?: "")
    val moves = listOf(
        stringResource(R.string.move_left) to (-1 to 0),
        stringResource(R.string.move_up) to (0 to -1),
        stringResource(R.string.move_down) to (0 to 1),
        stringResource(R.string.move_right) to (1 to 0),
    )
    val previewLabel = stringResource(R.string.zone_preview)
    val shape = MaterialTheme.shapes.medium
    // The view pans under a drag near the edge, so the gesture reads where the tile is now rather than restarting.
    val corner by rememberUpdatedState(Offset(left, top))
    val dragTo by rememberUpdatedState(onDrag)
    val dropped by rememberUpdatedState(onDragEnd)

    if (drag != null) LandingOutline(landing(rect, drag), scale, offsetX, offsetY, shape)
    Box(Modifier.offset { IntOffset(left.roundToInt(), top.roundToInt()) }.size(widthDp, heightDp)) {
        Surface(
            shape = shape,
            color = container,
            contentColor = content,
            // A zone with plants in flower has a coloured edge, and its tile says how many in words too.
            border = when {
                selected -> BorderStroke(3.dp, MaterialTheme.colorScheme.primary)
                // A flowering layer says the same in its own way, so the edge would only repeat it.
                view.inFlower > 0 && layer != PlotLayer.BLOOM_NOW && layer != PlotLayer.BLOOM_LATER -> BorderStroke(2.dp, PollenTheme.colors.bloom.colour)
                else -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            },
            modifier = Modifier
                .fillMaxSize()
                .shadow(if (selected || drag != null) 8.dp else 2.dp, shape)
                .clip(shape)
                .combinedClickable(
                    onClick = onTap,
                    onLongClickLabel = if (editing) null else previewLabel,
                    onLongClick = if (editing) {
                        null
                    } else {
                        {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onPreview()
                        }
                    },
                )
                .semantics {
                    contentDescription = description
                    this.selected = selected
                    if (selected) customActions = moves.map { (label, step) -> CustomAccessibilityAction(label) { onNudge(step.first, step.second); true } }
                }
                .then(
                    if (editing) {
                        Modifier.pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = { haptics.performHapticFeedback(HapticFeedbackType.LongPress) },
                                onDragEnd = {
                                    haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                                    dropped()
                                },
                                onDragCancel = { dropped() },
                            ) { change, amount ->
                                change.consume()
                                dragTo(DragPart.Move, amount, change.position + corner)
                            }
                        }
                    } else {
                        Modifier
                    },
                ),
        ) {
            // The sun layer lies over the tile's background and under its words, as a map layer lies under its labels.
            val paint = when (layer) {
                PlotLayer.SUN -> sun?.let { sunLayer(it) }
                PlotLayer.BLOOM_NOW, PlotLayer.BLOOM_LATER -> bloom?.let { bloomLayer(it) }
                null -> null
            }
            val unrecorded = layer != null && paint == null
            val outline = MaterialTheme.colorScheme.outline
            Box(
                Modifier.fillMaxSize().drawBehind {
                    if (paint != null) drawLayer(paint)
                    if (unrecorded) drawUnrecordedOutline(outline)
                },
            ) {
                TileContent(view, kinds, hives, hotels, due, next?.let { it to nextWateringShort(it, water.today, water.window) }, widthDp.value, heightDp.value, sun, bloomLine)
            }
        }
        if (selected) CornerHandles(Offset(left, top), shown.widthCm * scale, shown.heightCm * scale, onDrag, onDragEnd)
    }
}

/**
 * What fits on a tile depends on its size on screen: just the name when zoomed out, then the next watering, then
 * plants, then badges, then how many [kinds] of animals have been seen there.
 */
@Composable
private fun TileContent(view: ZoneView, kinds: Int, hives: Int, hotels: Int, due: Int, next: Pair<PlannedWatering, String>?, widthDp: Float, heightDp: Float, sun: Sun? = null, bloomLine: String? = null) {
    // With large text a name gets two lines and shrinks as far as its standard size to fit, so it is cut short only when
    // even that cannot hold it; the zone kind's icon gives up its room first.
    val large = largeText()
    Column(Modifier.fillMaxSize().padding(Spacing.s), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        val hasCounts = hives > 0 || hotels > 0 || due > 0
        val flowers = bloomLine ?: view.inFlower.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.zone_tile_in_flower, it, it) }
        val showFlowers = heightDp >= 64 && flowers != null
        val counts = if (hasCounts) TileCounts.of(widthDp, heightDp, showFlowers) else TileCounts.HIDDEN
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            if (widthDp >= 72 && !large) Icon(painterResource(view.zone.kind.icon), contentDescription = null, modifier = Modifier.size(16.dp))
            ZoneName(view.zone.name, large, Modifier.weight(1f, fill = false))
            if (counts == TileCounts.BESIDE_NAME) ZoneCounts(hives, hotels, due)
            if (widthDp >= 56 && sun != null) Icon(painterResource(sun.icon), contentDescription = null, modifier = Modifier.size(16.dp))
        }
        if (showFlowers) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(painterResource(R.drawable.ic_local_florist), contentDescription = null, tint = PollenTheme.colors.bloom.colour, modifier = Modifier.size(14.dp))
                Text(flowers, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                if (counts == TileCounts.WITH_FLOWERS) ZoneCounts(hives, hotels, due)
            }
        } else if (counts == TileCounts.OWN_ROW) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.s)) { ZoneCounts(hives, hotels, due) }
        }
        // The next watering (or a separate counts row) takes a line, so what comes after it needs that much more room.
        val watering = next?.takeIf { heightDp >= 56 }
        val room = heightDp - (if (watering != null) WATERING_ROW_DP else 0f) - (if (counts == TileCounts.OWN_ROW) WATERING_ROW_DP else 0f)
        if (watering != null) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(painterResource(watering.first.icon()), contentDescription = null, modifier = Modifier.size(14.dp))
                Text(watering.second, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (room >= 76 && view.plants.isNotEmpty()) {
            // The plants overlap a little, as a bed's plants do, and grow with a roomy tile. Plants with their own
            // cut-out come first, so the tile looks like what grows in it.
            val size = if (room >= 150 && widthDp >= 180) 40f else 30f
            val step = size - 8f
            val fit = (((widthDp - 16 - size) / step).toInt() + 1).coerceAtLeast(1)
            // When they do not all fit, the last place says how many more there are.
            val shown = if (view.plants.size > fit && fit >= 2) fit - 1 else fit
            val more = view.plants.size - shown
            val ordered = view.plants.sortedBy { it.plant.thumbnail == null }
            Row(horizontalArrangement = Arrangement.spacedBy((-8).dp), verticalAlignment = Alignment.CenterVertically) {
                // A light disc keeps each plant visible on any tile colour.
                ordered.take(shown).forEach {
                    PlantAvatar(
                        it.species?.form,
                        size.dp,
                        thumbnail = it.plant.thumbnail,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        inFlower = it.plant.id in view.flowering,
                    )
                }
                if (more > 0 && fit >= 2) Text(stringResource(R.string.zone_tile_more, more), style = MaterialTheme.typography.labelLarge, maxLines = 1, modifier = Modifier.padding(start = 12.dp))
            }
        }
        if (room >= 116 && view.badges.isNotEmpty()) {
            IconBadges(view.badges.map { BadgeItem(it.icon, stringResource(it.label), it.tone) }, size = 24.dp)
        }
        if (room >= 148 && kinds > 0) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(painterResource(R.drawable.ic_raven), contentDescription = null, modifier = Modifier.size(16.dp))
                Text(pluralStringResource(R.plurals.zone_tile_wildlife, kinds, kinds), style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/**
 * A zone's name on its tile: one line normally, and with large text up to two, shrinking from the phone's text size
 * as far as the standard size so a short tile still shows whole words.
 */
@Composable
private fun ZoneName(name: String, large: Boolean, modifier: Modifier = Modifier) {
    val style = MaterialTheme.typography.titleSmall
    val scale = LocalDensity.current.fontScale
    Text(
        name,
        style = style,
        maxLines = if (large) 2 else 1,
        overflow = TextOverflow.Ellipsis,
        autoSize = if (large) TextAutoSize.StepBased(minFontSize = (style.fontSize.value / scale).sp, maxFontSize = style.fontSize, stepSize = 0.5.sp) else null,
        modifier = modifier,
    )
}

/** Where a zone's tile shows how many hives, bee hotels and jobs due it has. */
internal enum class TileCounts {
    BESIDE_NAME, WITH_FLOWERS, OWN_ROW, HIDDEN;

    companion object {
        /**
         * Beside the name on a wide tile. On a narrow one they share the flowers' row or have their own, so the name
         * keeps its room, and a tile too short for a second row has them beside the name again. Only a tile too narrow
         * for any of this hides them, and its description still counts them.
         */
        fun of(widthDp: Float, heightDp: Float, flowers: Boolean): TileCounts = when {
            widthDp < 96 -> HIDDEN
            widthDp >= 150 || heightDp < 64 -> BESIDE_NAME
            flowers -> WITH_FLOWERS
            else -> OWN_ROW
        }
    }
}

/** A zone's hives, bee hotels and jobs due today, each with its icon and only when it has any. */
@Composable
private fun ZoneCounts(hives: Int, hotels: Int, due: Int) {
    if (hives > 0) BeeHomeCount(R.drawable.ic_hive, hives)
    if (hotels > 0) BeeHomeCount(R.drawable.ic_cottage, hotels)
    if (due > 0) BeeHomeCount(R.drawable.ic_notifications, due)
}

@Composable
private fun BeeHomeCount(icon: Int, count: Int) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(16.dp))
        if (count > 1) Text(count.toString(), style = MaterialTheme.typography.labelMedium)
    }
}

/** The space kept around the zones when the whole plot is shown, and the room left for the buttons over the canvas. */
private const val FIT_MARGIN_DP = 24f
private const val FIT_END_CONTROLS_DP = 72f
private const val FIT_CONTROLS_DP = 88f

/** Half-metre grid lines are drawn once they are this many pixels apart. */
private const val HALF_METRE_MIN_PX = 48f

/** The lengths the scale bar may show, in centimetres, and the longest it may be drawn. */
private val SCALE_STEPS_CM = listOf(50, 100, 200, 500, 1_000, 2_000, 5_000, 10_000)
private const val SCALE_BAR_MAX_DP = 96

/** The height of the next watering's line on a tile, with the space after it. */
private const val WATERING_ROW_DP = 22f

@Composable
private fun kindColours(kind: ZoneKind): Pair<Color, Color> {
    val s = MaterialTheme.colorScheme
    return when (kind) {
        ZoneKind.GARDEN_BED -> s.primaryContainer to s.onPrimaryContainer
        ZoneKind.VEG_PATCH, ZoneKind.ORCHARD, ZoneKind.HIVE_CORNER -> s.secondaryContainer to s.onSecondaryContainer
        ZoneKind.POND -> s.tertiaryContainer to s.onTertiaryContainer
        ZoneKind.LAWN, ZoneKind.POTS, ZoneKind.OTHER -> s.surfaceContainerHighest to s.onSurface
    }
}

/**
 * A structure on the canvas: its footprint in a quiet colour with its icon and name, an oval for a round one. It is
 * only looked at until the layout is edited; then a press chooses it, a drag on it moves it and a drag on a corner
 * handle resizes it, as for a zone, and the toolbar's Move and resize does the same with buttons.
 */
@Composable
private fun StructureTile(
    structure: Structure,
    scale: Float,
    offsetX: Float,
    offsetY: Float,
    editing: Boolean,
    selected: Boolean,
    drag: ZoneDrag?,
    onTap: () -> Unit,
    onDrag: (DragPart, Offset, Offset) -> Unit,
    onDragEnd: () -> Unit,
    onNudge: (right: Int, down: Int) -> Unit,
) {
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val rect = structure.rect
    val shown = drag?.let { dragged(rect, it) } ?: rect
    val left = offsetX + shown.xCm * scale
    val top = offsetY + shown.yCm * scale
    val widthDp = with(density) { (shown.widthCm * scale).toDp() }
    val heightDp = with(density) { (shown.heightCm * scale).toDp() }
    val shape = if (structure.shape == StructureShape.OVAL) CircleShape else MaterialTheme.shapes.extraSmall
    val wet = structure.kind == StructureKind.POOL || structure.kind == StructureKind.WATER_TANK
    val colours = MaterialTheme.colorScheme
    val description = stringResource(
        R.string.structure_tile_description,
        structure.name,
        stringResource(structure.kind.label),
        UiFormat.metresFromCm(rect.widthCm),
        UiFormat.metresFromCm(rect.heightCm),
    )
    val moves = listOf(
        stringResource(R.string.move_left) to (-1 to 0),
        stringResource(R.string.move_up) to (0 to -1),
        stringResource(R.string.move_down) to (0 to 1),
        stringResource(R.string.move_right) to (1 to 0),
    )
    // Read through these, so the gesture, which lives as long as the structure, always sees the latest place.
    val corner by rememberUpdatedState(Offset(left, top))
    val dragTo by rememberUpdatedState(onDrag)
    val dropped by rememberUpdatedState(onDragEnd)
    val press by rememberUpdatedState(onTap)

    if (drag != null) LandingOutline(landing(rect, drag), scale, offsetX, offsetY, shape)
    Box(Modifier.offset { IntOffset(left.roundToInt(), top.roundToInt()) }.size(widthDp, heightDp)) {
        Surface(
            shape = shape,
            // A pool or a tank holds water, so it is in water's blue-green, as watering is everywhere else.
            color = if (wet) PollenTheme.colors.water.container else colours.surfaceDim,
            contentColor = if (wet) PollenTheme.colors.water.onContainer else colours.onSurfaceVariant,
            border = BorderStroke(if (selected) 3.dp else 1.dp, if (selected) colours.primary else colours.outline),
            modifier = Modifier
                .fillMaxSize()
                .clip(shape)
                .then(if (editing) Modifier.clickable(onClickLabel = stringResource(R.string.structure_choose)) { press() } else Modifier)
                .clearAndSetSemantics {
                    contentDescription = description
                    this.selected = selected
                    if (selected) customActions = moves.map { (label, step) -> CustomAccessibilityAction(label) { onNudge(step.first, step.second); true } }
                    if (editing) onClick(label = null) { press(); true }
                }
                .then(
                    if (editing) {
                        Modifier.pointerInput(structure.id) {
                            detectDragGestures(
                                onDragStart = { haptics.performHapticFeedback(HapticFeedbackType.LongPress) },
                                onDragEnd = {
                                    haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                                    dropped()
                                },
                                onDragCancel = { dropped() },
                            ) { change, amount ->
                                change.consume()
                                dragTo(DragPart.Move, amount, change.position + corner)
                            }
                        }
                    } else {
                        Modifier
                    },
                ),
        ) {
            Column(Modifier.fillMaxSize().padding(4.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                if (heightDp >= 28.dp && widthDp >= 28.dp) Icon(painterResource(structure.kind.icon), contentDescription = null, modifier = Modifier.size(20.dp))
                if (widthDp >= 64.dp && heightDp >= 52.dp) Text(structure.name, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (selected) CornerHandles(Offset(left, top), shown.widthCm * scale, shown.heightCm * scale, onDrag, onDragEnd)
    }
}

/** Where a dragged zone or structure will land on the grid, outlined under the one being dragged. */
@Composable
private fun LandingOutline(landing: ZoneRect, scale: Float, offsetX: Float, offsetY: Float, shape: androidx.compose.ui.graphics.Shape) {
    val density = LocalDensity.current
    Box(
        Modifier
            .offset { IntOffset((offsetX + landing.xCm * scale).roundToInt(), (offsetY + landing.yCm * scale).roundToInt()) }
            .size(with(density) { (landing.widthCm * scale).toDp() }, with(density) { (landing.heightCm * scale).toDp() })
            .border(BorderStroke(2.dp, MaterialTheme.colorScheme.primary), shape),
    )
}

/**
 * A handle on each corner of the chosen zone or structure, drawn 28 dp across and taking touches over 48 dp, centred
 * on the corner. A drag on one resizes from that corner while the opposite corner stays. [topLeft] and the size are
 * where the tile is on the canvas, in pixels, so the drag can tell where the finger is for panning at the edge.
 */
@Composable
private fun BoxScope.CornerHandles(topLeft: Offset, width: Float, height: Float, onDrag: (DragPart, Offset, Offset) -> Unit, onDragEnd: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    val dragTo by rememberUpdatedState(onDrag)
    val dropped by rememberUpdatedState(onDragEnd)
    val origin by rememberUpdatedState(topLeft)
    val size by rememberUpdatedState(Size(width, height))
    Corner.entries.forEach { corner ->
        val description = stringResource(
            when (corner) {
                Corner.TOP_LEFT -> R.string.plot_handle_top_left
                Corner.TOP_RIGHT -> R.string.plot_handle_top_right
                Corner.BOTTOM_LEFT -> R.string.plot_handle_bottom_left
                Corner.BOTTOM_RIGHT -> R.string.plot_handle_bottom_right
            },
        )
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(
                    when (corner) {
                        Corner.TOP_LEFT -> Alignment.TopStart
                        Corner.TOP_RIGHT -> Alignment.TopEnd
                        Corner.BOTTOM_LEFT -> Alignment.BottomStart
                        Corner.BOTTOM_RIGHT -> Alignment.BottomEnd
                    },
                )
                .offset(if (corner.left) (-20).dp else 20.dp, if (corner.top) (-20).dp else 20.dp)
                .size(48.dp)
                .semantics { contentDescription = description }
                .pointerInput(corner) {
                    detectDragGestures(
                        onDragStart = { haptics.performHapticFeedback(HapticFeedbackType.LongPress) },
                        onDragEnd = {
                            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                            dropped()
                        },
                        onDragCancel = { dropped() },
                    ) { change, amount ->
                        change.consume()
                        // The handle sits on its corner, which is about where the finger is.
                        val at = origin + Offset(if (corner.left) 0f else size.width, if (corner.top) 0f else size.height)
                        dragTo(DragPart.Resize(corner), amount, at + change.position - Offset(this.size.width / 2f, this.size.height / 2f))
                    }
                },
        ) {
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    // The icon's arrows point out of the top right and bottom left; the other two corners turn it.
                    val turn = if (corner == Corner.TOP_LEFT || corner == Corner.BOTTOM_RIGHT) 90f else 0f
                    Icon(painterResource(R.drawable.ic_open_in_full), contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(16.dp).rotate(turn))
                }
            }
        }
    }
}

/**
 * How the sun layer draws a setting: one colour from a single warm-to-cool scale, laid over the tile at
 * [LAYER_ALPHA], and for shade a diagonal hatch, close for full shade and wide for part shade, so the layer does not
 * rest on colour alone.
 */
private data class LayerPaint(val colour: Color, val mark: Color, val stepDp: Float?, val dots: Boolean = false)

private const val LAYER_ALPHA = 0.55f

@Composable
private fun sunLayer(sun: Sun): LayerPaint {
    val colours = PollenTheme.colors
    return when (sun) {
        Sun.FULL_SUN -> LayerPaint(colours.fullSun.fill, colours.fullSun.mark, null)
        Sun.PART_SHADE -> LayerPaint(colours.partShade.fill, colours.partShade.mark, 14f)
        Sun.FULL_SHADE -> LayerPaint(colours.fullShade.fill, colours.fullShade.mark, 7f)
    }
}

/**
 * How a flowering layer draws a zone's [BloomGrade]: one colour from a single pale-to-deep scale, and dots that come
 * closer as more of the zone is in flower, so the grade does not rest on colour alone. A zone with none in flower has
 * the palest wash and no dots.
 */
@Composable
private fun bloomLayer(grade: BloomGrade): LayerPaint {
    val grades = PollenTheme.colors.bloomGrades
    val step = when (grade) {
        BloomGrade.NONE -> null
        BloomGrade.FEW -> 16f
        BloomGrade.SOME -> 11f
        BloomGrade.MOST -> 7f
    }
    val colours = grades[grade.ordinal.coerceAtMost(grades.lastIndex)]
    return LayerPaint(colours.fill, colours.mark, step, dots = true)
}

private fun DrawScope.drawLayer(layer: LayerPaint) {
    drawRect(layer.colour.copy(alpha = LAYER_ALPHA))
    val step = layer.stepDp?.dp?.toPx() ?: return
    if (layer.dots) {
        val dot = layer.mark.copy(alpha = 0.45f)
        val radius = 1.6.dp.toPx()
        var row = 0
        var y = step / 2
        while (y < size.height) {
            // Every other row is set half a step along, as a printed stipple is.
            var x = if (row % 2 == 0) step / 2 else step
            while (x < size.width) {
                drawCircle(dot, radius, Offset(x, y))
                x += step
            }
            y += step
            row++
        }
        return
    }
    val hatch = layer.mark.copy(alpha = 0.35f)
    val stroke = 1.5.dp.toPx()
    // Lines from the bottom left to the top right, across the whole tile.
    var start = -size.height
    while (start < size.width) {
        drawLine(hatch, Offset(start, size.height), Offset(start + size.height, 0f), strokeWidth = stroke)
        start += step
    }
}

/** A dashed edge inside a zone with no sun setting, which the sun layer leaves uncoloured. */
private fun DrawScope.drawUnrecordedOutline(colour: Color) {
    val inset = 3.dp.toPx()
    drawRoundRect(
        colour,
        topLeft = Offset(inset, inset),
        size = Size(size.width - 2 * inset, size.height - 2 * inset),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(13.dp.toPx()),
        style = Stroke(width = 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))),
    )
}

/** The key to the layer that is on: each step's swatch, icon and name, and the look of a zone with nothing recorded. */
@Composable
private fun LayerKey(layer: PlotLayer, laterMonth: Month?, modifier: Modifier) {
    val outline = MaterialTheme.colorScheme.outline
    val base = MaterialTheme.colorScheme.surfaceContainerHigh
    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.94f), shadowElevation = 1.dp, modifier = modifier) {
        Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            val title = when (layer) {
                PlotLayer.SUN -> stringResource(R.string.plot_sun_key)
                PlotLayer.BLOOM_NOW -> stringResource(R.string.plot_bloom_key_now)
                PlotLayer.BLOOM_LATER -> stringResource(R.string.plot_bloom_key_later, laterMonth?.let { UiFormat.monthName(it) }.orEmpty())
            }
            Text(title, style = MaterialTheme.typography.labelMedium, modifier = Modifier.semantics { heading() })
            if (layer == PlotLayer.SUN) {
                Sun.entries.forEach { sun ->
                    val paint = sunLayer(sun)
                    KeyRow(stringResource(sun.label), sun.icon) {
                        Box(Modifier.size(16.dp).clip(MaterialTheme.shapes.extraSmall).background(base).drawBehind { drawLayer(paint) })
                    }
                }
            } else {
                BloomGrade.entries.reversed().forEach { grade ->
                    val paint = bloomLayer(grade)
                    KeyRow(stringResource(grade.label), null) {
                        Box(Modifier.size(16.dp).clip(MaterialTheme.shapes.extraSmall).background(base).drawBehind { drawLayer(paint) })
                    }
                }
            }
            KeyRow(stringResource(if (layer == PlotLayer.SUN) R.string.plot_sun_unrecorded else R.string.plot_bloom_unrecorded), null) {
                Box(Modifier.size(16.dp).clip(MaterialTheme.shapes.extraSmall).background(base).drawBehind { drawUnrecordedOutline(outline) })
            }
        }
    }
}

private val BloomGrade.label: Int
    get() = when (this) {
        BloomGrade.MOST -> R.string.plot_bloom_most
        BloomGrade.SOME -> R.string.plot_bloom_some
        BloomGrade.FEW -> R.string.plot_bloom_few
        BloomGrade.NONE -> R.string.plot_bloom_none
    }

/** A zone's grade under a flowering [layer], or null under another layer or when its plants' flowering is unknown. */
private fun ZoneView.bloom(layer: PlotLayer?): BloomGrade? = when (layer) {
    PlotLayer.BLOOM_NOW -> BloomGrade.of(inFlower, floweringKnown)
    PlotLayer.BLOOM_LATER -> BloomGrade.of(inFlowerLater, floweringKnown)
    else -> null
}

/** The words a tile shows under a flowering layer, such as "4 of 6 in flower", or null under any other. */
@Composable
private fun bloomLine(view: ZoneView, layer: PlotLayer?): String? = when {
    view.floweringKnown == 0 -> null
    layer == PlotLayer.BLOOM_NOW -> stringResource(R.string.zone_tile_bloom_now, view.inFlower, view.floweringKnown)
    layer == PlotLayer.BLOOM_LATER -> stringResource(
        R.string.zone_tile_bloom_later,
        view.inFlowerLater,
        view.floweringKnown,
        view.laterMonth?.let { UiFormat.monthName(it) }.orEmpty(),
    )
    else -> null
}

@Composable
private fun KeyRow(label: String, icon: Int?, swatch: @Composable () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        swatch()
        if (icon != null) Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(14.dp))
        Text(label, style = MaterialTheme.typography.labelSmall)
    }
}

/** The round button that opens the Plot's layers, as on a map. */
@Composable
private fun LayersButton(on: Boolean, onClick: () -> Unit, modifier: Modifier) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (on) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.92f),
        shadowElevation = 1.dp,
        modifier = modifier.size(44.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(painterResource(R.drawable.ic_layers), contentDescription = stringResource(R.string.plot_layers), modifier = Modifier.size(22.dp))
        }
    }
}

/** An arrow pointing to the side of the plot that faces north, with an N. */
@Composable
private fun NorthArrow(north: NorthSide, modifier: Modifier) {
    val side = stringResource(
        when (north) {
            NorthSide.TOP -> R.string.plot_north_top
            NorthSide.RIGHT -> R.string.plot_north_right
            NorthSide.BOTTOM -> R.string.plot_north_bottom
            NorthSide.LEFT -> R.string.plot_north_left
        },
    ).lowercase()
    val description = stringResource(R.string.plot_north_description, side)
    val turn = when (north) {
        NorthSide.TOP -> 0f
        NorthSide.RIGHT -> 90f
        NorthSide.BOTTOM -> 180f
        NorthSide.LEFT -> 270f
    }
    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.92f), shadowElevation = 1.dp, modifier = modifier.size(44.dp).clearAndSetSemantics { contentDescription = description }) {
        Box(contentAlignment = Alignment.Center) {
            Icon(painterResource(R.drawable.ic_navigation), contentDescription = null, modifier = Modifier.size(22.dp).rotate(turn))
            Text("N", style = MaterialTheme.typography.labelSmall, modifier = Modifier.align(
                when (north) {
                    NorthSide.TOP -> Alignment.TopCenter
                    NorthSide.RIGHT -> Alignment.CenterEnd
                    NorthSide.BOTTOM -> Alignment.BottomCenter
                    NorthSide.LEFT -> Alignment.CenterStart
                },
            ).padding(2.dp))
        }
    }
}
