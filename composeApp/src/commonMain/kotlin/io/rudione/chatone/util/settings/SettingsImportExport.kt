package io.rudione.chatone.util.settings

import com.russhwolf.settings.Settings
import io.rudione.chatone.domain.model.ImageUploaderConfig
import io.rudione.chatone.util.security.SecretVault
import io.github.aakira.napier.Napier
import kotlin.time.Clock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull

@Serializable
data class SettingsBackup(
    val version: Int = 1,
    val exportedAt: Long = 0L,
    val values: Map<String, JsonElement> = emptyMap()
)

object SettingsImportExport {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val PORTABLE_KEYS: List<String> = listOf(
        "dark_theme",
        "timestamp_format",
        "show_deleted",
        "show_whispers_in_chat",
        "scrollback_limit",
        "emote_size",
        "show_badges",
        "font_size",
        "default_timeout",
        "confirm_mod_actions",
        "channel_navigation",
        "highlight_rules",
        "mention_sound",
        "mention_volume",
        "custom_sound_path",
        "mention_sound_id",
        "mention_sound_cooldown_ms",
        "mention_sound_channels",
        "mention_sound_media_volume",
        "always_on_top",
        "always_on_top_mode",
        "hide_sidebar",
        "ui_scale",
        "language",
        "pause_on_hover",
        "pause_hotkey",
        "pause_hotkey_mode",
        "show_inline_images",
        "inline_image_max_height",
        "clip_preview_width",
        "chat_message_scale_percent",
        "show_chat_gifs",
        "custom_themes_json",
        "active_custom_theme_id",
        "wallpaper_path",
        "emote_picker_mouse_leave",
        "custom_mod_buttons",
        "all_mod_buttons_v2",
        "macros",
        "chat_commands",
        "show_chat_header",
        "smooth_chat_enabled",
        "alternate_row_bg",
        "show_default_delete",
        "show_default_timeout",
        "show_default_ban",
        "mod_buttons_on_hover",
        "mod_buttons_in_chat",
        "mod_slider",
        "screen_chat",
        "disable_scroll_on_alt",
        "link_open_mode",
        "accent_color_index",
        "image_uploader_config"
    )

    private val PORTABLE_INTS = setOf(
        "timestamp_format", "scrollback_limit", "emote_size", "font_size", "default_timeout",
        "channel_navigation", "mention_sound_cooldown_ms", "pause_hotkey_mode", "show_inline_images",
        "inline_image_max_height", "clip_preview_width", "chat_message_scale_percent", "accent_color_index"
    )
    private val PORTABLE_FLOATS = setOf("mention_volume", "ui_scale")
    private val PORTABLE_FLAGS = setOf(
        "dark_theme", "show_deleted", "show_whispers_in_chat", "show_badges", "confirm_mod_actions",
        "mention_sound", "mention_sound_media_volume", "always_on_top", "hide_sidebar", "pause_on_hover",
        "show_chat_gifs", "emote_picker_mouse_leave", "show_chat_header", "smooth_chat_enabled",
        "alternate_row_bg", "show_default_delete", "show_default_timeout", "show_default_ban",
        "mod_buttons_on_hover", "mod_buttons_in_chat", "disable_scroll_on_alt"
    )

    private const val KEY_IMAGE_UPLOADER = "image_uploader_config"
    private const val UPLOADER_ENABLED_FIELD = "enabled"
    private val LOCAL_FILE_KEYS = setOf("wallpaper_path", "custom_sound_path")
    private const val MAX_LOCAL_PATH_CHARS = 1024

    private val SECRET_FIELDS = setOf("extraHeaders")
    private val SECRET_LIST_FIELDS = setOf("formFields")

    internal fun withSecretsRedacted(key: String, element: JsonElement): JsonElement {
        if (key != KEY_IMAGE_UPLOADER) return element
        val raw = (element as? JsonPrimitive)?.contentOrNull ?: return JsonPrimitive("")
        val text = SecretVault.open(raw)
        return try {
            val obj = json.parseToJsonElement(text).jsonObject
            val cleaned = buildMap {
                putAll(obj)
                // Custom endpoints can carry credentials in their path, query or user info.
                val url = (obj["requestUrl"] as? JsonPrimitive)?.contentOrNull
                if (url != null && url != ImageUploaderConfig.DEFAULT_REQUEST_URL &&
                    url != "https://catbox.moe/user/api.php") {
                    put("requestUrl", JsonPrimitive(""))
                    put("enabled", JsonPrimitive(false))
                }
                SECRET_FIELDS.forEach { field ->
                    if (field in obj) put(field, JsonPrimitive(""))
                }
                SECRET_LIST_FIELDS.forEach { field ->
                    if (field in obj) put(field, JsonArray(emptyList()))
                }
            }
            JsonPrimitive(JsonObject(cleaned).toString())
        } catch (e: Exception) {
            Napier.w("Settings export: failed to redact uploader", tag = "SettingsIO")
            JsonPrimitive("")
        }
    }

    fun snapshot(settings: Settings, redactSecrets: Boolean = false): SettingsBackup {
        val map = mutableMapOf<String, JsonElement>()
        for (key in PORTABLE_KEYS) {
            try {
                val raw = readValue(settings, key) ?: continue
                map[key] = when {
                    redactSecrets -> withSecretsRedacted(key, raw)
                    key == KEY_IMAGE_UPLOADER -> checkNotNull(protectedUploader(raw, legacy = true)) {
                        "Cannot capture protected settings"
                    }
                    else -> normalizeValue(key, raw)
                }
            } catch (e: Exception) {
                if (!redactSecrets) throw e
                Napier.w("Settings export: failed to read key=$key", tag = "SettingsIO")
            }
        }
        return SettingsBackup(
            version = 1,
            exportedAt = Clock.System.now().toEpochMilliseconds(),
            values = map
        )
    }

    private fun protectedUploader(element: JsonElement, legacy: Boolean): JsonPrimitive? {
        val raw = (element as? JsonPrimitive)?.contentOrNull ?: return null
        if (legacy && raw.isEmpty()) return JsonPrimitive("")
        if (legacy && SecretVault.isSealed(raw)) {
            val text = SecretVault.open(raw)
            runCatching { json.decodeFromString<ImageUploaderConfig>(text) }.getOrNull() ?: return null
            return JsonPrimitive(raw)
        }
        val config = runCatching { json.decodeFromString<ImageUploaderConfig>(raw) }.getOrNull() ?: return null
        val plain = if (!legacy) config else {
            var unreadable = false
            val decoded = config.opened { value ->
                SecretVault.open(value).also { if (value.isNotEmpty() && it.isEmpty()) unreadable = true }
            }
            if (unreadable) return null
            decoded
        }
        return SecretVault.sealForStorage(json.encodeToString(ImageUploaderConfig.serializer(), plain))
            ?.let { JsonPrimitive(it) }
    }

    fun applyReplace(settings: Settings, backup: SettingsBackup) = apply(settings, backup, legacy = true)

    internal fun applyProfile(settings: Settings, backup: SettingsBackup, commit: () -> Unit) =
        apply(settings, backup, legacy = true, commit = commit)

    private fun apply(settings: Settings, backup: SettingsBackup, legacy: Boolean, commit: () -> Unit = {}) {
        // Validate the new profile and read a rollback snapshot before the first write.
        val next = PORTABLE_KEYS.associateWith { key ->
            val value = backup.values[key] ?: return@associateWith null
            if (key == KEY_IMAGE_UPLOADER) {
                checkNotNull(protectedUploader(value, legacy)) { "Cannot restore protected settings" }
            } else {
                normalizeValue(key, value)
            }
        }
        val previous = PORTABLE_KEYS.associateWith { readValue(settings, it) }
        val attempted = ArrayList<String>()
        try {
            for ((key, value) in next) {
                if (value == previous[key]) continue
                attempted.add(key)
                replaceValue(settings, key, value)
            }
            commit()
        } catch (error: Exception) {
            for (key in attempted.asReversed()) {
                try {
                    replaceValue(settings, key, previous[key])
                } catch (_: Exception) {
                    Napier.e("Failed to restore a setting after a write error", tag = "SettingsIO")
                }
            }
            throw error
        }
    }

    fun applyUntrusted(settings: Settings, backup: SettingsBackup): Boolean {
        val sanitized = sanitizeUntrusted(backup)
        if (sanitized.values.isEmpty()) return false
        return try {
            apply(settings, sanitized, legacy = false)
            true
        } catch (e: kotlin.coroutines.cancellation.CancellationException) {
            throw e
        } catch (_: Exception) {
            Napier.w("Settings import failed to store settings", tag = "SettingsIO")
            false
        }
    }

    internal fun sanitizeUntrusted(backup: SettingsBackup): SettingsBackup {
        val cleaned = LinkedHashMap<String, JsonElement>()
        for ((key, element) in backup.values) {
            if (key !in PORTABLE_KEYS) continue
            val safe = when (key) {
                KEY_IMAGE_UPLOADER -> disabledUploader(element)
                in LOCAL_FILE_KEYS -> element.takeIf { isPlainLocalPath((it as? JsonPrimitive)?.contentOrNull) }
                else -> element
            } ?: continue
            cleaned[key] = safe
        }
        return backup.copy(values = cleaned)
    }

    private fun disabledUploader(element: JsonElement): JsonElement? {
        val text = (element as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() } ?: return null
        val config = runCatching { json.parseToJsonElement(text).jsonObject }.getOrNull() ?: return null
        return JsonPrimitive(JsonObject(config + (UPLOADER_ENABLED_FIELD to JsonPrimitive(false))).toString())
    }

    internal fun isPlainLocalPath(path: String?): Boolean {
        if (path.isNullOrEmpty() || path.length > MAX_LOCAL_PATH_CHARS) return false
        if (path.any { it.code < 0x20 }) return false
        if (path.length >= 2 && path[0].isPathSeparator() && path[1].isPathSeparator()) return false
        val driveAbsolute = path.length >= 3 && path[0].isAsciiLetter() && path[1] == ':' && path[2].isPathSeparator()
        return driveAbsolute || path[0] == '/'
    }

    private fun Char.isPathSeparator(): Boolean = this == '/' || this == '\\'

    private fun Char.isAsciiLetter(): Boolean = this in 'a'..'z' || this in 'A'..'Z'

    private inline fun <T> readType(read: () -> T?): T? = try {
        read()
    } catch (_: ClassCastException) {
        // SharedPreferences has typed keys. Trying a different accessor is expected.
        null
    }

    private fun readValue(settings: Settings, key: String): JsonPrimitive? {
        if (!settings.hasKey(key)) return null
        // Numeric NSUserDefaults keys may also have a string representation.
        val expected = when (key) {
            in PORTABLE_FLAGS -> readType { settings.getBooleanOrNull(key) }?.let(::JsonPrimitive)
            in PORTABLE_INTS -> readType { settings.getIntOrNull(key) }?.let(::JsonPrimitive)
            in PORTABLE_FLOATS -> readType { settings.getFloatOrNull(key) }?.let(::JsonPrimitive)
            else -> readType { settings.getStringOrNull(key) }?.let(::JsonPrimitive)
        }
        return expected
            ?: readType { settings.getStringOrNull(key) }?.let(::JsonPrimitive)
            ?: readType { settings.getIntOrNull(key) }?.let(::JsonPrimitive)
            ?: readType { settings.getLongOrNull(key) }?.let(::JsonPrimitive)
            ?: readType { settings.getFloatOrNull(key) }?.let(::JsonPrimitive)
            ?: readType { settings.getBooleanOrNull(key) }?.let(::JsonPrimitive)
            ?: error("Unsupported value in portable settings")
    }

    private fun normalizeValue(key: String, value: JsonElement): JsonPrimitive {
        val raw = (value as? JsonPrimitive)?.contentOrNull ?: error("Invalid portable setting")
        return when (key) {
            in PORTABLE_FLAGS -> JsonPrimitive(when (raw.lowercase()) {
                "true", "1" -> true
                "false", "0" -> false
                else -> error("Invalid boolean setting")
            })
            in PORTABLE_INTS -> {
                // Older backups may contain an on/off flag from before the mode picker.
                val oldMode = if (key == "show_inline_images") {
                    raw.lowercase().toBooleanStrictOrNull()?.let { if (it) 0 else 1 }
                } else null
                JsonPrimitive(checkNotNull(raw.toIntOrNull() ?: oldMode) { "Invalid integer setting" })
            }
            "ui_scale" -> JsonPrimitive(checkNotNull(raw.toFloatOrNull()?.takeIf { it in 0.7f..2f }) {
                "Invalid interface scale"
            })
            "mention_volume" -> JsonPrimitive(checkNotNull(raw.toFloatOrNull()?.takeIf { it in 0f..1f }) {
                "Invalid mention volume"
            })
            else -> JsonPrimitive(raw)
        }
    }

    private fun replaceValue(settings: Settings, key: String, element: JsonPrimitive?) {
        when {
            element == null -> settings.remove(key)
            element.isString -> settings.putString(key, element.contentOrNull ?: "")
            element.booleanOrNull != null -> settings.putBoolean(key, element.boolean)
            element.intOrNull != null -> settings.putInt(key, element.intOrNull!!)
            element.longOrNull != null -> settings.putLong(key, element.longOrNull!!)
            element.floatOrNull != null -> settings.putFloat(key, element.floatOrNull!!)
            else -> error("Invalid portable setting")
        }
    }

    fun toJson(backup: SettingsBackup): String =
        json.encodeToString(SettingsBackup.serializer(), backup)

    // Account snapshots must be complete local backups. Import also accepts loose JSON and CSV.
    internal fun fromProfileJson(text: String): SettingsBackup? = runCatching {
        val root = json.parseToJsonElement(text).jsonObject
        if ("values" !in root) return null
        json.decodeFromString(SettingsBackup.serializer(), text).takeIf { it.version == 1 }
    }.getOrNull()

    fun fromJson(text: String): SettingsBackup? {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return null
        if (looksLikeCsv(trimmed)) return fromCsv(trimmed)
        return runCatching {
            val root = json.parseToJsonElement(trimmed).jsonObject
            if (root.keys.any { it == "values" || it == "version" || it == "exportedAt" }) {
                fromProfileJson(trimmed)
            } else {
                root.toMap().takeIf { values -> values.keys.any { it in PORTABLE_KEYS } }
                    ?.let { SettingsBackup(values = it) }
            }
        }.getOrNull()
    }

    private fun looksLikeCsv(text: String): Boolean {
        val firstLine = text.lineSequence().firstOrNull { it.isNotBlank() } ?: return false
        if (firstLine.startsWith("{") || firstLine.startsWith("[")) return false
        return firstLine.contains("\t") || firstLine.contains(",")
    }

    fun toCsv(backup: SettingsBackup): String = buildString {
        appendLine("# CHATONE SETTINGS BACKUP v${backup.version} @ ${backup.exportedAt}")
        appendLine("key\tvalue\ttype")
        backup.values.entries.sortedBy { it.key }.forEach { (k, v) ->
            val (value, type) = primitiveToPair(v)
            appendLine("$k\t${escapeCsv(value)}\t$type")
        }
    }

    fun fromCsv(text: String): SettingsBackup? {
        val map = mutableMapOf<String, JsonElement>()
        val sep = if (text.lineSequence().firstOrNull { it.contains("\t") } != null) "\t" else ","
        for (rawLine in text.lines()) {
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("#") || line.startsWith("key$sep")) continue
            val parts = line.split(sep, limit = 3)
            if (parts.size < 2) continue
            val key = parts[0].trim()
            val value = unescapeCsv(parts[1])
            val type = parts.getOrNull(2)?.trim().orEmpty()
            map[key] = pairToPrimitive(value, type)
        }
        if (map.isEmpty()) return null
        return SettingsBackup(values = map)
    }

    fun toXlsx(backup: SettingsBackup): String =
        buildSettingsXlsx(backup)

    private fun primitiveToPair(element: JsonElement): Pair<String, String> {
        if (element !is JsonPrimitive) return element.toString() to "json"
        return when {
            element.isString -> (element.contentOrNull ?: "") to "string"
            element.booleanOrNull != null -> element.boolean.toString() to "boolean"
            element.intOrNull != null -> element.intOrNull.toString() to "int"
            element.longOrNull != null -> element.longOrNull.toString() to "long"
            element.floatOrNull != null -> element.floatOrNull.toString() to "float"
            element.doubleOrNull != null -> element.doubleOrNull.toString() to "float"
            else -> element.contentOrNull.orEmpty() to "string"
        }
    }

    private fun pairToPrimitive(value: String, type: String): JsonElement = when (type.lowercase()) {
        "boolean" -> JsonPrimitive(value.toBooleanStrictOrNull() ?: false)
        "int" -> JsonPrimitive(value.toIntOrNull() ?: 0)
        "long" -> JsonPrimitive(value.toLongOrNull() ?: 0L)
        "float", "double" -> JsonPrimitive(value.toFloatOrNull() ?: 0f)
        else -> JsonPrimitive(value)
    }

    private fun escapeCsv(s: String): String =
        s.replace("\\", "\\\\").replace("\t", "\\t").replace("\n", "\\n").replace("\r", "\\r")

    private fun unescapeCsv(s: String): String =
        s.replace("\\n", "\n").replace("\\r", "\r").replace("\\t", "\t").replace("\\\\", "\\")

    private fun JsonObject.toMap(): Map<String, JsonElement> =
        this.entries.associate { (k, v) -> k to v }
}
