package com.example.desktop

import androidx.compose.runtime.Composable
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.unit.Density
import java.util.PriorityQueue
import java.util.concurrent.ConcurrentLinkedQueue
import javax.swing.SwingUtilities
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Delay
import kotlinx.coroutines.DisposableHandle
import kotlinx.coroutines.InternalCoroutinesApi
import org.jetbrains.skia.Image

/**
 * A scene whose work all happens on one thread, as in the app. Left to itself [ImageComposeScene] goes on
 * wherever something finished: what arrived from the disk or the network changed the scene while it was drawn or closed.
 * That thread is the one of the window system, because Compose itself puts late work there no matter who draws.
 * Time passes from frame to frame only, so it does not matter how slow the machine is.
 */
@OptIn(ExperimentalComposeUiApi::class)
class Stage(width: Int, height: Int, density: Density, content: @Composable () -> Unit) {
    private val clock = StageClock()
    val scene = onWindowThread { ImageComposeScene(width, height, density, clock, content) }
    val semanticsOwners get() = scene.semanticsOwners

    fun render(nanoTime: Long): Image = onWindowThread {
        clock.passTo(nanoTime / 1_000_000)
        scene.render(nanoTime).also { clock.passTo(nanoTime / 1_000_000) }
    }

    /** Lets time go by without painting. */
    fun passTo(nanoTime: Long) = onWindowThread { clock.passTo(nanoTime / 1_000_000) }

    fun sendPointerEvent(eventType: PointerEventType, position: Offset, timeMillis: Long, type: PointerType) = onWindowThread {
        scene.sendPointerEvent(eventType, position, timeMillis = timeMillis, type = type)
        Unit
    }

    /** A key of the keyboard, down and up. */
    @OptIn(InternalComposeUiApi::class)
    fun press(key: Key, shift: Boolean = false) = onWindowThread {
        listOf(KeyEventType.KeyDown, KeyEventType.KeyUp).forEach { scene.sendKeyEvent(KeyEvent(key = key, type = it, isShiftPressed = shift)) }
    }

    fun close() = onWindowThread { scene.close() }
}

private fun <T> onWindowThread(work: () -> T): T {
    if (SwingUtilities.isEventDispatchThread()) return work()
    var result: Result<T>? = null
    SwingUtilities.invokeAndWait { result = runCatching(work) }
    return result!!.getOrThrow()
}

@OptIn(InternalCoroutinesApi::class)
private class StageClock : CoroutineDispatcher(), Delay {
    private class Later(val at: Long, val order: Long, val run: () -> Unit)

    private var now = 0L
    private var order = 0L
    private val ready = ConcurrentLinkedQueue<Runnable>()
    private val later = PriorityQueue<Later>(compareBy<Later> { it.at }.thenBy { it.order })

    override fun dispatch(context: CoroutineContext, block: Runnable) {
        ready += block
    }

    override fun scheduleResumeAfterDelay(timeMillis: Long, continuation: CancellableContinuation<Unit>) {
        add(timeMillis) { with(continuation) { resumeUndispatched(Unit) } }
    }

    override fun invokeOnTimeout(timeMillis: Long, block: Runnable, context: CoroutineContext): DisposableHandle {
        val it = add(timeMillis) { block.run() }
        return DisposableHandle { synchronized(later) { later -= it } }
    }

    private fun add(timeMillis: Long, run: () -> Unit) = synchronized(later) { Later(now + timeMillis, order++, run).also { later += it } }

    fun passTo(time: Long) {
        synchronized(later) { now = time }
        repeat(100_000) {
            val next = ready.poll()
            if (next != null) next.run()
            else (synchronized(later) { if ((later.peek()?.at ?: Long.MAX_VALUE) <= now) later.poll() else null } ?: return).run()
        }
    }
}
