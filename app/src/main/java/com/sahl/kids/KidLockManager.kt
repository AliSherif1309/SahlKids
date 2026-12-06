package com.sahl.kids

import android.app.Activity
import android.app.ActivityManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.CancellationSignal
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.WindowManager
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlin.random.Random

object KidLockManager {
    enum class PinningStatus { READY, SETUP, CHECK }

    fun getPinningStatus(context: Context): PinningStatus {
        return try {
            when (Settings.Secure.getInt(context.contentResolver, "lock_to_app_enabled", -1)) {
                1 -> PinningStatus.READY
                0 -> PinningStatus.SETUP
                else -> PinningStatus.CHECK
            }
        } catch (_: Exception) {
            PinningStatus.CHECK
        }
    }

    fun isLockTaskActive(context: Context): Boolean {
        return try {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return false
            am.lockTaskModeState != ActivityManager.LOCK_TASK_MODE_NONE
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Opens the most direct Screen Pinning / Security settings screen available on this device.
     */
    fun openPinningSettings(context: Context) {
        val pm = context.packageManager
        val candidates = listOf(
            // AOSP Screen Pinning sub-settings
            Intent("android.settings.ACTION_SCREEN_PINNING_SETTINGS"),
            Intent().setComponent(
                ComponentName(
                    "com.android.settings",
                    "com.android.settings.Settings\$ScreenPinningSettingsActivity"
                )
            ),
            Intent().setComponent(
                ComponentName(
                    "com.android.settings",
                    "com.android.settings.SubSettings"
                )
            ).putExtra(":settings:show_fragment", "com.android.settings.security.ScreenPinningSettings"),
            // Standard Security settings fallback
            Intent(Settings.ACTION_SECURITY_SETTINGS),
            // Universal Settings fallback
            Intent(Settings.ACTION_SETTINGS)
        )

        for (candidate in candidates) {
            try {
                if (pm.resolveActivity(candidate, 0) != null) {
                    if (context !is Activity) {
                        candidate.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(candidate)
                    return
                }
            } catch (_: Exception) {
            }
        }
    }

    fun startPinning(activity: Activity): Boolean {
        return try {
            activity.startLockTask()
            true
        } catch (_: Exception) {
            false
        }
    }

    fun stopPinning(activity: Activity) {
        try {
            if (isLockTaskActive(activity)) {
                activity.stopLockTask()
            }
        } catch (_: Exception) {
        }
    }

    fun applyKidImmersive(activity: Activity, enabled: Boolean) {
        val window = activity.window ?: return
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        if (enabled) {
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    /**
     * Triggers OS Biometric/Device Credential verification on API 30+,
     * falling back to a simple parent math gate only if the device has no screen lock.
     */
    fun authenticateParent(activity: Activity, onSuccess: () -> Unit) {
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL

        val canAuth = try {
            val bm = activity.getSystemService(BiometricManager::class.java)
            bm?.canAuthenticate(authenticators) == BiometricManager.BIOMETRIC_SUCCESS
        } catch (_: Exception) {
            false
        }

        if (canAuth) {
            try {
                val prompt = BiometricPrompt.Builder(activity)
                    .setTitle(activity.getString(R.string.parent_auth_title))
                    .setSubtitle(activity.getString(R.string.parent_auth_subtitle))
                    .setAllowedAuthenticators(authenticators)
                    .build()

                val cancellation = CancellationSignal()
                prompt.authenticate(
                    cancellation,
                    ContextCompat.getMainExecutor(activity),
                    object : BiometricPrompt.AuthenticationCallback() {
                        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                            onSuccess()
                        }

                        override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                            if (errorCode == BiometricPrompt.BIOMETRIC_ERROR_NO_DEVICE_CREDENTIAL ||
                                errorCode == BiometricPrompt.BIOMETRIC_ERROR_HW_UNAVAILABLE ||
                                errorCode == BiometricPrompt.BIOMETRIC_ERROR_NO_BIOMETRICS
                            ) {
                                showMathFallbackDialog(activity, onSuccess)
                            }
                        }
                    }
                )
                return
            } catch (_: Exception) {
            }
        }

        showMathFallbackDialog(activity, onSuccess)
    }

    private fun showMathFallbackDialog(activity: Activity, onSuccess: () -> Unit) {
        val a = Random.nextInt(12, 39)
        val b = Random.nextInt(11, 29)
        val expected = a + b

        val box = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
        }

        val promptTv = TextView(activity).apply {
            text = activity.getString(R.string.parent_math_prompt, a, b)
            textSize = 16f
            setTextColor(SahlUi.color(activity, R.color.sahl_text_primary))
            SahlUi.applyFont(this, bold = true)
            setPadding(0, 0, 0, SahlUi.dp(activity, 10f))
        }
        val errorTv = TextView(activity).apply {
            text = ""
            textSize = 13f
            setTextColor(SahlUi.color(activity, R.color.sahl_danger))
            SahlUi.applyFont(this)
            setPadding(0, SahlUi.dp(activity, 6f), 0, 0)
        }
        val input = EditText(activity).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            gravity = Gravity.CENTER
            textSize = 18f
            setTextColor(SahlUi.color(activity, R.color.sahl_text_primary))
            SahlUi.applyFont(this, bold = true)
            background = SahlUi.roundedDrawable(
                fillColor = SahlUi.color(activity, R.color.sahl_surface_elevated),
                radiusPx = SahlUi.dpF(activity, 14f),
                strokeColor = SahlUi.color(activity, R.color.sahl_outline),
                strokeWidthPx = SahlUi.dp(activity, 1f).coerceAtLeast(1)
            )
            setPadding(
                SahlUi.dp(activity, 14f),
                SahlUi.dp(activity, 12f),
                SahlUi.dp(activity, 14f),
                SahlUi.dp(activity, 12f)
            )
        }

        box.addView(promptTv)
        box.addView(input)
        box.addView(errorTv)

        var dialogRef: android.app.Dialog? = null
        dialogRef = SahlUi.sahlAlertDialog(
            c = activity,
            title = activity.getString(R.string.parent_math_title),
            customView = box,
            positiveText = activity.getString(R.string.unlock),
            autoDismissPositive = false,
            onPositive = {
                val answer = input.text?.toString()?.trim()?.toIntOrNull()
                if (answer == expected) {
                    dialogRef?.dismiss()
                    onSuccess()
                } else {
                    errorTv.text = activity.getString(R.string.parent_math_wrong)
                    input.setText("")
                }
            },
            negativeText = activity.getString(R.string.cancel)
        )
    }
}
