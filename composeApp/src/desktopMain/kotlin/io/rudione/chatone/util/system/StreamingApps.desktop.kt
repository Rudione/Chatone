package io.rudione.chatone.util.system

import io.rudione.chatone.domain.streamer.StreamingAppProbe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

actual fun streamingAppProbe(): StreamingAppProbe = ObsProcessProbe

internal object ObsProcessProbe : StreamingAppProbe {
    private val OBS_EXECUTABLES = setOf("obs", "obs64", "obs32", "obs-studio")

    @Volatile
    private var knownPid: Long? = null

    override val isSupported: Boolean = true

    override suspend fun isRunning(): Boolean = withContext(Dispatchers.IO) {
        val cached = knownPid
        if (cached != null && ProcessHandle.of(cached).map { it.isAlive }.orElse(false)) return@withContext true
        val found = ProcessHandle.allProcesses().use { processes ->
            processes.filter { isObs(it) }.findFirst().orElse(null)
        }
        knownPid = found?.pid()
        found != null
    }

    internal fun isObsExecutable(command: String): Boolean =
        File(command).name.lowercase().removeSuffix(".exe") in OBS_EXECUTABLES

    private fun isObs(process: ProcessHandle): Boolean =
        runCatching { process.info().command().map(::isObsExecutable).orElse(false) }.getOrDefault(false)
}
