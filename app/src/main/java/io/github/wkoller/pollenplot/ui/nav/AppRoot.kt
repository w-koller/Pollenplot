package io.github.wkoller.pollenplot.ui.nav

import io.github.wkoller.pollenplot.data.CalendarKind
import io.github.wkoller.pollenplot.data.CalendarItem
import io.github.wkoller.pollenplot.ui.calendar.CalendarDayScreen
import io.github.wkoller.pollenplot.ui.calendar.CalendarScreen
import kotlinx.coroutines.flow.first
import io.github.wkoller.pollenplot.ui.compost.CompostScreen
import io.github.wkoller.pollenplot.ui.compost.CompostBinScreen
import io.github.wkoller.pollenplot.ui.plants.GraveyardScreen
import io.github.wkoller.pollenplot.ui.library.LibraryScreen
import io.github.wkoller.pollenplot.domain.garden.ManyZones
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.material3.WideNavigationRail
import androidx.compose.material3.WideNavigationRailItem
import androidx.compose.material3.WideNavigationRailValue
import androidx.compose.material3.rememberWideNavigationRailState
import io.github.wkoller.pollenplot.ui.components.expandedWindow
import io.github.wkoller.pollenplot.ui.components.mediumWindow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.LocalTextStyle
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import androidx.work.WorkManager
import io.github.wkoller.pollenplot.AppContainer
import io.github.wkoller.pollenplot.MainActivity
import io.github.wkoller.pollenplot.ai.AskSubject
import io.github.wkoller.pollenplot.domain.assistant.RecordKind
import io.github.wkoller.pollenplot.domain.garden.PlantEventKind
import io.github.wkoller.pollenplot.domain.id.PhotoScope
import io.github.wkoller.pollenplot.domain.wildlife.LifeGroup
import io.github.wkoller.pollenplot.ml.PackState
import io.github.wkoller.pollenplot.scan.AddPhotosWorker
import io.github.wkoller.pollenplot.domain.bees.stingless.NativeLogKind
import io.github.wkoller.pollenplot.report.ReportPart
import io.github.wkoller.pollenplot.ui.assistant.AskModel
import io.github.wkoller.pollenplot.ui.assistant.AskScreen
import io.github.wkoller.pollenplot.ui.bees.BeesScreen
import io.github.wkoller.pollenplot.ui.bees.HiveEditorScreen
import io.github.wkoller.pollenplot.ui.bees.HotelEditorScreen
import io.github.wkoller.pollenplot.ui.bees.HotelLookScreen
import io.github.wkoller.pollenplot.ui.bees.HotelScreen
import io.github.wkoller.pollenplot.ui.bees.HotelUpkeepScreen
import io.github.wkoller.pollenplot.ui.bees.HiveScreen
import io.github.wkoller.pollenplot.ui.bees.HoneyRecordKind
import io.github.wkoller.pollenplot.ui.bees.HoneyRecordScreen
import io.github.wkoller.pollenplot.ui.bees.NativeHiveEditorScreen
import io.github.wkoller.pollenplot.ui.bees.NativeHiveScreen
import io.github.wkoller.pollenplot.ui.bees.NativeLogScreen
import io.github.wkoller.pollenplot.ui.components.LocalAppMenu
import io.github.wkoller.pollenplot.ui.components.LocalNotices
import io.github.wkoller.pollenplot.ui.components.MoreItem
import io.github.wkoller.pollenplot.ui.guides.GuidesScreen
import io.github.wkoller.pollenplot.ui.components.LocalOpenSearch
import io.github.wkoller.pollenplot.ui.components.rememberNotices
import io.github.wkoller.pollenplot.ui.guides.GuideScreen
import io.github.wkoller.pollenplot.ui.identify.IdentifyModel
import io.github.wkoller.pollenplot.ui.identify.IdentifyScreen
import io.github.wkoller.pollenplot.ui.feeding.FeedScreen
import io.github.wkoller.pollenplot.ui.feeding.OwnProductScreen
import io.github.wkoller.pollenplot.ui.plants.AddPlantScreen
import io.github.wkoller.pollenplot.ui.problems.LogProblemScreen
import io.github.wkoller.pollenplot.ui.problems.ProblemScreen
import io.github.wkoller.pollenplot.ui.problems.TreatmentScreen
import io.github.wkoller.pollenplot.ui.plants.EditFactsScreen
import io.github.wkoller.pollenplot.ui.plants.HarvestScreen
import io.github.wkoller.pollenplot.ui.plants.PlantEventScreen
import io.github.wkoller.pollenplot.ui.plants.PlantPhotoScreen
import io.github.wkoller.pollenplot.ui.plants.PotEditScreen
import io.github.wkoller.pollenplot.ui.plants.label
import io.github.wkoller.pollenplot.ui.plants.PlantDetailScreen
import io.github.wkoller.pollenplot.ui.plot.PlotScreen
import io.github.wkoller.pollenplot.ui.plot.TodayActions
import io.github.wkoller.pollenplot.ui.plot.WaterFeatureScreen
import io.github.wkoller.pollenplot.ui.plot.ZoneDetailScreen
import io.github.wkoller.pollenplot.ui.plot.ZoneEditorScreen
import io.github.wkoller.pollenplot.ui.review.PlantPhotosDialog
import io.github.wkoller.pollenplot.ui.review.ReviewModel
import io.github.wkoller.pollenplot.ui.review.ReviewScreen
import io.github.wkoller.pollenplot.ui.rhythms.RhythmsScreen
import io.github.wkoller.pollenplot.ui.search.SearchScreen
import io.github.wkoller.pollenplot.ui.settings.AboutScreen
import io.github.wkoller.pollenplot.ui.settings.DataSourcesScreen
import io.github.wkoller.pollenplot.ui.settings.GardenLocationModel
import io.github.wkoller.pollenplot.ui.settings.GardenLocationScreen
import io.github.wkoller.pollenplot.ui.settings.LicenceTextScreen
import io.github.wkoller.pollenplot.ui.settings.LicencesScreen
import io.github.wkoller.pollenplot.ui.settings.ModelsScreen
import io.github.wkoller.pollenplot.ui.settings.ScanSettingsScreen
import io.github.wkoller.pollenplot.ui.settings.BackupModel
import io.github.wkoller.pollenplot.ui.settings.BackupScreen
import io.github.wkoller.pollenplot.ui.settings.ExportScreen
import io.github.wkoller.pollenplot.ui.settings.SettingsScreen
import io.github.wkoller.pollenplot.ui.setup.SetupScreen
import io.github.wkoller.pollenplot.ui.seed.SeedLinks
import io.github.wkoller.pollenplot.ui.seed.SeedModel
import io.github.wkoller.pollenplot.ui.seed.SeedScreen
import io.github.wkoller.pollenplot.ui.water.LineEditorScreen
import io.github.wkoller.pollenplot.ui.water.WaterScreen
import io.github.wkoller.pollenplot.ui.weeds.CompareScreen
import io.github.wkoller.pollenplot.ui.weeds.WeedFinderScreen
import io.github.wkoller.pollenplot.ui.weeds.WeedsScreen
import io.github.wkoller.pollenplot.ui.wildlife.AnimalPhotosDialog
import io.github.wkoller.pollenplot.ui.wildlife.AnimalScreen
import io.github.wkoller.pollenplot.ui.wildlife.SightingScreen
import io.github.wkoller.pollenplot.ui.wildlife.WildlifeScreen
import io.github.wkoller.pollenplot.ui.wishlist.WishScreen
import io.github.wkoller.pollenplot.ui.wishlist.WishlistScreen
import androidx.compose.ui.platform.LocalResources
import io.github.wkoller.pollenplot.data.Watering
import io.github.wkoller.pollenplot.R
import java.time.LocalDate
import kotlinx.coroutines.launch

/** At most this many photos can be added at once, which keeps one batch to a few minutes of work. */
private const val MAX_ADDED_PHOTOS = 30

/**
 * The app's frame: the main tabs in a navigation bar (or a rail on wide screens) around one navigation host. The host
 * always sits at the same place in the layout, so turning the phone keeps the screens the user has open.
 */
@Composable
fun AppRoot(
    container: AppContainer,
    navController: NavHostController = rememberNavController(),
    open: String? = null,
    onOpened: () -> Unit = {},
    setup: Boolean = false,
) {
    val context = LocalContext.current
    val entry by navController.currentBackStackEntryAsState()
    val destination = entry?.destination
    val currentTab = TopLevelTab.entries.firstOrNull { tab -> destination?.hierarchy?.any { it.hasRoute(tab.route::class) } == true }
    val showTabs = currentTab != null
    // A medium window has the tabs in a rail at the side, and an expanded one has room for their labels beside them.
    val wide = mediumWindow()
    val expanded = expandedWindow()
    val railState = rememberWideNavigationRailState(if (expanded) WideNavigationRailValue.Expanded else WideNavigationRailValue.Collapsed)
    LaunchedEffect(expanded) { if (expanded) railState.expand() else railState.collapse() }
    val transitions = navTransitions()

    fun openTab(tab: TopLevelTab) = navController.navigate(tab.route) {
        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }

    // Photos chosen in the system's photo picker need no permission. The app keeps read access while it looks at
    // them in the background, then shows them in the Review queue as they are done. The group the photos show is kept
    // while the picker is open, because the quick models cannot tell a plant from an animal.
    var pickingGroup by rememberSaveable { mutableStateOf(LifeGroup.PLANT.name) }
    var pickingOne by rememberSaveable { mutableStateOf(false) }
    var askingAnimal by rememberSaveable { mutableStateOf(false) }
    var askingPlants by rememberSaveable { mutableStateOf(false) }
    val pickPhotos = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(MAX_ADDED_PHOTOS)) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        uris.forEach { uri ->
            runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        }
        AddPhotosWorker.enqueue(context, uris, LifeGroup.of(pickingGroup), if (pickingOne) PhotoScope.ONE else PhotoScope.SEVERAL)
        navController.navigate(ReviewRoute) { launchSingleTop = true }
    }
    val addPhotos = { group: LifeGroup, scope: PhotoScope ->
        pickingGroup = group.name
        pickingOne = scope == PhotoScope.ONE
        pickPhotos.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }
    // Plant photos are asked whether each shows one plant or a bed of several, before they are chosen.
    if (askingPlants) {
        PlantPhotosDialog(onDismiss = { askingPlants = false }) { scope ->
            askingPlants = false
            addPhotos(LifeGroup.PLANT, scope)
        }
    }
    if (askingAnimal) {
        AnimalPhotosDialog(onDismiss = { askingAnimal = false }) { group ->
            askingAnimal = false
            addPhotos(group, PhotoScope.ONE)
        }
    }

    // A notification can ask for a screen, such as the Review queue after a scan. It opens once the navigation host
    // has its first screen, because there is nowhere to navigate from before then.
    val ready = entry != null
    LaunchedEffect(open, ready) {
        if (!ready) return@LaunchedEffect
        when {
            open == MainActivity.OPEN_REVIEW -> navController.navigate(ReviewRoute) { launchSingleTop = true }
            open == MainActivity.OPEN_WEEDS -> navController.navigate(WeedsRoute) { launchSingleTop = true }
            // A tab opens as if it were chosen in the navigation bar.
            open == MainActivity.OPEN_BEES -> openTab(TopLevelTab.BEES)
            open == MainActivity.OPEN_WATER -> openTab(TopLevelTab.WATER)
            open == MainActivity.OPEN_PLOT -> openTab(TopLevelTab.PLOT)
            open == MainActivity.OPEN_COMPOST -> navController.navigate(CompostRoute) { launchSingleTop = true }
            open == MainActivity.OPEN_CALENDAR -> navController.navigate(CalendarRoute) { launchSingleTop = true }
            open == MainActivity.OPEN_SEED -> navController.navigate(SeedRoute()) { launchSingleTop = true }
            open != null && open.startsWith(MainActivity.OPEN_GUIDE) -> navController.navigate(GuideRoute(open.removePrefix(MainActivity.OPEN_GUIDE)))
            else -> return@LaunchedEffect
        }
        onOpened()
    }

    Row(Modifier.fillMaxSize()) {
        if (wide && showTabs) {
            WideNavigationRail(state = railState) {
                TopLevelTab.entries.forEach { tab ->
                    WideNavigationRailItem(
                        selected = tab == currentTab,
                        onClick = { openTab(tab) },
                        icon = { Icon(painterResource(if (tab == currentTab) tab.selectedIcon else tab.icon), contentDescription = null) },
                        label = { TabLabel(stringResource(tab.label)) },
                        railExpanded = expanded,
                    )
                }
            }
        }
        Scaffold(
            modifier = Modifier.weight(1f),
            contentWindowInsets = WindowInsets(0),
            bottomBar = {
                if (!wide && showTabs) {
                    ShortNavigationBar {
                        TopLevelTab.entries.forEach { tab ->
                            ShortNavigationBarItem(
                                selected = tab == currentTab,
                                onClick = { openTab(tab) },
                                icon = { Icon(painterResource(if (tab == currentTab) tab.selectedIcon else tab.icon), contentDescription = null) },
                                label = { TabLabel(stringResource(tab.label)) },
                            )
                        }
                    }
                }
            },
        ) { padding ->
            val railInsets = if (wide && showTabs) Modifier.consumeWindowInsets(WindowInsets.safeDrawing.only(WindowInsetsSides.Start)) else Modifier
            // Every tab's More menu ends with these, so the assistant and the guides are one press from anywhere.
            // A job on the calendar opens the page it is about, as the Today card's lines do.
            val openCalendarItem: (CalendarItem) -> Unit = { item ->
                val id = item.target
                when (item.kind) {
                    CalendarKind.WATER -> openTab(TopLevelTab.WATER)
                    CalendarKind.HIVE -> id?.let { navController.navigate(HiveRoute(it)) }
                    CalendarKind.POT -> id?.let { navController.navigate(PlantRoute(it)) }
                    CalendarKind.FEED -> navController.navigate(FeedRoute(id))
                    CalendarKind.PROBLEM -> id?.let { navController.navigate(ProblemRoute(it)) }
                    CalendarKind.PRUNE -> id?.let { navController.navigate(PlantEventRoute(it, pruning = true)) }
                    CalendarKind.HOTEL -> id?.let { navController.navigate(HotelRoute(it)) }
                    CalendarKind.COMPOST -> id?.let { navController.navigate(CompostBinRoute(it)) }
                }
            }
            val appMenu = listOf(
                MoreItem(stringResource(R.string.ask_garden_open), R.drawable.ic_forum) { navController.navigate(AskRoute()) },
                MoreItem(stringResource(R.string.guides_title), R.drawable.ic_menu_book) { navController.navigate(GuidesRoute) },
                MoreItem(stringResource(R.string.calendar_title), R.drawable.ic_calendar_month) { navController.navigate(CalendarRoute) },
            )
            CompositionLocalProvider(LocalOpenSearch provides { navController.navigate(SearchRoute) }, LocalNotices provides rememberNotices(), LocalAppMenu provides appMenu) {
                NavHost(
                    navController = navController,
                    startDestination = if (setup) SetupRoute() else PlotRoute,
                    modifier = Modifier.padding(padding).consumeWindowInsets(padding).then(railInsets),
                    enterTransition = transitions.enter,
                    exitTransition = transitions.exit,
                    popEnterTransition = transitions.popEnter,
                    popExitTransition = transitions.popExit,
                ) {
                    val openSettings = { navController.navigate(SettingsRoute) }
                    val back: () -> Unit = { navController.popBackStack() }
                    composable<PlotRoute> {
                        val notices = LocalNotices.current
                        val resources = LocalResources.current
                        val scope = rememberCoroutineScope()
                        PlotScreen(
                            onLibrary = { navController.navigate(LibraryRoute()) },
                            onGraveyard = { navController.navigate(GraveyardRoute) },
                            onCompost = { navController.navigate(CompostRoute) },
                            onSeed = { navController.navigate(SeedRoute()) },
                            onCalendar = { navController.navigate(CalendarRoute) },
                            settings = container.settingsStore,
                            garden = container.garden,
                            views = container.views,
                            onOpenSettings = openSettings,
                            onAdd = { action ->
                                when (action) {
                                    AddAction.IDENTIFY -> navController.navigate(IdentifyRoute())
                                    AddAction.PHOTOS -> askingPlants = true
                                    AddAction.ANIMAL_PHOTOS -> askingAnimal = true
                                    AddAction.WEED -> navController.navigate(IdentifyRoute(checkingWeed = true))
                                    AddAction.FIELD -> navController.navigate(IdentifyRoute(field = true))
                                    AddAction.FEED -> navController.navigate(FeedRoute())
                                    AddAction.PLANT -> navController.navigate(AddPlantRoute())
                                    // The Plot adds a zone itself, in a dialog over the canvas.
                                    AddAction.ZONE -> Unit
                                    // The Bees tab's own choices.
                                    AddAction.HONEY_HIVE, AddAction.NATIVE_HIVE, AddAction.HOTEL -> Unit
                                    AddAction.SIGHTING -> navController.navigate(AddSightingRoute())
                                }
                            },
                            onOpenZone = { navController.navigate(ZoneRoute(it)) },
                            onEditZone = { navController.navigate(ZoneEditRoute(it)) },
                            onOpenPlant = { navController.navigate(PlantRoute(it)) },
                            onSearch = { navController.navigate(SearchRoute) },
                            onReview = { navController.navigate(ReviewRoute) },
                            onWeeds = { navController.navigate(WeedsRoute) },
                            onWishlist = { navController.navigate(WishlistRoute) },
                            today = container.today,
                            onOpenWater = { openTab(TopLevelTab.WATER) },
                            onOpenBees = { openTab(TopLevelTab.BEES) },
                            onOpenGuide = { navController.navigate(GuideRoute(it)) },
                            water = container.waterViews,
                            feeding = container.feedViews,
                            onOpenProblem = { navController.navigate(ProblemRoute(it)) },
                            habitat = container.habitatViews,
                            todayActions = TodayActions(
                                onHive = { navController.navigate(HiveRoute(it)) },
                                onHotel = { navController.navigate(HotelRoute(it)) },
                                onFeedZone = { navController.navigate(FeedRoute(it)) },
                                onPrune = { navController.navigate(PlantEventRoute(it, pruning = true)) },
                                onCompost = { navController.navigate(CompostBinRoute(it)) },
                                onTurned = { item ->
                                    scope.launch {
                                        val batch = container.compostViews.bins.first().firstOrNull { it.bin.id == item.binId }?.batch ?: return@launch
                                        val event = container.compost.addEvent(batch.id, io.github.wkoller.pollenplot.domain.compost.CompostEventKind.TURNED, LocalDate.now(container.clock))
                                        notices?.show(resources.getString(R.string.today_compost_turned_notice, item.bin)) { container.compost.deleteEvent(event.id) }
                                    }
                                },
                                onWatered = { item ->
                                    scope.launch {
                                        val watering = Watering(container.water.newId(), item.lineId, item.zoneId, LocalDate.now(container.clock))
                                        container.water.recordWatering(watering)
                                        notices?.show(resources.getString(R.string.water_watered_notice, item.name)) { container.water.deleteWatering(watering.id) }
                                    }
                                },
                                onFlushed = { item ->
                                    scope.launch {
                                        val event = container.pots.addEvent(item.plantId, PlantEventKind.FLUSHED, LocalDate.now(container.clock))
                                        notices?.show(resources.getString(R.string.today_flushed_notice, item.plant)) { container.pots.deleteEvent(event.id) }
                                    }
                                },
                            ),
                        )
                    }
                    composable<FeedRoute> { entry ->
                        FeedScreen(
                            zoneId = entry.toRoute<FeedRoute>().zoneId,
                            feeds = container.feeds,
                            views = container.views,
                            today = LocalDate.now(container.clock),
                            onAddProduct = { navController.navigate(OwnProductRoute) },
                            onBack = back,
                        )
                    }
                    composable<OwnProductRoute> { OwnProductScreen(container.feeds, onBack = back) }
                    composable<ZoneRoute> { entry ->
                        val id = entry.toRoute<ZoneRoute>().id
                        val cleanScope = rememberCoroutineScope()
                        val cleanNotices = LocalNotices.current
                        val cleanedText = stringResource(R.string.water_cleaned_notice)
                        val zoneResources = LocalResources.current
                        ZoneDetailScreen(
                            views = container.views,
                            zoneId = id,
                            onBack = back,
                            onEdit = { navController.navigate(ZoneEditRoute(id)) },
                            onOpenPlant = { navController.navigate(PlantRoute(it)) },
                            onAddPlant = { navController.navigate(LibraryRoute(zoneId = id)) },
                            // A photo taken or chosen from a zone's page is of that zone, so it is offered first in review.
                            onAddByPhoto = {
                                cleanScope.launch { container.settingsStore.update { it.copy(lastZoneId = id) } }
                                navController.navigate(IdentifyRoute())
                            },
                            onAddFromGallery = {
                                cleanScope.launch { container.settingsStore.update { it.copy(lastZoneId = id) } }
                                askingPlants = true
                            },
                            onOpenSighting = { navController.navigate(SightingRoute(it)) },
                            onAddSighting = { navController.navigate(AddSightingRoute(zoneId = id)) },
                            water = container.waterViews,
                            onOpenWater = { openTab(TopLevelTab.WATER) },
                            feeding = container.feedViews,
                            onRecordFeed = { navController.navigate(FeedRoute(id)) },
                            habitat = container.habitatViews,
                            onAddWater = { navController.navigate(WaterFeatureRoute(zoneId = id)) },
                            onOpenWaterFeature = { navController.navigate(WaterFeatureRoute(featureId = it)) },
                            onWaterCleaned = { featureId ->
                                cleanScope.launch {
                                    val before = container.habitat.waterFeature(featureId)?.cleanedOn
                                    container.habitat.cleaned(featureId, LocalDate.now(container.clock))
                                    cleanNotices?.show(cleanedText) { container.habitat.cleaned(featureId, before) }
                                }
                            },
                            onOpenHive = { navController.navigate(HiveRoute(it)) },
                            onOpenNativeHive = { navController.navigate(NativeHiveRoute(it)) },
                            onOpenHotel = { navController.navigate(HotelRoute(it)) },
                            onWatered = { lineId, name ->
                                cleanScope.launch {
                                    val watering = Watering(container.water.newId(), lineId, if (lineId == null) id else null, LocalDate.now(container.clock))
                                    container.water.recordWatering(watering)
                                    cleanNotices?.show(zoneResources.getString(R.string.water_watered_notice, name)) { container.water.deleteWatering(watering.id) }
                                }
                            },
                        )
                    }
                    composable<CalendarRoute> {
                        CalendarScreen(
                            container.calendar,
                            container.water,
                            container.settingsStore,
                            onBack = back,
                            onOpenDay = { navController.navigate(CalendarDayRoute(it.toEpochDay())) },
                            onOpenItem = openCalendarItem,
                        )
                    }
                    composable<CalendarDayRoute> { entry ->
                        CalendarDayScreen(container.calendar, LocalDate.ofEpochDay(entry.toRoute<CalendarDayRoute>().epochDay), onBack = back, onOpenItem = openCalendarItem)
                    }
                    composable<CompostRoute> {
                        CompostScreen(container.compostViews, container.compost, onBack = back, onOpenBin = { navController.navigate(CompostBinRoute(it)) })
                    }
                    composable<CompostBinRoute> { entry ->
                        CompostBinScreen(container.compostViews, container.compost, entry.toRoute<CompostBinRoute>().id, onBack = back)
                    }
                    composable<WaterFeatureRoute> { entry ->
                        val route = entry.toRoute<WaterFeatureRoute>()
                        WaterFeatureScreen(container.habitat, route.zoneId, route.featureId, LocalDate.now(container.clock), onBack = back)
                    }
                    composable<ZoneEditRoute> { entry ->
                        ZoneEditorScreen(
                            garden = container.garden,
                            zoneId = entry.toRoute<ZoneEditRoute>().id,
                            onBack = back,
                            onRemoved = { navController.popBackStack(PlotRoute, inclusive = false) },
                        )
                    }
                    composable<PlantRoute> { entry ->
                        val id = entry.toRoute<PlantRoute>().id
                        val scope = rememberCoroutineScope()
                        val notices = LocalNotices.current
                        val resources = LocalResources.current
                        PlantDetailScreen(
                            views = container.views,
                            garden = container.garden,
                            knowledge = container.knowledge,
                            plantId = id,
                            onBack = back,
                            onCompare = { navController.navigate(CompareRoute(it, plantId = id)) },
                            help = container.weedHelp,
                            onOpenAnimal = { navController.navigate(AnimalRoute(it)) },
                            onOpenSighting = { navController.navigate(SightingRoute(it)) },
                            onAsk = { navController.navigate(AskRoute(plantId = id)) },
                            assistant = container.assistant,
                            onOpenModels = { navController.navigate(ModelsRoute) },
                            onEditFacts = { navController.navigate(EditFactsRoute(id)) },
                            plantNames = container::plantNames,
                            onOpenPhoto = { photoId, detectionId -> navController.navigate(PlantPhotoRoute(photoId, detectionId)) },
                            today = LocalDate.now(container.clock),
                            pots = container.potViews,
                            onEditPot = { navController.navigate(PotEditRoute(id)) },
                            onRecordCare = { navController.navigate(PlantEventRoute(id)) },
                            onRemoveEvent = { event ->
                                scope.launch {
                                    container.pots.deleteEvent(event.id)
                                    notices?.show(resources.getString(R.string.event_removed)) { container.pots.addEvent(event.plantId, event.kind, event.date, event.notes) }
                                }
                            },
                            problems = container.problemViews,
                            onOpenProblem = { navController.navigate(ProblemRoute(it)) },
                            onLogProblem = { navController.navigate(LogProblemRoute(id)) },
                            crops = container.harvestViews,
                            onRecordHarvest = { navController.navigate(HarvestRoute(id)) },
                            onOpenHarvest = { navController.navigate(HarvestRoute(id, it)) },
                            onRecordPruning = { navController.navigate(PlantEventRoute(id, pruning = true)) },
                            onOpenZone = { navController.navigate(ZoneRoute(it)) },
                            onOpenPlant = { navController.navigate(PlantRoute(it)) },
                        )
                    }
                    composable<HarvestRoute> { entry ->
                        val route = entry.toRoute<HarvestRoute>()
                        HarvestScreen(route.plantId, route.harvestId, container.harvests, LocalDate.now(container.clock), onBack = back)
                    }
                    composable<LogProblemRoute> { entry ->
                        LogProblemScreen(
                            plantId = entry.toRoute<LogProblemRoute>().plantId,
                            catalogue = container.catalogue,
                            problems = container.problems,
                            today = LocalDate.now(container.clock),
                            savePhoto = container::saveProblemPhoto,
                            lookForProblems = if (container.problemModelReady) container::lookForProblems else null,
                            onBack = back,
                        )
                    }
                    composable<ProblemRoute> { entry ->
                        val id = entry.toRoute<ProblemRoute>().id
                        val scope = rememberCoroutineScope()
                        ProblemScreen(
                            id = id,
                            views = container.problemViews,
                            problems = container.problems,
                            onBack = back,
                            onRecordTreatment = {
                                scope.launch {
                                    container.problems.problem(id)?.let { navController.navigate(TreatmentRoute(id, it.plantId)) }
                                }
                            },
                            onOpenAnimal = { navController.navigate(AnimalRoute(it)) },
                        )
                    }
                    composable<TreatmentRoute> { entry ->
                        val route = entry.toRoute<TreatmentRoute>()
                        TreatmentScreen(route.problemId, route.plantId, container.problemViews, container.problems, LocalDate.now(container.clock), onBack = back)
                    }
                    composable<PotEditRoute> { entry ->
                        PotEditScreen(entry.toRoute<PotEditRoute>().plantId, container.pots, onBack = back)
                    }
                    composable<PlantEventRoute> { entry ->
                        val route = entry.toRoute<PlantEventRoute>()
                        val kinds = if (route.pruning) PlantEventKind.PRUNING else PlantEventKind.POT
                        PlantEventScreen(route.plantId, container.pots, LocalDate.now(container.clock), kinds, onBack = back)
                    }
                    composable<EditFactsRoute> { entry ->
                        EditFactsScreen(
                            plantId = entry.toRoute<EditFactsRoute>().plantId,
                            views = container.views,
                            knowledge = container.knowledge,
                            corrections = container.corrections,
                            onBack = back,
                            pruning = container.pruningGuide,
                        )
                    }
                    composable<PlantPhotoRoute> { entry ->
                        val route = entry.toRoute<PlantPhotoRoute>()
                        PlantPhotoScreen(container.garden, container.knowledge, route.photoId, route.detectionId, onBack = back, views = container.views)
                    }
                    composable<AddPlantRoute> { entry ->
                        val route = entry.toRoute<AddPlantRoute>()
                        AddPlantScreen(
                            knowledge = container.knowledge,
                            garden = container.garden,
                            views = container.views,
                            initialZoneId = route.zoneId,
                            initialSpecies = route.species,
                            onBack = back,
                            manyZones = container.settingsStore.settings.collectAsStateWithLifecycle(initialValue = null).value?.manyZones ?: ManyZones.ASK,
                            onAdded = { plantId ->
                                // A plant added from the wishlist marks its wish planted.
                                route.wishId?.let(container::wishPlanted)
                                navController.navigate(PlantRoute(plantId)) { popUpTo<AddPlantRoute> { inclusive = true } }
                            },
                        )
                    }
                    composable<LibraryRoute> { entry ->
                        LibraryScreen(
                            knowledge = container.knowledge,
                            views = container.views,
                            library = container.library,
                            photos = container.libraryPhotos,
                            settings = container.settingsStore,
                            initialZoneId = entry.toRoute<LibraryRoute>().zoneId,
                            onBack = back,
                            onOpenPlant = { navController.navigate(PlantRoute(it)) },
                        )
                    }
                    composable<GraveyardRoute> {
                        GraveyardScreen(container.views, container.garden, onBack = back, onOpenPlant = { navController.navigate(PlantRoute(it)) })
                    }
                    composable<SearchRoute> {
                        SearchScreen(
                            garden = container.garden,
                            views = container.views,
                            knowledge = container.knowledge,
                            meaning = container.meaning,
                            onBack = back,
                            onOpenZone = { navController.navigate(ZoneRoute(it)) },
                            onOpenPlant = { navController.navigate(PlantRoute(it)) },
                            onAddSpecies = { navController.navigate(AddPlantRoute(species = it)) },
                            onAskGarden = { navController.navigate(AskRoute()) },
                            onOpenSighting = { navController.navigate(SightingRoute(it)) },
                            onOpenHive = { navController.navigate(HiveRoute(it)) },
                            onOpenNativeHive = { navController.navigate(NativeHiveRoute(it)) },
                            onOpenHotel = { navController.navigate(HotelRoute(it)) },
                            onOpenWish = { navController.navigate(WishRoute(it)) },
                            onOpenProblem = { navController.navigate(ProblemRoute(it)) },
                            onOpenWaterFeature = { navController.navigate(WaterFeatureRoute(featureId = it)) },
                            onOpenCompostBin = { navController.navigate(CompostBinRoute(it)) },
                            places = container.searchPlaces.zoneOf,
                        )
                    }
                    composable<IdentifyRoute> { entry ->
                        val route = entry.toRoute<IdentifyRoute>()
                        val model = viewModel {
                            IdentifyModel(
                                container.analysis, { container.identifier }, container.garden, container.knowledge, container.settingsStore,
                                createSavedStateHandle(), container::recordsNearby,
                                field = route.field,
                                wishes = container.wishes,
                                readPhoto = container::readChosenPhoto,
                                discardFieldPhoto = container::discardFieldPhoto,
                            )
                        }
                        IdentifyScreen(
                            model = model,
                            views = container.views,
                            knowledge = container.knowledge,
                            settings = container.settingsStore,
                            onBack = back,
                            onOpenPlant = { navController.navigate(PlantRoute(it)) },
                            onAddByName = { navController.navigate(AddPlantRoute()) { popUpTo<IdentifyRoute> { inclusive = true } } },
                            checkingWeed = route.checkingWeed,
                            help = container.weedHelp,
                            onOpenWishlist = { navController.navigate(WishlistRoute) { popUpTo<IdentifyRoute> { inclusive = true } } },
                            accurateReady = container.accurate.state.collectAsStateWithLifecycle().value == PackState.Ready,
                            onOpenModels = { navController.navigate(ModelsRoute) },
                            onCompare = { detection, species -> navController.navigate(CompareRoute(species, detectionId = detection)) },
                            onOpenFinder = { navController.navigate(WeedFinderRoute(it)) },
                            onAllDone = { navController.popBackStack(PlotRoute, inclusive = false) },
                        )
                    }
                    composable<ReviewRoute> {
                        val model = viewModel { ReviewModel(container.garden, container.settingsStore, WorkManager.getInstance(container.appContext), container.analysis) }
                        ReviewScreen(
                            model = model,
                            views = container.views,
                            knowledge = container.knowledge,
                            settings = container.settingsStore,
                            onBack = back,
                            onOpenPlant = { navController.navigate(PlantRoute(it)) },
                            onAddPhotos = { askingPlants = true },
                            onIdentify = { navController.navigate(IdentifyRoute()) },
                            onCompare = { detection, species -> navController.navigate(CompareRoute(species, detectionId = detection)) },
                            onAllDone = { navController.popBackStack(PlotRoute, inclusive = false) },
                        )
                    }
                    composable<RhythmsRoute> {
                        RhythmsScreen(
                            rhythms = container.rhythms,
                            onOpenSettings = openSettings,
                            onOpenPlant = { navController.navigate(PlantRoute(it)) },
                            onAddSpecies = { navController.navigate(AddPlantRoute(species = it)) },
                        )
                    }
                    composable<WildlifeRoute> {
                        WildlifeScreen(
                            habitat = container.habitatViews,
                            views = container.views,
                            knowledge = container.knowledge,
                            settings = container.settingsStore,
                            clock = container.clock,
                            onOpenSettings = openSettings,
                            onAdd = { action ->
                                when (action) {
                                    // Birds are what most people photograph first; the camera's chips change it.
                                    AddAction.IDENTIFY -> navController.navigate(IdentifyRoute(group = LifeGroup.BIRD.name))
                                    AddAction.SIGHTING -> navController.navigate(AddSightingRoute())
                                    AddAction.PHOTOS -> askingPlants = true
                                    AddAction.ANIMAL_PHOTOS -> askingAnimal = true
                                    AddAction.WEED -> navController.navigate(IdentifyRoute(checkingWeed = true))
                                    AddAction.FIELD -> navController.navigate(IdentifyRoute(field = true))
                                    AddAction.FEED -> navController.navigate(FeedRoute())
                                    AddAction.PLANT -> navController.navigate(AddPlantRoute())
                                    // The Plot adds a zone itself, in a dialog over the canvas.
                                    AddAction.ZONE -> Unit
                                    // The Bees tab's own choices.
                                    AddAction.HONEY_HIVE, AddAction.NATIVE_HIVE, AddAction.HOTEL -> Unit
                                }
                            },
                            onOpenAnimal = { navController.navigate(AnimalRoute(it)) },
                            onOpenSighting = { navController.navigate(SightingRoute(it)) },
                            onSetLocation = { navController.navigate(GardenLocationRoute) },
                        )
                    }
                    composable<AnimalRoute> { entry ->
                        val key = entry.toRoute<AnimalRoute>().key
                        AnimalScreen(
                            views = container.views,
                            knowledge = container.knowledge,
                            key = key,
                            onBack = back,
                            onOpenSighting = { navController.navigate(SightingRoute(it)) },
                            onOpenPlant = { navController.navigate(PlantRoute(it)) },
                            onAsk = { navController.navigate(AskRoute(animalKey = key)) },
                        )
                    }
                    composable<AskRoute> { entry ->
                        val route = entry.toRoute<AskRoute>()
                        val subject = when {
                            route.plantId != null -> AskSubject.Plant(route.plantId)
                            route.animalKey != null -> AskSubject.Animal(route.animalKey)
                            else -> AskSubject.Garden
                        }
                        val model = viewModel { AskModel(container.assistant, subject) }
                        AskScreen(
                            model = model,
                            assistant = container.assistant,
                            views = container.views,
                            knowledge = container.knowledge,
                            onBack = back,
                            onOpenModels = { navController.navigate(ModelsRoute) },
                            onOpenRecord = { record ->
                                when (record.kind) {
                                    RecordKind.PLANT -> navController.navigate(PlantRoute(record.id))
                                    RecordKind.ZONE -> navController.navigate(ZoneRoute(record.id))
                                    RecordKind.SIGHTING -> navController.navigate(SightingRoute(record.id))
                                    RecordKind.HIVE -> navController.navigate(HiveRoute(record.id))
                                    RecordKind.NATIVE_HIVE -> navController.navigate(NativeHiveRoute(record.id))
                                    RecordKind.HOTEL -> navController.navigate(HotelRoute(record.id))
                                    RecordKind.WISH -> navController.navigate(WishRoute(record.id))
                                    RecordKind.PROBLEM -> navController.navigate(ProblemRoute(record.id))
                                    RecordKind.WATER_FEATURE -> navController.navigate(WaterFeatureRoute(featureId = record.id))
                                    RecordKind.COMPOST_BIN -> navController.navigate(CompostBinRoute(record.id))
                                }
                            },
                            pulse = container.askViews::current,
                        )
                    }
                    composable<SightingRoute> { entry ->
                        SightingScreen(
                            views = container.views,
                            knowledge = container.knowledge,
                            garden = container.garden,
                            clock = container.clock,
                            sightingId = entry.toRoute<SightingRoute>().id,
                            startZoneId = null,
                            onBack = back,
                            onOpenAnimal = { navController.navigate(AnimalRoute(it)) },
                        )
                    }
                    composable<AddSightingRoute> { entry ->
                        SightingScreen(
                            views = container.views,
                            knowledge = container.knowledge,
                            garden = container.garden,
                            clock = container.clock,
                            sightingId = null,
                            startZoneId = entry.toRoute<AddSightingRoute>().zoneId,
                            onBack = back,
                            onOpenAnimal = { navController.navigate(AnimalRoute(it)) },
                        )
                    }
                    composable<BeesRoute> {
                        BeesScreen(
                            beeViews = container.beeViews,
                            views = container.views,
                            settings = container.settingsStore,
                            notifications = container.notifications,
                            guides = container.guides,
                            onOpenSettings = openSettings,
                            onAddHive = { navController.navigate(HiveEditRoute()) },
                            onOpenHive = { navController.navigate(HiveRoute(it)) },
                            onAddNativeHive = { navController.navigate(NativeHiveEditRoute()) },
                            onOpenNativeHive = { navController.navigate(NativeHiveRoute(it)) },
                            onOpenAnimal = { navController.navigate(AnimalRoute(it)) },
                            onAddHotel = { navController.navigate(HotelEditRoute()) },
                            onOpenHotel = { navController.navigate(HotelRoute(it)) },
                            onOpenGuide = { navController.navigate(GuideRoute(it)) },
                            onReport = { navController.navigate(ExportRoute(FOCUS_BEES)) },
                        )
                    }
                    composable<HotelRoute> { entry ->
                        val id = entry.toRoute<HotelRoute>().id
                        HotelScreen(
                            views = container.beeViews,
                            hotels = container.hotels,
                            hotelId = id,
                            onBack = back,
                            onEdit = { navController.navigate(HotelEditRoute(id)) },
                            onLook = { navController.navigate(HotelLookRoute(id)) },
                            onUpkeep = { navController.navigate(HotelUpkeepRoute(id)) },
                        )
                    }
                    composable<HotelEditRoute> { entry ->
                        HotelEditorScreen(
                            hotels = container.hotels,
                            views = container.views,
                            hotelId = entry.toRoute<HotelEditRoute>().id,
                            today = container.beeViews.today(),
                            onBack = back,
                            onDeleted = { navController.popBackStack(BeesRoute, inclusive = false) },
                            onCreated = { id -> navController.navigate(HotelRoute(id)) { popUpTo<HotelEditRoute> { inclusive = true } } },
                        )
                    }
                    composable<HotelLookRoute> { entry ->
                        HotelLookScreen(entry.toRoute<HotelLookRoute>().hotelId, container.hotels, container.beeViews.today(), onBack = back)
                    }
                    composable<HotelUpkeepRoute> { entry ->
                        HotelUpkeepScreen(entry.toRoute<HotelUpkeepRoute>().hotelId, container.hotels, container.beeViews.today(), onBack = back)
                    }
                    composable<NativeHiveRoute> { entry ->
                        val id = entry.toRoute<NativeHiveRoute>().id
                        NativeHiveScreen(
                            views = container.beeViews,
                            natives = container.nativeBees,
                            hiveId = id,
                            onBack = back,
                            onEdit = { navController.navigate(NativeHiveEditRoute(id)) },
                            onRecord = { kind -> navController.navigate(NativeLogRoute(id, kind.name)) },
                        )
                    }
                    composable<NativeHiveEditRoute> { entry ->
                        NativeHiveEditorScreen(
                            natives = container.nativeBees,
                            views = container.views,
                            hiveId = entry.toRoute<NativeHiveEditRoute>().id,
                            today = container.beeViews.today(),
                            onBack = back,
                            onDeleted = { navController.popBackStack(BeesRoute, inclusive = false) },
                            onCreated = { id -> navController.navigate(NativeHiveRoute(id)) { popUpTo<NativeHiveEditRoute> { inclusive = true } } },
                        )
                    }
                    composable<NativeLogRoute> { entry ->
                        val route = entry.toRoute<NativeLogRoute>()
                        NativeLogScreen(NativeLogKind.valueOf(route.kind), route.hiveId, container.nativeBees, container.beeViews.today(), onBack = back)
                    }
                    composable<GuideRoute> { entry -> GuideScreen(container.guides, entry.toRoute<GuideRoute>().id, onBack = back) }
                    composable<GuidesRoute> {
                        val current by container.settingsStore.settings.collectAsStateWithLifecycle(initialValue = null)
                        GuidesScreen(container.guides, current?.gardenState, onOpen = { navController.navigate(GuideRoute(it)) }, onBack = back)
                    }
                    composable<HiveRoute> { entry ->
                        val id = entry.toRoute<HiveRoute>().id
                        HiveScreen(
                            views = container.beeViews,
                            bees = container.bees,
                            hiveId = id,
                            onBack = back,
                            onEdit = { navController.navigate(HiveEditRoute(id)) },
                            onRecord = { kind -> navController.navigate(HoneyRecordRoute(id, kind.name)) },
                        )
                    }
                    composable<HiveEditRoute> { entry ->
                        HiveEditorScreen(
                            bees = container.bees,
                            views = container.views,
                            hiveId = entry.toRoute<HiveEditRoute>().id,
                            today = container.beeViews.today(),
                            onBack = back,
                            onDeleted = { navController.popBackStack(BeesRoute, inclusive = false) },
                            onCreated = { id -> navController.navigate(HiveRoute(id)) { popUpTo<HiveEditRoute> { inclusive = true } } },
                        )
                    }
                    composable<HoneyRecordRoute> { entry ->
                        val route = entry.toRoute<HoneyRecordRoute>()
                        HoneyRecordScreen(HoneyRecordKind.valueOf(route.kind), route.hiveId, container.bees, container.settingsStore, container.beeViews.today(), onBack = back)
                    }
                    composable<WaterRoute> {
                        WaterScreen(
                            views = container.waterViews,
                            water = container.water,
                            settings = container.settingsStore,
                            notifications = container.notifications,
                            onOpenSettings = openSettings,
                            onAddLine = { navController.navigate(LineEditRoute()) },
                            onEditLine = { navController.navigate(LineEditRoute(it)) },
                            onOpenGuide = { navController.navigate(GuideRoute(it)) },
                            onReport = { navController.navigate(ExportRoute(FOCUS_WATER)) },
                        )
                    }
                    composable<LineEditRoute> { entry -> LineEditorScreen(container.water, container.views, entry.toRoute<LineEditRoute>().id, onBack = back) }
                    composable<SettingsRoute> {
                        SettingsScreen(
                            store = container.settingsStore,
                            onBack = back,
                            onOpenLocation = { navController.navigate(GardenLocationRoute) },
                            onOpenScanning = { navController.navigate(ScanSettingsRoute) },
                            onOpenModels = { navController.navigate(ModelsRoute) },
                            onOpenExport = { navController.navigate(ExportRoute()) },
                            onOpenBackup = { navController.navigate(BackupRoute) },
                            onOpenAbout = { navController.navigate(AboutRoute) },
                            onSetUpAgain = { navController.navigate(SetupRoute(again = true)) },
                            onOpenSeed = { navController.navigate(SeedRoute()) },
                            onOpenBees = { openTab(TopLevelTab.BEES) },
                            onOpenWater = { openTab(TopLevelTab.WATER) },
                            notifications = container.notifications,
                        )
                    }
                    composable<SetupRoute> { entry ->
                        val again = entry.toRoute<SetupRoute>().again
                        val model = viewModel { GardenLocationModel(container.places, container.location, container.settingsStore) }
                        val seeded by entry.savedStateHandle.getStateFlow<Boolean?>(SEEDED, null).collectAsStateWithLifecycle()
                        SetupScreen(
                            seeded = seeded,
                            onSeed = { navController.navigate(SeedRoute(setup = true)) },
                            onSeededSeen = { entry.savedStateHandle[SEEDED] = null },
                            location = model,
                            settings = container.settingsStore,
                            meaning = container.meaning,
                            accurate = container.accurate,
                            gemma = container.gemma,
                            garden = container.garden,
                            gallery = container.gallery,
                            notifications = container.notifications,
                            clock = container.clock,
                        ) {
                            if (again) {
                                navController.popBackStack()
                            } else {
                                navController.navigate(PlotRoute) { popUpTo<SetupRoute> { inclusive = true } }
                            }
                        }
                    }
                    composable<SeedRoute> { entry ->
                        val setup = entry.toRoute<SeedRoute>().setup
                        val model = viewModel {
                            SeedModel(container.seed, container.knowledge, container.garden, container.water, container.pots, container.calendar, container.seedInbox, container.clock)
                        }
                        val packs by container.accurate.state.collectAsStateWithLifecycle()
                        SeedScreen(
                            model = model,
                            views = container.views,
                            plantNames = { container.analysis.plantNames() },
                            hasAccuratePack = packs.let { container.accurate.ready },
                            links = SeedLinks(
                                zone = { navController.navigate(ZoneEditRoute(it)) },
                                line = { navController.navigate(LineEditRoute(it)) },
                                plant = { navController.navigate(PlantRoute(it)) },
                                freshMix = { navController.navigate(PlantEventRoute(it)) },
                                job = openCalendarItem,
                                models = { navController.navigate(ModelsRoute) },
                            ),
                            onBack = back,
                            onDone = { added ->
                                when {
                                    setup -> {
                                        navController.previousBackStackEntry?.savedStateHandle?.set(SEEDED, added)
                                        navController.popBackStack()
                                    }
                                    // What was added is on the Plot, so that is where the user goes next. The Plot is
                                    // reached by going back to it, because opening its tab would bring back this page.
                                    added -> if (!navController.popBackStack<PlotRoute>(inclusive = false)) navController.popBackStack()
                                    else -> navController.popBackStack()
                                }
                            },
                        )
                    }
                    composable<ExportRoute> { entry ->
                        val focus = entry.toRoute<ExportRoute>().focus
                        val current by container.settingsStore.settings.collectAsStateWithLifecycle(initialValue = null)
                        val stateName = current?.gardenState?.let { stringResource(it.label) }
                        ExportScreen(
                            today = container.beeViews.today(),
                            report = { parts, from, to, pdf, pictures, out -> container.writeReport(parts, from, to, pdf, out, pictures) },
                            jsonLd = { container.exportJsonLd() },
                            darwinCore = { container.exportDarwinCore(stateName) },
                            onBack = back,
                            share = container::reportForSharing,
                            initialParts = when (focus) {
                                FOCUS_BEES -> setOf(ReportPart.HONEY, ReportPart.NATIVE, ReportPart.HOTELS, ReportPart.TASKS)
                                FOCUS_WATER -> setOf(ReportPart.WATER, ReportPart.TASKS)
                                else -> ReportPart.entries.toSet()
                            },
                        )
                    }
                    composable<BackupRoute> {
                        val model = viewModel { BackupModel(container.backups, context.contentResolver) }
                        val current by container.settingsStore.settings.collectAsStateWithLifecycle(initialValue = null)
                        BackupScreen(model, current?.lastBackupAt, container.clock.zone, onBack = back)
                    }
                    composable<ModelsRoute> { ModelsScreen(container.meaning, container.accurate, container.gemma, container.diseasePack, onBack = back) }
                    composable<GardenLocationRoute> {
                        val model = viewModel { GardenLocationModel(container.places, container.location, container.settingsStore) }
                        GardenLocationScreen(model, container.settingsStore, onBack = back)
                    }
                    composable<WeedsRoute> {
                        WeedsScreen(
                            views = container.views,
                            knowledge = container.knowledge,
                            settings = container.settingsStore,
                            onBack = back,
                            onOpenPlant = { navController.navigate(PlantRoute(it)) },
                            onCheckWeed = { navController.navigate(IdentifyRoute(checkingWeed = true)) },
                            onSetLocation = { navController.navigate(GardenLocationRoute) },
                            onCompare = { navController.navigate(CompareRoute(it)) },
                            onOpenFinder = { navController.navigate(WeedFinderRoute()) },
                            help = container.weedHelp,
                            photos = container.libraryPhotos,
                        )
                    }
                    composable<WishlistRoute> {
                        WishlistScreen(
                            views = container.wishViews,
                            onBack = back,
                            onOpenWish = { navController.navigate(WishRoute(it)) },
                            onFindPlant = { navController.navigate(IdentifyRoute(field = true)) },
                        )
                    }
                    composable<WishRoute> { entry ->
                        val id = entry.toRoute<WishRoute>().id
                        WishScreen(
                            id = id,
                            wishViews = container.wishViews,
                            views = container.views,
                            knowledge = container.knowledge,
                            help = container.weedHelp,
                            onBack = back,
                            onPlant = { species, zoneId -> navController.navigate(AddPlantRoute(zoneId = zoneId, species = species, wishId = id)) },
                        )
                    }
                    composable<CompareRoute> { entry ->
                        val route = entry.toRoute<CompareRoute>()
                        CompareScreen(
                            species = route.species,
                            botanical = route.botanical,
                            detectionId = route.detectionId,
                            plantId = route.plantId,
                            views = container.views,
                            garden = container.garden,
                            knowledge = container.knowledge,
                            photos = container.weedPhotos,
                            onBack = back,
                            onOpenFinder = { navController.navigate(WeedFinderRoute(route.detectionId)) },
                        )
                    }
                    composable<WeedFinderRoute> { entry ->
                        val detectionId = entry.toRoute<WeedFinderRoute>().detectionId
                        WeedFinderScreen(
                            views = container.views,
                            garden = container.garden,
                            detectionId = detectionId,
                            onBack = back,
                            onOpen = { species, botanical -> navController.navigate(CompareRoute(species, botanical = botanical, detectionId = detectionId)) },
                        )
                    }
                    composable<ScanSettingsRoute> {
                        ScanSettingsScreen(container.settingsStore, container.gallery, container.notifications, container.clock, onBack = back)
                    }
                    composable<AboutRoute> {
                        AboutScreen(
                            onBack = back,
                            onOpenLicences = { navController.navigate(LicencesRoute) },
                            onOpenSources = { navController.navigate(DataSourcesRoute) },
                        )
                    }
                    composable<DataSourcesRoute> { DataSourcesScreen(container.weeds.sources, onBack = back) }
                    composable<LicencesRoute> { LicencesScreen(onBack = back, onOpen = { navController.navigate(LicenceTextRoute(it)) }) }
                    composable<LicenceTextRoute> { LicenceTextScreen(file = it.toRoute<LicenceTextRoute>().file, onBack = back) }
                }
            }
        }
    }
}

/**
 * A tab's name on one line. With large text the name shrinks only as far as it must to fit beside the others, and
 * never below its size with standard text, so it never breaks inside a word.
 */
@Composable
private fun TabLabel(text: String) {
    val size = LocalTextStyle.current.fontSize
    val scale = LocalDensity.current.fontScale
    Text(
        text,
        maxLines = 1,
        autoSize = if (scale > 1f) TextAutoSize.StepBased(minFontSize = (size.value / scale).sp, maxFontSize = size, stepSize = 0.5.sp) else null,
        // Shrunk to fit, two names would otherwise touch and read as one.
        modifier = Modifier.padding(horizontal = 2.dp),
    )
}
