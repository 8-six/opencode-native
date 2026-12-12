import com.android.build.api.dsl.CommonExtension
import org.gradle.api.JavaVersion
import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalog
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.getByType
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinAndroidProjectExtension

object OpenCodeBuild {
    const val COMPILE_SDK = 37
    const val COMPILE_SDK_MINOR = 1
    const val MIN_SDK = 29
    const val TARGET_SDK = 37
    const val NAMESPACE = "dev.eightsix.opencode"
}

internal val Project.libs: VersionCatalog
    get() = extensions.getByType<VersionCatalogsExtension>().named("libs")

internal fun VersionCatalog.lib(alias: String) = findLibrary(alias).get()

internal fun Project.configureKotlin() {
    extensions.configure<KotlinAndroidProjectExtension> {
        jvmToolchain(21)
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_21)
            allWarningsAsErrors.set(providers.gradleProperty("warningsAsErrors").map(String::toBoolean).orElse(false))
            freeCompilerArgs.addAll(
                "-opt-in=kotlinx.coroutines.ExperimentalCoroutinesApi",
            )
        }
    }
}

internal fun CommonExtension.configureAndroid() {
    compileSdk {
        version = release(OpenCodeBuild.COMPILE_SDK) { minorApiLevel = OpenCodeBuild.COMPILE_SDK_MINOR }
    }
    defaultConfig.minSdk = OpenCodeBuild.MIN_SDK
    compileOptions.sourceCompatibility = JavaVersion.VERSION_21
    compileOptions.targetCompatibility = JavaVersion.VERSION_21
    testOptions.unitTests.isReturnDefaultValues = true
    testOptions.unitTests.isIncludeAndroidResources = true
    lint.abortOnError = true
    lint.checkDependencies = false
    lint.disable += setOf("GradleDependency", "NewerVersionAvailable", "AndroidGradlePluginVersion")
}

internal fun Project.addCommonDependencies() {
    dependencies {
        add("implementation", libs.lib("kotlinx-coroutines-android"))
        add("testImplementation", libs.lib("junit"))
        add("testImplementation", libs.lib("kotlinx-coroutines-test"))
        add("testImplementation", libs.lib("turbine"))
    }
}

internal fun Project.configureCompose() {
    extensions.configure<KotlinAndroidProjectExtension> {
        compilerOptions.freeCompilerArgs.addAll(
            "-opt-in=androidx.compose.material3.ExperimentalMaterial3Api",
            "-opt-in=androidx.compose.material3.ExperimentalMaterial3ExpressiveApi",
        )
    }
    dependencies {
        add("implementation", platform(libs.lib("compose-bom")))
        add("testImplementation", platform(libs.lib("compose-bom")))
    }
}
