package com.example

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FolderSpecial
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.local.VaultItemEntity
import com.example.security.VaultLockState
import com.example.ui.AuthViewModel
import com.example.ui.VaultViewModel
import com.example.ui.screens.AlbumDetailScreen
import com.example.ui.screens.AlbumsScreen
import com.example.ui.screens.BiometricSetupScreen
import com.example.ui.screens.ConfirmPinScreen
import com.example.ui.screens.CreatePinScreen
import com.example.ui.screens.EncryptedNotesScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.PhotoViewerScreen
import com.example.ui.screens.PinRecoveryScreen
import com.example.ui.screens.PrivatePhotosScreen
import com.example.ui.screens.PrivateVideosScreen
import com.example.ui.screens.RecoverySetupScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.VaultUnlockScreen
import com.example.ui.screens.VideoPlayerScreen
import com.example.ui.screens.WelcomeScreen
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.GoldWash
import com.example.ui.theme.IvoryText
import com.example.ui.theme.LiquidGold
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.PlatinumMuted
import com.example.ui.theme.ShadowVaultTheme

private object Routes {
    const val WELCOME = "welcome"
    const val CREATE_PIN = "create_pin"
    const val CONFIRM_PIN = "confirm_pin"
    const val RECOVERY_SETUP = "recovery_setup"
    const val BIOMETRIC_SETUP = "biometric_setup"
    const val UNLOCK = "unlock"
    const val PIN_RECOVERY = "pin_recovery"

    const val HOME = "home"
    const val PHOTOS = "photos"
    const val VIDEOS = "videos"
    const val ALBUMS = "albums"
    const val NOTES = "notes"
    const val SETTINGS = "settings"
    const val ALBUM_DETAIL = "album_detail/{albumId}"
    const val PHOTO_VIEWER = "photo_viewer/{itemId}"
    const val VIDEO_PLAYER = "video_player/{itemId}"
}

private data class VaultNavItem(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val testTag: String
)

class MainActivity : FragmentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as ShadowVaultApp
        val authFactory = AuthViewModel.Factory(app.authManager, app.sessionManager, app.vaultRepository)
        val vaultFactory = VaultViewModel.Factory(
            vaultRepository = app.vaultRepository,
            authManager = app.authManager,
            cryptoVaultManager = app.cryptoVaultManager,
            sessionManager = app.sessionManager
        )

        setContent {
            ShadowVaultTheme {
                val lockState by app.sessionManager.lockState.collectAsStateWithLifecycle()
                val authViewModel: AuthViewModel = viewModel(factory = authFactory)
                val vaultViewModel: VaultViewModel = viewModel(factory = vaultFactory)
                val securitySettings by vaultViewModel.securitySettings.collectAsStateWithLifecycle()

                LaunchedEffect(securitySettings.screenCaptureBlocked) {
                    if (securitySettings.screenCaptureBlocked) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    }
                }

                ShadowVaultRoot(
                    lockState = lockState,
                    activity = this@MainActivity,
                    authViewModel = authViewModel,
                    vaultViewModel = vaultViewModel,
                    app = app
                )
            }
        }
    }
}

@Composable
private fun ShadowVaultRoot(
    lockState: VaultLockState,
    activity: FragmentActivity,
    authViewModel: AuthViewModel,
    vaultViewModel: VaultViewModel,
    app: ShadowVaultApp
) {
    when (lockState) {
        VaultLockState.LOADING -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianVoid),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = ChampagneGold)
            }
        }

        VaultLockState.NEEDS_ONBOARDING -> {
            val navController = rememberNavController()
            NavHost(navController = navController, startDestination = Routes.WELCOME) {
                composable(Routes.WELCOME) {
                    WelcomeScreen(
                        onGetStarted = { navController.navigate(Routes.CREATE_PIN) }
                    )
                }
                composable(Routes.CREATE_PIN) {
                    CreatePinScreen(
                        authViewModel = authViewModel,
                        onPinCreated = { navController.navigate(Routes.CONFIRM_PIN) },
                        onBack = { navController.popBackStack() }
                    )
                }
                composable(Routes.CONFIRM_PIN) {
                    ConfirmPinScreen(
                        authViewModel = authViewModel,
                        onPinConfirmed = { navController.navigate(Routes.RECOVERY_SETUP) },
                        onBack = { navController.popBackStack() }
                    )
                }
                composable(Routes.RECOVERY_SETUP) {
                    RecoverySetupScreen(
                        authViewModel = authViewModel,
                        onRecoverySaved = { navController.navigate(Routes.BIOMETRIC_SETUP) },
                        onBack = { navController.popBackStack() }
                    )
                }
                composable(Routes.BIOMETRIC_SETUP) {
                    BiometricSetupScreen(
                        authViewModel = authViewModel,
                        activity = activity,
                        onComplete = { authViewModel.finishOnboardingAndUnlock() }
                    )
                }
            }
        }

        VaultLockState.LOCKED -> {
            val navController = rememberNavController()
            NavHost(navController = navController, startDestination = Routes.UNLOCK) {
                composable(Routes.UNLOCK) {
                    VaultUnlockScreen(
                        authViewModel = authViewModel,
                        activity = activity,
                        onForgotPin = { navController.navigate(Routes.PIN_RECOVERY) }
                    )
                }
                composable(Routes.PIN_RECOVERY) {
                    PinRecoveryScreen(
                        authViewModel = authViewModel,
                        onRecovered = { /* Session unlocks automatically */ },
                        onBack = { navController.popBackStack() }
                    )
                }
            }
        }

        VaultLockState.UNLOCKED -> {
            UnlockedVaultScaffold(
                activity = activity,
                vaultViewModel = vaultViewModel,
                app = app
            )
        }
    }
}

@Composable
private fun UnlockedVaultScaffold(
    activity: FragmentActivity,
    vaultViewModel: VaultViewModel,
    app: ShadowVaultApp
) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val snackbarHostState = remember { SnackbarHostState() }
    val statusMessage by vaultViewModel.statusMessage.collectAsStateWithLifecycle()

    var pendingSafRestore by remember { mutableStateOf<Pair<VaultItemEntity, Boolean>?>(null) }
    val safCreateDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        vaultViewModel.setSystemPickerActive(false)
        val pending = pendingSafRestore
        pendingSafRestore = null
        if (uri != null && pending != null) {
            vaultViewModel.restoreItemToUri(pending.first.id, uri, pending.second)
        }
    }

    val requestSafRestore: (VaultItemEntity, Boolean) -> Unit = { item, deleteFromVault ->
        pendingSafRestore = item to deleteFromVault
        vaultViewModel.setSystemPickerActive(true)
        safCreateDocLauncher.launch(item.displayName)
    }

    LaunchedEffect(statusMessage) {
        statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            vaultViewModel.clearStatusMessage()
        }
    }

    val navItems = remember {
        listOf(
            VaultNavItem(Routes.HOME, "Vault", Icons.Filled.Home, "nav_home"),
            VaultNavItem(Routes.PHOTOS, "Photos", Icons.Filled.PhotoLibrary, "nav_photos"),
            VaultNavItem(Routes.VIDEOS, "Videos", Icons.Filled.VideoLibrary, "nav_videos"),
            VaultNavItem(Routes.ALBUMS, "Albums", Icons.Filled.FolderSpecial, "nav_albums"),
            VaultNavItem(Routes.SETTINGS, "Settings", Icons.Filled.Settings, "nav_settings")
        )
    }

    val showChrome = currentRoute in navItems.map { it.route }

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(Routes.HOME) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid)
    ) {
        val useRail = maxWidth >= 600.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (showChrome && useRail) {
                NavigationRail(
                    containerColor = ObsidianSurface,
                    contentColor = IvoryText
                ) {
                    navItems.forEach { item ->
                        val selected = currentRoute == item.route
                        NavigationRailItem(
                            selected = selected,
                            onClick = { navigateTopLevel(item.route) },
                            icon = { Icon(item.icon, contentDescription = item.label) },
                            label = { Text(item.label, style = MaterialTheme.typography.labelSmall) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = LiquidGold,
                                selectedTextColor = LiquidGold,
                                indicatorColor = GoldWash,
                                unselectedIconColor = PlatinumMuted,
                                unselectedTextColor = PlatinumMuted
                            ),
                            modifier = Modifier.testTag(item.testTag)
                        )
                    }
                }
            }

            Scaffold(
                containerColor = ObsidianVoid,
                snackbarHost = {
                    SnackbarHost(snackbarHostState) { data ->
                        Snackbar(
                            snackbarData = data,
                            containerColor = ObsidianSurface,
                            contentColor = IvoryText,
                            actionColor = LiquidGold
                        )
                    }
                },
                bottomBar = {
                    if (showChrome && !useRail) {
                        NavigationBar(
                            containerColor = ObsidianSurface,
                            tonalElevation = 0.dp
                        ) {
                            navItems.forEach { item ->
                                val selected = currentRoute == item.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTopLevel(item.route) },
                                    icon = { Icon(item.icon, contentDescription = item.label) },
                                    label = { Text(item.label, style = MaterialTheme.typography.labelSmall) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = LiquidGold,
                                        selectedTextColor = LiquidGold,
                                        indicatorColor = GoldWash,
                                        unselectedIconColor = PlatinumMuted,
                                        unselectedTextColor = PlatinumMuted
                                    ),
                                    modifier = Modifier.testTag(item.testTag)
                                )
                            }
                        }
                    }
                },
                modifier = Modifier.weight(1f)
            ) { innerPadding ->
                NavHost(
                    navController = navController,
                    startDestination = Routes.HOME,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    composable(Routes.HOME) {
                        HomeScreen(
                            vaultViewModel = vaultViewModel,
                            onOpenPhotos = { navigateTopLevel(Routes.PHOTOS) },
                            onOpenVideos = { navigateTopLevel(Routes.VIDEOS) },
                            onOpenAlbums = { navigateTopLevel(Routes.ALBUMS) },
                            onOpenNotes = { navController.navigate(Routes.NOTES) },
                            onOpenSettings = { navigateTopLevel(Routes.SETTINGS) },
                            onOpenPhotoViewer = { id -> navController.navigate("photo_viewer/$id") },
                            onOpenVideoPlayer = { id -> navController.navigate("video_player/$id") }
                        )
                    }
                    composable(Routes.NOTES) {
                        EncryptedNotesScreen(
                            vaultViewModel = vaultViewModel,
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable(Routes.PHOTOS) {
                        PrivatePhotosScreen(
                            vaultViewModel = vaultViewModel,
                            onOpenPhotoViewer = { id -> navController.navigate("photo_viewer/$id") },
                            onRequestSafRestore = requestSafRestore
                        )
                    }
                    composable(Routes.VIDEOS) {
                        PrivateVideosScreen(
                            vaultViewModel = vaultViewModel,
                            onOpenVideoPlayer = { id -> navController.navigate("video_player/$id") },
                            onRequestSafRestore = requestSafRestore
                        )
                    }
                    composable(Routes.ALBUMS) {
                        AlbumsScreen(
                            vaultViewModel = vaultViewModel,
                            onOpenAlbumDetail = { albumId -> navController.navigate("album_detail/$albumId") }
                        )
                    }
                    composable(Routes.SETTINGS) {
                        SettingsScreen(
                            vaultViewModel = vaultViewModel,
                            activity = activity
                        )
                    }
                    composable(
                        route = Routes.ALBUM_DETAIL,
                        arguments = listOf(navArgument("albumId") { type = NavType.StringType })
                    ) { backStack ->
                        val albumId = backStack.arguments?.getString("albumId").orEmpty()
                        AlbumDetailScreen(
                            albumId = albumId,
                            vaultViewModel = vaultViewModel,
                            onBack = { navController.popBackStack() },
                            onOpenPhotoViewer = { id -> navController.navigate("photo_viewer/$id") },
                            onOpenVideoPlayer = { id -> navController.navigate("video_player/$id") }
                        )
                    }
                    composable(
                        route = Routes.PHOTO_VIEWER,
                        arguments = listOf(navArgument("itemId") { type = NavType.StringType })
                    ) { backStack ->
                        val itemId = backStack.arguments?.getString("itemId").orEmpty()
                        PhotoViewerScreen(
                            initialItemId = itemId,
                            vaultViewModel = vaultViewModel,
                            onBack = { navController.popBackStack() },
                            onRequestSafRestore = requestSafRestore
                        )
                    }
                    composable(
                        route = Routes.VIDEO_PLAYER,
                        arguments = listOf(navArgument("itemId") { type = NavType.StringType })
                    ) { backStack ->
                        val itemId = backStack.arguments?.getString("itemId").orEmpty()
                        VideoPlayerScreen(
                            itemId = itemId,
                            vaultViewModel = vaultViewModel,
                            cryptoVaultManager = app.cryptoVaultManager,
                            onBack = { navController.popBackStack() },
                            onRequestSafRestore = requestSafRestore
                        )
                    }
                }
            }
        }
    }
}
