package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CandlestickChart
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CandlestickChart
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.model.ThemeMode
import com.example.ui.screens.AssistantScreen
import com.example.ui.screens.DetailScreen
import com.example.ui.screens.MarketScreen
import com.example.ui.screens.ScannerScreen
import com.example.ui.screens.WatchlistScreen
import com.example.ui.theme.EntradeAiTheme
import com.example.ui.viewmodel.MainViewModel
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height

private const val ROUTE_MARKET = "market"
private const val ROUTE_SCANNER = "scanner"
private const val ROUTE_WATCHLIST = "watchlist"
private const val ROUTE_ASSISTANT = "assistant"
private const val ROUTE_DETAIL = "detail/{symbol}"

private data class TopDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val TOP_DESTINATIONS = listOf(
    TopDestination(ROUTE_MARKET, R.string.nav_market, Icons.Rounded.CandlestickChart, Icons.Outlined.CandlestickChart, "nav_market"),
    TopDestination(ROUTE_SCANNER, R.string.nav_scanner, Icons.Rounded.Radar, Icons.Outlined.Radar, "nav_scanner"),
    TopDestination(ROUTE_WATCHLIST, R.string.nav_watchlist, Icons.Rounded.Bookmark, Icons.Outlined.BookmarkBorder, "nav_watchlist"),
    TopDestination(ROUTE_ASSISTANT, R.string.nav_assistant, Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome, "nav_assistant")
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Configure Firebase App Check with launch intent before any UI or Firebase operations.
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            val vm: MainViewModel = viewModel()
            val uiState by vm.uiState.collectAsStateWithLifecycle()
            val watchlist by vm.watchlist.collectAsStateWithLifecycle()
            val savedReports by vm.savedReports.collectAsStateWithLifecycle()

            EntradeAiTheme(themeMode = uiState.themeMode) {
                EntradeAiApp(
                    vm = vm,
                    uiState = uiState,
                    watchlist = watchlist,
                    savedReports = savedReports
                )
            }
        }
    }
}

@Composable
private fun EntradeAiApp(
    vm: MainViewModel,
    uiState: com.example.ui.viewmodel.MainUiState,
    watchlist: List<com.example.data.model.WatchlistItem>,
    savedReports: List<com.example.data.model.AiStockReport>
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val isTopRoute = TOP_DESTINATIONS.any { it.route == currentRoute }

    val snackbarHostState = remember { SnackbarHostState() }
    var showThemeDialog by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.userNotice) {
        uiState.userNotice?.let { notice ->
            snackbarHostState.showSnackbar(notice)
            vm.clearUserNotice()
        }
    }

    fun openDetail(symbol: String) {
        val clean = symbol.trim().uppercase()
        vm.openStockDetail(clean)
        navController.navigate("detail/$clean") {
            launchSingleTop = true
        }
    }

    fun navigateTop(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (isTopRoute && !useNavRail) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        TOP_DESTINATIONS.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTop(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding)
            ) {
                if (isTopRoute && useNavRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        TOP_DESTINATIONS.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTop(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = ROUTE_MARKET,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(ROUTE_MARKET) {
                        MarketScreen(
                            uiState = uiState,
                            onRefresh = vm::refreshMarket,
                            onSearchQueryChange = vm::updateSearchQuery,
                            onSearchSubmit = { symbol ->
                                vm.fetchCustomSymbolAndAdd(symbol) { loaded ->
                                    openDetail(loaded)
                                }
                            },
                            onFilterChange = vm::setMarketFilter,
                            onStockClick = ::openDetail,
                            onOpenThemeDialog = { showThemeDialog = true }
                        )
                    }
                    composable(ROUTE_SCANNER) {
                        ScannerScreen(
                            uiState = uiState,
                            onRunScan = vm::runMarketScan,
                            onFilterChange = vm::setScannerFilter,
                            onStockClick = ::openDetail
                        )
                    }
                    composable(ROUTE_WATCHLIST) {
                        WatchlistScreen(
                            watchlist = watchlist,
                            allStocks = uiState.stocks,
                            savedReports = savedReports,
                            onStockClick = ::openDetail,
                            onSaveAlert = vm::saveWatchlistSymbolAndAlerts,
                            onRemoveWatchlist = vm::removeFromWatchlist,
                            onDeleteReport = vm::deleteSavedReport
                        )
                    }
                    composable(ROUTE_ASSISTANT) {
                        AssistantScreen(
                            uiState = uiState,
                            onSendMessage = vm::sendChatMessage
                        )
                    }
                    composable(
                        route = ROUTE_DETAIL,
                        arguments = listOf(navArgument("symbol") { type = NavType.StringType })
                    ) { backStack ->
                        val sym = backStack.arguments?.getString("symbol").orEmpty().uppercase()
                        LaunchedEffect(sym) {
                            if (sym.isNotBlank() && uiState.detailSymbol != sym) {
                                vm.openStockDetail(sym)
                            }
                        }
                        val wlItem = watchlist.firstOrNull { it.symbol == sym }
                        DetailScreen(
                            uiState = uiState,
                            watchlistItem = wlItem,
                            onBack = { navController.popBackStack() },
                            onSelectTimeframe = vm::selectDetailTimeframe,
                            onGenerateAiReport = vm::generateDetailAiReport,
                            onSaveReport = vm::saveCurrentDetailReport,
                            onToggleWatchlist = { vm.toggleWatchlist(sym) },
                            onUpdateAlert = vm::saveWatchlistSymbolAndAlerts
                        )
                    }
                }
            }
        }
    }

    if (showThemeDialog) {
        AlertDialog(
            onDismissRequest = { showThemeDialog = false },
            title = { Text("Chọn giao diện") },
            text = {
                Column(modifier = Modifier.selectableGroup()) {
                    ThemeMode.entries.forEach { mode ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .selectable(
                                    selected = uiState.themeMode == mode,
                                    onClick = {
                                        vm.setThemeMode(mode)
                                        showThemeDialog = false
                                    },
                                    role = Role.RadioButton
                                ),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = uiState.themeMode == mode,
                                onClick = null
                            )
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.padding(start = 10.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showThemeDialog = false }) {
                    Text(stringResource(R.string.action_close))
                }
            }
        )
    }
}
