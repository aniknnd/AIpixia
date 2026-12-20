package com.example

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.features.gallery.GalleryViewModel
import com.example.ui.navigation.FolioAppShell
import com.example.ui.theme.FolioTheme

class MainActivity : FragmentActivity() {

    private lateinit var viewModel: GalleryViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        viewModel = ViewModelProvider(this)[GalleryViewModel::class.java]
        val adService = (application as FolioApplication).adService

        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            FolioTheme(themeMode = settings.themeMode) {
                FolioAppShell(
                    viewModel = viewModel,
                    adService = adService
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Re-check permissions & MediaStore when returning from Android settings
        viewModel.refreshPermissionAndLoad()
    }
}
