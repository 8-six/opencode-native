plugins {
    alias(libs.plugins.opencode.library.compose)
}

dependencies {
    api(project(":core:model"))
    api(libs.compose.material3)
    api(libs.compose.ui)
    api(libs.compose.foundation)
    api(libs.material.kolor)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)
}
