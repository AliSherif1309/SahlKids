package com.sahl.kids

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout

/**
 * Memory-only Finger Doodle on a warm cream full-screen canvas with smooth quadratic Bezier
 * thick strokes, 6 oversized circular color swatches, and 1 big Clear button with a gentle
 * sparkle fade. Never saves anything to disk.
 */
class KidDoodleView(
    context: Context,
    private val audio: KidAudio,
    onHome: () -> Unit
) : FrameLayout(context) {

    private val palette = intArrayOf(
        Color.parseColor("#0B5D4B"), // Sahl Emerald
        Color.parseColor("#E05A47"), // Coral Red
        Color.parseColor("#E8A317"), // Sunny Gold
        Color.parseColor("#2B78B8"), // Sky Blue
        Color.parseColor("#8B52B5"), // Berry Purple
        Color.parseColor("#24302C")  // Charcoal Ink
    )

    private val canvasView: DoodleCanvasView
    private val swatchViews = mutableListOf<View>()
    private var selectedIndex = 0

    init {
        setBackgroundColor(Color.parseColor("#FAF7F0"))

        canvasView = DoodleCanvasView(context).apply {
            activeColor = palette[0]
        }
        addView(canvasView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))

        // Top-end big Clear button with sparkle icon
        val clearBtn = FrameLayout(context).apply {
            contentDescription = context.getString(R.string.doodle_clear_desc)
            background = SahlUi.rippleDrawable(
                c = context,
                fillColor = SahlUi.color(context, R.color.sahl_surface_card),
                radiusDp = 28f,
                strokeColor = SahlUi.color(context, R.color.sahl_gold),
                strokeWidthDp = 2f
            )
            elevation = SahlUi.dpF(context, 4f)
            isClickable = true
            isFocusable = true
            setOnClickListener { v ->
                KidChrome.bounce(v)
                audio.tapHaptic(strong = true)
                audio.playPop(high = true)
                canvasView.animate()
                    .alpha(0.15f)
                    .setDuration(180L)
                    .withEndAction {
                        canvasView.clearCanvas()
                        canvasView.animate().alpha(1f).setDuration(220L).start()
                    }
                    .start()
            }
            addView(
                SahlUi.iconView(
                    context,
                    R.drawable.ic_sparkle,
                    sizeDp = 28f,
                    tintColor = SahlUi.color(context, R.color.sahl_emerald)
                ),
                LayoutParams(SahlUi.dp(context, 28f), SahlUi.dp(context, 28f), Gravity.CENTER)
            )
        }
        addView(
            clearBtn,
            LayoutParams(SahlUi.dp(context, 56f), SahlUi.dp(context, 56f), Gravity.TOP or Gravity.END).apply {
                topMargin = SahlUi.dp(context, 24f)
                marginEnd = SahlUi.dp(context, 18f)
            }
        )

        // Bottom tray with 6 oversized circular color swatches
        val swatchTray = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = SahlUi.roundedDrawable(
                fillColor = Color.argb(235, 255, 255, 255),
                radiusPx = SahlUi.dpF(context, 34f),
                strokeColor = Color.parseColor("#D8D3C4"),
                strokeWidthPx = SahlUi.dp(context, 1.5f)
            )
            elevation = SahlUi.dpF(context, 6f)
            setPadding(SahlUi.dp(context, 12f), SahlUi.dp(context, 10f), SahlUi.dp(context, 12f), SahlUi.dp(context, 10f))
        }

        palette.forEachIndexed { index, swatchColor ->
            val swatch = View(context).apply {
                isClickable = true
                isFocusable = true
                setOnClickListener { v ->
                    KidChrome.bounce(v)
                    audio.tapHaptic()
                    audio.playNote(330.0 + index * 55.0, durationMs = 130, volume = 0.16)
                    selectedIndex = index
                    canvasView.activeColor = swatchColor
                    refreshSwatches()
                }
            }
            swatchViews.add(swatch)
            swatchTray.addView(
                swatch,
                LinearLayout.LayoutParams(SahlUi.dp(context, 46f), SahlUi.dp(context, 46f)).apply {
                    val m = SahlUi.dp(context, 4f)
                    setMargins(m, 0, m, 0)
                }
            )
        }
        refreshSwatches()

        addView(
            swatchTray,
            LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply {
                bottomMargin = SahlUi.dp(context, 24f)
            }
        )

        addView(KidChrome.homePill(context, audio, onHome))
    }

    private fun refreshSwatches() {
        val gold = SahlUi.color(context, R.color.sahl_gold)
        swatchViews.forEachIndexed { idx, view ->
            val selected = idx == selectedIndex
            view.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(palette[idx])
                if (selected) {
                    setStroke(SahlUi.dp(context, 4f), gold)
                } else {
                    setStroke(SahlUi.dp(context, 2f), Color.WHITE)
                }
            }
            val targetScale = if (selected) 1.14f else 0.94f
            view.animate().scaleX(targetScale).scaleY(targetScale).setDuration(140L).start()
        }
    }

    private class DoodleCanvasView(context: Context) : View(context) {
        private data class Stroke(val path: Path, val color: Int)

        private val strokes = mutableListOf<Stroke>()
        private var currentPath: Path? = null
        private var lastX = 0f
        private var lastY = 0f

        var activeColor: Int = Color.parseColor("#0B5D4B")

        private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            strokeWidth = SahlUi.dpF(context, 16f)
        }

        fun clearCanvas() {
            strokes.clear()
            currentPath = null
            invalidate()
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            val x = event.x
            val y = event.y
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    val path = Path().apply { moveTo(x, y) }
                    currentPath = path
                    strokes.add(Stroke(path, activeColor))
                    lastX = x
                    lastY = y
                    invalidate()
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    val path = currentPath ?: return true
                    val midX = (lastX + x) / 2f
                    val midY = (lastY + y) / 2f
                    path.quadTo(lastX, lastY, midX, midY)
                    lastX = x
                    lastY = y
                    invalidate()
                    return true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    currentPath?.lineTo(x, y)
                    currentPath = null
                    invalidate()
                    return true
                }
            }
            return super.onTouchEvent(event)
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            for (s in strokes) {
                strokePaint.color = s.color
                canvas.drawPath(s.path, strokePaint)
            }
        }
    }
}
