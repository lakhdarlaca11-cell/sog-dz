package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.repository.SoukRepository
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOutUser
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.FavoritesScreen
import com.example.ui.screens.ListingDetailScreen
import com.example.ui.screens.PostListingScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.theme.SoukDzTheme
import com.example.ui.viewmodel.SoukViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class MainTab(
    val labelAr: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
) {
    EXPLORE("السوق", Icons.Filled.Storefront, Icons.Outlined.Storefront, "nav_explore"),
    FAVORITES("المفضلة", Icons.Filled.Favorite, Icons.Outlined.FavoriteBorder, "nav_favorites"),
    PROFILE("حسابي", Icons.Filled.Person, Icons.Outlined.Person, "nav_profile")
}

private sealed interface AppRoute {
    data object Tabs : AppRoute
    data class Detail(val listingId: String) : AppRoute
    data class Post(val editingListingId: String? = null) : AppRoute
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SoukDzTheme {
                AppContent()
            }
        }
    }
}

@Composable
private fun AppContent() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            SoukMainScaffold(currentUserId = user.uid)
        }
    }
}

@Composable
private fun SoukMainScaffold(currentUserId: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val viewModel: SoukViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val appCtx = context.applicationContext
                val db = FirebaseFirestore.getInstance(
                    appCtx.getString(R.string.firestore_database_id)
                )
                SoukViewModel(SoukRepository(db), currentUserId)
            }
        }
    )

    val filteredListings by viewModel.filteredListingsState.collectAsStateWithLifecycle()
    val filterState by viewModel.filterState.collectAsStateWithLifecycle()
    val favoriteIds by viewModel.favoriteIds.collectAsStateWithLifecycle()
    val favoritesState by viewModel.favoritesState.collectAsStateWithLifecycle()
    val myListingsState by viewModel.myListingsState.collectAsStateWithLifecycle()
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(MainTab.EXPLORE) }
    var currentRoute by remember { mutableStateOf<AppRoute>(AppRoute.Tabs) }

    LaunchedEffect(viewModel) {
        viewModel.snackbarEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            floatingActionButton = {
                if (currentRoute is AppRoute.Tabs && currentTab != MainTab.FAVORITES) {
                    FloatingActionButton(
                        onClick = { currentRoute = AppRoute.Post(null) },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("fab_post_listing")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = "نشر إعلان جديد"
                        )
                    }
                }
            },
            bottomBar = {
                if (!useRail && currentRoute is AppRoute.Tabs) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        MainTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.labelAr
                                    )
                                },
                                label = { Text(tab.labelAr) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                ),
                                modifier = Modifier.testTag(tab.tag)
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
                if (useRail && currentRoute is AppRoute.Tabs) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing)
                    ) {
                        Spacer(modifier = Modifier.weight(1f))
                        MainTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.labelAr
                                    )
                                },
                                label = { Text(tab.labelAr) },
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    when (val route = currentRoute) {
                        is AppRoute.Tabs -> when (currentTab) {
                            MainTab.EXPLORE -> ExploreScreen(
                                listingsState = filteredListings,
                                filterState = filterState,
                                favoriteIds = favoriteIds,
                                onSearchChange = viewModel::updateSearchQuery,
                                onSelectCategory = viewModel::selectCategory,
                                onSelectWilaya = viewModel::selectWilaya,
                                onSelectSort = viewModel::selectSort,
                                onClearFilters = viewModel::clearFilters,
                                onListingClick = { id -> currentRoute = AppRoute.Detail(id) },
                                onToggleFavorite = viewModel::toggleFavorite,
                                onOpenPostListing = { currentRoute = AppRoute.Post(null) }
                            )

                            MainTab.FAVORITES -> FavoritesScreen(
                                favoritesState = favoritesState,
                                onOpenListing = { id -> currentRoute = AppRoute.Detail(id) },
                                onRemoveFavorite = viewModel::removeFavorite,
                                onGoExplore = { currentTab = MainTab.EXPLORE }
                            )

                            MainTab.PROFILE -> ProfileScreen(
                                profileState = profileState,
                                myListingsState = myListingsState,
                                favoriteIds = favoriteIds,
                                onSaveProfile = viewModel::saveProfile,
                                onOpenListing = { id -> currentRoute = AppRoute.Detail(id) },
                                onToggleFavorite = viewModel::toggleFavorite,
                                onOpenPostListing = { currentRoute = AppRoute.Post(null) },
                                onSignOut = { signOutUser(credentialManager, scope) }
                            )
                        }

                        is AppRoute.Detail -> ListingDetailScreen(
                            listingId = route.listingId,
                            viewModel = viewModel,
                            favoriteIds = favoriteIds,
                            onBack = { currentRoute = AppRoute.Tabs },
                            onEditListing = { id -> currentRoute = AppRoute.Post(id) }
                        )

                        is AppRoute.Post -> PostListingScreen(
                            editingListingId = route.editingListingId,
                            viewModel = viewModel,
                            onDone = { id ->
                                currentRoute = if (id != null) AppRoute.Detail(id) else AppRoute.Tabs
                            },
                            onCancel = {
                                currentRoute = if (route.editingListingId != null) {
                                    AppRoute.Detail(route.editingListingId)
                                } else {
                                    AppRoute.Tabs
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}
