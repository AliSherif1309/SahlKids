package com.sahl.kids

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import java.io.File

class ParentPanelView(
    context: Context,
    private var config: ParentConfig,
    private val callbacks: Callbacks
) : FrameLayout(context) {

    interface Callbacks {
        fun onStartKidMode()
        fun onOpenPinningSettings()
        fun onRequestCameraPermission()
        fun onPickPhotos()
        fun onDeletePhoto(filename: String)
        fun onClearAllPhotos()
        fun onConfigChanged(newConfig: ParentConfig)
        fun onExportBackup()
        fun onImportBackup()
    }

    private val contentColumn: LinearLayout
    private val pinningBanner: LinearLayout
    private val pinningSubtitleTv: TextView
    private val pinningBadgeSlot: FrameLayout
    private val pinningActionSlot: FrameLayout
    private val cameraSubtitleTv: TextView
    private val cameraBadgeSlot: FrameLayout
    private val photosCountTv: TextView
    private val managePhotosBtn: View

    init {
        setBackgroundColor(SahlUi.color(context, R.color.sahl_surface))

        val baseH = SahlUi.dp(context, 18f)
        val baseTop = SahlUi.dp(context, 20f)
        val baseBot = SahlUi.dp(context, 28f)

        contentColumn = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(baseH, baseTop, baseH, baseBot)
        }

        // Header
        val header = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(SahlUi.dp(context, 4f), 0, SahlUi.dp(context, 4f), SahlUi.dp(context, 16f))
        }
        val titleCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            addView(TextView(context).apply {
                text = context.getString(R.string.parent_dashboard_title)
                textSize = 26f
                setTextColor(SahlUi.color(context, R.color.sahl_text_primary))
                SahlUi.applyFont(this, bold = true)
            })
            addView(TextView(context).apply {
                text = context.getString(R.string.parent_dashboard_subtitle)
                textSize = 13.5f
                setTextColor(SahlUi.color(context, R.color.sahl_text_secondary))
                SahlUi.applyFont(this)
                setPadding(0, SahlUi.dp(context, 2f), 0, 0)
            })
        }
        header.addView(titleCol)
        contentColumn.addView(header)

        // Prominent Start Kid Mode CTA
        val startCta = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = SahlUi.rippleDrawable(
                c = context,
                fillColor = SahlUi.color(context, R.color.sahl_emerald),
                radiusDp = 24f,
                strokeColor = SahlUi.color(context, R.color.sahl_gold),
                strokeWidthDp = 1.75f
            )
            elevation = SahlUi.dpF(context, 3f)
            minimumHeight = SahlUi.dp(context, 58f)
            setPadding(SahlUi.dp(context, 20f), SahlUi.dp(context, 14f), SahlUi.dp(context, 20f), SahlUi.dp(context, 14f))
            isClickable = true
            isFocusable = true
            setOnClickListener { callbacks.onStartKidMode() }
            addView(
                SahlUi.iconView(context, R.drawable.ic_play, sizeDp = 24f, tintColor = Color.WHITE).apply {
                    (layoutParams as LinearLayout.LayoutParams).marginEnd = SahlUi.dp(context, 10f)
                }
            )
            addView(TextView(context).apply {
                text = context.getString(R.string.start_kid_mode)
                textSize = 16.5f
                setTextColor(Color.WHITE)
                SahlUi.applyFont(this, bold = true)
            })
        }
        contentColumn.addView(
            startCta,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = SahlUi.dp(context, 14f)
            }
        )

        // Top Setup Banner (visible until Screen Pinning is enabled)
        pinningBanner = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = SahlUi.roundedDrawable(
                fillColor = SahlUi.color(context, R.color.sahl_status_setup_bg),
                radiusPx = SahlUi.dpF(context, 20f),
                strokeColor = SahlUi.color(context, R.color.sahl_gold),
                strokeWidthPx = SahlUi.dp(context, 1.25f)
            )
            setPadding(SahlUi.dp(context, 16f), SahlUi.dp(context, 14f), SahlUi.dp(context, 16f), SahlUi.dp(context, 14f))
            addView(TextView(context).apply {
                text = context.getString(R.string.pinning_banner_title)
                textSize = 15.5f
                setTextColor(SahlUi.color(context, R.color.sahl_status_setup_fg))
                SahlUi.applyFont(this, bold = true)
            })
            addView(TextView(context).apply {
                text = context.getString(R.string.pinning_banner_hint)
                textSize = 13f
                setTextColor(SahlUi.color(context, R.color.sahl_status_setup_fg))
                SahlUi.applyFont(this)
                setPadding(0, SahlUi.dp(context, 4f), 0, SahlUi.dp(context, 12f))
            })
            addView(
                SahlUi.pillButton(
                    c = context,
                    label = context.getString(R.string.enable_pinning),
                    style = SahlUi.PillStyle.PRIMARY,
                    iconRes = R.drawable.ic_shield
                ) { callbacks.onOpenPinningSettings() },
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            )
        }
        contentColumn.addView(
            pinningBanner,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = SahlUi.dp(context, 16f)
            }
        )

        // Section 1: Setup & Lock Readiness
        contentColumn.addView(SahlUi.sectionTitle(context, context.getString(R.string.section_setup)))
        val setupCard = SahlUi.card(context)

        pinningSubtitleTv = TextView(context).apply {
            textSize = 12.5f
            setTextColor(SahlUi.color(context, R.color.sahl_text_secondary))
            SahlUi.applyFont(this)
            setPadding(0, SahlUi.dp(context, 2f), 0, 0)
        }
        pinningBadgeSlot = FrameLayout(context)
        pinningActionSlot = FrameLayout(context)

        val pinningRow = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(SahlUi.dp(context, 4f), SahlUi.dp(context, 12f), SahlUi.dp(context, 4f), SahlUi.dp(context, 12f))
        }
        val pinningHeader = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(
                SahlUi.iconView(context, R.drawable.ic_shield, sizeDp = 20f, tintColor = SahlUi.color(context, R.color.sahl_emerald)).apply {
                    (layoutParams as LinearLayout.LayoutParams).marginEnd = SahlUi.dp(context, 12f)
                }
            )
            val labelCol = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = SahlUi.dp(context, 10f)
                }
                addView(TextView(context).apply {
                    text = context.getString(R.string.row_screen_pinning)
                    textSize = 15f
                    setTextColor(SahlUi.color(context, R.color.sahl_text_primary))
                    SahlUi.applyFont(this)
                })
                addView(pinningSubtitleTv)
            }
            addView(labelCol)
            addView(
                pinningBadgeSlot,
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            )
        }
        pinningRow.addView(pinningHeader)
        pinningRow.addView(
            pinningActionSlot,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = SahlUi.dp(context, 10f)
                marginStart = SahlUi.dp(context, 32f)
            }
        )
        setupCard.addView(pinningRow)
        setupCard.addView(SahlUi.divider(context))

        // Camera permission row
        cameraSubtitleTv = TextView(context).apply {
            textSize = 12.5f
            setTextColor(SahlUi.color(context, R.color.sahl_text_secondary))
            SahlUi.applyFont(this)
            setPadding(0, SahlUi.dp(context, 2f), 0, 0)
        }
        cameraBadgeSlot = FrameLayout(context)
        val cameraRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(SahlUi.dp(context, 4f), SahlUi.dp(context, 12f), SahlUi.dp(context, 4f), SahlUi.dp(context, 12f))
            addView(
                SahlUi.iconView(context, R.drawable.ic_camera, sizeDp = 20f, tintColor = SahlUi.color(context, R.color.sahl_emerald)).apply {
                    (layoutParams as LinearLayout.LayoutParams).marginEnd = SahlUi.dp(context, 12f)
                }
            )
            val labelCol = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = SahlUi.dp(context, 10f)
                }
                addView(TextView(context).apply {
                    text = context.getString(R.string.row_camera_perm)
                    textSize = 15f
                    setTextColor(SahlUi.color(context, R.color.sahl_text_primary))
                    SahlUi.applyFont(this)
                })
                addView(cameraSubtitleTv)
            }
            addView(labelCol)
            addView(
                cameraBadgeSlot,
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            )
        }
        setupCard.addView(cameraRow)
        contentColumn.addView(setupCard)

        // Section 2: Safe Photos Manager
        contentColumn.addView(SahlUi.sectionTitle(context, context.getString(R.string.section_photos)))
        val photosCard = SahlUi.card(context)
        photosCountTv = TextView(context).apply {
            textSize = 15.5f
            setTextColor(SahlUi.color(context, R.color.sahl_text_primary))
            SahlUi.applyFont(this, bold = true)
        }
        managePhotosBtn = SahlUi.pillButton(context, context.getString(R.string.manage_photos), SahlUi.PillStyle.OUTLINED) {
            showManagePhotosDialog()
        }
        val photosBox = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(SahlUi.dp(context, 4f), SahlUi.dp(context, 12f), SahlUi.dp(context, 4f), SahlUi.dp(context, 12f))
            addView(photosCountTv)
            addView(TextView(context).apply {
                text = context.getString(R.string.photos_subtitle)
                textSize = 12.5f
                setTextColor(SahlUi.color(context, R.color.sahl_text_secondary))
                SahlUi.applyFont(this)
                setPadding(0, SahlUi.dp(context, 2f), 0, SahlUi.dp(context, 12f))
            })
            val btnRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                addView(
                    SahlUi.pillButton(
                        c = context,
                        label = context.getString(R.string.add_photos),
                        style = SahlUi.PillStyle.TONAL,
                        iconRes = R.drawable.ic_add
                    ) { callbacks.onPickPhotos() },
                    LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        marginEnd = SahlUi.dp(context, 10f)
                    }
                )
                addView(
                    managePhotosBtn,
                    LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                )
            }
            addView(btnRow)
        }
        photosCard.addView(photosBox)
        contentColumn.addView(photosCard)

        // Section 3: Mini-Apps Toggles
        contentColumn.addView(SahlUi.sectionTitle(context, context.getString(R.string.section_mini_apps)))
        val appsCard = SahlUi.card(context)
        val appSpecs = listOf(
            Triple(KidMiniApp.PHOTOS, R.string.app_photos, R.string.app_photos_desc) to R.drawable.ic_photos,
            Triple(KidMiniApp.PHONE, R.string.app_phone, R.string.app_phone_desc) to R.drawable.ic_phone,
            Triple(KidMiniApp.CAMERA, R.string.app_camera, R.string.app_camera_desc) to R.drawable.ic_camera,
            Triple(KidMiniApp.SWITCHES, R.string.app_switches, R.string.app_switches_desc) to R.drawable.ic_switches,
            Triple(KidMiniApp.DOODLE, R.string.app_doodle, R.string.app_doodle_desc) to R.drawable.ic_doodle,
            Triple(KidMiniApp.MUSIC, R.string.app_music, R.string.app_music_desc) to R.drawable.ic_music
        )
        appSpecs.forEachIndexed { idx, (meta, iconRes) ->
            val (app, titleRes, descRes) = meta
            appsCard.addView(
                SahlUi.toggleRow(
                    c = context,
                    label = context.getString(titleRes),
                    initial = config.isEnabled(app),
                    subtitle = context.getString(descRes),
                    iconRes = iconRes
                ) { enabled ->
                    config = config.withAppEnabled(app, enabled)
                    callbacks.onConfigChanged(config)
                }
            )
            if (idx < appSpecs.lastIndex) appsCard.addView(SahlUi.divider(context))
        }
        contentColumn.addView(appsCard)

        // Section 4: Sound, Haptics & Sleep Timer
        contentColumn.addView(SahlUi.sectionTitle(context, context.getString(R.string.section_comfort)))
        val comfortCard = SahlUi.card(context)
        comfortCard.addView(
            SahlUi.toggleRow(
                c = context,
                label = context.getString(R.string.pref_sound),
                initial = config.soundEnabled,
                subtitle = context.getString(R.string.pref_sound_sub),
                iconRes = R.drawable.ic_sound
            ) { enabled ->
                config = config.copy(soundEnabled = enabled)
                callbacks.onConfigChanged(config)
            }
        )
        comfortCard.addView(SahlUi.divider(context))
        comfortCard.addView(
            SahlUi.toggleRow(
                c = context,
                label = context.getString(R.string.pref_haptics),
                initial = config.hapticsEnabled,
                subtitle = context.getString(R.string.pref_haptics_sub),
                iconRes = R.drawable.ic_vibrate
            ) { enabled ->
                config = config.copy(hapticsEnabled = enabled)
                callbacks.onConfigChanged(config)
            }
        )
        comfortCard.addView(SahlUi.divider(context))
        comfortCard.addView(
            SahlUi.choiceRow(
                c = context,
                label = context.getString(R.string.pref_sleep_timer),
                initialValue = formatTimerLabel(config.sleepTimerMinutes),
                iconRes = R.drawable.ic_timer
            ) { valueTv ->
                val options = ParentConfig.ALLOWED_TIMER_MINUTES
                val labels = options.map { formatTimerLabel(it) }
                val currentIdx = options.indexOf(config.sleepTimerMinutes).coerceAtLeast(0)
                SahlUi.showBottomSheetPicker(
                    c = context,
                    title = context.getString(R.string.timer_picker_title),
                    items = labels,
                    selectedIndex = currentIdx
                ) { pickedIdx ->
                    val minutes = options[pickedIdx]
                    config = config.copy(sleepTimerMinutes = minutes)
                    valueTv.text = formatTimerLabel(minutes)
                    callbacks.onConfigChanged(config)
                }
            }
        )
        contentColumn.addView(comfortCard)

        // Section 5: Backup & Sahl Suite
        contentColumn.addView(SahlUi.sectionTitle(context, context.getString(R.string.section_backup)))
        val backupCard = SahlUi.card(context)
        val backupBtns = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(SahlUi.dp(context, 4f), SahlUi.dp(context, 12f), SahlUi.dp(context, 4f), SahlUi.dp(context, 12f))
            addView(
                SahlUi.pillButton(
                    c = context,
                    label = context.getString(R.string.export_settings),
                    style = SahlUi.PillStyle.TONAL,
                    iconRes = R.drawable.ic_backup
                ) { callbacks.onExportBackup() },
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    marginEnd = SahlUi.dp(context, 10f)
                }
            )
            addView(
                SahlUi.pillButton(
                    c = context,
                    label = context.getString(R.string.import_settings),
                    style = SahlUi.PillStyle.OUTLINED,
                    iconRes = R.drawable.ic_restore
                ) { callbacks.onImportBackup() },
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            )
        }
        backupCard.addView(backupBtns)
        backupCard.addView(SahlUi.divider(context))
        backupCard.addView(
            LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(SahlUi.dp(context, 4f), SahlUi.dp(context, 10f), SahlUi.dp(context, 4f), SahlUi.dp(context, 8f))
                addView(TextView(context).apply {
                    text = context.getString(R.string.sahl_suite_title)
                    textSize = 13.5f
                    setTextColor(SahlUi.color(context, R.color.sahl_text_secondary))
                    SahlUi.applyFont(this, bold = true)
                })
                addView(SahlUi.offlineSahlSuiteStrip(context))
            }
        )
        contentColumn.addView(backupCard)

        val scroll = ScrollView(context).apply {
            isVerticalScrollBarEnabled = false
            addView(contentColumn)
        }
        ViewCompat.setOnApplyWindowInsetsListener(contentColumn) { v, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.statusBars() or
                    WindowInsetsCompat.Type.displayCutout() or
                    WindowInsetsCompat.Type.navigationBars()
            )
            v.setPadding(baseH + bars.left, baseTop + bars.top, baseH + bars.right, baseBot + bars.bottom)
            insets
        }
        addView(scroll, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))

        refreshStatus()
    }

    fun refreshStatus() {
        // 1. Screen Pinning status
        val pinStatus = KidLockManager.getPinningStatus(context)
        pinningBanner.visibility = if (pinStatus == KidLockManager.PinningStatus.READY) View.GONE else View.VISIBLE
        pinningBadgeSlot.removeAllViews()
        pinningActionSlot.removeAllViews()

        when (pinStatus) {
            KidLockManager.PinningStatus.READY -> {
                pinningSubtitleTv.text = context.getString(R.string.row_screen_pinning_ready)
                pinningBadgeSlot.addView(
                    SahlUi.statusBadge(context, context.getString(R.string.status_ready), SahlUi.BadgeTone.READY)
                )
                pinningActionSlot.visibility = View.GONE
            }
            KidLockManager.PinningStatus.SETUP -> {
                pinningSubtitleTv.text = context.getString(R.string.row_screen_pinning_setup)
                pinningBadgeSlot.addView(
                    SahlUi.statusBadge(context, context.getString(R.string.status_setup), SahlUi.BadgeTone.SETUP)
                )
                pinningActionSlot.visibility = View.VISIBLE
                pinningActionSlot.addView(
                    SahlUi.pillButton(context, context.getString(R.string.enable_pinning), SahlUi.PillStyle.TONAL) {
                        callbacks.onOpenPinningSettings()
                    }
                )
            }
            KidLockManager.PinningStatus.CHECK -> {
                pinningSubtitleTv.text = context.getString(R.string.row_screen_pinning_check)
                pinningBadgeSlot.addView(
                    SahlUi.statusBadge(context, context.getString(R.string.status_check), SahlUi.BadgeTone.CHECK)
                )
                pinningActionSlot.visibility = View.VISIBLE
                pinningActionSlot.addView(
                    SahlUi.pillButton(context, context.getString(R.string.enable_pinning), SahlUi.PillStyle.OUTLINED) {
                        callbacks.onOpenPinningSettings()
                    }
                )
            }
        }

        // 2. Camera permission status
        val hasCamera = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        cameraBadgeSlot.removeAllViews()
        if (hasCamera) {
            cameraSubtitleTv.text = context.getString(R.string.row_camera_perm_ready)
            cameraBadgeSlot.addView(
                SahlUi.statusBadge(context, context.getString(R.string.status_granted), SahlUi.BadgeTone.READY)
            )
        } else {
            cameraSubtitleTv.text = context.getString(R.string.row_camera_perm_needed)
            cameraBadgeSlot.addView(
                SahlUi.pillButton(context, context.getString(R.string.grant), SahlUi.PillStyle.TONAL) {
                    callbacks.onRequestCameraPermission()
                }
            )
        }

        // 3. Safe Photos count
        val count = KidPhotoStore.listPhotos(context).size
        photosCountTv.text = when (count) {
            0 -> context.getString(R.string.photos_count_zero)
            1 -> context.getString(R.string.photos_count_one)
            else -> context.getString(R.string.photos_count_many, count)
        }
        managePhotosBtn.visibility = if (count > 0) View.VISIBLE else View.GONE
    }

    private fun formatTimerLabel(minutes: Int): String =
        if (minutes <= 0) context.getString(R.string.timer_off)
        else context.getString(R.string.timer_min, minutes)

    private fun showManagePhotosDialog() {
        val photos = KidPhotoStore.listPhotos(context).toMutableList()
        val listBox = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }

        var dialogRef: android.app.Dialog? = null

        fun rebuildList() {
            listBox.removeAllViews()
            if (photos.isEmpty()) {
                dialogRef?.dismiss()
                refreshStatus()
                return
            }
            photos.forEachIndexed { idx, file ->
                listBox.addView(buildPhotoManageRow(file) {
                    callbacks.onDeletePhoto(file.name)
                    photos.removeAt(idx)
                    refreshStatus()
                    rebuildList()
                })
                if (idx < photos.lastIndex) listBox.addView(SahlUi.divider(context))
            }
        }
        rebuildList()

        dialogRef = SahlUi.sahlAlertDialog(
            c = context,
            title = context.getString(R.string.manage_photos_title),
            customView = listBox,
            neutralText = if (photos.isNotEmpty()) context.getString(R.string.remove_all_photos) else null,
            onNeutral = {
                callbacks.onClearAllPhotos()
                refreshStatus()
            },
            positiveText = context.getString(R.string.close)
        )
    }

    private fun buildPhotoManageRow(file: File, onRemove: () -> Unit): View {
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, SahlUi.dp(context, 8f), 0, SahlUi.dp(context, 8f))
        }
        val thumb = ImageView(context).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            val opts = BitmapFactory.Options().apply { inSampleSize = 8 }
            try {
                setImageBitmap(BitmapFactory.decodeFile(file.absolutePath, opts))
            } catch (_: Exception) {
            }
        }
        row.addView(
            thumb,
            LinearLayout.LayoutParams(SahlUi.dp(context, 54f), SahlUi.dp(context, 54f)).apply {
                marginEnd = SahlUi.dp(context, 12f)
            }
        )
        row.addView(
            TextView(context).apply {
                text = file.name
                textSize = 13f
                setTextColor(SahlUi.color(context, R.color.sahl_text_secondary))
                SahlUi.applyFont(this)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = SahlUi.dp(context, 8f)
                }
            }
        )
        row.addView(
            SahlUi.pillButton(
                c = context,
                label = context.getString(R.string.remove_photo),
                style = SahlUi.PillStyle.DANGER,
                iconRes = R.drawable.ic_delete,
                onClick = onRemove
            )
        )
        return row
    }
}
