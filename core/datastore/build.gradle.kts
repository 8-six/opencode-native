plugins {
    alias(libs.plugins.opencode.library)
    alias(libs.plugins.opencode.hilt)
}

dependencies {
    api(project(":core:common"))
    api(project(":core:model"))
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.room.runtime)
    add("ksp", libs.androidx.room.compiler)
}
