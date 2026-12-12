import com.android.build.api.dsl.ApplicationExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

/** `opencode.android.application`: the `:app` module. */
class AndroidApplicationConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) =
        with(target) {
            pluginManager.apply("com.android.application")
            pluginManager.apply("org.jetbrains.kotlin.plugin.compose")
            configureCompose()
            pluginManager.apply("org.jetbrains.kotlin.plugin.serialization")
            extensions.configure<ApplicationExtension> {
                configureAndroid()
                buildFeatures.compose = true
                defaultConfig.targetSdk = OpenCodeBuild.TARGET_SDK
            }
            configureKotlin()
            addCommonDependencies()
        }
}
