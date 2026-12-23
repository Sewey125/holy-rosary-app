package com.holyrosary.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CloudSyncTest {

    @Test
    fun mergePrayerEntriesPreservesAndDeduplicatesAcrossSyncs() {
        val a = PrayedRosary("2026-12-20", "JOYFUL", 53)
        val b = PrayedRosary("2026-12-21", "SORROWFUL", 53)
        val c = PrayedRosary("2026-12-22", "GLORIOUS", 250)

        val local = listOf(a, c)
        val cloud = listOf(a, b)
        val merged = CloudSync.mergePrayerEntries(local, cloud)
        assertEquals(listOf(a, b, c), merged)

        // Repeated sync is idempotent
        assertEquals(merged, CloudSync.mergePrayerEntries(merged, cloud))
    }

    @Test
    fun chooseNewerProgressPicksLatestResumableSession() {
        val older = SavedRosary(MysterySet.JOYFUL, Lang.EN, 10, false, emptyList(), 5, 1000L)
        val newer = SavedRosary(MysterySet.SORROWFUL, Lang.ML, 50, false, emptyList(), 12, 2000L)
        val notResumable = SavedRosary(MysterySet.GLORIOUS, Lang.EN, 10, false, emptyList(), 0, 9999L)

        assertEquals(newer, CloudSync.chooseNewerProgress(older, newer))
        assertEquals(older, CloudSync.chooseNewerProgress(older, notResumable))
        assertNull(CloudSync.chooseNewerProgress(notResumable, null))
    }
}
