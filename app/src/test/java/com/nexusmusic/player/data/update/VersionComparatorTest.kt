package com.nexusmusic.player.data.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionComparatorTest {

    @Test
    fun newerVersionsWin() {
        assertTrue(VersionComparator.compare("v1.1.0", "1.0") > 0)
        assertTrue(VersionComparator.compare("1.10", "1.9") > 0)
        assertTrue(VersionComparator.compare("2.0", "1.99.99") > 0)
    }

    @Test
    fun missingZerosAreEqual() {
        assertEquals(0, VersionComparator.compare("v1.0.0", "1.0"))
    }

    @Test
    fun finalReleaseBeatsPreRelease() {
        assertTrue(VersionComparator.compare("1.1.0", "1.1.0-beta.2") > 0)
        assertTrue(VersionComparator.compare("1.1.0-beta.10", "1.1.0-beta.2") > 0)
    }

    @Test
    fun nonVersionTagsAreRejected() {
        assertFalse(VersionComparator.isValid("latest"))
    }
}