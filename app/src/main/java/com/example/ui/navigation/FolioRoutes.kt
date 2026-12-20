package com.example.ui.navigation

import android.net.Uri
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.ui.graphics.vector.ImageVector

enum class TopLevelDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    PHOTOS(
        route = FolioRoutes.PHOTOS,
        label = "Photos",
        selectedIcon = Icons.Filled.PhotoLibrary,
        unselectedIcon = Icons.Outlined.PhotoLibrary,
    ),
    ALBUMS(
        route = FolioRoutes.ALBUMS,
        label = "Albums",
        selectedIcon = Icons.Filled.Collections,
        unselectedIcon = Icons.Outlined.Collections,
    ),
    EDITOR(
        route = FolioRoutes.EDITOR,
        label = "Editor",
        selectedIcon = Icons.Filled.Tune,
        unselectedIcon = Icons.Outlined.Tune,
    ),
    TOOLS(
        route = FolioRoutes.TOOLS,
        label = "Tools",
        selectedIcon = Icons.Filled.Build,
        unselectedIcon = Icons.Outlined.Build,
    ),
    SETTINGS(
        route = FolioRoutes.SETTINGS,
        label = "Settings",
        selectedIcon = Icons.Filled.Settings,
        unselectedIcon = Icons.Outlined.Settings,
    ),
}

object FolioRoutes {
    const val PHOTOS = "photos"
    const val VIDEOS = "videos"
    const val ALBUMS = "albums"
    const val EDITOR = "editor"
    const val TOOLS = "tools"
    const val SETTINGS = "settings"

    const val ALBUM_DETAIL = "album_detail/{albumKey}"
    const val VIEWER = "viewer/{uriEncoded}/{scopeKey}"
    const val PHOTO_EDITOR = "photo_editor/{uriEncoded}"
    const val VIDEO_EDITOR = "video_editor/{uriEncoded}"

    const val VAULT = "vault"
    const val DUPLICATES = "duplicates"
    const val STORAGE = "storage"
    const val LARGE_FILES = "large_files"
    const val TRASH = "trash"

    fun albumDetail(albumKey: String): String = "album_detail/${Uri.encode(albumKey)}"
    fun viewer(uri: Uri, scopeKey: String = "all"): String =
        "viewer/${Uri.encode(uri.toString())}/${Uri.encode(scopeKey)}"
    fun photoEditor(uri: Uri): String = "photo_editor/${Uri.encode(uri.toString())}"
    fun videoEditor(uri: Uri): String = "video_editor/${Uri.encode(uri.toString())}"
}
