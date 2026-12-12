plugins {
    `kotlin-dsl`
}

dependencies {
    implementation(libs.android.gradle.plugin)
    implementation(libs.kotlin.gradle.plugin)
    implementation(libs.compose.compiler.gradle.plugin)
    implementation(libs.kotlin.serialization.gradle.plugin)
    implementation(libs.ksp.gradle.plugin)
    implementation(libs.hilt.gradle.plugin)
    implementation(libs.spotless.gradle.plugin)
}

gradlePlugin {
    plugins {
        register("application") {
            id = "opencode.android.application"
            implementationClass = "AndroidApplicationConventionPlugin"
        }
        register("library") {
            id = "opencode.android.library"
            implementationClass = "AndroidLibraryConventionPlugin"
        }
        register("libraryCompose") {
            id = "opencode.android.library.compose"
            implementationClass = "AndroidLibraryComposeConventionPlugin"
        }
        register("feature") {
            id = "opencode.android.feature"
            implementationClass = "AndroidFeatureConventionPlugin"
        }
        register("hilt") {
            id = "opencode.android.hilt"
            implementationClass = "HiltConventionPlugin"
        }
        register("spotless") {
            id = "opencode.spotless"
            implementationClass = "SpotlessConventionPlugin"
        }
    }
}
