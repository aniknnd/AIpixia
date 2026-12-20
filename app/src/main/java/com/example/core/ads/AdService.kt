package com.example.core.ads

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Clean monetization abstraction layer.
 *
 * Strict Folio UX policy:
 * - Zero ads over photos or videos
 * - Zero ads inside Photo Editor, Video Editor, Media Viewer, or during export
 * - App operates seamlessly offline with NoOpAdService when no ad SDK is configured
 *
 * Replace [NoOpAdService] with an AdMob/mediation implementation before release,
 * injecting test/production ad unit IDs via BuildConfig/Secrets rather than hardcoding.
 */
enum class AdPlacement {
    GALLERY_FOOTER,
    ALBUMS_FOOTER,
    TOOLS_FOOTER,
}

interface AdService {
    val isEnabled: Boolean
    val isConfigured: Boolean
    fun canShowInterstitial(): Boolean
    fun onNavigationBoundaryReached()
    fun loadBanner(placement: AdPlacement): Boolean
}

class NoOpAdService : AdService {
    override val isEnabled: Boolean = false
    override val isConfigured: Boolean = false
    override fun canShowInterstitial(): Boolean = false
    override fun onNavigationBoundaryReached() = Unit
    override fun loadBanner(placement: AdPlacement): Boolean = false
}

/**
 * Reserved composable hook for non-editor banner placements.
 * Renders nothing while [AdService.isEnabled] is false so no fake ads appear.
 */
@Composable
fun AdBannerSlot(
    adService: AdService,
    placement: AdPlacement,
    modifier: Modifier = Modifier,
) {
    if (!adService.isEnabled || !adService.loadBanner(placement)) return
    // Production ad SDK banner view plugs in here, explicitly separated from gallery content.
    androidx.compose.foundation.layout.Box(modifier = modifier.fillMaxWidth())
}
