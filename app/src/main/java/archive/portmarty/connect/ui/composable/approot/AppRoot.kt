package archive.portmarty.connect.ui.composable.approot

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import archive.portmarty.connect.R
import archive.portmarty.connect.data.overlay.GhvmrktOverlayDataState
import archive.portmarty.connect.ui.overlay.GhvmrktOverlay
import archive.portmarty.connect.ui.viewmodel.GhvmrktOverlayViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import archive.portmarty.connect.ui.composable.approot.bottombar.BottomNavItem
import archive.portmarty.connect.ui.composable.approot.bottombar.AppBottomBar
import archive.portmarty.connect.ui.composable.approot.topbar.AppTopBar
import archive.portmarty.connect.ui.composable.navigation.AppNavHost
import archive.portmarty.connect.ui.composable.navigation.NavRoute
import archive.portmarty.connect.ui.state.DataUiState
import archive.portmarty.connect.ui.theme.Primary
import archive.portmarty.connect.ui.theme.StatusBarIconsFor
import archive.portmarty.connect.ui.viewmodel.AppViewModel
import org.koin.androidx.compose.koinViewModel
import kotlin.reflect.KClass

private val navigationItems: List<BottomNavItem> = listOf(
    BottomNavItem(
        titleRes = R.string.avmct_bottom_bar_nav_item_home_title,
        icon = Icons.Default.Home,
        route = NavRoute.Home
    ),
    BottomNavItem(
        titleRes = R.string.avmct_bottom_bar_nav_item_cart_title,
        icon = Icons.Default.ShoppingCart,
        route = NavRoute.Cart
    ),
    BottomNavItem(
        titleRes = R.string.avmct_bottom_bar_nav_item_orders_title,
        icon = Icons.AutoMirrored.Filled.List,
        route = NavRoute.Orders
    ),
    BottomNavItem(
        titleRes = R.string.avmct_bottom_bar_nav_item_settings_title,
        icon = Icons.Default.Settings,
        route = NavRoute.Settings
    ),
)

private val topBarHiddenScreens: List<KClass<out NavRoute>> = listOf(
    NavRoute.Splash::class,
    NavRoute.Onboarding::class,
)

private val bottomBarHiddenScreens: List<KClass<out NavRoute>> = listOf(
    NavRoute.Splash::class,
    NavRoute.Onboarding::class,
    NavRoute.ProductDetails::class,
    NavRoute.Checkout::class,
)

@Composable
fun AppRoot(
    overlayViewModel: GhvmrktOverlayViewModel,
    viewModel: AppViewModel = koinViewModel()
) {
    val overlayState by overlayViewModel.dataState.collectAsStateWithLifecycle()
    val cartPopulatedState by viewModel.cartPopulatedState.collectAsState()
    val itemsInCartState by viewModel.itemsInCartState.collectAsState()

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination

    // True also while the destination is still null (before the first navigation).
    val isSplash = currentDestination == null || currentDestination.hasRoute(NavRoute.Splash::class)

    var shouldShowClearCartDialog by remember { mutableStateOf(false) }

    val shouldShowBottomBar = !currentDestination.matchesAnyRoute(bottomBarHiddenScreens)
    val shouldShowTopBar = !currentDestination.matchesAnyRoute(topBarHiddenScreens)

    val onNavigateToRoute = { item: BottomNavItem ->
        navController.navigate(item.route) {
            popUpTo(NavRoute.Home) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AppRootContent(
            navController = navController,
            currentDestination = currentDestination,
            itemsInCart = itemsInCartState,
            isCartNotEmpty = cartPopulatedState is DataUiState.Populated,
            shouldShowTopBar = shouldShowTopBar,
            shouldShowBottomBar = shouldShowBottomBar,
            onClearCartIconClick = { shouldShowClearCartDialog = true },
            onNavigateToRoute = onNavigateToRoute,
            onNavigateBack = { navController.popBackStack() },
            overlayViewModel = overlayViewModel,
        )

        if (shouldShowClearCartDialog) {
            ClearCartDialog(
                onDismiss = { shouldShowClearCartDialog = false },
                onConfirm = {
                    viewModel.clearCart()
                    shouldShowClearCartDialog = false
                }
            )
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .windowInsetsTopHeight(WindowInsets.statusBars)
                .background(Primary)
        )

        // Last, above everything. Always composed so the start page can work while the splash is shown.
        GhvmrktOverlay(
            viewModel = overlayViewModel,
            visible = !isSplash && (overlayState is GhvmrktOverlayDataState.Active || overlayState is GhvmrktOverlayDataState.Preview),
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun AppRootContent(
    navController: NavHostController,
    currentDestination: NavDestination?,
    itemsInCart: Int,
    isCartNotEmpty: Boolean,
    shouldShowTopBar: Boolean,
    shouldShowBottomBar: Boolean,
    onClearCartIconClick: () -> Unit,
    onNavigateToRoute: (BottomNavItem) -> Unit,
    onNavigateBack: () -> Unit,
    overlayViewModel: GhvmrktOverlayViewModel,
) {
    Scaffold(
        topBar = {
            if (shouldShowTopBar) {
                AppTopBar(
                    currentDestination = currentDestination,
                    isCartNotEmpty = isCartNotEmpty,
                    onClearCartIconClick = onClearCartIconClick,
                    onNavigateBack = onNavigateBack,
                )
            } else {
                StatusBarIconsFor(MaterialTheme.colorScheme.background)
            }
        },

        bottomBar = {
            if (shouldShowBottomBar) {
                AppBottomBar(
                    itemsInCart = itemsInCart,
                    currentDestination = currentDestination,
                    navigationItems = navigationItems,
                    onNavigateToRoute = onNavigateToRoute,
                )
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { paddingValues ->
        // Отступ применяется только сверху: снизу контент заходит под панель,
        // и его нижнюю границу каждый экран задаёт себе сам через
        // LocalContentBottomPadding. Иначе список обрывался бы у края панели, и
        // за плиточными вариантами был бы виден фон, а не уходящие карточки.
        CompositionLocalProvider(
            LocalContentBottomPadding provides paddingValues.calculateBottomPadding()
        ) {
            AppNavHost(
                navController = navController,
                overlayViewModel = overlayViewModel,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = paddingValues.calculateTopPadding()),
            )
        }
    }
}

fun NavDestination?.matchesAnyRoute(routes: List<KClass<out NavRoute>>): Boolean {
    return this?.let { destination ->
        routes.any { route -> destination.hasRoute(route) }
    } == true
}
