package io.rudione.chatone.presentation.components.platform

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp
import io.rudione.chatone.domain.model.PlatformId

internal object PlatformGlyphs {

    val Twitch: ImageVector by lazy {
        glyph("platform.twitch") {
            moveTo(5f, 2.5f)
            lineTo(21f, 2.5f)
            lineTo(21f, 13.5f)
            lineTo(16.5f, 18f)
            lineTo(12.5f, 18f)
            lineTo(9.5f, 21f)
            lineTo(9.5f, 18f)
            lineTo(3.5f, 18f)
            lineTo(3.5f, 6f)
            close()
            moveTo(11f, 7f)
            lineTo(11f, 12.5f)
            lineTo(13f, 12.5f)
            lineTo(13f, 7f)
            close()
            moveTo(15.5f, 7f)
            lineTo(15.5f, 12.5f)
            lineTo(17.5f, 12.5f)
            lineTo(17.5f, 7f)
            close()
        }
    }

    val Kick: ImageVector by lazy {
        glyph("platform.kick") {
            moveTo(4f, 3f)
            lineTo(9.5f, 3f)
            lineTo(9.5f, 8.5f)
            lineTo(12f, 8.5f)
            lineTo(12f, 6f)
            lineTo(14.5f, 6f)
            lineTo(14.5f, 3f)
            lineTo(20f, 3f)
            lineTo(20f, 8.5f)
            lineTo(17.5f, 8.5f)
            lineTo(17.5f, 11f)
            lineTo(15f, 11f)
            lineTo(15f, 13f)
            lineTo(17.5f, 13f)
            lineTo(17.5f, 15.5f)
            lineTo(20f, 15.5f)
            lineTo(20f, 21f)
            lineTo(14.5f, 21f)
            lineTo(14.5f, 18f)
            lineTo(12f, 18f)
            lineTo(12f, 15.5f)
            lineTo(9.5f, 15.5f)
            lineTo(9.5f, 21f)
            lineTo(4f, 21f)
            close()
        }
    }

    val YouTube: ImageVector by lazy {
        glyph("platform.youtube") {
            moveTo(6f, 5f)
            lineTo(18f, 5f)
            curveTo(20.2f, 5f, 22f, 6.8f, 22f, 9f)
            lineTo(22f, 15f)
            curveTo(22f, 17.2f, 20.2f, 19f, 18f, 19f)
            lineTo(6f, 19f)
            curveTo(3.8f, 19f, 2f, 17.2f, 2f, 15f)
            lineTo(2f, 9f)
            curveTo(2f, 6.8f, 3.8f, 5f, 6f, 5f)
            close()
            moveTo(10f, 8.8f)
            lineTo(10f, 15.2f)
            lineTo(15.5f, 12f)
            close()
        }
    }

    val TikTok: ImageVector by lazy {
        glyph("platform.tiktok") {
            moveTo(13.5f, 2.5f)
            lineTo(16.6f, 2.5f)
            curveTo(16.9f, 4.7f, 18.4f, 6.2f, 20.5f, 6.4f)
            lineTo(20.5f, 9.5f)
            curveTo(19.1f, 9.5f, 17.7f, 9.1f, 16.6f, 8.3f)
            lineTo(16.6f, 15.2f)
            curveTo(16.6f, 18.7f, 13.8f, 21.5f, 10.3f, 21.5f)
            curveTo(6.8f, 21.5f, 4f, 18.7f, 4f, 15.2f)
            curveTo(4f, 11.7f, 6.8f, 8.9f, 10.3f, 8.9f)
            lineTo(10.3f, 12.1f)
            curveTo(8.6f, 12.1f, 7.2f, 13.5f, 7.2f, 15.2f)
            curveTo(7.2f, 16.9f, 8.6f, 18.3f, 10.3f, 18.3f)
            curveTo(12f, 18.3f, 13.5f, 16.9f, 13.5f, 15.2f)
            close()
        }
    }

    fun of(platform: PlatformId): ImageVector? = when (platform) {
        PlatformId.Twitch -> Twitch
        PlatformId.Kick -> Kick
        PlatformId.YouTube -> YouTube
        PlatformId.TikTok -> TikTok
        else -> null
    }

    private fun glyph(name: String, body: PathBuilder.() -> Unit): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).path(fill = SolidColor(Color.Black), pathFillType = PathFillType.EvenOdd, pathBuilder = body).build()
}
