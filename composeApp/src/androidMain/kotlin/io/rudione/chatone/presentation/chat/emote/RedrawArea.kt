package io.rudione.chatone.presentation.chat.emote

import android.graphics.Canvas
import android.graphics.RenderNode
import android.graphics.drawable.Drawable
import android.os.Build
import androidx.annotation.RequiresApi

@RequiresApi(Build.VERSION_CODES.Q)
internal class RedrawArea(private val drawable: Drawable) {

    private val node = RenderNode("AnimatedEmote").apply { clipToBounds = true }

    fun draw(canvas: Canvas) {
        val bounds = drawable.bounds
        if (bounds.isEmpty) return
        node.setPosition(bounds)
        val recording = node.beginRecording(bounds.width(), bounds.height())
        try {
            drawable.draw(recording)
        } finally {
            node.endRecording()
        }
        canvas.drawRenderNode(node)
    }
}
