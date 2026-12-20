package sk.cvicko.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import sk.cvicko.Platform
import sk.cvicko.data.Report
import sk.cvicko.data.Repository
import sk.cvicko.domain.Journal
import sk.cvicko.domain.WhatsNewDecision
import kotlin.reflect.KClass

@Serializable object TodayRoute
@Serializable object CalendarRoute
@Serializable object PlanRoute
@Serializable object TrainingsRoute
@Serializable object ProgressRoute
@Serializable object ReportsRoute
@Serializable data class TrainingEditRoute(val id: String? = null)
@Serializable data class ActivityEditRoute(val id: String? = null)
@Serializable data class ReportRoute(val id: String)
@Serializable object PrinciplesEditRoute
@Serializable data class SessionEditRoute(val id: String? = null, val date: String? = null)

private data class Tab(val route: Any, val cls: KClass<*>, val icon: String, val label: String)

private val TABS = listOf(
    Tab(TodayRoute, TodayRoute::class, "🏠", "Dnes"),
    Tab(CalendarRoute, CalendarRoute::class, "📅", "Kalendár"),
    Tab(PlanRoute, PlanRoute::class, "🗓️", "Plán"),
    Tab(TrainingsRoute, TrainingsRoute::class, "🏋️", "Tréningy"),
    Tab(ProgressRoute, ProgressRoute::class, "📈", "Progres"),
    Tab(ReportsRoute, ReportsRoute::class, "📝", "Reporty"),
)

/** Zdieľaný stav obrazoviek: repozitár, aktuálna snímka dát a coroutine scope pre zápisy. */
class AppState(
    val repo: Repository,
    val platform: Platform,
    val journal: Journal,
    val settings: Map<String, String>,
    val reports: List<Report>,
    val scope: CoroutineScope,
    val snackbar: SnackbarHostState,
) {
    fun launch(block: suspend Repository.() -> Unit) {
        scope.launch { repo.block() }
    }

    fun toast(text: String) {
        scope.launch { snackbar.showSnackbar(text) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun App(repo: Repository, platform: Platform) {
    CvickoTheme {
        // „Čo je nové“ po aktualizácii; zisťuje sa pred seedom, aby sa dala rozlíšiť čerstvá inštalácia
        var whatsNew by remember { mutableStateOf<WhatsNewDecision?>(null) }
        LaunchedEffect(Unit) {
            whatsNew = repo.checkWhatsNew(platform.appVersion).takeIf { it.releases.isNotEmpty() }
            repo.ensureSeeded()
            platform.scheduleWeeklyReport(repo.reportSchedule())
            platform.scheduleTrainingReminders()
        }
        val journal by repo.journal.collectAsState(initial = null)
        val settings by repo.settings.collectAsState(initial = emptyMap())
        val reports by repo.reports.collectAsState(initial = emptyList())
        val scope = rememberCoroutineScope()
        val snackbar = remember { SnackbarHostState() }
        val nav = rememberNavController()
        val backStack by nav.currentBackStackEntryAsState()

        // automatický report pri otvorení appky (ak ho plánovač systému nestihol)
        LaunchedEffect(journal != null) {
            journal?.let { repo.runScheduledReport(it) }
        }

        whatsNew?.let { d ->
            if (journal != null) WhatsNewDialog(d.releases) {
                d.remember?.let { v -> scope.launch { repo.markWhatsNewSeen(v) } }
                whatsNew = null
            }
        }

        // pri otvorenej klávesnici sa spodná lišta skryje a obsah sa zmenší nad klávesnicu
        val imeOpen = WindowInsets.ime.getBottom(LocalDensity.current) > 0

        Scaffold(
            snackbarHost = { SnackbarHost(snackbar) },
            bottomBar = {
                if (!imeOpen) NavigationBar {
                    TABS.forEach { tab ->
                        val selected = backStack?.destination?.hasRoute(tab.cls) == true
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                nav.navigate(tab.route) {
                                    popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Text(tab.icon) },
                            label = { Text(tab.label, style = MaterialTheme.typography.labelSmall, maxLines = 1) },
                        )
                    }
                }
            },
        ) { padding ->
            val j = journal
            if (j == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                return@Scaffold
            }
            val state = AppState(repo, platform, j, settings, reports, scope, snackbar)
            // prechod na inú záložku spodnej lišty (rovnako ako ťuknutie na ňu)
            fun openTab(route: Any) = nav.navigate(route) {
                popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
            NavHost(
                nav,
                startDestination = TodayRoute,
                modifier = Modifier.padding(padding).consumeWindowInsets(padding).imePadding(),
            ) {
                composable<TodayRoute> {
                    TodayScreen(
                        state,
                        onNewTraining = { nav.navigate(TrainingEditRoute(null)) },
                        onOpenPlan = { openTab(PlanRoute) },
                    )
                }
                composable<CalendarRoute> {
                    CalendarScreen(state, onEditSession = { id, date -> nav.navigate(SessionEditRoute(id, date.toString())) })
                }
                composable<SessionEditRoute> {
                    val r = it.toRoute<SessionEditRoute>()
                    SessionEditor(state, r.id, r.date, onDone = { nav.popBackStack() })
                }
                composable<PlanRoute> {
                    PlanScreen(
                        state,
                        onEditPrinciples = { nav.navigate(PrinciplesEditRoute) },
                        onNewTraining = { nav.navigate(TrainingEditRoute(null)) },
                    )
                }
                composable<PrinciplesEditRoute> { PrinciplesEditor(state, onDone = { nav.popBackStack() }) }
                composable<TrainingsRoute> {
                    TrainingsScreen(
                        state,
                        onEditTraining = { nav.navigate(TrainingEditRoute(it)) },
                        onEditActivity = { nav.navigate(ActivityEditRoute(it)) },
                    )
                }
                composable<TrainingEditRoute> {
                    TrainingEditor(state, it.toRoute<TrainingEditRoute>().id, onDone = { nav.popBackStack() })
                }
                composable<ActivityEditRoute> {
                    ActivityEditor(state, it.toRoute<ActivityEditRoute>().id, onDone = { nav.popBackStack() })
                }
                composable<ProgressRoute> { ProgressScreen(state) }
                composable<ReportsRoute> { ReportsScreen(state, onOpen = { nav.navigate(ReportRoute(it)) }) }
                composable<ReportRoute> {
                    ReportDetail(state, it.toRoute<ReportRoute>().id, onBack = { nav.popBackStack() })
                }
            }
        }
    }
}
