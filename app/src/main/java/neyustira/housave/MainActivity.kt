package neyustira.housave

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import neyustira.housave.core.designsystem.component.HousaveBottomBar
import neyustira.housave.core.designsystem.component.HousaveBottomTab
import neyustira.housave.core.designsystem.component.HousaveEmptyState
import neyustira.housave.core.designsystem.component.HousaveTopAppBar
import neyustira.housave.core.designsystem.component.QuickActionBottomSheet
import neyustira.housave.core.designsystem.theme.HousaveTheme

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // Must run before super.onCreate so Android 12+ and compat splash transitions cleanly.
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            HousaveTheme {
                HousaveAppShell()
            }
        }
    }
}

/**
 * Day 1 app shell demonstrating the Deep Brown design system, bottom navigation,
 * and quick-action sheet before full NavHost and feature screens arrive in Day 2+.
 */
@Composable
fun HousaveAppShell(
    modifier: Modifier = Modifier
) {
    var selectedTab by rememberSaveable { mutableStateOf(HousaveBottomTab.Home) }
    var showQuickActions by rememberSaveable { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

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
                onTabSelected = { selectedTab = it },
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

@Preview(showBackground = true)
@Composable
private fun HousaveAppShellPreview() {
    HousaveTheme {
        HousaveAppShell()
    }
}
