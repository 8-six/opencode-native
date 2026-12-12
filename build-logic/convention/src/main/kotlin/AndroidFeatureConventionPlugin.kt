import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.tasks.testing.Test
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.withType

/** `opencode.android.feature`: library + Hilt + core modules + Compose/M3/Nav3 stack. Features depend on `:core:*` only. */
class AndroidFeatureConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) =
        with(target) {
            pluginManager.apply("opencode.android.library.compose")
            pluginManager.apply("opencode.android.hilt")
            // Feature modules are UI-only until screens get Robolectric tests; don't fail on an empty suite.
            tasks.withType<Test>().configureEach { failOnNoDiscoveredTests.set(false) }
            dependencies {
                add("implementation", project(":core:common"))
                add("implementation", project(":core:model"))
                add("implementation", project(":core:data"))
                add("implementation", project(":core:designsystem"))
                add("implementation", project(":core:ui"))
                add("implementation", libs.lib("compose-material3"))
                add("implementation", libs.lib("compose-ui-tooling-preview"))
                add("debugImplementation", libs.lib("compose-ui-tooling"))
                add("implementation", libs.lib("androidx-lifecycle-runtime-compose"))
                add("implementation", libs.lib("androidx-lifecycle-viewmodel-compose"))
                add("implementation", libs.lib("androidx-hilt-lifecycle-viewmodel-compose"))
                add("implementation", libs.lib("androidx-navigation3-runtime"))
                add("implementation", libs.lib("kotlinx-collections-immutable"))
                add("implementation", libs.lib("coil-compose"))
                add("testImplementation", libs.lib("junit"))
                add("testImplementation", libs.lib("robolectric"))
                add("testImplementation", libs.lib("compose-ui-test-junit4"))
                add("debugImplementation", libs.lib("compose-ui-test-manifest"))
            }
        }
}
