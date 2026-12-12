plugins {
    alias(libs.plugins.opencode.library)
    alias(libs.plugins.opencode.hilt)
}

dependencies {
    api(project(":core:common"))
    api(project(":core:model"))
    api(project(":core:network"))
    api(project(":core:datastore"))
    implementation(libs.androidx.core.ktx)
    testImplementation(libs.okhttp.mockwebserver)
}
