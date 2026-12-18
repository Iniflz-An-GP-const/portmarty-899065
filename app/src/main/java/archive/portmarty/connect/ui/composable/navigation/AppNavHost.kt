package archive.portmarty.connect.ui.composable.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navDeepLink
import androidx.navigation.toRoute
import archive.portmarty.connect.ui.composable.screen.cart.GhvmrktCartScreen
import archive.portmarty.connect.ui.composable.screen.checkout.GhvmrktCheckoutScreen
import archive.portmarty.connect.ui.composable.screen.home.GhvmrktHomeScreen
import archive.portmarty.connect.ui.composable.screen.onboarding.GhvmrktOnboardingScreen
import archive.portmarty.connect.ui.composable.screen.order.GhvmrktOrdersScreen
import archive.portmarty.connect.ui.composable.screen.productdetails.GhvmrktProductDetailsScreen
import archive.portmarty.connect.ui.composable.screen.settings.GhvmrktSettingsScreen
import archive.portmarty.connect.ui.composable.screen.splash.GhvmrktSplashScreen
import archive.portmarty.connect.ui.viewmodel.GhvmrktOverlayViewModel

@Composable
fun AppNavHost(
    navController: NavHostController,
    overlayViewModel: GhvmrktOverlayViewModel,
    modifier: Modifier = Modifier,
) {
    NavHost(
        navController = navController,
        startDestination = NavRoute.Splash,
        modifier = modifier,
    ) {
        composable<NavRoute.Splash> {
            GhvmrktSplashScreen(
                overlayViewModel = overlayViewModel,
                onNavigateToHomeScreen = {
                    navController.navigate(route = NavRoute.Home) {
                        popUpTo(navController.graph.startDestinationId) {
                            inclusive = true
                        }
                        launchSingleTop = true
                    }
                },
                onNavigateToOnboarding = {
                    navController.navigate(route = NavRoute.Onboarding) {
                        popUpTo(navController.graph.startDestinationId) {
                            inclusive = true
                        }
                        launchSingleTop = true
                    }
                }
            )
        }

        composable<NavRoute.Onboarding> {
            GhvmrktOnboardingScreen(
                onNavigateToHomeScreen = {
                    navController.navigate(NavRoute.Home) {
                        popUpTo(NavRoute.Onboarding) {
                            inclusive = true
                        }
                        launchSingleTop = true
                    }
                }
            )
        }

        composable<NavRoute.Home>(
            deepLinks = listOf(navDeepLink { uriPattern = "portmarty://app/home" })
        ) {
            GhvmrktHomeScreen(
                onNavigateToProductDetails = { id: Int ->
                    navController.navigate(
                        route = NavRoute.ProductDetails(id = id)
                    )
                }
            )
        }

        composable<NavRoute.ProductDetails>(
            deepLinks = listOf(navDeepLink { uriPattern = "portmarty://app/product/{id}" })
        ) { backStackEntry ->
            val productDetails: NavRoute.ProductDetails = backStackEntry.toRoute()
            GhvmrktProductDetailsScreen(
                productId = productDetails.id,
            )
        }

        composable<NavRoute.Cart>(
            deepLinks = listOf(navDeepLink { uriPattern = "portmarty://app/cart" })
        ) {
            GhvmrktCartScreen(
                onNavigateToCheckoutScreen = {
                    navController.navigate(NavRoute.Checkout)
                }
            )
        }

        composable<NavRoute.Checkout>(
            deepLinks = listOf(navDeepLink { uriPattern = "portmarty://app/checkout" })
        ) {
            GhvmrktCheckoutScreen(
                onNavigateToOrdersScreen = {
                    navController.navigate(NavRoute.Orders) {
                        popUpTo(NavRoute.Home) { inclusive = false }
                    }
                }
            )
        }

        composable<NavRoute.Orders>(
            deepLinks = listOf(navDeepLink { uriPattern = "portmarty://app/orders" })
        ) {
            GhvmrktOrdersScreen()
        }

        composable<NavRoute.Settings>(
            deepLinks = listOf(navDeepLink { uriPattern = "portmarty://app/settings" })
        ) {
            GhvmrktSettingsScreen()
        }
    }
}