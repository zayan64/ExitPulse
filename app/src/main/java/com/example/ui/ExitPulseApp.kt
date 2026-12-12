package com.example.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.PulseDashboardScreen
import com.example.ui.screens.ReleaseNotesSheet
import com.example.ui.screens.WidgetStudioScreen
import kotlinx.coroutines.launch

const val ROUTE_PULSE = "pulse"
const val ROUTE_WIDGET = "widget"
const val ROUTE_HISTORY = "history"

private data class NavDestination(
  val route: String,
  val labelRes: Int,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
)

private val Destinations = listOf(
  NavDestination(
    route = ROUTE_PULSE,
    labelRes = R.string.nav_pulse,
    selectedIcon = Icons.Filled.Radar,
    unselectedIcon = Icons.Outlined.Radar,
  ),
  NavDestination(
    route = ROUTE_WIDGET,
    labelRes = R.string.nav_widget,
    selectedIcon = Icons.Filled.Widgets,
    unselectedIcon = Icons.Outlined.Widgets,
  ),
  NavDestination(
    route = ROUTE_HISTORY,
    labelRes = R.string.nav_history,
    selectedIcon = Icons.Filled.History,
    unselectedIcon = Icons.Outlined.History,
  ),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExitPulseApp(
  viewModel: ExitPulseViewModel = viewModel(),
  isDarkTheme: Boolean = true,
  onToggleTheme: () -> Unit = {},
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val navController = rememberNavController()
  val backStackEntry by navController.currentBackStackEntryAsState()
  val currentRoute = backStackEntry?.destination?.route ?: ROUTE_PULSE
  val snackbarHostState = remember { SnackbarHostState() }
  val coroutineScope = rememberCoroutineScope()
  var showReleaseNotes by remember { mutableStateOf(false) }

  val showMessage: (String) -> Unit = { msg ->
    coroutineScope.launch {
      snackbarHostState.currentSnackbarData?.dismiss()
      snackbarHostState.showSnackbar(msg)
    }
  }

  val navigateTo: (String) -> Unit = { route ->
    navController.navigate(route) {
      popUpTo(navController.graph.findStartDestination().id) { saveState = true }
      launchSingleTop = true
      restoreState = true
    }
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useNavRail = maxWidth >= 600.dp

    Scaffold(
      contentWindowInsets = WindowInsets.safeDrawing,
      snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
      topBar = {
        TopAppBar(
          colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background,
            titleContentColor = MaterialTheme.colorScheme.onBackground,
          ),
          title = {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Image(
                painter = painterResource(id = R.drawable.img_app_icon_fg),
                contentDescription = stringResource(R.string.app_name),
                modifier = Modifier
                  .size(30.dp)
                  .clip(RoundedCornerShape(8.dp)),
              )
              Text(
                text = stringResource(R.string.pulse_title),
                style = MaterialTheme.typography.titleLarge,
              )
            }
          },
          actions = {
            IconButton(
              onClick = onToggleTheme,
              modifier = Modifier.testTag("theme_toggle_button"),
            ) {
              Icon(
                imageVector = if (isDarkTheme) Icons.Default.LightMode else Icons.Default.DarkMode,
                contentDescription = if (isDarkTheme) "Switch to light mode" else "Switch to dark mode",
                tint = MaterialTheme.colorScheme.onBackground,
              )
            }
            Surface(
              onClick = { showReleaseNotes = true },
              color = MaterialTheme.colorScheme.primaryContainer,
              shape = RoundedCornerShape(100.dp),
              modifier = Modifier
                .padding(end = 12.dp)
                .testTag("version_notes_button"),
            ) {
              Text(
                text = stringResource(R.string.pulse_version_badge),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
              )
            }
          },
        )
      },
      bottomBar = {
        if (!useNavRail) {
          NavigationBar(
            containerColor = MaterialTheme.colorScheme.surface,
          ) {
            Destinations.forEach { dest ->
              val selected = currentRoute == dest.route
              val label = stringResource(dest.labelRes)
              NavigationBarItem(
                selected = selected,
                onClick = { navigateTo(dest.route) },
                icon = {
                  Icon(
                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                    contentDescription = label,
                  )
                },
                label = { Text(label) },
                modifier = Modifier.testTag("nav_tab_${dest.route}"),
              )
            }
          }
        }
      },
    ) { innerPadding ->
      Row(
        modifier = Modifier
          .fillMaxSize()
          .padding(innerPadding),
      ) {
        if (useNavRail) {
          NavigationRail(
            containerColor = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxHeight(),
          ) {
            Destinations.forEach { dest ->
              val selected = currentRoute == dest.route
              val label = stringResource(dest.labelRes)
              NavigationRailItem(
                selected = selected,
                onClick = { navigateTo(dest.route) },
                icon = {
                  Icon(
                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                    contentDescription = label,
                  )
                },
                label = { Text(label) },
                modifier = Modifier.testTag("nav_rail_${dest.route}"),
              )
            }
          }
        }

        NavHost(
          navController = navController,
          startDestination = ROUTE_PULSE,
          modifier = Modifier.weight(1f),
        ) {
          composable(ROUTE_PULSE) {
            PulseDashboardScreen(
              state = uiState,
              onRefresh = viewModel::refreshPulse,
              onToggleMask = viewModel::toggleInAppMask,
              onNavigateToWidgetStudio = { navigateTo(ROUTE_WIDGET) },
              onShowMessage = showMessage,
            )
          }
          composable(ROUTE_WIDGET) {
            WidgetStudioScreen(
              state = uiState,
              onSelectTheme = viewModel::setWidgetTheme,
              onToggleMaskWidget = viewModel::setMaskIpOnWidget,
              onToggleShowIspAsn = viewModel::setShowIspAsn,
              onToggleShowCoordinates = viewModel::setShowCoordinates,
              onSelectRefreshInterval = viewModel::setAutoRefreshMinutes,
              onCommitLiveIntervalSeconds = viewModel::setLiveMonitorIntervalSeconds,
              onStartLiveMonitor = viewModel::startLiveMonitor,
              onStopLiveMonitor = viewModel::stopLiveMonitor,
              onSaveCustomGeoIpUrl = viewModel::setCustomGeoIpUrl,
              onSyncWidgets = viewModel::syncHomeWidgets,
              onShowMessage = showMessage,
            )
          }
          composable(ROUTE_HISTORY) {
            HistoryScreen(
              state = uiState,
              onSelectFilter = viewModel::setHistoryFilter,
              onDeleteEntry = viewModel::deleteHistoryEntry,
              onClearAll = viewModel::clearHistory,
              onShowMessage = showMessage,
            )
          }
        }
      }
    }
  }

  if (showReleaseNotes) {
    ReleaseNotesSheet(onDismiss = { showReleaseNotes = false })
  }
}
