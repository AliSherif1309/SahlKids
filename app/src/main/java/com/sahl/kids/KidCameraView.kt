package com.sahl.kids

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner

/**
 * Toy Camera: live CameraX mirror defaulting to the front camera, with a chunky flip button
 * and a giant shutter button that flashes softly, plays a click, and shows a 3-second
 * floating Polaroid bubble strictly in RAM (NEVER writes any file to disk or MediaStore).
 * Never prompts for CAMERA permission in Kid Mode.
 */
class KidCameraView(
    context: Context,
    private val lifecycleOwner: LifecycleOwner,
    private val audio: KidAudio,
    onHome: () -> Unit
) : FrameLayout(context) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var lensFacing = CameraSelector.LENS_FACING_FRONT
    private var cameraProvider: ProcessCameraProvider? = null
    private var previewView: PreviewView? = null
    private var polaroidBitmap: Bitmap? = null
    private var polaroidCard: LinearLayout? = null
    private var polaroidImage: ImageView? = null
    private var flashOverlay: View? = null

    private val hidePolaroidRunnable = Runnable {
        polaroidCard?.animate()
            ?.alpha(0f)
            ?.scaleX(0.8f)
            ?.scaleY(0.8f)
            ?.setDuration(240L)
            ?.withEndAction {
                polaroidCard?.visibility = View.GONE
                polaroidImage?.setImageDrawable(null)
                polaroidBitmap?.let { if (!it.isRecycled) it.recycle() }
                polaroidBitmap = null
            }
            ?.start()
    }

    init {
        setBackgroundColor(Color.parseColor("#0D1513"))

        val hasCamera = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED

        if (hasCamera) {
            setupLiveCamera()
        } else {
            addView(buildLockedState(), LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        }

        addView(KidChrome.homePill(context, audio, onHome))
    }

    private fun buildLockedState(): View {
        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(SahlUi.color(context, R.color.sahl_surface))
            setPadding(SahlUi.dp(context, 32f), 0, SahlUi.dp(context, 32f), 0)
            addView(
                FrameLayout(context).apply {
                    background = SahlUi.roundedDrawable(
                        fillColor = SahlUi.color(context, R.color.kid_tile_camera),
                        radiusPx = SahlUi.dpF(context, 28f),
                        strokeColor = SahlUi.color(context, R.color.sahl_gold),
                        strokeWidthPx = SahlUi.dp(context, 2f)
                    )
                    addView(
                        SahlUi.iconView(
                            context,
                            R.drawable.ic_camera,
                            sizeDp = 52f,
                            tintColor = SahlUi.color(context, R.color.kid_tile_camera_accent)
                        ),
                        LayoutParams(SahlUi.dp(context, 52f), SahlUi.dp(context, 52f), Gravity.CENTER)
                    )
                },
                LinearLayout.LayoutParams(SahlUi.dp(context, 112f), SahlUi.dp(context, 112f)).apply {
                    bottomMargin = SahlUi.dp(context, 18f)
                }
            )
            addView(TextView(context).apply {
                text = context.getString(R.string.camera_locked_title)
                textSize = 22f
                gravity = Gravity.CENTER
                setTextColor(SahlUi.color(context, R.color.sahl_text_primary))
                SahlUi.applyFont(this, bold = true)
                setPadding(0, 0, 0, SahlUi.dp(context, 8f))
            })
            addView(TextView(context).apply {
                text = context.getString(R.string.camera_locked_msg)
                textSize = 15.5f
                gravity = Gravity.CENTER
                setTextColor(SahlUi.color(context, R.color.sahl_text_secondary))
                SahlUi.applyFont(this)
            })
        }
    }

    private fun setupLiveCamera() {
        val pv = PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
        previewView = pv
        addView(pv, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))

        val flash = View(context).apply {
            setBackgroundColor(Color.WHITE)
            alpha = 0f
            visibility = View.GONE
        }
        flashOverlay = flash
        addView(flash, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))

        // Floating Polaroid bubble (RAM-only snapshot)
        val pImg = ImageView(context).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
        }
        polaroidImage = pImg
        val pCard = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = SahlUi.roundedDrawable(
                fillColor = Color.WHITE,
                radiusPx = SahlUi.dpF(context, 18f),
                strokeColor = SahlUi.color(context, R.color.sahl_gold),
                strokeWidthPx = SahlUi.dp(context, 2f)
            )
            elevation = SahlUi.dpF(context, 10f)
            setPadding(SahlUi.dp(context, 10f), SahlUi.dp(context, 10f), SahlUi.dp(context, 10f), SahlUi.dp(context, 22f))
            visibility = View.GONE
            addView(pImg, LinearLayout.LayoutParams(SahlUi.dp(context, 152f), SahlUi.dp(context, 186f)))
        }
        polaroidCard = pCard
        addView(
            pCard,
            LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.END).apply {
                topMargin = SahlUi.dp(context, 84f)
                marginEnd = SahlUi.dp(context, 20f)
            }
        )

        // Bottom controls: chunky Flip button + giant Shutter button
        val controls = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(SahlUi.dp(context, 24f), SahlUi.dp(context, 16f), SahlUi.dp(context, 24f), SahlUi.dp(context, 34f))
        }

        val flipBtn = FrameLayout(context).apply {
            contentDescription = context.getString(R.string.camera_flip_desc)
            background = SahlUi.rippleDrawable(
                c = context,
                fillColor = Color.argb(210, 11, 93, 75),
                radiusDp = 34f,
                strokeColor = SahlUi.color(context, R.color.sahl_gold),
                strokeWidthDp = 2f
            )
            isClickable = true
            isFocusable = true
            setOnClickListener { v ->
                KidChrome.bounce(v)
                audio.tapHaptic()
                audio.playPop(high = true)
                lensFacing = if (lensFacing == CameraSelector.LENS_FACING_FRONT) {
                    CameraSelector.LENS_FACING_BACK
                } else {
                    CameraSelector.LENS_FACING_FRONT
                }
                bindCamera()
            }
            addView(
                SahlUi.iconView(context, R.drawable.ic_camera_flip, sizeDp = 32f, tintColor = Color.WHITE),
                LayoutParams(SahlUi.dp(context, 32f), SahlUi.dp(context, 32f), Gravity.CENTER)
            )
        }

        val shutterBtn = FrameLayout(context).apply {
            contentDescription = context.getString(R.string.camera_shutter_desc)
            background = SahlUi.rippleDrawable(
                c = context,
                fillColor = Color.WHITE,
                radiusDp = 48f,
                strokeColor = SahlUi.color(context, R.color.sahl_gold),
                strokeWidthDp = 5f
            )
            isClickable = true
            isFocusable = true
            setOnClickListener { v ->
                KidChrome.bounce(v)
                audio.tapHaptic(strong = true)
                audio.playShutterClick()
                triggerMemorySnap()
            }
            addView(
                SahlUi.iconView(context, R.drawable.ic_camera, sizeDp = 40f, tintColor = SahlUi.color(context, R.color.sahl_emerald)),
                LayoutParams(SahlUi.dp(context, 40f), SahlUi.dp(context, 40f), Gravity.CENTER)
            )
        }

        controls.addView(
            flipBtn,
            LinearLayout.LayoutParams(SahlUi.dp(context, 68f), SahlUi.dp(context, 68f)).apply {
                marginEnd = SahlUi.dp(context, 28f)
            }
        )
        controls.addView(shutterBtn, LinearLayout.LayoutParams(SahlUi.dp(context, 96f), SahlUi.dp(context, 96f)))

        addView(controls, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM))

        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            try {
                cameraProvider = future.get()
                bindCamera()
            } catch (_: Exception) {
            }
        }, ContextCompat.getMainExecutor(context))
    }

    private fun bindCamera() {
        val provider = cameraProvider ?: return
        val pv = previewView ?: return
        try {
            provider.unbindAll()
            val preview = Preview.Builder().build().also {
                it.surfaceProvider = pv.surfaceProvider
            }
            val selector = CameraSelector.Builder().requireLensFacing(lensFacing).build()
            if (provider.hasCamera(selector)) {
                provider.bindToLifecycle(lifecycleOwner, selector, preview)
            } else {
                provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview)
            }
        } catch (_: Exception) {
        }
    }

    private fun triggerMemorySnap() {
        flashOverlay?.apply {
            visibility = View.VISIBLE
            alpha = 0.85f
            animate().alpha(0f).setDuration(220L).withEndAction {
                visibility = View.GONE
            }.start()
        }

        val snap = try {
            previewView?.bitmap
        } catch (_: Exception) {
            null
        } ?: return

        val old = polaroidBitmap
        polaroidBitmap = snap
        polaroidImage?.setImageBitmap(snap)
        if (old != null && old !== snap && !old.isRecycled) old.recycle()

        mainHandler.removeCallbacks(hidePolaroidRunnable)
        polaroidCard?.apply {
            visibility = View.VISIBLE
            alpha = 0f
            scaleX = 0.7f
            scaleY = 0.7f
            rotation = -6f
            animate().alpha(1f).scaleX(1f).scaleY(1f).rotation(-3f).setDuration(220L).start()
        }
        mainHandler.postDelayed(hidePolaroidRunnable, 3000L)
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        mainHandler.removeCallbacks(hidePolaroidRunnable)
        try {
            cameraProvider?.unbindAll()
        } catch (_: Exception) {
        }
        polaroidImage?.setImageDrawable(null)
        polaroidBitmap?.let { if (!it.isRecycled) it.recycle() }
        polaroidBitmap = null
    }
}
