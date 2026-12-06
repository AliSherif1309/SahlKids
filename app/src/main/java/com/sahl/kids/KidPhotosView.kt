package com.sahl.kids

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.view.GestureDetector
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import java.io.File
import java.util.concurrent.Executors
import kotlin.math.abs

/**
 * Read-only toddler photo album displaying only photos explicitly copied by the parent
 * into filesDir/kid_photos/. Horizontal swipe left/right with indicator dots.
 * Zero delete, edit, share, or info controls.
 */
class KidPhotosView(
    context: Context,
    private val audio: KidAudio,
    onHome: () -> Unit
) : FrameLayout(context) {

    private val loader = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())
    private val photos: List<File> = KidPhotoStore.listPhotos(context)
    private var currentIndex = 0
    private var currentBitmap: Bitmap? = null

    private val imageView: ImageView
    private val dotsRow: LinearLayout

    init {
        setBackgroundColor(SahlUi.color(context, R.color.sahl_surface))

        imageView = ImageView(context).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
        }
        addView(imageView)

        dotsRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = SahlUi.roundedDrawable(Color.argb(120, 11, 40, 33), SahlUi.dpF(context, 16f))
            setPadding(SahlUi.dp(context, 12f), SahlUi.dp(context, 8f), SahlUi.dp(context, 12f), SahlUi.dp(context, 8f))
        }

        if (photos.isEmpty()) {
            addView(buildEmptyState(), LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        } else {
            addView(
                dotsRow,
                LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply {
                    bottomMargin = SahlUi.dp(context, 28f)
                }
            )
            setupSwipeGestures()
            showPhoto(0, animateDir = 0)
        }

        addView(KidChrome.homePill(context, audio, onHome))
    }

    private fun buildEmptyState(): View {
        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(SahlUi.dp(context, 32f), 0, SahlUi.dp(context, 32f), 0)
            addView(
                FrameLayout(context).apply {
                    background = SahlUi.roundedDrawable(
                        fillColor = SahlUi.color(context, R.color.kid_tile_photos),
                        radiusPx = SahlUi.dpF(context, 28f),
                        strokeColor = SahlUi.color(context, R.color.sahl_gold),
                        strokeWidthPx = SahlUi.dp(context, 2f)
                    )
                    addView(
                        SahlUi.iconView(
                            context,
                            R.drawable.ic_photos,
                            sizeDp = 52f,
                            tintColor = SahlUi.color(context, R.color.kid_tile_photos_accent)
                        ),
                        LayoutParams(SahlUi.dp(context, 52f), SahlUi.dp(context, 52f), Gravity.CENTER)
                    )
                },
                LinearLayout.LayoutParams(SahlUi.dp(context, 112f), SahlUi.dp(context, 112f)).apply {
                    bottomMargin = SahlUi.dp(context, 20f)
                }
            )
            addView(TextView(context).apply {
                text = context.getString(R.string.photos_empty_kid)
                textSize = 18f
                gravity = Gravity.CENTER
                setTextColor(SahlUi.color(context, R.color.sahl_text_secondary))
                SahlUi.applyFont(this, bold = true)
            })
        }
    }

    private fun setupSwipeGestures() {
        val detector = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent): Boolean = true

            override fun onFling(
                e1: MotionEvent?,
                e2: MotionEvent,
                velocityX: Float,
                velocityY: Float
            ): Boolean {
                if (e1 == null) return false
                val dx = e2.x - e1.x
                val dy = e2.y - e1.y
                if (abs(dx) > abs(dy) && abs(dx) > SahlUi.dpF(context, 40f)) {
                    if (dx < 0) nextPhoto() else prevPhoto()
                    return true
                }
                return false
            }

            override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                if (photos.size > 1) {
                    if (e.x > width * 0.5f) nextPhoto() else prevPhoto()
                }
                return true
            }
        })

        imageView.isClickable = true
        imageView.setOnTouchListener { _, event ->
            detector.onTouchEvent(event)
            true
        }
    }

    private fun nextPhoto() {
        if (photos.size <= 1) return
        val next = (currentIndex + 1) % photos.size
        audio.tapHaptic()
        audio.playPop(high = true)
        showPhoto(next, animateDir = 1)
    }

    private fun prevPhoto() {
        if (photos.size <= 1) return
        val prev = if (currentIndex - 1 < 0) photos.lastIndex else currentIndex - 1
        audio.tapHaptic()
        audio.playPop(high = false)
        showPhoto(prev, animateDir = -1)
    }

    private fun showPhoto(index: Int, animateDir: Int) {
        currentIndex = index
        updateDots()
        val file = photos[index]
        loader.execute {
            val bmp = try {
                BitmapFactory.decodeFile(file.absolutePath)
            } catch (_: Exception) {
                null
            }
            mainHandler.post {
                if (!isAttachedToWindow && currentBitmap != null) {
                    bmp?.recycle()
                    return@post
                }
                val old = currentBitmap
                currentBitmap = bmp
                if (animateDir != 0) {
                    val shift = SahlUi.dpF(context, 48f) * animateDir
                    imageView.alpha = 0.25f
                    imageView.translationX = shift
                    imageView.setImageBitmap(bmp)
                    imageView.animate().alpha(1f).translationX(0f).setDuration(190L).start()
                } else {
                    imageView.setImageBitmap(bmp)
                }
                if (old != null && old !== bmp && !old.isRecycled) {
                    old.recycle()
                }
            }
        }
    }

    private fun updateDots() {
        dotsRow.removeAllViews()
        val maxDots = photos.size.coerceAtMost(12)
        val activeDot = if (photos.size <= 12) currentIndex else (currentIndex * maxDots) / photos.size
        val gold = SahlUi.color(context, R.color.sahl_gold)
        for (i in 0 until maxDots) {
            val isSelected = i == activeDot
            val size = SahlUi.dp(context, if (isSelected) 10f else 7f)
            dotsRow.addView(
                View(context).apply {
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(if (isSelected) gold else Color.argb(145, 255, 255, 255))
                    }
                },
                LinearLayout.LayoutParams(size, size).apply {
                    val m = SahlUi.dp(context, 4f)
                    setMargins(m, 0, m, 0)
                }
            )
        }
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        loader.shutdownNow()
        imageView.setImageDrawable(null)
        currentBitmap?.let { if (!it.isRecycled) it.recycle() }
        currentBitmap = null
    }
}
