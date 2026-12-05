package io.rudione.chatone.util.system

import java.io.File
import java.util.Base64

internal object UpdateLaunchPlan {

    const val RELAUNCH_SWITCH = "/RELAUNCH=1"
    private const val APP_DIR = "Chatone"
    private const val APP_EXE = "Chatone.exe"
    private const val MAC_SCRIPT = "/update/macos-install.sh"
    private const val SCRIPT_NAME = "chatone-update"
    private const val PROCESS_WAIT_SECONDS = 60

    fun command(
        installer: File,
        osName: String,
        appPath: String?,
        pid: Long,
        canWrite: (File) -> Boolean = File::canWrite
    ): List<String> {
        val os = osName.lowercase()
        val extension = installer.extension.lowercase()
        return when {
            os.contains("win") && extension == "exe" -> listOf(
                installer.absolutePath,
                "/VERYSILENT",
                "/SUPPRESSMSGBOXES",
                "/NORESTART",
                "/CLOSEAPPLICATIONS",
                RELAUNCH_SWITCH
            )

            os.contains("win") && extension == "msi" -> powerShell(
                msiScript(
                    installer,
                    appPath,
                    pid
                )
            )

            os.contains("win") -> listOf(
                windowsSystem32Path("rundll32.exe"),
                "url.dll,FileProtocolHandler",
                installer.absolutePath
            )

            os.contains("mac") && extension == "dmg" -> {
                val bundle = macBundle(appPath, canWrite)
                val script = macScript()
                if (bundle != null && script != null) {
                    listOf(
                        "/bin/sh",
                        "-c",
                        script,
                        SCRIPT_NAME,
                        pid.toString(),
                        installer.absolutePath,
                        bundle.absolutePath
                    )
                } else {
                    listOf("open", installer.absolutePath)
                }
            }

            os.contains("mac") -> listOf("open", installer.absolutePath)
            else -> listOf("xdg-open", installer.absolutePath)
        }
    }

    internal fun macBundle(appPath: String?, canWrite: (File) -> Boolean): File? {
        val bundle = appPath?.let { File(it).parentFile?.parentFile?.parentFile } ?: return null
        if (!bundle.name.endsWith(".app")) return null
        val parent = bundle.parentFile ?: return null
        return bundle.takeIf { canWrite(it) && canWrite(parent) }
    }

    internal fun msiScript(installer: File, appPath: String?, pid: Long): String = buildString {
        val msiexec = windowsSystem32Path("msiexec.exe")
        appendLine("Wait-Process -Id $pid -Timeout $PROCESS_WAIT_SECONDS -ErrorAction SilentlyContinue")
        appendLine(
            "try { Start-Process -FilePath ${quote(msiexec)} " +
                    "-ArgumentList @('/i', ${quote("\"${installer.absolutePath}\"")}, '/qn', '/norestart') " +
                    "-Wait -ErrorAction Stop } catch { }"
        )
        appendLine("\$installed = Join-Path \$env:LOCALAPPDATA ${quote("$APP_DIR\\$APP_EXE")}")
        val fallback = appPath?.let(::quote) ?: "\$installed"
        appendLine("\$target = if (Test-Path -LiteralPath \$installed) { \$installed } else { $fallback }")
        appendLine(
            "if (Test-Path -LiteralPath \$target) { " +
                    "Start-Process -FilePath \$target -WorkingDirectory (Split-Path -Parent \$target) }"
        )
        installer.parentFile?.let { dir ->
            appendLine("Remove-Item -LiteralPath ${quote(dir.absolutePath)} -Recurse -Force -ErrorAction SilentlyContinue")
        }
    }

    private fun powerShell(script: String): List<String> = listOf(
        windowsSystem32Path("WindowsPowerShell\\v1.0\\powershell.exe"),
        "-NoProfile", "-NonInteractive", "-ExecutionPolicy", "Bypass", "-WindowStyle", "Hidden",
        "-EncodedCommand", Base64.getEncoder().encodeToString(script.toByteArray(Charsets.UTF_16LE))
    )

    private fun quote(value: String): String = "'" + value.replace("'", "''") + "'"

    private fun macScript(): String? = runCatching {
        UpdateLaunchPlan::class.java.getResourceAsStream(MAC_SCRIPT)
            ?.use { it.readBytes().decodeToString() }
    }.getOrNull()
}
