package neyustira.housave.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.launch
import neyustira.housave.R
import neyustira.housave.core.designsystem.component.HousaveBottomBar
import neyustira.housave.core.designsystem.component.HousaveBottomTab
import neyustira.housave.core.designsystem.component.HousaveEmptyState
import neyustira.housave.core.designsystem.component.HousaveTopAppBar
import neyustira.housave.core.designsystem.component.QuickActionBottomSheet
import neyustira.housave.feature.location.LocationDetailScreen
import neyustira.housave.feature.location.LocationDetailViewModel
import neyustira.housave.feature.onboarding.OnboardingScreen
import neyustira.housave.feature.onboarding.PersonalizeRoomScreen
import neyustira.housave.feature.onboarding.PersonalizeRoomViewModel
import neyustira.housave.feature.onboarding.SplashScreen
import neyustira.housave.feature.onboarding.SplashViewModel

private const val DELETED_LOCATION_NAME_KEY = "deleted_location_name"

@Composable
fun HousaveNavHost(
    modifier: Modifier = Modifier,
    startDestination: Any = SplashRoute,
    navController: NavHostController = rememberNavController()
) {
    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = modifier
    ) {
        composable<SplashRoute> {
            val viewModel: SplashViewModel = hiltViewModel()
            SplashScreen(
                viewModel = viewModel,
                onNavigateToHome = {
                    navController.navigate(HomeRoute) {
                        popUpTo(SplashRoute) { inclusive = true }
                    }
                },
                onNavigateToOnboarding = {
                    navController.navigate(OnboardingRoute) {
                        popUpTo(SplashRoute) { inclusive = true }
                    }
                }
            )
        }

        composable<OnboardingRoute> {
            OnboardingScreen(
                onContinueToRooms = {
                    navController.navigate(PersonalizeRoomRoute)
                }
            )
        }

        composable<PersonalizeRoomRoute> {
            val viewModel: PersonalizeRoomViewModel = hiltViewModel()
            PersonalizeRoomScreen(
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() },
                onOnboardingCompleted = {
                    navController.navigate(HomeRoute) {
                        popUpTo(OnboardingRoute) { inclusive = true }
                    }
                }
            )
        }

        composable<HomeRoute> {
            MainTabScaffold(
                navController = navController,
                selectedTab = HousaveBottomTab.Home
            )
        }

        composable<ProfileRoute> {
            MainTabScaffold(
                navController = navController,
                selectedTab = HousaveBottomTab.Profile
            )
        }

        composable<LocationDetailRoute> { backStackEntry ->
            val viewModel: LocationDetailViewModel = hiltViewModel()
            val context = LocalContext.current
            val deletedChildName = backStackEntry.savedStateHandle.get<String>(DELETED_LOCATION_NAME_KEY)
            LocationDetailScreen(
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() },
                onLocationClick = { childLocationId ->
                    navController.navigate(LocationDetailRoute(childLocationId))
                },
                onLocationDeleted = { deletedName ->
                    navController.previousBackStackEntry
                        ?.savedStateHandle
                        ?.set(DELETED_LOCATION_NAME_KEY, deletedName)
                    navController.popBackStack()
                },
                externalSnackbarMessage = deletedChildName?.let {
                    context.getString(R.string.location_detail_deleted_snackbar, it)
                },
                onExternalSnackbarShown = {
                    backStackEntry.savedStateHandle.remove<String>(DELETED_LOCATION_NAME_KEY)
                }
            )
        }
    }
}

@Composable
private fun MainTabScaffold(
    navController: NavHostController,
    selectedTab: HousaveBottomTab,
    modifier: Modifier = Modifier
) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    var showQuickActions by rememberSaveable { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current

    val deletedLocationName = navBackStackEntry
        ?.savedStateHandle
        ?.get<String>(DELETED_LOCATION_NAME_KEY)

    LaunchedEffect(deletedLocationName) {
        if (!deletedLocationName.isNullOrBlank()) {
            navBackStackEntry?.savedStateHandle?.remove<String>(DELETED_LOCATION_NAME_KEY)
            snackbarHostState.showSnackbar(
                context.getString(R.string.location_detail_deleted_snackbar, deletedLocationName)
            )
        }
    }

    val addItemPendingMessage = stringResource(R.string.shell_add_item_pending)
    val scanQrPendingMessage = stringResource(R.string.shell_scan_qr_pending)

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            HousaveTopAppBar(
                title = stringResource(
                    when (selectedTab) {
                        HousaveBottomTab.Home -> R.string.nav_home
                        HousaveBottomTab.Profile -> R.string.nav_profile
                    }
                )
            )
        },
        bottomBar = {
            HousaveBottomBar(
                selectedTab = selectedTab,
                onTabSelected = { targetTab ->
                    val alreadyOnTarget = when (targetTab) {
                        HousaveBottomTab.Home -> currentDestination?.hasRoute<HomeRoute>() == true
                        HousaveBottomTab.Profile -> currentDestination?.hasRoute<ProfileRoute>() == true
                    }
                    if (!alreadyOnTarget) {
                        val route = when (targetTab) {
                            HousaveBottomTab.Home -> HomeRoute
                            HousaveBottomTab.Profile -> ProfileRoute
                        }
                        navController.navigate(route) {
                            popUpTo(HomeRoute) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                },
                onQuickAddClick = { showQuickActions = true }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.Center
        ) {
            when (selectedTab) {
                HousaveBottomTab.Home -> {
                    HousaveEmptyState(
                        icon = Icons.Outlined.Inventory2,
                        title = stringResource(R.string.shell_home_empty_title),
                        description = stringResource(R.string.shell_home_empty_desc),
                        actionLabel = stringResource(R.string.shell_home_empty_action),
                        onAction = { showQuickActions = true }
                    )
                }

                HousaveBottomTab.Profile -> {
                    HousaveEmptyState(
                        icon = Icons.Outlined.Settings,
                        title = stringResource(R.string.shell_profile_empty_title),
                        description = stringResource(R.string.shell_profile_empty_desc)
                    )
                }
            }
        }
    }

    if (showQuickActions) {
        QuickActionBottomSheet(
            onDismissRequest = { showQuickActions = false },
            onAddItemClick = {
                showQuickActions = false
                coroutineScope.launch {
                    snackbarHostState.showSnackbar(addItemPendingMessage)
                }
            },
            onScanQrClick = {
                showQuickActions = false
                coroutineScope.launch {
                    snackbarHostState.showSnackbar(scanQrPendingMessage)
                }
            }
        )
    }
}
