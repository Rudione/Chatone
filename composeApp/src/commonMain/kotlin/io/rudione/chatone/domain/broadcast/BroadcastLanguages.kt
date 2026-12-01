package io.rudione.chatone.domain.broadcast

data class BroadcastLanguage(val code: String, val endonym: String)

object BroadcastLanguages {
    const val OTHER = "other"

    val all: List<BroadcastLanguage> = listOf(
        BroadcastLanguage("ru", "Русский"),
        BroadcastLanguage("en", "English"),
        BroadcastLanguage("uk", "Українська"),
        BroadcastLanguage("de", "Deutsch"),
        BroadcastLanguage("fr", "Français"),
        BroadcastLanguage("es", "Español"),
        BroadcastLanguage("pt", "Português"),
        BroadcastLanguage("it", "Italiano"),
        BroadcastLanguage("pl", "Polski"),
        BroadcastLanguage("tr", "Türkçe"),
        BroadcastLanguage("cs", "Čeština"),
        BroadcastLanguage("sk", "Slovenčina"),
        BroadcastLanguage("bg", "Български"),
        BroadcastLanguage("ro", "Română"),
        BroadcastLanguage("hu", "Magyar"),
        BroadcastLanguage("el", "Ελληνικά"),
        BroadcastLanguage("nl", "Nederlands"),
        BroadcastLanguage("sv", "Svenska"),
        BroadcastLanguage("no", "Norsk"),
        BroadcastLanguage("da", "Dansk"),
        BroadcastLanguage("fi", "Suomi"),
        BroadcastLanguage("ar", "العربية"),
        BroadcastLanguage("hi", "हिन्दी"),
        BroadcastLanguage("th", "ไทย"),
        BroadcastLanguage("vi", "Tiếng Việt"),
        BroadcastLanguage("id", "Bahasa Indonesia"),
        BroadcastLanguage("ms", "Bahasa Melayu"),
        BroadcastLanguage("tl", "Tagalog"),
        BroadcastLanguage("ja", "日本語"),
        BroadcastLanguage("ko", "한국어"),
        BroadcastLanguage("zh", "中文"),
        BroadcastLanguage("zh-hk", "中文 (香港)"),
        BroadcastLanguage("ca", "Català"),
        BroadcastLanguage("asl", "ASL")
    )

    fun find(code: String): BroadcastLanguage? = all.firstOrNull { it.code.equals(code, ignoreCase = true) }

    fun isSupported(code: String): Boolean = code.equals(OTHER, ignoreCase = true) || find(code) != null
}
