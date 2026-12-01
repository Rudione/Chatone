plugins {
    id("chatone.kmp.compose")
}

kotlin {
    android {
        namespace = "io.rudione.chatone.icons"
    }

    sourceSets {
        commonMain.dependencies {
            implementation(libs.compose.ui)
        }
    }
}
