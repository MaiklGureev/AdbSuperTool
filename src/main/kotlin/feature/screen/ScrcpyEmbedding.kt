package ru.gureev.feature.screen

import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.ptr.IntByReference
import com.sun.jna.win32.StdCallLibrary
import com.sun.jna.win32.StdCallLibrary.StdCallCallback
import java.awt.Canvas
import java.util.concurrent.ConcurrentHashMap

internal object ScrcpyEmbedding {
    val isSupported: Boolean = System.getProperty("os.name").startsWith("Windows")

    private val user32 by lazy { Native.load("user32", User32::class.java) }
    private val sessions = ConcurrentHashMap<Long, Session>()

    fun attach(processId: Long, canvas: Canvas, width: Int, height: Int) {
        if (!isSupported || !canvas.isDisplayable || width <= 0 || height <= 0) return
        val window = sessions[processId]?.window ?: findWindow(processId) ?: return
        val host = Native.getComponentID(canvas)
        val session = sessions[processId] ?: run {
            val style = user32.GetWindowLongPtrW(window, GWL_STYLE)?.let(Pointer::nativeValue) ?: return
            Session(window, style).also { sessions[processId] = it }
        }
        if (session.host != host) {
            user32.SetWindowLongPtrW(window, GWL_STYLE, Pointer((session.originalStyle and WS_POPUP.inv()) or WS_CHILD))
            user32.SetParent(window, Pointer(host))
            session.host = host
        }
        user32.MoveWindow(window, 0, 0, width, height, true)
        user32.ShowWindow(window, SW_SHOW)
    }

    fun isAttached(processId: Long): Boolean {
        val session = sessions[processId] ?: return false
        return session.host != 0L && user32.IsWindow(session.window)
    }

    fun detach(processId: Long) {
        val session = sessions.remove(processId) ?: return
        if (!user32.IsWindow(session.window)) return
        user32.SetParent(session.window, null)
        user32.SetWindowLongPtrW(session.window, GWL_STYLE, Pointer(session.originalStyle))
        user32.SetWindowPos(
            session.window,
            null,
            120,
            100,
            480,
            840,
            SWP_NOZORDER or SWP_FRAMECHANGED or SWP_SHOWWINDOW,
        )
        user32.ShowWindow(session.window, SW_SHOW)
        user32.SetForegroundWindow(session.window)
    }

    private fun findWindow(processId: Long): Pointer? {
        var result: Pointer? = null
        user32.EnumWindows(object : EnumWindowsProc {
            override fun callback(window: Pointer, data: Pointer?): Boolean {
                val pid = IntByReference()
                user32.GetWindowThreadProcessId(window, pid)
                if (pid.value.toLong() == processId && user32.IsWindowVisible(window)) {
                    result = window
                    return false
                }
                return true
            }
        }, null)
        return result
    }

    private data class Session(val window: Pointer, val originalStyle: Long, var host: Long = 0)

    private interface EnumWindowsProc : StdCallCallback {
        fun callback(window: Pointer, data: Pointer?): Boolean
    }

    private interface User32 : StdCallLibrary {
        fun EnumWindows(callback: EnumWindowsProc, data: Pointer?): Boolean
        fun GetWindowThreadProcessId(window: Pointer, processId: IntByReference): Int
        fun IsWindowVisible(window: Pointer): Boolean
        fun IsWindow(window: Pointer): Boolean
        fun GetWindowLongPtrW(window: Pointer, index: Int): Pointer?
        fun SetWindowLongPtrW(window: Pointer, index: Int, value: Pointer): Pointer?
        fun SetParent(window: Pointer, parent: Pointer?): Pointer?
        fun MoveWindow(window: Pointer, x: Int, y: Int, width: Int, height: Int, repaint: Boolean): Boolean
        fun SetWindowPos(window: Pointer, after: Pointer?, x: Int, y: Int, width: Int, height: Int, flags: Int): Boolean
        fun ShowWindow(window: Pointer, command: Int): Boolean
        fun SetForegroundWindow(window: Pointer): Boolean
    }

    private const val GWL_STYLE = -16
    private const val WS_CHILD = 0x40000000L
    private const val WS_POPUP = 0x80000000L
    private const val SW_SHOW = 5
    private const val SWP_NOZORDER = 0x0004
    private const val SWP_FRAMECHANGED = 0x0020
    private const val SWP_SHOWWINDOW = 0x0040
}
