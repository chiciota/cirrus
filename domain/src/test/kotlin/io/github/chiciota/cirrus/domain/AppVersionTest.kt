package io.github.chiciota.cirrus.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppVersionTest {

    @Test
    fun versionsCompareByNumberAndNotByText() {
        assertTrue(AppVersion.isNewer(candidate = "v1.0.10", installed = "1.0.9"))
        assertTrue(AppVersion.isNewer(candidate = "2.0", installed = "1.9.9"))
        assertFalse(AppVersion.isNewer(candidate = "v1.0.0", installed = "1.0.0"))
        assertFalse(AppVersion.isNewer(candidate = "v0.9.0", installed = "1.0.0"))
    }

    @Test
    fun aFinishedVersionReplacesItsOwnTestBuild() {
        assertTrue(AppVersion.isNewer(candidate = "v1.0.0", installed = "1.0.0-dev"))
        assertFalse(AppVersion.isNewer(candidate = "v1.0.0-beta1", installed = "1.0.0"))
    }

    @Test
    fun aMissingPatchNumberIsZero() {
        assertEquals(AppVersion.parse("1.2.0"), AppVersion.parse("v1.2"))
    }

    @Test
    fun aNameThatIsNotAVersionIsNeverAnnounced() {
        listOf("latest", "", "1", "release-1.0.0", "1.0.0.0", "99999999999.0.0").forEach { name ->
            assertNull(name, AppVersion.parse(name))
            assertFalse(AppVersion.isNewer(candidate = name, installed = "1.0.0"))
        }
    }
}
