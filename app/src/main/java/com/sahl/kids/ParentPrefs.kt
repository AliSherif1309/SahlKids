package com.sahl.kids

import android.content.Context
import org.json.JSONObject

enum class KidMiniApp(val key: String) {
    PHOTOS("photos"),
    PHONE("phone"),
    CAMERA("camera"),
    SWITCHES("switches"),
    DOODLE("doodle"),
    MUSIC("music")
}

data class ParentConfig(
    val photosEnabled: Boolean = true,
    val phoneEnabled: Boolean = true,
    val cameraEnabled: Boolean = true,
    val switchesEnabled: Boolean = true,
    val doodleEnabled: Boolean = true,
    val musicEnabled: Boolean = true,
    val soundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val sleepTimerMinutes: Int = 0
) {
    fun isEnabled(app: KidMiniApp): Boolean = when (app) {
        KidMiniApp.PHOTOS -> photosEnabled
        KidMiniApp.PHONE -> phoneEnabled
        KidMiniApp.CAMERA -> cameraEnabled
        KidMiniApp.SWITCHES -> switchesEnabled
        KidMiniApp.DOODLE -> doodleEnabled
        KidMiniApp.MUSIC -> musicEnabled
    }

    fun withAppEnabled(app: KidMiniApp, enabled: Boolean): ParentConfig = when (app) {
        KidMiniApp.PHOTOS -> copy(photosEnabled = enabled)
        KidMiniApp.PHONE -> copy(phoneEnabled = enabled)
        KidMiniApp.CAMERA -> copy(cameraEnabled = enabled)
        KidMiniApp.SWITCHES -> copy(switchesEnabled = enabled)
        KidMiniApp.DOODLE -> copy(doodleEnabled = enabled)
        KidMiniApp.MUSIC -> copy(musicEnabled = enabled)
    }

    fun enabledApps(): List<KidMiniApp> = KidMiniApp.values().filter { isEnabled(it) }

    companion object {
        const val SCHEMA_VERSION = 1
        const val BACKUP_FILENAME = "sahl-kids-backup.json"
        val ALLOWED_TIMER_MINUTES = listOf(0, 5, 10, 15, 20)

        fun sanitizeTimerMinutes(minutes: Int): Int =
            if (minutes in ALLOWED_TIMER_MINUTES) minutes else 0

        fun toBackupJson(config: ParentConfig): String {
            val root = JSONObject()
            root.put("app", "com.sahl.kids")
            root.put("schemaVersion", SCHEMA_VERSION)
            root.put("photosEnabled", config.photosEnabled)
            root.put("phoneEnabled", config.phoneEnabled)
            root.put("cameraEnabled", config.cameraEnabled)
            root.put("switchesEnabled", config.switchesEnabled)
            root.put("doodleEnabled", config.doodleEnabled)
            root.put("musicEnabled", config.musicEnabled)
            root.put("soundEnabled", config.soundEnabled)
            root.put("hapticsEnabled", config.hapticsEnabled)
            root.put("sleepTimerMinutes", sanitizeTimerMinutes(config.sleepTimerMinutes))
            return root.toString(2)
        }

        /**
         * Parses and validates a parent settings backup JSON string.
         * Returns null if malformed, missing the app signature, or using an unsupported schema.
         */
        fun fromBackupJson(raw: String): ParentConfig? {
            val trimmed = raw.trim()
            if (trimmed.isEmpty() || !trimmed.startsWith("{")) return null
            return try {
                val obj = JSONObject(trimmed)
                if (obj.optString("app") != "com.sahl.kids") return null
                val version = obj.optInt("schemaVersion", -1)
                if (version != SCHEMA_VERSION) return null

                val timerRaw = obj.opt("sleepTimerMinutes")
                if (timerRaw != null && timerRaw !is Number) return null
                val timerVal = (timerRaw as? Number)?.toInt() ?: 0
                if (timerVal !in ALLOWED_TIMER_MINUTES) return null

                fun readBool(key: String, default: Boolean): Boolean? {
                    if (!obj.has(key)) return default
                    val v = obj.opt(key)
                    return v as? Boolean
                }

                ParentConfig(
                    photosEnabled = readBool("photosEnabled", true) ?: return null,
                    phoneEnabled = readBool("phoneEnabled", true) ?: return null,
                    cameraEnabled = readBool("cameraEnabled", true) ?: return null,
                    switchesEnabled = readBool("switchesEnabled", true) ?: return null,
                    doodleEnabled = readBool("doodleEnabled", true) ?: return null,
                    musicEnabled = readBool("musicEnabled", true) ?: return null,
                    soundEnabled = readBool("soundEnabled", true) ?: return null,
                    hapticsEnabled = readBool("hapticsEnabled", true) ?: return null,
                    sleepTimerMinutes = timerVal
                )
            } catch (_: Exception) {
                null
            }
        }
    }
}

/**
 * Pure state machine for the optional Calm Sleep Timer in Kid Mode.
 */
data class SleepTimerState(
    val active: Boolean = false,
    val expiresAtMs: Long = 0L,
    val expired: Boolean = false
) {
    fun remainingMs(nowMs: Long): Long {
        if (!active || expired) return 0L
        return (expiresAtMs - nowMs).coerceAtLeast(0L)
    }

    companion object {
        fun start(durationMinutes: Int, nowMs: Long): SleepTimerState {
            val safeMin = ParentConfig.sanitizeTimerMinutes(durationMinutes)
            if (safeMin <= 0) return SleepTimerState(active = false, expiresAtMs = 0L, expired = false)
            return SleepTimerState(
                active = true,
                expiresAtMs = nowMs + safeMin * 60_000L,
                expired = false
            )
        }

        fun evaluate(state: SleepTimerState, nowMs: Long): SleepTimerState {
            if (!state.active || state.expired) return state
            return if (nowMs >= state.expiresAtMs) {
                state.copy(expired = true)
            } else {
                state
            }
        }

        fun reset(): SleepTimerState = SleepTimerState(active = false, expiresAtMs = 0L, expired = false)
    }
}

class ParentPrefs(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): ParentConfig = ParentConfig(
        photosEnabled = prefs.getBoolean("photos", true),
        phoneEnabled = prefs.getBoolean("phone", true),
        cameraEnabled = prefs.getBoolean("camera", true),
        switchesEnabled = prefs.getBoolean("switches", true),
        doodleEnabled = prefs.getBoolean("doodle", true),
        musicEnabled = prefs.getBoolean("music", true),
        soundEnabled = prefs.getBoolean("sound", true),
        hapticsEnabled = prefs.getBoolean("haptics", true),
        sleepTimerMinutes = ParentConfig.sanitizeTimerMinutes(prefs.getInt("sleep_timer", 0))
    )

    fun save(config: ParentConfig) {
        prefs.edit()
            .putBoolean("photos", config.photosEnabled)
            .putBoolean("phone", config.phoneEnabled)
            .putBoolean("camera", config.cameraEnabled)
            .putBoolean("switches", config.switchesEnabled)
            .putBoolean("doodle", config.doodleEnabled)
            .putBoolean("music", config.musicEnabled)
            .putBoolean("sound", config.soundEnabled)
            .putBoolean("haptics", config.hapticsEnabled)
            .putInt("sleep_timer", ParentConfig.sanitizeTimerMinutes(config.sleepTimerMinutes))
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "sahl_kids_parent_prefs"
    }
}
