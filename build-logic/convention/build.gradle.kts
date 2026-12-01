import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    `kotlin-dsl`
}

group = "io.rudione.chatone.buildlogic"

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
}

dependencies {
    compileOnly(libs.android.gradlePlugin)
    compileOnly(libs.kotlin.gradlePlugin)
}

gradlePlugin {
    plugins {
        register("kmpLibrary") {
            id = "chatone.kmp.library"
            implementationClass = "io.rudione.chatone.buildlogic.KmpLibraryConventionPlugin"
        }
        register("kmpCompose") {
            id = "chatone.kmp.compose"
            implementationClass = "io.rudione.chatone.buildlogic.KmpComposeConventionPlugin"
        }
    }
}
