package com.sahl.kids

import android.Manifest
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import java.util.concurrent.Executors

/**
 * Single-Activity host for Sahl Kids.
 * Swaps views inside a single root container so Android Screen Pinning (startLockTask)
 * never drops or flickers between Kid Home, the 6 mini-apps, and the Calm Sleep Screen.
 */
class MainActivity : ComponentActivity() {

    private enum class Screen { PARENT, KID_HOME, MINI_APP, SLEEP }

    private lateinit var rootContainer: FrameLayout
    private lateinit var prefs: ParentPrefs
    private lateinit var audio: KidAudio

    private var config: ParentConfig = ParentConfig()
    private var currentScreen: Screen = Screen.PARENT
    private var parentPanelView: ParentPanelView? = null
    private var sleepTimerState: SleepTimerState = SleepTimerState.reset()

    private val ioExecutor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    private val sleepTicker = object : Runnable {
        override fun run() {
            if (currentScreen == Screen.PARENT || currentScreen == Screen.SLEEP) return
            val evaluated = SleepTimerState.evaluate(sleepTimerState, System.currentTimeMillis())
            sleepTimerState = evaluated
            if (evaluated.expired) {
                showSleepScreen()
            } else if (evaluated.active) {
                mainHandler.postDelayed(this, 5000L)
            }
        }
    }

    private val pickPhotosLauncher = registerForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNullOrEmpty()) return@registerForActivityResult
        ioExecutor.execute {
            val added = KidPhotoStore.importPhotos(this, uris)
            mainHandler.post {
                if (added > 0) {
                    Toast.makeText(this, getString(R.string.photos_added_toast, added), Toast.LENGTH_SHORT).show()
                }
                parentPanelView?.refreshStatus()
            }
        }
    }

    private val cameraPermLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ ->
        parentPanelView?.refreshStatus()
    }

    private val exportBackupLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        ioExecutor.execute {
            val ok = try {
                contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(ParentConfig.toBackupJson(config).toByteArray(Charsets.UTF_8))
                }
                true
            } catch (_: Exception) {
                false
            }
            mainHandler.post {
                Toast.makeText(
                    this,
                    getString(if (ok) R.string.backup_exported else R.string.backup_invalid),
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    private val importBackupLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        ioExecutor.execute {
            val restored = try {
                contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    ?.let { ParentConfig.fromBackupJson(it) }
            } catch (_: Exception) {
                null
            }
            mainHandler.post {
                if (restored != null) {
                    config = restored
                    prefs.save(config)
                    syncAudioPrefs()
                    Toast.makeText(this, getString(R.string.backup_imported), Toast.LENGTH_SHORT).show()
                    if (currentScreen == Screen.PARENT) showParentDashboard()
                } else {
                    Toast.makeText(this, getString(R.string.backup_invalid), Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SahlCore.catchCrashes(this)

        prefs = ParentPrefs(this)
        config = prefs.load()
        audio = KidAudio(this)
        syncAudioPrefs()

        rootContainer = FrameLayout(this)
        setContentView(rootContainer)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when (currentScreen) {
                    Screen.PARENT -> {
                        isEnabled = false
                        onBackPressedDispatcher.onBackPressed()
                    }
                    Screen.MINI_APP -> showKidHome()
                    Screen.KID_HOME, Screen.SLEEP -> {
                        // Back is intentionally trapped in Kid Mode.
                    }
                }
            }
        })

        showParentDashboard()
    }

    override fun onResume() {
        super.onResume()
        if (currentScreen == Screen.PARENT) {
            KidLockManager.applyKidImmersive(this, false)
            parentPanelView?.refreshStatus()
        } else {
            KidLockManager.applyKidImmersive(this, true)
            if (sleepTimerState.active && !sleepTimerState.expired) {
                val evaluated = SleepTimerState.evaluate(sleepTimerState, System.currentTimeMillis())
                sleepTimerState = evaluated
                if (evaluated.expired) {
                    showSleepScreen()
                } else {
                    mainHandler.removeCallbacks(sleepTicker)
                    mainHandler.postDelayed(sleepTicker, 1000L)
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        mainHandler.removeCallbacks(sleepTicker)
        ioExecutor.shutdownNow()
        audio.release()
    }

    private fun syncAudioPrefs() {
        audio.soundEnabled = config.soundEnabled
        audio.hapticsEnabled = config.hapticsEnabled
    }

    private fun showParentDashboard() {
        currentScreen = Screen.PARENT
        mainHandler.removeCallbacks(sleepTicker)
        sleepTimerState = SleepTimerState.reset()
        KidLockManager.applyKidImmersive(this, false)

        val panel = ParentPanelView(this, config, object : ParentPanelView.Callbacks {
            override fun onStartKidMode() = handleStartKidModeClicked()
            override fun onOpenPinningSettings() = KidLockManager.openPinningSettings(this@MainActivity)
            override fun onRequestCameraPermission() = cameraPermLauncher.launch(Manifest.permission.CAMERA)
            override fun onPickPhotos() = pickPhotosLauncher.launch(arrayOf("image/*"))
            override fun onDeletePhoto(filename: String) {
                KidPhotoStore.deletePhoto(this@MainActivity, filename)
            }
            override fun onClearAllPhotos() {
                KidPhotoStore.deleteAll(this@MainActivity)
            }
            override fun onConfigChanged(newConfig: ParentConfig) {
                config = newConfig
                prefs.save(config)
                syncAudioPrefs()
            }
            override fun onExportBackup() {
                exportBackupLauncher.launch(ParentConfig.BACKUP_FILENAME)
            }
            override fun onImportBackup() {
                importBackupLauncher.launch(arrayOf("application/json", "*/*"))
            }
        })
        parentPanelView = panel
        swapRoot(panel)
    }

    private fun handleStartKidModeClicked() {
        val status = KidLockManager.getPinningStatus(this)
        if (status == KidLockManager.PinningStatus.SETUP) {
            SahlUi.sahlAlertDialog(
                c = this,
                title = getString(R.string.pinning_warning_title),
                message = getString(R.string.pinning_warning_message),
                positiveText = getString(R.string.open_setting_now),
                onPositive = { KidLockManager.openPinningSettings(this) },
                negativeText = getString(R.string.start_soft_locked),
                onNegative = { enterKidMode(pinWithOs = false) }
            )
            return
        }
        enterKidMode(pinWithOs = true)
    }

    private fun enterKidMode(pinWithOs: Boolean) {
        if (pinWithOs) {
            KidLockManager.startPinning(this)
        }
        KidLockManager.applyKidImmersive(this, true)
        sleepTimerState = SleepTimerState.start(config.sleepTimerMinutes, System.currentTimeMillis())
        mainHandler.removeCallbacks(sleepTicker)
        if (sleepTimerState.active) {
            mainHandler.postDelayed(sleepTicker, 5000L)
        }
        showKidHome()
    }

    private fun showKidHome() {
        currentScreen = Screen.KID_HOME
        parentPanelView = null
        val home = KidHomeView(
            context = this,
            config = config,
            audio = audio,
            onSelectApp = { app -> openMiniApp(app) },
            onParentExitRequested = { requestParentExit() }
        )
        swapRoot(home)
    }

    private fun openMiniApp(app: KidMiniApp) {
        currentScreen = Screen.MINI_APP
        val view: View = when (app) {
            KidMiniApp.PHOTOS -> KidPhotosView(this, audio) { showKidHome() }
            KidMiniApp.PHONE -> KidPhoneView(this, audio) { showKidHome() }
            KidMiniApp.CAMERA -> KidCameraView(this, this, audio) { showKidHome() }
            KidMiniApp.SWITCHES -> KidSwitchesView(this, audio) { showKidHome() }
            KidMiniApp.DOODLE -> KidDoodleView(this, audio) { showKidHome() }
            KidMiniApp.MUSIC -> KidMusicView(this, audio) { showKidHome() }
        }
        swapRoot(view)
    }

    private fun showSleepScreen() {
        currentScreen = Screen.SLEEP
        mainHandler.removeCallbacks(sleepTicker)
        val sleepView = KidSleepView(this) { requestParentExit() }
        sleepView.alpha = 0f
        swapRoot(sleepView)
        sleepView.animate().alpha(1f).setDuration(650L).start()
    }

    private fun requestParentExit() {
        KidLockManager.authenticateParent(this) {
            KidLockManager.stopPinning(this)
            showParentDashboard()
        }
    }

    private fun swapRoot(view: View) {
        rootContainer.removeAllViews()
        rootContainer.addView(
            view,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        rootContainer.requestApplyInsets()
    }
}
