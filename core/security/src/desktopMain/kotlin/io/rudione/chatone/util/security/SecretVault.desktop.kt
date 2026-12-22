package io.rudione.chatone.util.security

import com.russhwolf.settings.Settings
import com.sun.jna.platform.win32.Crypt32Util
import com.sun.jna.platform.win32.WinCrypt
import io.github.aakira.napier.Napier
import java.io.File
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.FileAlreadyExistsException
import java.nio.file.attribute.PosixFilePermission
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

private const val TAG = "SecretVault"
private const val KEYCHAIN_SERVICE = "io.rudione.chatone"
private const val KEYCHAIN_ACCOUNT = "master-key"
private const val KEY_BYTES = 32
private const val IV_BYTES = 12
private const val GCM_TAG_BITS = 128
private const val DPAPI_BLOB_FILE = "secret.dpapi"
private const val DPAPI_ENTROPY_DOMAIN = "chatone-dpapi-entropy-v1"
private const val KEY_DPAPI_PEPPER = "vault_dpapi_pepper_v1"

private val osName: String = System.getProperty("os.name", "").lowercase()
private val isMac: Boolean = osName.contains("mac")
private val isWindows: Boolean = osName.contains("win")

private enum class KeyBackend(val displayName: String, val osProtected: Boolean) {
    WINDOWS_DPAPI("Windows DPAPI", true),
    MACOS_KEYCHAIN("macOS Keychain", true),
    LINUX_SECRET_SERVICE("libsecret (Secret Service)", true),
    LOCAL_FILE("local key file (0600)", false),
    UNAVAILABLE("unavailable", false)
}

private class MasterKey(val bytes: ByteArray, val backend: KeyBackend)

actual object PlatformSecretCipher {

    private val random = SecureRandom()

    private val master: MasterKey by lazy { resolveMasterKey() }

    actual val backendName: String get() = master.backend.displayName

    actual val isOsProtected: Boolean get() = master.backend.osProtected

    actual fun seal(plain: String): String? {
        val key = master.bytes.takeIf { it.isNotEmpty() } ?: return null
        return try {
            val iv = ByteArray(IV_BYTES).also { random.nextBytes(it) }
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(
                Cipher.ENCRYPT_MODE,
                SecretKeySpec(key, "AES"),
                GCMParameterSpec(GCM_TAG_BITS, iv)
            )
            val body = cipher.doFinal(plain.toByteArray(StandardCharsets.UTF_8))
            Base64.getEncoder().encodeToString(iv + body)
        } catch (e: Exception) {
            Napier.e("seal failed: ${e.message}", tag = TAG)
            null
        }
    }

    actual fun open(payload: String): String? {
        val key = master.bytes.takeIf { it.isNotEmpty() } ?: return null
        return try {
            val raw = Base64.getDecoder().decode(payload)
            if (raw.size <= IV_BYTES) return null
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(
                Cipher.DECRYPT_MODE,
                SecretKeySpec(key, "AES"),
                GCMParameterSpec(GCM_TAG_BITS, raw.copyOfRange(0, IV_BYTES))
            )
            String(
                cipher.doFinal(raw.copyOfRange(IV_BYTES, raw.size)),
                StandardCharsets.UTF_8
            )
        } catch (e: Exception) {
            if (reportedFailures.add(payload.hashCode())) {
                Napier.w("open failed: ${e.message}, the value was sealed with another master key", tag = TAG)
            }
            null
        }
    }

    private val reportedFailures: MutableSet<Int> = ConcurrentHashMap.newKeySet()
}

private fun resolveMasterKey(): MasterKey {
    val resolved = runCatching {
        when {
            isWindows -> windowsKey()
            isMac -> macKey()
            else -> linuxKey()
        }
    }.getOrNull()
    if (resolved == null) {
        Napier.w("Master key unavailable, protected writes suspended", tag = TAG)
        return MasterKey(ByteArray(0), KeyBackend.UNAVAILABLE)
    }
    Napier.d("Secrets protected by ${resolved.backend.displayName}", tag = TAG)
    return resolved
}

private fun chatoneDir(): File =
    File(System.getProperty("user.home"), ".chatone").apply { mkdirs() }

private fun newKey(): ByteArray = ByteArray(KEY_BYTES).also { SecureRandom().nextBytes(it) }

private fun File.hardenPermissions() {
    runCatching {
        Files.setPosixFilePermissions(
            toPath(),
            setOf(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE)
        )
    }
}

// Only an absent file can be provisioned. A locked, damaged or unreadable
// key must survive so a later start can still recover the original profile.
internal fun loadOrCreateKey(
    file: File,
    decode: (ByteArray) -> ByteArray?,
    generate: () -> ByteArray?
): ByteArray? = runCatching {
    val path = file.toPath()
    if (Files.notExists(path, LinkOption.NOFOLLOW_LINKS)) {
        val payload = generate() ?: return null
        if (decode(payload)?.size != KEY_BYTES) return null
        val staged = Files.createTempFile(path.toAbsolutePath().parent, ".chatone-key-", ".tmp")
        try {
            staged.toFile().hardenPermissions()
            staged.toFile().outputStream().use { output ->
                output.write(Base64.getEncoder().encode(payload))
                output.fd.sync()
            }
            try {
                // Publish without replacing a key created by a concurrent launch.
                Files.createLink(path, staged)
            } catch (_: FileAlreadyExistsException) {
                // Read the winner below.
            } catch (_: UnsupportedOperationException) {
                Files.move(staged, path)
            }
        } finally {
            Files.deleteIfExists(staged)
        }
    }
    val payload = Base64.getDecoder().decode(file.readText().trim())
    decode(payload)?.takeIf { it.size == KEY_BYTES }
}.getOrNull()

private fun windowsKey(): MasterKey? {
    val blobFile = File(chatoneDir(), DPAPI_BLOB_FILE)
    val existing = !Files.notExists(blobFile.toPath(), LinkOption.NOFOLLOW_LINKS)
    if (!existing && File(chatoneDir(), "secret.key").isFile) return fileKey()
    val entropy = dpapiEntropy(create = !existing)
    val key = loadOrCreateKey(
        blobFile,
        decode = { blob -> entropy?.let { dpapiUnprotect(blob, it) } ?: dpapiUnprotect(blob, null) },
        generate = { protectDpapiKey(newKey(), entropy) }
    ) ?: return null
    return MasterKey(key, KeyBackend.WINDOWS_DPAPI)
}

private fun dpapiEntropy(create: Boolean): ByteArray? {
    val store = Settings()
    val stored = store.getStringOrNull(KEY_DPAPI_PEPPER)
    val pepper = if (stored != null) {
        Base64.getDecoder().decode(stored).also { require(it.size == KEY_BYTES) }
    } else {
        if (!create) return null // Legacy DPAPI without additional entropy.
        val fresh = newKey()
        val encoded = Base64.getEncoder().encodeToString(fresh)
        store.putString(KEY_DPAPI_PEPPER, encoded)
        check(store.getStringOrNull(KEY_DPAPI_PEPPER) == encoded)
        fresh
    }
    return MessageDigest.getInstance("SHA-256").digest(
        DPAPI_ENTROPY_DOMAIN.toByteArray(StandardCharsets.UTF_8) + pepper
    )
}

private val NO_PROMPT: WinCrypt.CRYPTPROTECT_PROMPTSTRUCT? = null

private fun dpapiUnprotect(blob: ByteArray, entropy: ByteArray?): ByteArray? = runCatching {
    if (entropy == null) {
        Crypt32Util.cryptUnprotectData(blob)
    } else {
        Crypt32Util.cryptUnprotectData(
            blob,
            entropy,
            WinCrypt.CRYPTPROTECT_UI_FORBIDDEN,
            NO_PROMPT
        )
    }
}.getOrNull()

private fun protectDpapiKey(key: ByteArray, entropy: ByteArray?): ByteArray =
    if (entropy == null) {
        Crypt32Util.cryptProtectData(key)
    } else {
        Crypt32Util.cryptProtectData(
            key,
            entropy,
            WinCrypt.CRYPTPROTECT_UI_FORBIDDEN,
            "",
            NO_PROMPT
        )
    }

private fun macKey(): MasterKey? =
    MacKeychainKey(
        service = KEYCHAIN_SERVICE,
        account = KEYCHAIN_ACCOUNT,
        keySize = KEY_BYTES,
        newKey = ::newKey,
        run = ::runCommand
    ).resolve()?.let { MasterKey(it, KeyBackend.MACOS_KEYCHAIN) }

private fun linuxKey(): MasterKey? {
    val attributes = listOf("service", KEYCHAIN_SERVICE, "key", KEYCHAIN_ACCOUNT)
    val lookup = listOf("secret-tool", "lookup") + attributes
    val hasTool = System.getenv("PATH").orEmpty().split(File.pathSeparatorChar)
        .any { File(it, "secret-tool").canExecute() }
    if (!hasTool) return fileKey()
    val result = runCommand(lookup, null) ?: return null
    if (result.exitCode == 0) {
        val bytes = Base64.getDecoder().decode(result.output.trim())
        return bytes.takeIf { it.size == KEY_BYTES }?.let { MasterKey(it, KeyBackend.LINUX_SECRET_SERVICE) }
    }
    if (result.exitCode != 1 || result.output.isNotBlank()) return null
    if (File(chatoneDir(), "secret.key").isFile) return fileKey()
    val key = newKey()
    val encoded = Base64.getEncoder().encodeToString(key)
    val command = listOf("secret-tool", "store", "--label=Chatone master key") + attributes
    if (runCommand(command, encoded)?.exitCode != 0) return null
    val confirmed = runCommand(lookup, null) ?: return null
    if (confirmed.exitCode != 0 || confirmed.output.trim() != encoded) return null
    return MasterKey(key, KeyBackend.LINUX_SECRET_SERVICE)
}

private fun fileKey(): MasterKey? {
    val key = loadOrCreateKey(File(chatoneDir(), "secret.key"), decode = { it }, generate = ::newKey)
    return key?.let { MasterKey(it, KeyBackend.LOCAL_FILE) }
}

private fun runCommand(command: List<String>, stdin: String?): CommandResult? = try {
    val process = ProcessBuilder(command)
        .redirectErrorStream(true)
        .start()
    if (stdin != null) {
        process.outputStream.use { it.write(stdin.toByteArray(StandardCharsets.UTF_8)) }
    } else {
        process.outputStream.close()
    }
    if (!process.waitFor(10, TimeUnit.SECONDS)) {
        process.destroyForcibly()
        null
    } else {
        CommandResult(process.exitValue(), process.inputStream.bufferedReader().readText())
    }
} catch (e: Exception) {
    null
}
