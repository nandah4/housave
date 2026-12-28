package neyustira.housave

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import neyustira.housave.core.designsystem.theme.HousaveTheme
import neyustira.housave.feature.onboarding.SplashDestination
import neyustira.housave.feature.onboarding.SplashViewModel
import neyustira.housave.navigation.HomeRoute
import neyustira.housave.navigation.HousaveNavHost
import neyustira.housave.navigation.OnboardingRoute

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val splashViewModel: SplashViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        // Hold the system splash screen until DataStore resolves onboarding state
        // so returning users never see a brief flash of the onboarding flow.
        val splashScreen = installSplashScreen()
        splashScreen.setKeepOnScreenCondition { splashViewModel.uiState.value.isChecking }
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            HousaveTheme {
                val splashState by splashViewModel.uiState.collectAsStateWithLifecycle()
                val startDestination = when (splashState.destination) {
                    SplashDestination.HOME -> HomeRoute()
                    SplashDestination.ONBOARDING -> OnboardingRoute
                    null -> return@HousaveTheme
                }
                HousaveNavHost(startDestination = startDestination)
            }
        }
    }
}
