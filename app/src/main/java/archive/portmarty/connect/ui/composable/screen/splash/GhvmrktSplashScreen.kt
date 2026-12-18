package archive.portmarty.connect.ui.composable.screen.splash

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import archive.portmarty.connect.data.overlay.GhvmrktOverlayDataState
import archive.portmarty.connect.ui.viewmodel.GhvmrktOverlayViewModel
import archive.portmarty.connect.ui.viewmodel.SplashViewModel
import org.koin.androidx.compose.koinViewModel

@Composable
fun GhvmrktSplashScreen(
    modifier: Modifier = Modifier,
    overlayViewModel: GhvmrktOverlayViewModel,
    viewModel: SplashViewModel = koinViewModel(),
    onNavigateToHomeScreen: () -> Unit,
    onNavigateToOnboarding: () -> Unit,
) {
    val onboardedState by viewModel.onboardedState.collectAsStateWithLifecycle()
    val overlayState by overlayViewModel.dataState.collectAsStateWithLifecycle()
    var isAnimationFinished by remember { mutableStateOf(false) }

    LaunchedEffect(isAnimationFinished, onboardedState, overlayState) {
        // Keep splash until overlay is done: Closed = native app opens, Active/Preview = WebView shown on top.
        val isDone = overlayState is GhvmrktOverlayDataState.Closed ||
                overlayState is GhvmrktOverlayDataState.Active ||
                overlayState is GhvmrktOverlayDataState.Preview
        if (!isDone) return@LaunchedEffect
        val isOnboarded = onboardedState
        if (isAnimationFinished && isOnboarded != null) {
            if (isOnboarded) onNavigateToHomeScreen() else onNavigateToOnboarding()
        }
    }

    SplashContent(
        modifier = modifier,
        onAnimationFinished = { isAnimationFinished = true },
    )
}
