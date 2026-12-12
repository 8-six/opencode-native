import com.android.build.api.dsl.LibraryExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

/** `opencode.android.library`: a plain Android library (no Compose); namespace derives from the path. */
class AndroidLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) =
        with(target) {
            pluginManager.apply("com.android.library")
            pluginManager.apply("org.jetbrains.kotlin.plugin.serialization")
            extensions.configure<LibraryExtension> {
                configureAndroid()
                namespace = OpenCodeBuild.NAMESPACE + "." + path.removePrefix(":").replace(":", ".").replace("-", "")
            }
            configureKotlin()
            addCommonDependencies()
        }
}
