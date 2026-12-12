package dev.eightsix.opencode.core.data.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.eightsix.opencode.core.common.AppError
import dev.eightsix.opencode.core.common.OcLog
import dev.eightsix.opencode.core.common.OcResult
import dev.eightsix.opencode.core.common.ocResult
import dev.eightsix.opencode.core.model.OcJson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
internal data class GhAsset(
    val name: String,
    @SerialName("browser_download_url") val url: String,
    val size: Long = 0,
)

@Serializable
internal data class GhRelease(
    @SerialName("tag_name") val tag: String,
    val name: String? = null,
    val body: String? = null,
    val prerelease: Boolean = false,
    val assets: List<GhAsset> = emptyList(),
)

/** A newer build found on GitHub Releases. */
data class UpdateInfo(
    val versionName: String,
    val notes: String,
    val apkUrl: String,
    val apkName: String,
    val sizeBytes: Long,
    val sha256Url: String?,
)

sealed interface DownloadState {
    data class Progress(
        val bytes: Long,
        val total: Long,
    ) : DownloadState

    data class Done(
        val file: File,
    ) : DownloadState
}

/** What [UpdateRepository.install] did. */
enum class InstallResult { Started, NeedsPermission }

/**
 * In-app updater: finds a newer release on GitHub (stable → latest release, nightly → the rolling
 * `nightly` prerelease), downloads the APK with a SHA-256 check, then hands it to the system
 * installer. Uses the plain HTTP client, so no server credentials are ever sent to GitHub.
 */
@Singleton
class UpdateRepository
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val client: OkHttpClient,
    ) {
        val channel: UpdateChannel = UpdateChannel.forPackage(context.packageName)

        private val installed =
            context.packageManager.getPackageInfo(context.packageName, 0).let { it.versionName.orEmpty() to it.longVersionCode }

        suspend fun check(): OcResult<UpdateInfo?> =
            ocResult {
                if (channel == UpdateChannel.Disabled) return@ocResult null
                val path = if (channel == UpdateChannel.Nightly) "releases/tags/nightly" else "releases/latest"
                val release = getRelease("https://api.github.com/repos/$REPO/$path")
                val apk = release.assets.firstOrNull { it.name.endsWith(".apk") } ?: return@ocResult null
                if (!UpdatePolicy.isNewer(channel, installed.first, installed.second, release.tag, release.body)) return@ocResult null
                UpdateInfo(
                    versionName = apk.name.removePrefix("opencode-native-").removeSuffix(".apk"),
                    notes = release.body.orEmpty(),
                    apkUrl = apk.url,
                    apkName = apk.name,
                    sizeBytes = apk.size,
                    sha256Url = release.assets.firstOrNull { it.name == apk.name + ".sha256" }?.url,
                )
            }

        private suspend fun getRelease(url: String): GhRelease =
            withContext(Dispatchers.IO) {
                val request =
                    Request
                        .Builder()
                        .url(url)
                        .header("Accept", "application/vnd.github+json")
                        .header("User-Agent", UA)
                        .build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) throw AppError.Server("update", "release lookup failed", response.code)
                    OcJson.decodeFromString(GhRelease.serializer(), response.body.string())
                }
            }

        /** Streams the APK into the app cache, verifies its checksum when one is published, and emits progress. */
        fun download(info: UpdateInfo): Flow<DownloadState> =
            flow {
                val dir = File(context.cacheDir, "updates").apply { mkdirs() }
                dir.listFiles()?.forEach { it.delete() }
                val target = File(dir, info.apkName)
                val digest = MessageDigest.getInstance("SHA-256")
                val request =
                    Request
                        .Builder()
                        .url(info.apkUrl)
                        .header("User-Agent", UA)
                        .build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) throw AppError.Server("update", "download failed", response.code)
                    val total = response.body.contentLength().takeIf { it > 0 } ?: info.sizeBytes
                    response.body.byteStream().use { input ->
                        target.outputStream().use { out ->
                            val buffer = ByteArray(BUFFER)
                            var done = 0L
                            var lastEmit = 0L
                            while (true) {
                                val n = input.read(buffer)
                                if (n < 0) break
                                out.write(buffer, 0, n)
                                digest.update(buffer, 0, n)
                                done += n
                                if (done - lastEmit >= PROGRESS_STEP) {
                                    lastEmit = done
                                    emit(DownloadState.Progress(done, total))
                                }
                            }
                        }
                    }
                }
                info.sha256Url?.let { url -> verify(url, digest.digest().joinToString("") { "%02x".format(it) }, target) }
                emit(DownloadState.Done(target))
            }.flowOn(Dispatchers.IO)

        private fun verify(
            sha256Url: String,
            actual: String,
            target: File,
        ) {
            val request =
                Request
                    .Builder()
                    .url(sha256Url)
                    .header("User-Agent", UA)
                    .build()
            val expected =
                client.newCall(request).execute().use { r ->
                    if (!r.isSuccessful) return
                    r.body
                        .string()
                        .trim()
                        .substringBefore(' ')
                        .lowercase()
                }
            if (expected.isNotEmpty() && expected != actual) {
                target.delete()
                OcLog.e(TAG, "checksum mismatch")
                throw IOException("checksum mismatch")
            }
        }

        /** Opens the system installer for [file]; if "install unknown apps" isn't granted, opens that setting instead. */
        fun install(file: File): InstallResult {
            if (!context.packageManager.canRequestPackageInstalls()) {
                context.startActivity(
                    Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + context.packageName))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
                return InstallResult.NeedsPermission
            }
            val uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
            context.startActivity(
                Intent(Intent.ACTION_VIEW)
                    .setDataAndType(uri, "application/vnd.android.package-archive")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            return InstallResult.Started
        }

        private companion object {
            const val TAG = "UpdateRepository"
            const val REPO = "8-six/opencode-native"
            const val UA = "opencode-native-updater"
            const val BUFFER = 64 * 1024
            const val PROGRESS_STEP = 256 * 1024L
        }
    }
