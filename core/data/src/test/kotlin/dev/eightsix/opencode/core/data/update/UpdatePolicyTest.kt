package dev.eightsix.opencode.core.data.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdatePolicyTest {
    @Test
    fun channelFollowsApplicationId() {
        assertEquals(UpdateChannel.Stable, UpdateChannel.forPackage("dev.eightsix.opencode"))
        assertEquals(UpdateChannel.Nightly, UpdateChannel.forPackage("dev.eightsix.opencode.nightly"))
        assertEquals(UpdateChannel.Disabled, UpdateChannel.forPackage("dev.eightsix.opencode.debug"))
    }

    @Test
    fun nightlyComparesCommitCount() {
        val notes = "Nightly build of main at abc1234 (nightly-20261212-abc1234, code 120)."
        assertEquals(120L, UpdatePolicy.nightlyCode(notes))
        assertTrue(UpdatePolicy.isNewer(UpdateChannel.Nightly, "nightly-x", 119, "nightly", notes))
        assertFalse(UpdatePolicy.isNewer(UpdateChannel.Nightly, "nightly-x", 120, "nightly", notes))
        assertFalse(UpdatePolicy.isNewer(UpdateChannel.Nightly, "nightly-x", 1, "nightly", "no code here"))
        assertNull(UpdatePolicy.nightlyCode(null))
    }

    @Test
    fun stableComparesSemver() {
        assertTrue(UpdatePolicy.isNewer(UpdateChannel.Stable, "1.2.3", 1, "v1.10.0", null))
        assertTrue(UpdatePolicy.isNewer(UpdateChannel.Stable, "0.1.0-dev", 1, "v0.1.1", null))
        assertFalse(UpdatePolicy.isNewer(UpdateChannel.Stable, "1.2.3", 1, "v1.2.3", null))
        assertFalse(UpdatePolicy.isNewer(UpdateChannel.Stable, "2.0.0", 1, "v1.9.9", null))
        assertFalse(UpdatePolicy.isNewer(UpdateChannel.Stable, "1.0.0", 1, "weird-tag", null))
    }

    @Test
    fun disabledNeverUpdates() {
        assertFalse(UpdatePolicy.isNewer(UpdateChannel.Disabled, "1.0.0", 1, "v9.9.9", null))
    }
}
