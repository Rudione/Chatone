plugins {
    id("chatone.kmp.library")
}

kotlin {
    android { withHostTest {} }
    sourceSets {
        commonMain.dependencies {
            api(libs.multiplatform.settings)
            implementation(libs.napier)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
        getByName("desktopMain").dependencies {
            implementation(libs.multiplatform.settings.noarg)
            implementation(libs.jna)
            implementation(libs.jna.platform)
        }
    }
}
