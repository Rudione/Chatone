package io.rudione.chatone.buildlogic

import org.gradle.api.Project

internal object ChatoneBuild {
    const val COMPILE_SDK = 37
    const val MIN_SDK = 24
    const val BASE_NAMESPACE = "io.rudione.chatone"
    const val DESKTOP_TARGET = "desktop"

    val compilerFlags = listOf(
        "-Xexpect-actual-classes",
        "-opt-in=kotlin.time.ExperimentalTime"
    )

    fun namespaceOf(project: Project): String {
        val suffix = project.path
            .removePrefix(":")
            .split(':')
            .joinToString(".") { segment -> segment.replace('-', '.').lowercase() }
        return "$BASE_NAMESPACE.$suffix"
    }
}
