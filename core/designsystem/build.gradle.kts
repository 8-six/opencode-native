plugins {
    alias(libs.plugins.opencode.library.compose)
}

dependencies {
    api(libs.compose.material3)
    api(libs.compose.ui)
    api(libs.compose.foundation)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)
}
