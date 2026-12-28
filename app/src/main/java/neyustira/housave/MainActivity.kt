package neyustira.housave

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import neyustira.housave.core.common.AppDeepLink
import neyustira.housave.core.common.DeepLinkConstants
import neyustira.housave.core.designsystem.theme.HousaveTheme
import neyustira.housave.feature.onboarding.SplashDestination
import neyustira.housave.feature.onboarding.SplashViewModel
import neyustira.housave.navigation.HomeRoute
import neyustira.housave.navigation.HousaveNavHost
import neyustira.housave.navigation.OnboardingRoute

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val splashViewModel: SplashViewModel by viewModels()
    private val pendingDeepLink = mutableStateOf<AppDeepLink?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        // Hold the system splash screen until DataStore resolves onboarding state
        // so returning users never see a brief flash of the onboarding flow.
        val splashScreen = installSplashScreen()
        splashScreen.setKeepOnScreenCondition { splashViewModel.uiState.value.isChecking }
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (savedInstanceState == null) {
            pendingDeepLink.value = parseDeepLink(intent)
        }

        setContent {
            HousaveTheme {
                val splashState by splashViewModel.uiState.collectAsStateWithLifecycle()
                val startDestination = when (splashState.destination) {
                    SplashDestination.HOME -> HomeRoute()
                    SplashDestination.ONBOARDING -> OnboardingRoute
                    null -> return@HousaveTheme
                }
                val deepLink = if (splashState.destination == SplashDestination.HOME) {
                    pendingDeepLink.value
                } else {
                    null
                }
                HousaveNavHost(
                    startDestination = startDestination,
                    pendingDeepLink = deepLink,
                    onDeepLinkConsumed = { pendingDeepLink.value = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingDeepLink.value = parseDeepLink(intent)
    }

    private fun parseDeepLink(intent: Intent?): AppDeepLink? {
        if (intent == null) return null
        val itemId = intent.getStringExtra(DeepLinkConstants.EXTRA_OPEN_ITEM_ID)
            ?.takeIf { it.isNotBlank() }
        if (itemId != null) {
            return AppDeepLink.OpenItem(itemId)
        }
        return when (intent.getStringExtra(DeepLinkConstants.EXTRA_WIDGET_ACTION)) {
            DeepLinkConstants.WIDGET_ACTION_SEARCH -> AppDeepLink.Search
            DeepLinkConstants.WIDGET_ACTION_ADD_ITEM -> AppDeepLink.AddItem
            DeepLinkConstants.WIDGET_ACTION_SCAN_QR -> AppDeepLink.ScanQr
            else -> null
        }
    }
}
