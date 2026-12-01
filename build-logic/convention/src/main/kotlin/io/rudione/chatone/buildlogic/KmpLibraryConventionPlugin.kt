package io.rudione.chatone.buildlogic

import com.android.build.api.dsl.KotlinMultiplatformAndroidLibraryTarget
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.plugins.ExtensionAware
import org.gradle.kotlin.dsl.configure
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

class KmpLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target.pluginManager) {
            apply("org.jetbrains.kotlin.multiplatform")
            apply("com.android.kotlin.multiplatform.library")
        }
        target.extensions.configure<KotlinMultiplatformExtension> {
            applyDefaultHierarchyTemplate()
            compilerOptions { freeCompilerArgs.addAll(ChatoneBuild.compilerFlags) }
            (this as ExtensionAware).extensions.configure<KotlinMultiplatformAndroidLibraryTarget> {
                namespace = ChatoneBuild.namespaceOf(target)
                compileSdk = ChatoneBuild.COMPILE_SDK
                minSdk = ChatoneBuild.MIN_SDK
                compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
            }
            jvm(ChatoneBuild.DESKTOP_TARGET) {
                compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
            }
            iosArm64()
            iosSimulatorArm64()
        }
    }
}
