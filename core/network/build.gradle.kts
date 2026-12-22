plugins {
    id("chatone.kmp.library")
}

kotlin {
    android { withHostTest {} }
    sourceSets {
        commonMain.dependencies {
            api(projects.core.common)
        }
        androidMain.dependencies {
            implementation(libs.koin.core)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.kotlinx.coroutines.test)
        }
    }
}
