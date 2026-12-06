package com.sahl.kids

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KidLogicTest {

    @Test
    fun parentConfigDefaultsAreSafeAndComplete() {
        val defaults = ParentConfig()
        assertEquals(6, defaults.enabledApps().size)
        assertTrue(defaults.photosEnabled)
        assertTrue(defaults.phoneEnabled)
        assertTrue(defaults.cameraEnabled)
        assertTrue(defaults.switchesEnabled)
        assertTrue(defaults.doodleEnabled)
        assertTrue(defaults.musicEnabled)
        assertTrue(defaults.soundEnabled)
        assertTrue(defaults.hapticsEnabled)
        assertEquals(0, defaults.sleepTimerMinutes)
    }

    @Test
    fun parentConfigJsonBackupRoundTrip() {
        val custom = ParentConfig(
            photosEnabled = true,
            phoneEnabled = false,
            cameraEnabled = false,
            switchesEnabled = true,
            doodleEnabled = true,
            musicEnabled = false,
            soundEnabled = false,
            hapticsEnabled = true,
            sleepTimerMinutes = 15
        )
        val json = ParentConfig.toBackupJson(custom)
        val restored = ParentConfig.fromBackupJson(json)
        assertNotNull(restored)
        assertEquals(custom, restored)
    }

    @Test
    fun parentConfigRejectsInvalidBackupPayloads() {
        assertNull(ParentConfig.fromBackupJson(""))
        assertNull(ParentConfig.fromBackupJson("not json"))
        assertNull(ParentConfig.fromBackupJson("[]"))
        // Wrong app identifier
        assertNull(
            ParentConfig.fromBackupJson(
                """{"app":"com.sahl.camera","schemaVersion":1,"sleepTimerMinutes":10}"""
            )
        )
        // Unsupported schema version
        assertNull(
            ParentConfig.fromBackupJson(
                """{"app":"com.sahl.kids","schemaVersion":99,"sleepTimerMinutes":10}"""
            )
        )
        // Disallowed timer value
        assertNull(
            ParentConfig.fromBackupJson(
                """{"app":"com.sahl.kids","schemaVersion":1,"sleepTimerMinutes":7}"""
            )
        )
        // Wrong type for boolean toggle
        assertNull(
            ParentConfig.fromBackupJson(
                """{"app":"com.sahl.kids","schemaVersion":1,"photosEnabled":"yes","sleepTimerMinutes":5}"""
            )
        )
    }

    @Test
    fun sleepTimerStateTransitionsWorkCorrectly() {
        val startMs = 1_700_000_000_000L

        // Off timer stays inactive
        val off = SleepTimerState.start(0, startMs)
        assertFalse(off.active)
        assertFalse(off.expired)
        assertEquals(0L, off.remainingMs(startMs))

        // Invalid duration sanitizes to Off
        val invalid = SleepTimerState.start(42, startMs)
        assertFalse(invalid.active)

        // 10-minute timer transitions cleanly from active -> expired -> reset
        val active = SleepTimerState.start(10, startMs)
        assertTrue(active.active)
        assertFalse(active.expired)
        assertEquals(600_000L, active.remainingMs(startMs))

        val mid = SleepTimerState.evaluate(active, startMs + 300_000L)
        assertTrue(mid.active)
        assertFalse(mid.expired)
        assertEquals(300_000L, mid.remainingMs(startMs + 300_000L))

        val expired = SleepTimerState.evaluate(mid, startMs + 600_000L)
        assertTrue(expired.active)
        assertTrue(expired.expired)
        assertEquals(0L, expired.remainingMs(startMs + 600_000L))

        val reset = SleepTimerState.reset()
        assertFalse(reset.active)
        assertFalse(reset.expired)
    }

    @Test
    fun photoStoreFilenameSafetyAndSorting() {
        val f1 = KidPhotoStore.buildPhotoFilename(1_700_000_001_000L, 0)
        val f2 = KidPhotoStore.buildPhotoFilename(1_700_000_001_000L, 1)
        val f3 = KidPhotoStore.buildPhotoFilename(1_700_000_002_000L, 0)

        assertTrue(KidPhotoStore.isSafePhotoFilename(f1))
        assertTrue(KidPhotoStore.isSafePhotoFilename(f2))
        assertTrue(KidPhotoStore.isSafePhotoFilename(f3))

        // Reject traversal, slashes, arbitrary names, wrong extensions
        assertFalse(KidPhotoStore.isSafePhotoFilename("../kid_1700000001000_0.jpg"))
        assertFalse(KidPhotoStore.isSafePhotoFilename("sub/kid_1700000001000_0.jpg"))
        assertFalse(KidPhotoStore.isSafePhotoFilename("kid_1700000001000_0.png"))
        assertFalse(KidPhotoStore.isSafePhotoFilename("photo.jpg"))
        assertFalse(KidPhotoStore.isSafePhotoFilename(""))

        val sorted = KidPhotoStore.sortPhotoFilenames(
            listOf(f3, "../bad.jpg", f2, "random.txt", f1)
        )
        assertEquals(listOf(f1, f2, f3), sorted)
    }
}
