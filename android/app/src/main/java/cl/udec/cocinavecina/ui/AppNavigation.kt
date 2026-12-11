package cl.udec.cocinavecina.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import cl.udec.cocinavecina.AppContainer
import cl.udec.cocinavecina.data.Repository
import cl.udec.cocinavecina.data.session.SessionState
import cl.udec.cocinavecina.ui.account.AccountRoute
import cl.udec.cocinavecina.ui.common.Loading
import cl.udec.cocinavecina.ui.components.BackTopBar
import cl.udec.cocinavecina.ui.explore.ExploreRoute
import cl.udec.cocinavecina.ui.login.LoginRoute
import cl.udec.cocinavecina.ui.moderation.ModerationScreen
import cl.udec.cocinavecina.ui.offer.OfferDetailRoute
import cl.udec.cocinavecina.ui.offer.ProposalTarget
import cl.udec.cocinavecina.ui.offer.ProposePriceRoute
import cl.udec.cocinavecina.ui.orders.OrderDetailRoute
import cl.udec.cocinavecina.ui.orders.OrdersHub
import cl.udec.cocinavecina.ui.orders.OrdersScreen
import cl.udec.cocinavecina.ui.orders.OrdersSection
import cl.udec.cocinavecina.ui.orders.PickupMapScreen
import cl.udec.cocinavecina.ui.password.ForgotPasswordRoute
import cl.udec.cocinavecina.ui.password.ResetPasswordRoute
import cl.udec.cocinavecina.ui.publish.PublishScreen
import cl.udec.cocinavecina.ui.requests.RequestTrackingRoute
import cl.udec.cocinavecina.ui.requests.RequestsScreen
import cl.udec.cocinavecina.ui.seller.SellerDashboardScreen
import cl.udec.cocinavecina.ui.seller.SellerHistoryRoute
import cl.udec.cocinavecina.ui.signup.SignUpRoute
import cl.udec.cocinavecina.ui.verification.VerificationDialog
import kotlinx.coroutines.launch

private const val NO_DISTANCE = -1L
private const val START_ROUTE = "explore"
private const val ORDERS_ROUTE = "orders"
private const val SELL_ROUTE = "sell"
private const val SELLER_HISTORY_ROUTE = "seller-history"
private const val PUBLISH_ROUTE = "publish"
private const val ACCOUNT_ROUTE = "account"
private const val MODERATION_ROUTE = "moderation"

private data class Destination(val route: String, val title: String, val icon: ImageVector)

@Composable
fun AppNavigation(container: AppContainer) {
    val sessionState by container.session.sessionState.collectAsStateWithLifecycle(initialValue = SessionState.Loading)
    when (val session = sessionState) {
        SessionState.Loading -> Loading()
        SessionState.Anonymous -> AnonymousFlow(container.repository)
        is SessionState.Active -> MainScaffold(container, session)
    }
    // El enlace del correo de restablecimiento se atiende encima de cualquier estado, sin desarmar la navegación de fondo.
    val resetToken by container.passwordReset.token.collectAsStateWithLifecycle()
    resetToken?.let { token ->
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            ResetPasswordRoute(
                repository = container.repository,
                token = token,
                onFinished = container.passwordReset::clear,
            )
        }
    }
    val verification by container.verification.state.collectAsStateWithLifecycle()
    VerificationDialog(verification, container.verification::dismiss)
}

@Composable
private fun AnonymousFlow(repository: Repository) {
    var signingUp by rememberSaveable { mutableStateOf(false) }
    var recoveringPassword by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = signingUp || recoveringPassword) {
        signingUp = false
        recoveringPassword = false
    }
    when {
        signingUp ->
            SignUpRoute(
                repository = repository,
                onTermsClick = {},
                onPrivacyClick = {},
                onLoginClick = { signingUp = false },
            )
        recoveringPassword ->
            ForgotPasswordRoute(
                repository = repository,
                onBack = { recoveringPassword = false },
            )
        else ->
            LoginRoute(
                repository = repository,
                onForgotPasswordClick = { recoveringPassword = true },
                onCreateAccountClick = { signingUp = true },
            )
    }
}

@Composable
private fun MainScaffold(
    container: AppContainer,
    session: SessionState.Active,
) {
    val nav = rememberNavController()
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var unreadEventsCount by rememberSaveable { mutableIntStateOf(0) }

    val logout: () -> Unit = {
        scope.launch {
            container.events.disconnect()
            container.endSession()
            container.session.clear()
        }
    }
    var ordersSection by rememberSaveable { mutableStateOf(OrdersSection.ORDERS) }
    val openRequestTracking: (Long) -> Unit = { requestId ->
        ordersSection = OrdersSection.REQUESTS
        nav.finishFlowInTab(ORDERS_ROUTE)
        nav.navigate("request/$requestId")
    }
    val openOrder: (Long) -> Unit = { orderId ->
        ordersSection = OrdersSection.ORDERS
        nav.finishFlowInTab(ORDERS_ROUTE)
        nav.navigate("order/$orderId")
    }
    val destinations =
        buildList {
            add(Destination(START_ROUTE, "Explorar", Icons.Filled.Search))
            add(Destination(ORDERS_ROUTE, "Pedidos", Icons.Filled.ShoppingCart))
            if (session.isSeller) add(Destination(SELL_ROUTE, "Vender", Icons.Filled.Add))
            add(Destination(ACCOUNT_ROUTE, "Cuenta", Icons.Filled.Person))
        }

    LaunchedEffect(session.userId) {
        container.events.connect()
        container.registerPush()
        container.events.events.collect { event ->
            unreadEventsCount++
            val message =
                when (event.entity) {
                    "purchase_request" -> "Nueva actualización en tus solicitudes"
                    "order" -> "Cambio de estado en el pedido #${event.entityId}"
                    else -> "Nueva notificación disponible"
                }
            snackbarHostState.showSnackbar(message)
        }
    }

    val verificationVersion by container.verification.successCount.collectAsStateWithLifecycle()
    val currentEntry by nav.currentBackStackEntryAsState()
    val selectedTab =
        remember(currentEntry, destinations) {
            destinations.firstOrNull { it.route != START_ROUTE && nav.hasInBackStack(it.route) }?.route ?: START_ROUTE
        }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            NavigationBar {
                destinations.forEach { d ->
                    NavigationBarItem(
                        selected = selectedTab == d.route,
                        onClick = {
                            if (d.route == ORDERS_ROUTE || d.route == SELL_ROUTE) {
                                unreadEventsCount = 0
                            }
                            if (d.route == selectedTab) {
                                nav.popBackStack(d.route, inclusive = false)
                            } else {
                                nav.openTab(d.route)
                            }
                        },
                        icon = {
                            if (d.route == ORDERS_ROUTE && unreadEventsCount > 0) {
                                BadgedBox(
                                    badge = { Badge { Text("$unreadEventsCount") } },
                                ) {
                                    Icon(d.icon, contentDescription = null)
                                }
                            } else {
                                Icon(d.icon, contentDescription = null)
                            }
                        },
                        label = { Text(d.title) },
                    )
                }
            }
        },
    ) { padding ->
        NavHost(nav, startDestination = START_ROUTE, modifier = Modifier.padding(padding)) {
            composable(START_ROUTE) {
                ExploreRoute(
                    repository = container.repository,
                    onOfferClick = { offerId, distanceMeters -> nav.navigate("offer/$offerId?distance=${distanceMeters ?: NO_DISTANCE}") },
                )
            }
            composable(
                "offer/{id}?distance={distance}",
                arguments =
                    listOf(
                        navArgument("id") { type = NavType.LongType },
                        navArgument("distance") {
                            type = NavType.LongType
                            defaultValue = NO_DISTANCE
                        },
                    ),
            ) { entry ->
                OfferDetailRoute(
                    repository = container.repository,
                    offerId = entry.arguments?.getLong("id") ?: 0L,
                    distanceMeters = entry.arguments?.getLong("distance")?.takeIf { it != NO_DISTANCE },
                    onBack = { nav.popBackStack() },
                    onProposePriceClick = { offerId, portions -> nav.navigate("offer/$offerId/proposal?portions=$portions") },
                    onPurchaseRequested = openRequestTracking,
                )
            }
            composable(
                "offer/{id}/proposal?portions={portions}",
                arguments =
                    listOf(
                        navArgument("id") { type = NavType.LongType },
                        navArgument("portions") {
                            type = NavType.IntType
                            defaultValue = 1
                        },
                    ),
            ) { entry ->
                ProposePriceRoute(
                    repository = container.repository,
                    target =
                        ProposalTarget.NewRequest(
                            offerId = entry.arguments?.getLong("id") ?: 0L,
                            initialPortions = entry.arguments?.getInt("portions") ?: 1,
                        ),
                    onBack = { nav.popBackStack() },
                    onRequestCompleted = openRequestTracking,
                )
            }
            composable("request/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) { entry ->
                val requestId = entry.arguments?.getLong("id") ?: 0L
                RequestTrackingRoute(
                    repository = container.repository,
                    events = container.events.events,
                    requestId = requestId,
                    onBack = { nav.popBackStack() },
                    onProposeAgain = { nav.navigate("request/$it/proposal") },
                    onOpenOrder = openOrder,
                )
            }
            composable("request/{id}/proposal", arguments = listOf(navArgument("id") { type = NavType.LongType })) { entry ->
                ProposePriceRoute(
                    repository = container.repository,
                    target = ProposalTarget.ExistingRequest(entry.arguments?.getLong("id") ?: 0L),
                    onBack = { nav.popBackStack() },
                    onRequestCompleted = { nav.popBackStack() },
                )
            }
            composable(SELL_ROUTE) {
                TabRootScreen("Vender", onBack = { nav.openTab(START_ROUTE) }) {
                    SellerDashboardScreen(
                        repository = container.repository,
                        events = container.events.events,
                        sellerId = session.userId,
                        onPublish = { nav.navigate(PUBLISH_ROUTE) },
                        onOpenOrder = { nav.navigate("order/$it") },
                        onOpenHistory = { nav.navigate(SELLER_HISTORY_ROUTE) },
                    )
                }
            }
            composable(SELLER_HISTORY_ROUTE) {
                TabRootScreen("Historial de ventas", onBack = { nav.popBackStack() }) {
                    SellerHistoryRoute(container.repository)
                }
            }
            composable(PUBLISH_ROUTE) {
                PublishScreen(
                    repository = container.repository,
                    onPublished = { nav.finishFlowInTab(SELL_ROUTE) },
                    onExit = { nav.popBackStack() },
                )
            }
            composable(ORDERS_ROUTE) {
                TabRootScreen("Pedidos", onBack = { nav.openTab(START_ROUTE) }) {
                    OrdersHub(
                        section = ordersSection,
                        onSectionChange = { ordersSection = it },
                        ordersContent = { OrdersScreen(container.repository, onOpen = { nav.navigate("order/$it") }) },
                        requestsContent = {
                            RequestsScreen(
                                repository = container.repository,
                                events = container.events.events,
                                onOpenRequest = { nav.navigate("request/$it") },
                                onOpenOrder = { nav.navigate("order/$it") },
                                isSeller = session.isSeller,
                                onOpenReceived = { nav.openTab(SELL_ROUTE) },
                            )
                        },
                    )
                }
            }
            composable("order/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) { entry ->
                OrderDetailRoute(
                    repository = container.repository,
                    events = container.events.events,
                    userId = session.userId,
                    orderId = entry.arguments?.getLong("id") ?: 0L,
                    onBack = { nav.popBackStack() },
                    onOpenPickupMap = { pickup ->
                        val address = Uri.encode(pickup.address)
                        nav.navigate("pickup-map?lat=${pickup.latitude}&lon=${pickup.longitude}&address=$address")
                    },
                )
            }
            composable(
                "pickup-map?lat={lat}&lon={lon}&address={address}",
                arguments =
                    listOf(
                        navArgument("lat") { type = NavType.StringType },
                        navArgument("lon") { type = NavType.StringType },
                        navArgument("address") { type = NavType.StringType },
                    ),
            ) { entry ->
                PickupMapScreen(
                    latitude = entry.arguments?.getString("lat")?.toDoubleOrNull() ?: 0.0,
                    longitude = entry.arguments?.getString("lon")?.toDoubleOrNull() ?: 0.0,
                    address = entry.arguments?.getString("address").orEmpty(),
                    onBack = { nav.popBackStack() },
                )
            }
            composable(ACCOUNT_ROUTE) {
                TabRootScreen("Mi cuenta", onBack = { nav.openTab(START_ROUTE) }) {
                    AccountRoute(
                        repository = container.repository,
                        verificationVersion = verificationVersion,
                        onModerationClick = { nav.navigate(MODERATION_ROUTE) },
                        onNotificationsConsentGranted = container::registerPush,
                        onLogout = logout,
                    )
                }
            }
            composable(MODERATION_ROUTE) {
                TabRootScreen("Moderación", onBack = { nav.popBackStack() }) {
                    ModerationScreen(container.repository)
                }
            }
        }
    }
}

@Composable
private fun TabRootScreen(
    title: String,
    onBack: () -> Unit,
    content: @Composable () -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        BackTopBar(title, onBack)
        Box(Modifier.weight(1f)) { content() }
    }
}

private fun NavHostController.hasInBackStack(route: String): Boolean = runCatching { getBackStackEntry(route) }.isSuccess

private fun NavHostController.openTab(route: String) {
    if (route == START_ROUTE) {
        popBackStack(START_ROUTE, inclusive = false)
        return
    }
    navigate(route) {
        popUpTo(START_ROUTE) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

private fun NavHostController.finishFlowInTab(route: String) {
    navigate(route) {
        popUpTo(START_ROUTE)
        launchSingleTop = true
    }
}
