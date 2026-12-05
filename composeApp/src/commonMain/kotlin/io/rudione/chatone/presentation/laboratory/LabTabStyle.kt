package io.rudione.chatone.presentation.laboratory

import androidx.compose.ui.graphics.Color
import io.rudione.chatone.presentation.laboratory.badges.LabAmber
import io.rudione.chatone.presentation.laboratory.badges.LabCoral
import io.rudione.chatone.presentation.laboratory.badges.LabGold
import io.rudione.chatone.presentation.laboratory.badges.LabMint
import io.rudione.chatone.presentation.laboratory.badges.LabSky
import io.rudione.chatone.presentation.laboratory.badges.LabTeal

internal const val LAB_GLOW_PALETTE_SIZE = 4

internal fun LabTab.glowPalette(): List<Color> = when (this) {
    LabTab.OVERVIEW -> listOf(LabSky, LabTeal, LabMint, LabSky)
    LabTab.BADGES -> listOf(LabTeal, LabGold, LabMint, LabSky)
    LabTab.DOWNLOADS -> listOf(LabMint, LabSky, LabTeal, LabMint)
    LabTab.PROFILE -> listOf(LabCoral, LabAmber, LabGold, LabCoral)
    LabTab.EXPERIMENTS -> listOf(LabGold, LabCoral, LabSky, LabAmber)
}
