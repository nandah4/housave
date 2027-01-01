package neyustira.housave.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import neyustira.housave.R
import neyustira.housave.core.common.AppDeepLink
import neyustira.housave.core.designsystem.component.HousaveBottomBar
import neyustira.housave.core.designsystem.component.HousaveBottomTab
import neyustira.housave.core.designsystem.component.HousaveTopAppBar
import neyustira.housave.core.designsystem.component.QuickActionBottomSheet
import neyustira.housave.feature.home.HomeScreen
import neyustira.housave.feature.home.HomeViewModel
import neyustira.housave.feature.home.RestockAndExpiryScreen
import neyustira.housave.feature.home.RestockAndExpiryViewModel
import neyustira.housave.feature.item.AddEditItemScreen
import neyustira.housave.feature.item.AddEditItemViewModel
import neyustira.housave.feature.item.ItemDetailScreen
import neyustira.housave.feature.item.ItemDetailViewModel
import neyustira.housave.feature.location.LocationDetailScreen
import neyustira.housave.feature.location.LocationDetailViewModel
import neyustira.housave.feature.onboarding.OnboardingScreen
import neyustira.housave.feature.onboarding.PersonalizeRoomScreen
import neyustira.housave.feature.onboarding.PersonalizeRoomViewModel
import neyustira.housave.feature.onboarding.SplashScreen
import neyustira.housave.feature.onboarding.SplashViewModel
import neyustira.housave.feature.profile.CategoryManagerScreen
import neyustira.housave.feature.profile.CategoryManagerViewModel
import neyustira.housave.feature.profile.ProfileSettingsScreen
import neyustira.housave.feature.profile.ProfileSettingsViewModel
import neyustira.housave.feature.scanner.QrScannerScreen
import neyustira.housave.feature.scanner.QrScannerViewModel

private const val DELETED_LOCATION_NAME_KEY = "deleted_location_name"
private const val DELETED_ITEM_NAME_KEY = "deleted_item_name"
private const val ITEM_SNACKBAR_MESSAGE_KEY = "item_snackbar_message"
private const val SCANNED_LOCATION_ID_KEY = "scanned_location_id"

@Composable
fun HousaveNavHost(
    modifier: Modifier = Modifier,
    startDestination: Any = SplashRoute,
    navController: NavHostController = rememberNavController(),
    pendingDeepLink: AppDeepLink? = null,
    onDeepLinkConsumed: () -> Unit = {}
) {
    LaunchedEffect(pendingDeepLink) {
        when (pendingDeepLink) {
            AppDeepLink.Search -> {
                navController.navigate(HomeRoute(focusSearch = true)) {
                    popUpTo<HomeRoute> { inclusive = true }
                    launchSingleTop = true
                }
                onDeepLinkConsumed()
            }
            AppDeepLink.AddItem -> {
                navController.navigate(AddEditItemRoute()) {
                    launchSingleTop = true
                }
                onDeepLinkConsumed()
            }
            AppDeepLink.ScanQr -> {
                navController.navigate(QrScannerRoute(ScanMode.OPEN_LOCATION.name)) {
                    launchSingleTop = true
                }
                onDeepLinkConsumed()
            }
            is AppDeepLink.OpenItem -> {
                navController.navigate(ItemDetailRoute(pendingDeepLink.itemId)) {
                    launchSingleTop = true
                }
                onDeepLinkConsumed()
            }
            null -> Unit
        }
    }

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
                    navController.navigate(HomeRoute()) {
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
                    navController.navigate(HomeRoute()) {
                        popUpTo(OnboardingRoute) { inclusive = true }
                    }
                }
            )
        }

        composable<HomeRoute> {
            val viewModel: HomeViewModel = hiltViewModel()
            MainTabScaffold(
                navController = navController,
                selectedTab = HousaveBottomTab.Home,
                homeViewModel = viewModel
            )
        }

        composable<ProfileRoute> {
            val viewModel: ProfileSettingsViewModel = hiltViewModel()
            MainTabScaffold(
                navController = navController,
                selectedTab = HousaveBottomTab.Profile,
                profileViewModel = viewModel
            )
        }

        composable<CategoryManagerRoute> {
            val viewModel: CategoryManagerViewModel = hiltViewModel()
            CategoryManagerScreen(
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable<RestockAndExpiryRoute> { backStackEntry ->
            val viewModel: RestockAndExpiryViewModel = hiltViewModel()
            val scannedLocationId by backStackEntry.savedStateHandle
                .getStateFlow<String?>(SCANNED_LOCATION_ID_KEY, null)
                .collectAsStateWithLifecycle()
            RestockAndExpiryScreen(
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() },
                onItemClick = { itemId ->
                    navController.navigate(ItemDetailRoute(itemId))
                },
                onScanQrClick = {
                    navController.navigate(QrScannerRoute(ScanMode.PICK_LOCATION.name))
                },
                scannedLocationId = scannedLocationId,
                onScannedLocationConsumed = {
                    backStackEntry.savedStateHandle.remove<String>(SCANNED_LOCATION_ID_KEY)
                }
            )
        }

        composable<LocationDetailRoute> { backStackEntry ->
            val viewModel: LocationDetailViewModel = hiltViewModel()
            val context = LocalContext.current
            val scannedLocationId by backStackEntry.savedStateHandle
                .getStateFlow<String?>(SCANNED_LOCATION_ID_KEY, null)
                .collectAsStateWithLifecycle()
            val deletedChildName = backStackEntry.savedStateHandle.get<String>(DELETED_LOCATION_NAME_KEY)
            val deletedItemName = backStackEntry.savedStateHandle.get<String>(DELETED_ITEM_NAME_KEY)
            val externalMessage = when {
                !deletedChildName.isNullOrBlank() -> context.getString(
                    R.string.location_detail_deleted_snackbar,
                    deletedChildName
                )
                !deletedItemName.isNullOrBlank() -> context.getString(
                    R.string.item_detail_deleted_snackbar,
                    deletedItemName
                )
                else -> null
            }
            LocationDetailScreen(
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() },
                onLocationClick = { childLocationId ->
                    navController.navigate(LocationDetailRoute(childLocationId))
                },
                onItemClick = { itemId ->
                    navController.navigate(ItemDetailRoute(itemId))
                },
                onLocationDeleted = { deletedName ->
                    navController.previousBackStackEntry
                        ?.savedStateHandle
                        ?.set(DELETED_LOCATION_NAME_KEY, deletedName)
                    navController.popBackStack()
                },
                onScanQrClick = {
                    navController.navigate(QrScannerRoute(ScanMode.PICK_LOCATION.name))
                },
                scannedLocationId = scannedLocationId,
                onScannedLocationConsumed = {
                    backStackEntry.savedStateHandle.remove<String>(SCANNED_LOCATION_ID_KEY)
                },
                externalSnackbarMessage = externalMessage,
                onExternalSnackbarShown = {
                    backStackEntry.savedStateHandle.remove<String>(DELETED_LOCATION_NAME_KEY)
                    backStackEntry.savedStateHandle.remove<String>(DELETED_ITEM_NAME_KEY)
                }
            )
        }

        composable<AddEditItemRoute> { backStackEntry ->
            val viewModel: AddEditItemViewModel = hiltViewModel()
            val context = LocalContext.current
            val scannedLocationId by backStackEntry.savedStateHandle
                .getStateFlow<String?>(SCANNED_LOCATION_ID_KEY, null)
                .collectAsStateWithLifecycle()
            AddEditItemScreen(
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() },
                onItemSaved = { savedId, savedName, isEditing ->
                    if (isEditing) {
                        navController.previousBackStackEntry
                            ?.savedStateHandle
                            ?.set(
                                ITEM_SNACKBAR_MESSAGE_KEY,
                                context.getString(R.string.item_form_saved_updated, savedName)
                            )
                        navController.popBackStack()
                    } else {
                        navController.navigate(ItemDetailRoute(savedId)) {
                            popUpTo<AddEditItemRoute> { inclusive = true }
                        }
                        navController.currentBackStackEntry
                            ?.savedStateHandle
                            ?.set(
                                ITEM_SNACKBAR_MESSAGE_KEY,
                                context.getString(R.string.item_form_saved_created, savedName)
                            )
                    }
                },
                onScanQrClick = {
                    navController.navigate(QrScannerRoute(ScanMode.PICK_LOCATION.name))
                },
                scannedLocationId = scannedLocationId,
                onScannedLocationConsumed = {
                    backStackEntry.savedStateHandle.remove<String>(SCANNED_LOCATION_ID_KEY)
                }
            )
        }

        composable<ItemDetailRoute> { backStackEntry ->
            val viewModel: ItemDetailViewModel = hiltViewModel()
            val itemSnackbarMessage = backStackEntry.savedStateHandle
                .get<String>(ITEM_SNACKBAR_MESSAGE_KEY)
            val scannedLocationId by backStackEntry.savedStateHandle
                .getStateFlow<String?>(SCANNED_LOCATION_ID_KEY, null)
                .collectAsStateWithLifecycle()
            ItemDetailScreen(
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() },
                onEditClick = { itemId ->
                    navController.navigate(AddEditItemRoute(itemId = itemId))
                },
                onNavigateToLocation = { locationId ->
                    navController.navigate(LocationDetailRoute(locationId))
                },
                onItemDeleted = { deletedName ->
                    navController.previousBackStackEntry
                        ?.savedStateHandle
                        ?.set(DELETED_ITEM_NAME_KEY, deletedName)
                    navController.popBackStack()
                },
                onScanQrClick = {
                    navController.navigate(QrScannerRoute(ScanMode.PICK_LOCATION.name))
                },
                scannedLocationId = scannedLocationId,
                onScannedLocationConsumed = {
                    backStackEntry.savedStateHandle.remove<String>(SCANNED_LOCATION_ID_KEY)
                },
                externalSnackbarMessage = itemSnackbarMessage,
                onExternalSnackbarShown = {
                    backStackEntry.savedStateHandle.remove<String>(ITEM_SNACKBAR_MESSAGE_KEY)
                }
            )
        }

        composable<QrScannerRoute> {
            val viewModel: QrScannerViewModel = hiltViewModel()
            QrScannerScreen(
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() },
                onOpenLocation = { locationId ->
                    navController.navigate(LocationDetailRoute(locationId)) {
                        popUpTo<QrScannerRoute> { inclusive = true }
                    }
                },
                onLocationPicked = { locationId ->
                    navController.previousBackStackEntry
                        ?.savedStateHandle
                        ?.set(SCANNED_LOCATION_ID_KEY, locationId)
                    navController.popBackStack()
                }
            )
        }
    }
}

@Composable
private fun MainTabScaffold(
    navController: NavHostController,
    selectedTab: HousaveBottomTab,
    modifier: Modifier = Modifier,
    homeViewModel: HomeViewModel? = null,
    profileViewModel: ProfileSettingsViewModel? = null
) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    var showQuickActions by rememberSaveable { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    val scannedLocationIdFlow = remember(navBackStackEntry) {
        navBackStackEntry?.savedStateHandle?.getStateFlow<String?>(SCANNED_LOCATION_ID_KEY, null)
    }
    val scannedLocationId = scannedLocationIdFlow?.collectAsStateWithLifecycle()?.value

    val deletedLocationName = navBackStackEntry
        ?.savedStateHandle
        ?.get<String>(DELETED_LOCATION_NAME_KEY)
    val deletedItemName = navBackStackEntry
        ?.savedStateHandle
        ?.get<String>(DELETED_ITEM_NAME_KEY)

    LaunchedEffect(deletedLocationName) {
        if (!deletedLocationName.isNullOrBlank()) {
            navBackStackEntry?.savedStateHandle?.remove<String>(DELETED_LOCATION_NAME_KEY)
            snackbarHostState.showSnackbar(
                context.getString(R.string.location_detail_deleted_snackbar, deletedLocationName)
            )
        }
    }

    LaunchedEffect(deletedItemName) {
        if (!deletedItemName.isNullOrBlank()) {
            navBackStackEntry?.savedStateHandle?.remove<String>(DELETED_ITEM_NAME_KEY)
            snackbarHostState.showSnackbar(
                context.getString(R.string.item_detail_deleted_snackbar, deletedItemName)
            )
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            if (selectedTab == HousaveBottomTab.Profile) {
                HousaveTopAppBar(title = stringResource(R.string.nav_profile))
            }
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
                        val route: Any = when (targetTab) {
                            HousaveBottomTab.Home -> HomeRoute()
                            HousaveBottomTab.Profile -> ProfileRoute
                        }
                        navController.navigate(route) {
                            popUpTo<HomeRoute> { saveState = true }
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
                    if (homeViewModel != null) {
                        HomeScreen(
                            viewModel = homeViewModel,
                            snackbarHostState = snackbarHostState,
                            onLocationClick = { locationId ->
                                navController.navigate(LocationDetailRoute(locationId))
                            },
                            onItemClick = { itemId ->
                                navController.navigate(ItemDetailRoute(itemId))
                            },
                            onOpenRestock = { initialTab ->
                                navController.navigate(RestockAndExpiryRoute(initialTab))
                            },
                            onAddItemClick = {
                                navController.navigate(AddEditItemRoute())
                            },
                            onScanQrClick = {
                                navController.navigate(QrScannerRoute(ScanMode.PICK_LOCATION.name))
                            },
                            scannedLocationId = scannedLocationId,
                            onScannedLocationConsumed = {
                                navBackStackEntry?.savedStateHandle?.remove<String>(SCANNED_LOCATION_ID_KEY)
                            }
                        )
                    }
                }

                HousaveBottomTab.Profile -> {
                    if (profileViewModel != null) {
                        ProfileSettingsScreen(
                            viewModel = profileViewModel,
                            snackbarHostState = snackbarHostState,
                            onManageCategoriesClick = {
                                navController.navigate(CategoryManagerRoute)
                            }
                        )
                    }
                }
            }
        }
    }

    if (showQuickActions) {
        QuickActionBottomSheet(
            onDismissRequest = { showQuickActions = false },
            onAddItemClick = {
                showQuickActions = false
                navController.navigate(AddEditItemRoute())
            },
            onScanQrClick = {
                showQuickActions = false
                navController.navigate(QrScannerRoute(ScanMode.OPEN_LOCATION.name))
            }
        )
    }
}
