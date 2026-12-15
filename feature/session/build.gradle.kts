plugins {
    alias(libs.plugins.opencode.feature)
}

dependencies {
    implementation(libs.androidx.browser)
    implementation(libs.androidx.activity.compose)
    testImplementation(libs.okhttp.mockwebserver)
}
