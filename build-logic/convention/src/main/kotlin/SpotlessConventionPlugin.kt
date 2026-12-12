import com.diffplug.gradle.spotless.SpotlessExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.attributes.Bundling
import org.gradle.api.attributes.Category
import org.gradle.api.attributes.LibraryElements
import org.gradle.api.attributes.Usage
import org.gradle.api.attributes.java.TargetJvmEnvironment
import org.gradle.api.tasks.JavaExec
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.named
import org.gradle.kotlin.dsl.register

/**
 * `opencode.spotless`: applied once at the root.
 * - Kotlin + Gradle KTS: ktlint CLI (+ Compose rules) on an isolated classpath, because the
 *   Spotless ktlint step breaks against the Kotlin compiler on the build-logic classpath.
 *   Tasks: `ktlintCheck`, `ktlintFormat`.
 * - XML, Markdown, YAML, TOML: Spotless (`spotlessCheck`, `spotlessApply`).
 * Aggregates: `./gradlew formatCheck` (CI) and `./gradlew format` (local).
 */
class SpotlessConventionPlugin : Plugin<Project> {
    override fun apply(target: Project): Unit =
        with(target) {
            pluginManager.apply("com.diffplug.spotless")
            extensions.configure<SpotlessExtension> {
                format("xml") {
                    target("**/src/**/*.xml")
                    targetExclude("**/build/**")
                    trimTrailingWhitespace()
                    endWithNewline()
                }
                format("misc") {
                    target("**/*.md", "**/*.yml", "**/*.toml", ".gitignore", ".editorconfig")
                    targetExclude("**/build/**", ".agents/**", ".claude/**")
                    trimTrailingWhitespace()
                    endWithNewline()
                }
            }
            val ktlint =
                configurations.create("ktlint") {
                    attributes.attribute(Bundling.BUNDLING_ATTRIBUTE, objects.named(Bundling.EXTERNAL))
                    attributes.attribute(Usage.USAGE_ATTRIBUTE, objects.named(Usage.JAVA_RUNTIME))
                    attributes.attribute(Category.CATEGORY_ATTRIBUTE, objects.named(Category.LIBRARY))
                    attributes.attribute(LibraryElements.LIBRARY_ELEMENTS_ATTRIBUTE, objects.named(LibraryElements.JAR))
                    attributes
                        .attribute(TargetJvmEnvironment.TARGET_JVM_ENVIRONMENT_ATTRIBUTE, objects.named(TargetJvmEnvironment.STANDARD_JVM))
                }
            dependencies.add("ktlint", "io.github.ktlint.core:ktlint-cli:" + libs.findVersion("ktlint").get().requiredVersion)
            dependencies.add("ktlint", "io.nlopez.compose.rules:ktlint:" + libs.findVersion("composeRules").get().requiredVersion)
            val sources = listOf("**/src/**/*.kt", "**/*.gradle.kts", "!**/build/**", "!.agents/**")
            val check =
                tasks.register<JavaExec>("ktlintCheck") {
                    group = "verification"
                    description = "Lints Kotlin sources with ktlint."
                    classpath = ktlint
                    mainClass.set("io.github.ktlint.core.Main")
                    args = listOf("--relative") + sources
                }
            val fix =
                tasks.register<JavaExec>("ktlintFormat") {
                    group = "formatting"
                    description = "Formats Kotlin sources with ktlint."
                    classpath = ktlint
                    mainClass.set("io.github.ktlint.core.Main")
                    args = listOf("-F", "--relative") + sources
                }
            tasks.register("formatCheck") {
                group = "verification"
                dependsOn(check, "spotlessCheck")
            }
            tasks.register("format") {
                group = "formatting"
                dependsOn(fix, "spotlessApply")
            }
        }
}
