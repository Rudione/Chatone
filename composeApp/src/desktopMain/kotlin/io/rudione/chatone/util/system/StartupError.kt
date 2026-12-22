package io.rudione.chatone.util.system

import io.rudione.chatone.data.local.DatabaseTooNewException
import java.util.Locale
import javax.swing.JOptionPane

internal enum class StartupError(private val russian: String, private val english: String) {
    RESET_UNFINISHED(
        "Не удалось завершить сброс данных. Закройте остальные окна Chatone и запустите приложение снова.",
        "Could not finish resetting data. Close other Chatone windows and start the app again."
    ),
    DATABASE_TOO_NEW(
        "Базу данных создала более новая версия Chatone. Установите последнюю версию приложения.",
        "The database was created by a newer version of Chatone. Install the latest version of the app."
    ),
    DATABASE_UNAVAILABLE(
        "Не удалось открыть базу данных. Закройте остальные окна Chatone, проверьте место на диске и запустите приложение снова.",
        "Could not open the database. Close other Chatone windows, check free disk space and start the app again."
    );

    fun message(locale: Locale = Locale.getDefault()): String = if (locale.language == "ru") russian else english

    fun show() = JOptionPane.showMessageDialog(null, message(), "Chatone", JOptionPane.ERROR_MESSAGE)

    companion object {
        fun ofDatabase(failure: Throwable): StartupError {
            val tooNew = generateSequence(failure) { it.cause }.take(MAX_CAUSES).any { it is DatabaseTooNewException }
            return if (tooNew) DATABASE_TOO_NEW else DATABASE_UNAVAILABLE
        }

        private const val MAX_CAUSES = 16
    }
}
