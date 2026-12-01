plugins {
    id("chatone.kmp.library")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(libs.jetbrains.lifecycle.viewmodel)
            api(libs.kotlinx.coroutines.core)
            implementation(libs.napier)
        }
    }
}
