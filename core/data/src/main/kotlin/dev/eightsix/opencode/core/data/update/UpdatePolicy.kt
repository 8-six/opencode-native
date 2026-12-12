package dev.eightsix.opencode.core.data.update

/** Which release stream this install follows. Decided by the application id suffix. */
enum class UpdateChannel {
    Stable,
    Nightly,
    Disabled,
    ;

    companion object {
        fun forPackage(packageName: String): UpdateChannel =
            when {
                packageName.endsWith(".nightly") -> Nightly
                packageName.endsWith(".debug") -> Disabled
                else -> Stable
            }
    }
}

/** Pure version comparison, kept free of Android types so it is unit tested. */
object UpdatePolicy {
    /** Nightly: the release notes carry `code N` (commit count). Higher than the installed code means newer. */
    fun nightlyCode(notes: String?): Long? =
        notes?.let {
            Regex("""code (\d+)""")
                .find(it)
                ?.groupValues
                ?.get(1)
                ?.toLongOrNull()
        }

    /** `v1.2.3` or `1.2.3` (suffixes such as `-rc1` are ignored) as a comparable triple. */
    fun semver(raw: String): Triple<Int, Int, Int>? {
        val m = Regex("""^v?(\d+)\.(\d+)\.(\d+)""").find(raw.trim()) ?: return null
        val (a, b, c) = m.destructured
        return Triple(a.toInt(), b.toInt(), c.toInt())
    }

    fun isNewer(
        channel: UpdateChannel,
        installedName: String,
        installedCode: Long,
        remoteTag: String,
        remoteNotes: String?,
    ): Boolean =
        when (channel) {
            UpdateChannel.Disabled -> {
                false
            }

            UpdateChannel.Nightly -> {
                (nightlyCode(remoteNotes) ?: return false) > installedCode
            }

            UpdateChannel.Stable -> {
                val remote = semver(remoteTag)
                val local = semver(installedName)
                if (remote == null) {
                    false
                } else if (local == null) {
                    true
                } else {
                    compare(remote, local) > 0
                }
            }
        }

    private fun compare(
        a: Triple<Int, Int, Int>,
        b: Triple<Int, Int, Int>,
    ): Int = compareValuesBy(a, b, { it.first }, { it.second }, { it.third })
}
