package io.rudione.chatone.util.system

import com.sun.jna.CallbackReference
import com.sun.jna.Pointer
import com.sun.jna.platform.win32.User32
import com.sun.jna.platform.win32.WinDef
import com.sun.jna.platform.win32.WinUser
import io.github.aakira.napier.Napier
import java.util.concurrent.ConcurrentHashMap

internal fun interface FrameHitTest {
    fun hitTest(lParam: WinDef.LPARAM): Int
}

internal object WindowsChildHitTest {

    private const val GWL_WNDPROC = -4
    private const val WM_NCHITTEST = 0x0084
    private const val WM_NCDESTROY = 0x0082
    private const val HTCLIENT = 1
    private const val HTTRANSPARENT = -1L

    private val forwarded = ConcurrentHashMap<Long, ChildProc>()

    fun forwardChildren(parentHwndValue: Long, frame: FrameHitTest, onClientHit: () -> Unit) {
        runCatching {
            val parent = WinDef.HWND(Pointer(parentHwndValue))
            User32.INSTANCE.EnumChildWindows(
                parent,
                { child, _ ->
                    forward(child, frame, onClientHit)
                    true
                },
                null
            )
        }.onFailure { e ->
            Napier.w("forwardChildren failed: ${e::class.simpleName}: ${e.message}", tag = "WindowsTitleBar")
        }
    }

    private fun forward(child: WinDef.HWND, frame: FrameHitTest, onClientHit: () -> Unit) {
        val childValue = Pointer.nativeValue(child.pointer)
        if (childValue == 0L || forwarded.containsKey(childValue)) return
        val user32 = User32.INSTANCE
        val original = Pointer(user32.GetWindowLongPtr(child, GWL_WNDPROC).toLong())
        val proc = ChildProc(childValue, frame, onClientHit, original)
        forwarded[childValue] = proc
        user32.SetWindowLongPtr(child, GWL_WNDPROC, CallbackReference.getFunctionPointer(proc))
    }

    private class ChildProc(
        private val childValue: Long,
        private val frame: FrameHitTest,
        private val onClientHit: () -> Unit,
        private val original: Pointer
    ) : WinUser.WindowProc {
        override fun callback(
            hwnd: WinDef.HWND,
            uMsg: Int,
            wParam: WinDef.WPARAM,
            lParam: WinDef.LPARAM
        ): WinDef.LRESULT = when (uMsg) {
            WM_NCHITTEST -> {
                if (frame.hitTest(lParam) != HTCLIENT) {
                    WinDef.LRESULT(HTTRANSPARENT)
                } else {
                    onClientHit()
                    User32.INSTANCE.CallWindowProc(original, hwnd, uMsg, wParam, lParam)
                }
            }

            WM_NCDESTROY -> {
                val result = User32.INSTANCE.CallWindowProc(original, hwnd, uMsg, wParam, lParam)
                forwarded.remove(childValue)
                result
            }

            else -> User32.INSTANCE.CallWindowProc(original, hwnd, uMsg, wParam, lParam)
        }
    }
}
