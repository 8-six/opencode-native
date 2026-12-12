plugins {
    alias(libs.plugins.opencode.library)
}

dependencies {
    api(project(":core:common"))
    api(project(":core:model"))
    api(libs.okhttp)
    implementation(libs.okhttp.sse)
    testImplementation(libs.okhttp.mockwebserver)
}
