package com.example.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.data.GuestLocalStore
import com.example.data.ProductCatalog
import com.example.data.ShopRepository
import com.example.data.attemptAutoSignIn
import com.example.data.authStateFlow
import com.example.model.UiState
import com.example.ui.components.SplashIntroOverlay
import com.example.ui.screens.BagAndCheckoutScreen
import com.example.ui.screens.DiscoverScreen
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.ProductDetailScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.WishlistScreen
import com.example.viewmodel.ShopViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

object VelouraRoutes {
    const val DISCOVER = "discover"
    const val EXPLORE = "explore"
    const val WISHLIST = "wishlist"
    const val BAG = "bag"
    const val PROFILE = "profile"
    const val PRODUCT_DETAIL = "product_detail/{productId}"

    fun productDetail(productId: String) = "product_detail/$productId"
}

private enum class TopNavTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    DISCOVER(VelouraRoutes.DISCOVER, R.string.nav_discover, Icons.Rounded.Home, Icons.Outlined.Home),
    EXPLORE(VelouraRoutes.EXPLORE, R.string.nav_explore, Icons.Rounded.Search, Icons.Outlined.Search),
    WISHLIST(VelouraRoutes.WISHLIST, R.string.nav_wishlist, Icons.Rounded.Favorite, Icons.Outlined.FavoriteBorder),
    BAG(VelouraRoutes.BAG, R.string.nav_bag, Icons.Rounded.ShoppingBag, Icons.Outlined.ShoppingBag),
    PROFILE(VelouraRoutes.PROFILE, R.string.nav_profile, Icons.Rounded.Person, Icons.Outlined.Person)
}

@Composable
fun AppNavigation(auth: FirebaseAuth = Firebase.auth) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var currentUser by remember { mutableStateOf(auth.currentUser) }
    var showSplash by rememberSaveable { mutableStateOf(true) }

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUser = firebaseAuth.currentUser
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    val liveUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = currentUser)
    val resolvedUser = liveUser ?: currentUser

    LaunchedEffect(Unit) {
        if (auth.currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = { currentUser = auth.currentUser },
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    val sessionKey = resolvedUser?.uid ?: "guest"

    Box(modifier = Modifier.fillMaxSize()) {
        key(sessionKey) {
            VelouraMainShell(
                user = resolvedUser,
                onReplayIntro = { showSplash = true }
            )
        }

        SplashIntroOverlay(
            visible = showSplash,
            onFinished = { showSplash = false }
        )
    }
}

@Composable
private fun VelouraMainShell(
    user: FirebaseUser?,
    onReplayIntro: () -> Unit
) {
    val vmKey = user?.uid ?: "guest"
    val shopViewModel: ShopViewModel = viewModel(
        key = vmKey,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val guestStore = GuestLocalStore(app)
                val repo = if (user != null) {
                    val databaseId = app.getString(R.string.firestore_database_id)
                    val db = FirebaseFirestore.getInstance(databaseId)
                    ShopRepository(db)
                } else {
                    null
                }
                ShopViewModel(repo, guestStore, user?.uid)
            }
        }
    )

    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: VelouraRoutes.DISCOVER
    val showChrome = currentRoute in TopNavTab.entries.map { it.route }

    val currency by shopViewModel.currency.collectAsStateWithLifecycle()
    val recentlyViewed by shopViewModel.recentlyViewedProducts.collectAsStateWithLifecycle()
    val customReviews by shopViewModel.customReviews.collectAsStateWithLifecycle()
    val wishlistState by shopViewModel.wishlistState.collectAsStateWithLifecycle()
    val cartState by shopViewModel.cartState.collectAsStateWithLifecycle()
    val addressesState by shopViewModel.addressesState.collectAsStateWithLifecycle()
    val ordersState by shopViewModel.ordersState.collectAsStateWithLifecycle()
    val selectedCategory by shopViewModel.selectedCategory.collectAsStateWithLifecycle()
    val discoverProducts by shopViewModel.discoverProducts.collectAsStateWithLifecycle()
    val exploreProducts by shopViewModel.exploreProducts.collectAsStateWithLifecycle()
    val searchQuery by shopViewModel.searchQuery.collectAsStateWithLifecycle()
    val sortOption by shopViewModel.sortOption.collectAsStateWithLifecycle()
    val priceFilter by shopViewModel.priceFilter.collectAsStateWithLifecycle()
    val bagPricing by shopViewModel.bagPricing.collectAsStateWithLifecycle()
    val promoInput by shopViewModel.promoInput.collectAsStateWithLifecycle()
    val appliedPromo by shopViewModel.appliedPromo.collectAsStateWithLifecycle()
    val expressShipping by shopViewModel.expressShipping.collectAsStateWithLifecycle()
    val selectedPayment by shopViewModel.selectedPaymentLabel.collectAsStateWithLifecycle()
    val selectedAddressId by shopViewModel.selectedAddressId.collectAsStateWithLifecycle()
    val isPlacingOrder by shopViewModel.isPlacingOrder.collectAsStateWithLifecycle()
    val lastConfirmedOrder by shopViewModel.lastConfirmedOrder.collectAsStateWithLifecycle()
    val snackbarMessage by shopViewModel.snackbarMessage.collectAsStateWithLifecycle()

    val wishlistedIds = remember(wishlistState) {
        (wishlistState as? UiState.Success)?.data?.map { it.productId }?.toSet() ?: emptySet()
    }

    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            shopViewModel.consumeSnackbar()
        }
    }

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 680.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (showChrome && !useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 4.dp
                    ) {
                        TopNavTab.entries.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    val icon = if (selected) tab.selectedIcon else tab.unselectedIcon
                                    if (tab == TopNavTab.BAG && bagPricing.itemCount > 0L) {
                                        BadgedBox(
                                            badge = {
                                                Badge(
                                                    containerColor = MaterialTheme.colorScheme.secondary,
                                                    contentColor = MaterialTheme.colorScheme.onSecondary
                                                ) {
                                                    Text(bagPricing.itemCount.toString())
                                                }
                                            }
                                        ) {
                                            Icon(icon, contentDescription = stringResource(tab.labelRes))
                                        }
                                    } else {
                                        Icon(icon, contentDescription = stringResource(tab.labelRes))
                                    }
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag("nav_${tab.route}")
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
            ) {
                if (showChrome && useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        TopNavTab.entries.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    val icon = if (selected) tab.selectedIcon else tab.unselectedIcon
                                    if (tab == TopNavTab.BAG && bagPricing.itemCount > 0L) {
                                        BadgedBox(
                                            badge = {
                                                Badge(
                                                    containerColor = MaterialTheme.colorScheme.secondary,
                                                    contentColor = MaterialTheme.colorScheme.onSecondary
                                                ) {
                                                    Text(bagPricing.itemCount.toString())
                                                }
                                            }
                                        ) {
                                            Icon(icon, contentDescription = stringResource(tab.labelRes))
                                        }
                                    } else {
                                        Icon(icon, contentDescription = stringResource(tab.labelRes))
                                    }
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                ),
                                modifier = Modifier.testTag("rail_${tab.route}")
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = VelouraRoutes.DISCOVER,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(VelouraRoutes.DISCOVER) {
                        DiscoverScreen(
                            userName = user?.displayName,
                            currency = currency,
                            selectedCategory = selectedCategory,
                            products = discoverProducts,
                            recentlyViewed = recentlyViewed,
                            wishlistedIds = wishlistedIds,
                            bagItemCount = bagPricing.itemCount,
                            onSelectCategory = shopViewModel::selectCategory,
                            onSelectCurrency = shopViewModel::setCurrency,
                            onApplyFlashPromo = shopViewModel::applyFlashPromo,
                            onOpenProduct = { productId ->
                                navController.navigate(VelouraRoutes.productDetail(productId))
                            },
                            onToggleWishlist = shopViewModel::toggleWishlist,
                            onQuickAdd = { product, size, color ->
                                shopViewModel.addToBag(product, size, color)
                            },
                            onOpenSearch = { navigateToTab(VelouraRoutes.EXPLORE) },
                            onOpenBag = { navigateToTab(VelouraRoutes.BAG) }
                        )
                    }

                    composable(VelouraRoutes.EXPLORE) {
                        ExploreScreen(
                            currency = currency,
                            searchQuery = searchQuery,
                            selectedCategory = selectedCategory,
                            sortOption = sortOption,
                            priceFilter = priceFilter,
                            products = exploreProducts,
                            wishlistedIds = wishlistedIds,
                            onSearchChange = shopViewModel::updateSearchQuery,
                            onSelectCategory = shopViewModel::selectCategory,
                            onSelectSort = shopViewModel::selectSortOption,
                            onSelectPriceFilter = shopViewModel::selectPriceFilter,
                            onResetFilters = shopViewModel::resetExploreFilters,
                            onOpenProduct = { productId ->
                                navController.navigate(VelouraRoutes.productDetail(productId))
                            },
                            onToggleWishlist = shopViewModel::toggleWishlist,
                            onQuickAdd = { product, size, color ->
                                shopViewModel.addToBag(product, size, color)
                            }
                        )
                    }

                    composable(VelouraRoutes.WISHLIST) {
                        WishlistScreen(
                            currency = currency,
                            wishlistState = wishlistState,
                            onOpenProduct = { productId ->
                                navController.navigate(VelouraRoutes.productDetail(productId))
                            },
                            onRemoveWishlist = shopViewModel::toggleWishlist,
                            onMoveToBag = shopViewModel::moveWishlistItemToBag,
                            onExploreClick = { navigateToTab(VelouraRoutes.DISCOVER) }
                        )
                    }

                    composable(VelouraRoutes.BAG) {
                        BagAndCheckoutScreen(
                            currency = currency,
                            cartState = cartState,
                            addressesState = addressesState,
                            pricing = bagPricing,
                            promoInput = promoInput,
                            appliedPromo = appliedPromo,
                            expressShipping = expressShipping,
                            selectedPaymentLabel = selectedPayment,
                            selectedAddressId = selectedAddressId,
                            isPlacingOrder = isPlacingOrder,
                            lastConfirmedOrder = lastConfirmedOrder,
                            onPromoInputChange = shopViewModel::updatePromoInput,
                            onApplyPromo = shopViewModel::applyPromoCode,
                            onClearPromo = shopViewModel::clearPromoCode,
                            onUpdateQuantity = shopViewModel::updateQuantity,
                            onRemoveItem = shopViewModel::removeFromBag,
                            onSelectExpressShipping = shopViewModel::setExpressShipping,
                            onSelectPaymentMethod = shopViewModel::selectPaymentMethod,
                            onSelectAddress = shopViewModel::selectAddress,
                            onSaveNewAddress = shopViewModel::saveNewAddress,
                            onPlaceOrder = shopViewModel::placeOrder,
                            onDismissConfirmation = shopViewModel::dismissOrderConfirmation,
                            onViewOrders = { navigateToTab(VelouraRoutes.PROFILE) },
                            onOpenProduct = { productId ->
                                navController.navigate(VelouraRoutes.productDetail(productId))
                            },
                            onExploreClick = { navigateToTab(VelouraRoutes.DISCOVER) }
                        )
                    }

                    composable(VelouraRoutes.PROFILE) {
                        ProfileScreen(
                            isSignedIn = shopViewModel.isSignedIn,
                            userDisplayName = user?.displayName,
                            userEmail = user?.email,
                            currency = currency,
                            ordersState = ordersState,
                            addressesState = addressesState,
                            onSelectCurrency = shopViewModel::setCurrency,
                            onAdvanceOrderStatus = shopViewModel::advanceOrderStatus,
                            onSaveAddress = shopViewModel::saveNewAddress,
                            onDeleteAddress = shopViewModel::deleteAddress,
                            onReplayIntro = onReplayIntro,
                            onExploreClick = { navigateToTab(VelouraRoutes.DISCOVER) }
                        )
                    }

                    composable(
                        route = VelouraRoutes.PRODUCT_DETAIL,
                        arguments = listOf(navArgument("productId") { type = NavType.StringType })
                    ) { entry ->
                        val productId = entry.arguments?.getString("productId") ?: ""
                        val product = ProductCatalog.findById(productId) ?: ProductCatalog.products.first()
                        ProductDetailScreen(
                            product = product,
                            currency = currency,
                            customReviews = customReviews[product.id].orEmpty(),
                            isWishlisted = wishlistedIds.contains(product.id),
                            onRecordedView = { shopViewModel.recordProductView(product.id) },
                            onBack = { navController.popBackStack() },
                            onToggleWishlist = { shopViewModel.toggleWishlist(product) },
                            onAddToBag = { size, color ->
                                shopViewModel.addToBag(product, size, color)
                            },
                            onSubmitReview = { author, rating, title, comment ->
                                shopViewModel.submitProductReview(product.id, author, rating, title, comment)
                            }
                        )
                    }
                }
            }
        }
    }
}
