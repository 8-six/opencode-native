plugins {
    alias(libs.plugins.opencode.library.compose)
}

dependencies {
    api(project(":core:designsystem"))
    api(project(":core:common"))
    api(project(":core:model"))
    api(libs.androidx.navigation3.runtime)
    api(libs.kotlinx.collections.immutable)
    implementation(libs.androidx.browser)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    implementation(libs.commonmark)
    implementation(libs.commonmark.gfm.tables)
    implementation(libs.commonmark.gfm.strikethrough)
    implementation(libs.commonmark.task.list)
    implementation(libs.commonmark.autolink)
    implementation(libs.compose.ui.tooling.preview)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.compose.ui.test.junit4)
    debugImplementation(libs.compose.ui.test.manifest)
}
