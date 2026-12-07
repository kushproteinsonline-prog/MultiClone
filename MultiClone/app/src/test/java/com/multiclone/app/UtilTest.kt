package com.multiclone.app

import com.multiclone.app.data.Compat
import com.multiclone.app.util.CompatibilityChecker
import com.multiclone.app.util.formatBytes
import org.junit.Assert.assertEquals
import org.junit.Test

class UtilTest {
    private fun decide(pkg: String = "a.b", supports: Boolean = true, system: Boolean = false) =
        CompatibilityChecker.decide(pkg, "com.multiclone.app", supports, system)

    @Test fun normalAppIsSupported() = assertEquals(Compat.SUPPORTED, decide())
    @Test fun systemAppIsLimited() = assertEquals(Compat.LIMITED, decide(system = true))
    @Test fun deviceWithoutProfilesIsUnsupported() = assertEquals(Compat.DEVICE_UNSUPPORTED, decide(supports = false))
    @Test fun ownPackageIsNeverCloned() = assertEquals(Compat.SELF, decide(pkg = "com.multiclone.app"))
    @Test fun selfWinsOverDeviceSupport() = assertEquals(Compat.SELF, decide(pkg = "com.multiclone.app", supports = false))

    @Test fun formatsBytes() {
        assertEquals("512 B", formatBytes(512))
        assertEquals("1.0 KB", formatBytes(1024))
        assertEquals("1.5 MB", formatBytes(1536L * 1024))
        assertEquals("2.00 GB", formatBytes(2L * 1024 * 1024 * 1024))
    }
}
