plugins {
    id("chatone.kmp.library")
    alias(libs.plugins.kotlinSerialization)
}

kotlin {
    android { withHostTest {} }
    sourceSets {
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.ktor.client.mock)
        }
        commonMain.dependencies {
            api(projects.core.platform)
            implementation(projects.core.common)
            implementation(projects.core.network)
            implementation(libs.ktor.client.core)
            implementation(libs.ktor.client.websockets)
            implementation(libs.kotlinx.serialization.json)
            implementation(libs.kotlinx.atomicfu)
            implementation(libs.napier)
        }
    }
}
