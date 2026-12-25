package com.example.optimize

import android.content.Context
import android.os.Process
import androidx.profileinstaller.ProfileVerifier
import com.example.BuildConfig
import com.example.service.ShizukuManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/** Whether the app runs as machine code. Only what Android itself has confirmed counts as [DONE]. */
enum class OptimizeState { UNKNOWN, RUNNING, WAITING_FOR_ANDROID, DONE, FAILED }

/** What has been done for one installed build. */
data class OptimizeRecord(val install: String = "", val attempts: Int = 0, val restarted: Boolean = false) {
    fun forInstall(now: String): OptimizeRecord = if (install == now) this else OptimizeRecord(install = now)
}

/** Everything that has to be over before the app may start anew. */
data class RestartConditions(
    val typing: Boolean = false,
    val somethingOpen: Boolean = false,
    val busy: Boolean = false,
    val unsaved: Boolean = false,
    val travelling: Boolean = false,
    val serving: Boolean = false,
    val millisSinceTouch: Long = Long.MAX_VALUE
) {
    val mayRestart: Boolean
        get() = !typing && !somethingOpen && !busy && !unsaved && !travelling && !serving && millisSinceTouch >= QUIET_MS

    companion object {
        const val QUIET_MS = 4_000L
    }
}

object OptimizeRules {
    const val MAX_ATTEMPTS = 2

    /** Every method is compiled, as opposed to only those a profile names. */
    fun isFullyCompiled(status: String): Boolean = status.trim().lowercase() in setOf("speed", "everything")

    fun shouldCompile(status: String, record: OptimizeRecord): Boolean = !isFullyCompiled(status) && record.attempts < MAX_ATTEMPTS

    /** Machine code is only picked up by a new process, once for each installed build and never after a failure. */
    fun shouldRestart(statusBefore: String, statusAfter: String, record: OptimizeRecord): Boolean =
        !isFullyCompiled(statusBefore) && isFullyCompiled(statusAfter) && !record.restarted
}

/** Has Android translate the whole app into machine code, as soon as nobody is waiting for the app. */
object AppOptimizer {
    private val _state = MutableStateFlow(OptimizeState.UNKNOWN)
    val state: StateFlow<OptimizeState> = _state.asStateFlow()

    private val _restartWanted = MutableStateFlow(false)
    val restartWanted: StateFlow<Boolean> = _restartWanted.asStateFlow()

    private val oneAtATime = Mutex()

    private fun store(context: Context) = context.getSharedPreferences("app_optimizer", Context.MODE_PRIVATE)

    private fun installId(context: Context): String {
        val at = runCatching { context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime }.getOrDefault(0L)
        return "${BuildConfig.VERSION_CODE}@$at"
    }

    private fun load(context: Context): OptimizeRecord = store(context).let {
        OptimizeRecord(it.getString("install", "").orEmpty(), it.getInt("attempts", 0), it.getBoolean("restarted", false))
    }.forInstall(installId(context))

    private fun save(context: Context, record: OptimizeRecord): Boolean = store(context).edit()
        .putString("install", record.install).putInt("attempts", record.attempts).putBoolean("restarted", record.restarted)
        .commit()

    /** [byHand] tries again even where trying on its own has been given up. */
    suspend fun run(context: Context, byHand: Boolean = false): OptimizeState = withContext(Dispatchers.IO) {
        oneAtATime.withLock {
            if (!ShizukuManager.isConnected()) {
                _state.value = statusFromAndroid(context)
                return@withLock _state.value
            }
            val before = ShizukuManager.compiledStatus(context).getOrNull()
            if (before == null) {
                _state.value = statusFromAndroid(context)
                return@withLock _state.value
            }
            val record = load(context)
            if (OptimizeRules.isFullyCompiled(before)) {
                _state.value = OptimizeState.DONE
                return@withLock OptimizeState.DONE
            }
            if (!byHand && !OptimizeRules.shouldCompile(before, record)) {
                _state.value = OptimizeState.FAILED
                return@withLock OptimizeState.FAILED
            }
            _state.value = OptimizeState.RUNNING
            save(context, record.copy(attempts = record.attempts + 1))
            val after = ShizukuManager.compileEverything(context).getOrNull().orEmpty()
            _state.value = if (OptimizeRules.isFullyCompiled(after)) OptimizeState.DONE else OptimizeState.FAILED
            if (OptimizeRules.shouldRestart(before, after, record)) _restartWanted.value = true
            _state.value
        }
    }

    /** Without Shizuku, Android decides by itself when it compiles, from the profile that comes with the app. */
    private fun statusFromAndroid(context: Context): OptimizeState = runCatching {
        val status = ProfileVerifier.getCompilationStatusAsync().get(20, TimeUnit.SECONDS)
        if (status.isCompiledWithProfile) OptimizeState.DONE else OptimizeState.WAITING_FOR_ANDROID
    }.getOrDefault(OptimizeState.WAITING_FOR_ANDROID)

    /** Not now; the next start uses the machine code anyway. */
    fun postpone() {
        _restartWanted.value = false
    }

    /** Remembers the restart before it happens, so that there can never be a second one. Returns false if that failed. */
    private fun markRestarted(context: Context): Boolean {
        _restartWanted.value = false
        val record = load(context)
        return !record.restarted && save(context, record.copy(restarted = true))
    }

    fun restart(context: Context, tabRoute: String) {
        if (markRestarted(context)) RestartActivity.restart(context, tabRoute)
    }

    /** Nobody is looking, so the process simply ends; the next start is a new one. */
    fun endInBackground(context: Context) {
        if (markRestarted(context)) Process.killProcess(Process.myPid())
    }
}
