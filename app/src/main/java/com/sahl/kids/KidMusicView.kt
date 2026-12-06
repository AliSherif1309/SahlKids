package com.sahl.kids

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.hypot
import kotlin.random.Random

/**
 * Xylophone & Pop Bubbles: 7 oversized colorful xylophone bars (C-B major scale)
 * synthesizing clean soft sine-wave notes via KidAudio + floating translucent bubbles
 * that pop with a soft chime on tap.
 */
class KidMusicView(
    context: Context,
    private val audio: KidAudio,
    onHome: () -> Unit
) : FrameLayout(context) {

    private data class XyloBar(val label: String, val freqHz: Double, val color: Int, val widthRatio: Float)

    private val bars = listOf(
        XyloBar("C", 261.63, Color.parseColor("#E05A47"), 1.00f),
        XyloBar("D", 293.66, Color.parseColor("#E88B28"), 0.95f),
        XyloBar("E", 329.63, Color.parseColor("#E2B729"), 0.90f),
        XyloBar("F", 349.23, Color.parseColor("#2A9D6F"), 0.85f),
        XyloBar("G", 392.00, Color.parseColor("#2689A8"), 0.80f),
        XyloBar("A", 440.00, Color.parseColor("#3F6CC9"), 0.75f),
        XyloBar("B", 493.88, Color.parseColor("#8956BA"), 0.70f)
    )

    private val bubbleOverlay: BubbleOverlayView

    init {
        setBackgroundColor(SahlUi.color(context, R.color.sahl_surface))

        val xyloColumn = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(
                SahlUi.dp(context, 18f),
                SahlUi.dp(context, 88f),
                SahlUi.dp(context, 18f),
                SahlUi.dp(context, 24f)
            )
        }

        bars.forEach { bar ->
            val barRow = FrameLayout(context).apply {
                background = SahlUi.rippleDrawable(
                    c = context,
                    fillColor = bar.color,
                    radiusDp = 24f,
                    strokeColor = Color.argb(110, 255, 255, 255),
                    strokeWidthDp = 2f
                )
                isClickable = true
                isFocusable = true
                setOnClickListener { v ->
                    KidChrome.bounce(v, scale = 0.95f)
                    audio.tapHaptic()
                    audio.playNote(bar.freqHz, durationMs = 380, volume = 0.24)
                    bubbleOverlay.spawnBurstBubble(bar.color)
                }
                addView(
                    TextView(context).apply {
                        text = bar.label
                        textSize = 22f
                        setTextColor(Color.WHITE)
                        SahlUi.applyFont(this, bold = true)
                    },
                    LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER)
                )
                // Decorative xylophone peg dots
                addView(
                    View(context).apply {
                        background = SahlUi.roundedDrawable(Color.argb(160, 255, 255, 255), SahlUi.dpF(context, 6f))
                    },
                    LayoutParams(SahlUi.dp(context, 12f), SahlUi.dp(context, 12f), Gravity.START or Gravity.CENTER_VERTICAL).apply {
                        marginStart = SahlUi.dp(context, 16f)
                    }
                )
                addView(
                    View(context).apply {
                        background = SahlUi.roundedDrawable(Color.argb(160, 255, 255, 255), SahlUi.dpF(context, 6f))
                    },
                    LayoutParams(SahlUi.dp(context, 12f), SahlUi.dp(context, 12f), Gravity.END or Gravity.CENTER_VERTICAL).apply {
                        marginEnd = SahlUi.dp(context, 16f)
                    }
                )
            }

            val wrapper = LinearLayout(context).apply {
                gravity = Gravity.CENTER
                weightSum = 1f
                addView(
                    barRow,
                    LinearLayout.LayoutParams(0, LayoutParams.MATCH_PARENT, bar.widthRatio)
                )
            }
            xyloColumn.addView(
                wrapper,
                LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f).apply {
                    val vMargin = SahlUi.dp(context, 5f)
                    setMargins(0, vMargin, 0, vMargin)
                }
            )
        }

        addView(xyloColumn, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))

        bubbleOverlay = BubbleOverlayView(context, audio)
        addView(bubbleOverlay, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))

        addView(KidChrome.homePill(context, audio, onHome))
    }

    private class BubbleOverlayView(
        context: Context,
        private val audio: KidAudio
    ) : View(context) {
        private data class Bubble(
            var x: Float,
            var y: Float,
            var radius: Float,
            var vy: Float,
            var color: Int,
            var popping: Boolean = false,
            var popProgress: Float = 0f
        )

        private val bubbles = mutableListOf<Bubble>()
        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = SahlUi.dpF(context, 2.5f)
        }
        private val highlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(150, 255, 255, 255)
        }
        private var running = false
        private val tick = object : Runnable {
            override fun run() {
                if (!running) return
                step()
                invalidate()
                postDelayed(this, 24L)
            }
        }

        fun spawnBurstBubble(tint: Int) {
            if (width <= 0 || height <= 0 || bubbles.size >= 14) return
            val r = SahlUi.dpF(context, Random.nextInt(26, 42).toFloat())
            bubbles.add(
                Bubble(
                    x = Random.nextFloat() * (width - r * 2f) + r,
                    y = height - r,
                    radius = r,
                    vy = SahlUi.dpF(context, Random.nextFloat() * 1.6f + 1.4f),
                    color = tint
                )
            )
        }

        private fun step() {
            if (width <= 0 || height <= 0) return
            if (bubbles.size < 6 && Random.nextInt(28) == 0) {
                val r = SahlUi.dpF(context, Random.nextInt(28, 44).toFloat())
                val pastel = intArrayOf(
                    Color.parseColor("#5CD6B4"),
                    Color.parseColor("#F5C84C"),
                    Color.parseColor("#6CB4F5"),
                    Color.parseColor("#F48C74"),
                    Color.parseColor("#CFA0F0")
                ).random()
                bubbles.add(
                    Bubble(
                        x = Random.nextFloat() * (width - r * 2f) + r,
                        y = height + r,
                        radius = r,
                        vy = SahlUi.dpF(context, Random.nextFloat() * 1.4f + 1.1f),
                        color = pastel
                    )
                )
            }

            val it = bubbles.iterator()
            while (it.hasNext()) {
                val b = it.next()
                if (b.popping) {
                    b.popProgress += 0.14f
                    if (b.popProgress >= 1f) it.remove()
                } else {
                    b.y -= b.vy
                    if (b.y + b.radius < 0f) it.remove()
                }
            }
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                val tx = event.x
                val ty = event.y
                for (i in bubbles.indices.reversed()) {
                    val b = bubbles[i]
                    if (!b.popping && hypot(tx - b.x, ty - b.y) <= b.radius * 1.25f) {
                        b.popping = true
                        audio.tapHaptic()
                        audio.playPop(high = true)
                        invalidate()
                        return true
                    }
                }
            }
            // Let taps that miss bubbles pass straight through to the xylophone bars underneath!
            return false
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            for (b in bubbles) {
                if (b.popping) {
                    val alpha = ((1f - b.popProgress) * 180).toInt().coerceIn(0, 180)
                    strokePaint.color = Color.argb(alpha, Color.red(b.color), Color.green(b.color), Color.blue(b.color))
                    canvas.drawCircle(b.x, b.y, b.radius * (1f + b.popProgress * 0.55f), strokePaint)
                } else {
                    fillPaint.color = Color.argb(82, Color.red(b.color), Color.green(b.color), Color.blue(b.color))
                    strokePaint.color = Color.argb(170, Color.red(b.color), Color.green(b.color), Color.blue(b.color))
                    canvas.drawCircle(b.x, b.y, b.radius, fillPaint)
                    canvas.drawCircle(b.x, b.y, b.radius, strokePaint)
                    canvas.drawCircle(b.x - b.radius * 0.3f, b.y - b.radius * 0.3f, b.radius * 0.2f, highlightPaint)
                }
            }
        }

        override fun onAttachedToWindow() {
            super.onAttachedToWindow()
            running = true
            post(tick)
        }

        override fun onDetachedFromWindow() {
            super.onDetachedFromWindow()
            running = false
            removeCallbacks(tick)
        }
    }
}
