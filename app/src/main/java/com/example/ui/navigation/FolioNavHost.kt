package com.example.ui.navigation

import android.net.Uri
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.core.ads.AdService
import com.example.features.albums.AlbumDetailScreen
import com.example.features.albums.AlbumsScreen
import com.example.features.editor_hub.EditorHubScreen
import com.example.features.gallery.GalleryViewModel
import com.example.features.gallery.PhotosScreen
import com.example.features.gallery.VideosScreen
import com.example.features.photo_editor.PhotoEditorScreen
import com.example.features.settings.SettingsScreen
import com.example.features.tools.DuplicateFinderScreen
import com.example.features.tools.LargeFilesScreen
import com.example.features.tools.StorageAnalyzerScreen
import com.example.features.tools.ToolsScreen
import com.example.features.tools.TrashScreen
import com.example.features.tools.VaultScreen
import com.example.features.video_editor.VideoEditorScreen
import com.example.features.viewer.MediaViewerScreen
import com.example.ui.components.PrismAuroraBackground
import com.example.ui.components.PrismGradients
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.PrismAqua
import com.example.ui.theme.PrismCoral
import com.example.ui.theme.PrismSky
import com.example.ui.theme.PrismTangerine
import com.example.ui.theme.PrismViolet

@Composable
fun FolioAppShell(
    viewModel: GalleryViewModel,
    adService: AdService,
) {
    val navController = rememberNavController()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val initialSettings by viewModel.initialSettings.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    val loadedSettings = initialSettings ?: return
    val startRoute = remember(loadedSettings.defaultTab) { loadedSettings.defaultTab.route }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val topLevelRoutes = remember { TopLevelDestination.entries.map { it.route }.toSet() }
    val showChrome = currentRoute in topLevelRoutes

    LaunchedEffect(uiState.message) {
        val msg = uiState.message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.consumeMessage()
    }

    fun navigateTopLevel(dest: TopLevelDestination) {
        adService.onNavigationBoundaryReached()
        navController.navigate(dest.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        PrismAuroraBackground {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = Color.Transparent,
                snackbarHost = {
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier.padding(bottom = if (showChrome && !useRail) 84.dp else 0.dp)
                    )
                },
            ) { innerPadding ->
                Box(modifier = Modifier.fillMaxSize()) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        if (showChrome && useRail) {
                            NavigationRail(
                                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                                modifier = Modifier
                                    .windowInsetsPadding(WindowInsets.statusBars)
                                    .windowInsetsPadding(WindowInsets.navigationBars)
                            ) {
                                TopLevelDestination.entries.forEach { dest ->
                                    val selected = currentRoute == dest.route
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { navigateTopLevel(dest) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = dest.label
                                            )
                                        },
                                        label = { Text(dest.label) }
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                                .then(
                                    if (showChrome) Modifier.windowInsetsPadding(WindowInsets.statusBars)
                                    else Modifier
                                )
                        ) {
                            NavHost(
                                navController = navController,
                                startDestination = startRoute,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                composable(FolioRoutes.PHOTOS) {
                                    PhotosScreen(
                                        uiState = uiState,
                                        viewModel = viewModel,
                                        adService = adService,
                                        onOpenViewer = { uri, scope ->
                                            navController.navigate(FolioRoutes.viewer(uri, scope))
                                        },
                                        onOpenVideos = {
                                            navController.navigate(FolioRoutes.VIDEOS)
                                        }
                                    )
                                }

                                composable(FolioRoutes.VIDEOS) {
                                    VideosScreen(
                                        uiState = uiState,
                                        viewModel = viewModel,
                                        onBack = { navController.popBackStack() },
                                        onOpenViewer = { uri, scope ->
                                            navController.navigate(FolioRoutes.viewer(uri, scope))
                                        },
                                        onEditVideo = { uri ->
                                            navController.navigate(FolioRoutes.videoEditor(uri))
                                        }
                                    )
                                }

                                composable(FolioRoutes.ALBUMS) {
                                    AlbumsScreen(
                                        uiState = uiState,
                                        viewModel = viewModel,
                                        adService = adService,
                                        onOpenAlbum = { albumKey ->
                                            navController.navigate(FolioRoutes.albumDetail(albumKey))
                                        }
                                    )
                                }

                                composable(
                                    route = FolioRoutes.ALBUM_DETAIL,
                                    arguments = listOf(navArgument("albumKey") { type = NavType.StringType })
                                ) { entry ->
                                    val key = Uri.decode(entry.arguments?.getString("albumKey") ?: "")
                                    AlbumDetailScreen(
                                        albumKey = key,
                                        uiState = uiState,
                                        viewModel = viewModel,
                                        onBack = { navController.popBackStack() },
                                        onOpenViewer = { uri, scope ->
                                            navController.navigate(FolioRoutes.viewer(uri, scope))
                                        }
                                    )
                                }

                                composable(FolioRoutes.EDITOR) {
                                    EditorHubScreen(
                                        uiState = uiState,
                                        viewModel = viewModel,
                                        onEditPhoto = { uri ->
                                            navController.navigate(FolioRoutes.photoEditor(uri))
                                        },
                                        onEditVideo = { uri ->
                                            navController.navigate(FolioRoutes.videoEditor(uri))
                                        }
                                    )
                                }

                                composable(FolioRoutes.TOOLS) {
                                    ToolsScreen(
                                        uiState = uiState,
                                        adService = adService,
                                        onOpenVault = { navController.navigate(FolioRoutes.VAULT) },
                                        onOpenDuplicates = { navController.navigate(FolioRoutes.DUPLICATES) },
                                        onOpenStorage = { navController.navigate(FolioRoutes.STORAGE) },
                                        onOpenLargeFiles = { navController.navigate(FolioRoutes.LARGE_FILES) },
                                        onOpenScreenshots = {
                                            navController.navigate(FolioRoutes.albumDetail("smart:screenshots"))
                                        },
                                        onOpenTrash = { navController.navigate(FolioRoutes.TRASH) },
                                    )
                                }

                                composable(FolioRoutes.SETTINGS) {
                                    SettingsScreen(
                                        uiState = uiState,
                                        viewModel = viewModel,
                                        onOpenVault = { navController.navigate(FolioRoutes.VAULT) },
                                        onOpenStorage = { navController.navigate(FolioRoutes.STORAGE) },
                                    )
                                }

                                composable(
                                    route = FolioRoutes.VIEWER,
                                    arguments = listOf(
                                        navArgument("uriEncoded") { type = NavType.StringType },
                                        navArgument("scopeKey") { type = NavType.StringType },
                                    )
                                ) { entry ->
                                    val uriStr = Uri.decode(entry.arguments?.getString("uriEncoded") ?: "")
                                    val scope = Uri.decode(entry.arguments?.getString("scopeKey") ?: "all")
                                    MediaViewerScreen(
                                        initialUri = Uri.parse(uriStr),
                                        scopeKey = scope,
                                        uiState = uiState,
                                        viewModel = viewModel,
                                        onBack = { navController.popBackStack() },
                                        onEditPhoto = { uri -> navController.navigate(FolioRoutes.photoEditor(uri)) },
                                        onEditVideo = { uri -> navController.navigate(FolioRoutes.videoEditor(uri)) },
                                    )
                                }

                                composable(
                                    route = FolioRoutes.PHOTO_EDITOR,
                                    arguments = listOf(navArgument("uriEncoded") { type = NavType.StringType })
                                ) { entry ->
                                    val uriStr = Uri.decode(entry.arguments?.getString("uriEncoded") ?: "")
                                    PhotoEditorScreen(
                                        sourceUri = Uri.parse(uriStr),
                                        viewModel = viewModel,
                                        onBack = { navController.popBackStack() },
                                    )
                                }

                                composable(
                                    route = FolioRoutes.VIDEO_EDITOR,
                                    arguments = listOf(navArgument("uriEncoded") { type = NavType.StringType })
                                ) { entry ->
                                    val uriStr = Uri.decode(entry.arguments?.getString("uriEncoded") ?: "")
                                    VideoEditorScreen(
                                        sourceUri = Uri.parse(uriStr),
                                        viewModel = viewModel,
                                        onBack = { navController.popBackStack() },
                                    )
                                }

                                composable(FolioRoutes.VAULT) {
                                    VaultScreen(
                                        uiState = uiState,
                                        viewModel = viewModel,
                                        onBack = { navController.popBackStack() }
                                    )
                                }

                                composable(FolioRoutes.DUPLICATES) {
                                    DuplicateFinderScreen(
                                        uiState = uiState,
                                        viewModel = viewModel,
                                        onBack = { navController.popBackStack() }
                                    )
                                }

                                composable(FolioRoutes.STORAGE) {
                                    StorageAnalyzerScreen(
                                        uiState = uiState,
                                        onBack = { navController.popBackStack() },
                                        onOpenViewer = { uri, scope ->
                                            navController.navigate(FolioRoutes.viewer(uri, scope))
                                        }
                                    )
                                }

                                composable(FolioRoutes.LARGE_FILES) {
                                    LargeFilesScreen(
                                        uiState = uiState,
                                        onBack = { navController.popBackStack() },
                                        onOpenViewer = { uri, scope ->
                                            navController.navigate(FolioRoutes.viewer(uri, scope))
                                        }
                                    )
                                }

                                composable(FolioRoutes.TRASH) {
                                    TrashScreen(
                                        uiState = uiState,
                                        viewModel = viewModel,
                                        onBack = { navController.popBackStack() }
                                    )
                                }
                            }
                        }
                    }

                    // Signature Floating Prism Capsule Dock
                    if (showChrome && !useRail) {
                        FloatingPrismDock(
                            currentRoute = currentRoute,
                            onSelect = { navigateTopLevel(it) },
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .windowInsetsPadding(WindowInsets.navigationBars)
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FloatingPrismDock(
    currentRoute: String?,
    onSelect: (TopLevelDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = LocalIsDarkTheme.current
    val dockShape = RoundedCornerShape(30.dp)
    val dockBg = if (isDark) Color(0xEC18132E) else Color(0xF5FFFFFF)
    val borderBrush = if (isDark) {
        Brush.horizontalGradient(
            listOf(
                PrismCoral.copy(alpha = 0.42f),
                PrismViolet.copy(alpha = 0.42f),
                PrismAqua.copy(alpha = 0.42f),
            )
        )
    } else {
        Brush.horizontalGradient(
            listOf(
                PrismCoral.copy(alpha = 0.28f),
                PrismViolet.copy(alpha = 0.28f),
                PrismAqua.copy(alpha = 0.28f),
            )
        )
    }

    Row(
        modifier = modifier
            .widthIn(max = 460.dp)
            .fillMaxWidth()
            .shadow(
                elevation = 18.dp,
                shape = dockShape,
                ambientColor = PrismViolet.copy(alpha = 0.35f),
                spotColor = PrismCoral.copy(alpha = 0.30f),
            )
            .clip(dockShape)
            .background(dockBg)
            .border(1.2.dp, borderBrush, dockShape)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        TopLevelDestination.entries.forEach { dest ->
            val selected = currentRoute == dest.route
            val tabBrush = when (dest) {
                TopLevelDestination.PHOTOS -> PrismGradients.sunsetCoral
                TopLevelDestination.ALBUMS -> PrismGradients.velvetViolet
                TopLevelDestination.EDITOR -> PrismGradients.aquaPulse
                TopLevelDestination.TOOLS -> PrismGradients.solarGold
                TopLevelDestination.SETTINGS -> PrismGradients.electricSky
            }
            val inactiveTint by animateColorAsState(
                targetValue = if (isDark) Color(0xFFB3A9D1) else Color(0xFF6B5F88),
                animationSpec = spring(),
                label = "dock_tint"
            )
            val interaction = remember { MutableInteractionSource() }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .then(if (selected) Modifier.background(tabBrush) else Modifier)
                    .clickable(
                        interactionSource = interaction,
                        indication = null,
                        onClick = { onSelect(dest) }
                    )
                    .testTag("nav_${dest.route}"),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                        contentDescription = dest.label,
                        tint = if (selected) Color.White else inactiveTint,
                        modifier = Modifier.size(21.dp)
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = dest.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) Color.White else inactiveTint,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
