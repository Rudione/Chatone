package io.rudione.chatone.data.download

import kotlinx.io.buffered
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.readString
import kotlinx.io.writeString
import kotlinx.serialization.json.Json

internal class DownloadIndex(val root: String) {
    private val fs = SystemFileSystem
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun ensureRoot(): Boolean = runCatching {
        val dir = Path(root)
        if (!fs.exists(dir)) fs.createDirectories(dir)
        true
    }.getOrDefault(false)

    fun load(): List<DownloadRecord> = runCatching {
        val dir = Path(root)
        if (!fs.exists(dir)) return@runCatching emptyList()
        fs.list(dir)
            .filter { it.name.endsWith(RECORD_SUFFIX) && DownloadPaths.isSafe(it.name) }
            .mapNotNull { path ->
                runCatching {
                    val text = fs.source(path).buffered().use { it.readString() }
                    json.decodeFromString(DownloadRecord.serializer(), text)
                }.getOrNull()?.takeIf { DownloadPaths.isSafe(it.id) }
            }
    }.getOrDefault(emptyList())

    fun save(record: DownloadRecord): Boolean = runCatching {
        ensureRoot()
        val target = Path(DownloadPaths.join(root, record.id + RECORD_SUFFIX))
        val temp = Path(target.toString() + TEMP_SUFFIX)
        fs.sink(temp).buffered().use { it.writeString(json.encodeToString(DownloadRecord.serializer(), record)) }
        fs.atomicMove(temp, target)
        true
    }.getOrDefault(false)

    fun remove(record: DownloadRecord) {
        val prefix = record.id + "."
        val owned = runCatching {
            fs.list(Path(root)).map { it.name }.filter { it.startsWith(prefix) }
        }.getOrDefault(emptyList())
        (owned + listOfNotNull(record.fileName, record.thumbnailName)).distinct().forEach(::deleteFile)
    }

    fun path(name: String): String = DownloadPaths.join(root, name)

    fun size(name: String): Long = runCatching { fs.metadataOrNull(Path(path(name)))?.size ?: 0L }.getOrDefault(0L)

    fun exists(name: String): Boolean = runCatching { fs.exists(Path(path(name))) }.getOrDefault(false)

    fun deleteFile(name: String) {
        if (!DownloadPaths.isSafe(name)) return
        runCatching { fs.delete(Path(path(name)), mustExist = false) }
    }

    fun move(from: String, to: String): Boolean = runCatching {
        fs.atomicMove(Path(path(from)), Path(path(to)))
        true
    }.getOrDefault(false)

    companion object {
        const val RECORD_SUFFIX = ".json"
        private const val TEMP_SUFFIX = ".tmp"

        fun partName(id: String): String = "$id.part"
    }
}
