package com.sahl.kids

import android.animation.ObjectAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout

/**
 * Busy Board / Toy Switches: sensory board with chunky custom animated toggle switches,
 * glowing colored LED bulbs, bouncy custom color-changing tactile sliders, and springy
 * push buttons with gentle haptics and soft click/pop tones.
 */
class KidSwitchesView(
    context: Context,
    private val audio: KidAudio,
    onHome: () -> Unit
) : FrameLayout(context) {

    private val bulbColors = intArrayOf(
        Color.parseColor("#FF5E5B"),
        Color.parseColor("#FFCA3A"),
        Color.parseColor("#2EC4B6"),
        Color.parseColor("#6A8EAE")
    )

    private val bulbs = mutableListOf<LedBulbView>()

    init {
        setBackgroundColor(SahlUi.color(context, R.color.sahl_surface))

        val board = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(
                SahlUi.dp(context, 18f),
                SahlUi.dp(context, 92f),
                SahlUi.dp(context, 18f),
                SahlUi.dp(context, 24f)
            )
        }

        // Row 1: 4 glowing LED bulbs
        val bulbsRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = SahlUi.roundedDrawable(
                fillColor = SahlUi.color(context, R.color.sahl_surface_card),
                radiusPx = SahlUi.dpF(context, 24f),
                strokeColor = SahlUi.color(context, R.color.sahl_outline),
                strokeWidthPx = SahlUi.dp(context, 1.5f)
            )
            setPadding(SahlUi.dp(context, 12f), SahlUi.dp(context, 16f), SahlUi.dp(context, 12f), SahlUi.dp(context, 16f))
        }
        bulbColors.forEachIndexed { idx, color ->
            val bulb = LedBulbView(context, color).apply {
                isLit = idx % 2 == 0
                setOnClickListener { v ->
                    KidChrome.bounce(v)
                    isLit = !isLit
                    audio.tapHaptic()
                    audio.playPop(high = isLit)
                }
            }
            bulbs.add(bulb)
            bulbsRow.addView(
                bulb,
                LinearLayout.LayoutParams(0, SahlUi.dp(context, 68f), 1f)
            )
        }
        board.addView(
            bulbsRow,
            LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = SahlUi.dp(context, 16f)
            }
        )

        // Row 2: 2x2 grid of chunky animated toggle switches wired to the 4 LED bulbs
        for (rowIdx in 0 until 2) {
            val switchRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
            }
            for (colIdx in 0 until 2) {
                val index = rowIdx * 2 + colIdx
                val toggle = ChunkyToySwitch(context, bulbColors[index], initialOn = index % 2 == 0) { isOn ->
                    bulbs[index].isLit = isOn
                    audio.tapHaptic(strong = isOn)
                    audio.playPop(high = isOn)
                }
                switchRow.addView(
                    toggle,
                    LinearLayout.LayoutParams(0, SahlUi.dp(context, 84f), 1f).apply {
                        val m = SahlUi.dp(context, 6f)
                        setMargins(m, m, m, m)
                    }
                )
            }
            board.addView(
                switchRow,
                LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)
            )
        }

        // Row 3: Two custom bouncy color-changing tactile sliders
        val sliderCard = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = SahlUi.roundedDrawable(
                fillColor = SahlUi.color(context, R.color.sahl_surface_card),
                radiusPx = SahlUi.dpF(context, 24f),
                strokeColor = SahlUi.color(context, R.color.sahl_outline),
                strokeWidthPx = SahlUi.dp(context, 1.5f)
            )
            setPadding(SahlUi.dp(context, 16f), SahlUi.dp(context, 16f), SahlUi.dp(context, 16f), SahlUi.dp(context, 16f))
        }
        sliderCard.addView(
            ToySliderView(context, Color.parseColor("#0B5D4B"), Color.parseColor("#E89B2D"), audio),
            LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, SahlUi.dp(context, 56f)).apply {
                bottomMargin = SahlUi.dp(context, 12f)
            }
        )
        sliderCard.addView(
            ToySliderView(context, Color.parseColor("#2B78B8"), Color.parseColor("#D65A86"), audio),
            LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, SahlUi.dp(context, 56f))
        )
        board.addView(
            sliderCard,
            LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                topMargin = SahlUi.dp(context, 12f)
                bottomMargin = SahlUi.dp(context, 16f)
            }
        )

        // Row 4: 3 springy push buttons with musical notes + bulb sparkle
        val pushRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        val pushPalette = listOf(
            Color.parseColor("#E05A47") to 392.00,
            Color.parseColor("#D4AF37") to 523.25,
            Color.parseColor("#0B5D4B") to 659.25
        )
        pushPalette.forEach { (btnColor, freq) ->
            val btn = FrameLayout(context).apply {
                background = SahlUi.rippleDrawable(
                    c = context,
                    fillColor = btnColor,
                    radiusDp = 42f,
                    strokeColor = Color.WHITE,
                    strokeWidthDp = 3f
                )
                isClickable = true
                isFocusable = true
                setOnClickListener { v ->
                    KidChrome.bounce(v, scale = 0.86f)
                    audio.tapHaptic(strong = true)
                    audio.playNote(freq, durationMs = 260)
                    bulbs.forEach { it.isLit = !it.isLit }
                }
                addView(
                    SahlUi.iconView(context, R.drawable.ic_sparkle, sizeDp = 32f, tintColor = Color.WHITE),
                    LayoutParams(SahlUi.dp(context, 32f), SahlUi.dp(context, 32f), Gravity.CENTER)
                )
            }
            pushRow.addView(
                btn,
                LinearLayout.LayoutParams(SahlUi.dp(context, 84f), SahlUi.dp(context, 84f)).apply {
                    val m = SahlUi.dp(context, 10f)
                    setMargins(m, 0, m, 0)
                }
            )
        }
        board.addView(pushRow, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))

        addView(board, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        addView(KidChrome.homePill(context, audio, onHome))
    }

    private class LedBulbView(context: Context, private val glowColor: Int) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = SahlUi.dpF(context, 2.5f)
        }

        var isLit: Boolean = false
            set(value) {
                field = value
                invalidate()
            }

        init {
            isClickable = true
            isFocusable = true
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val cx = width / 2f
            val cy = height / 2f
            val radius = (minOf(width, height) * 0.34f).coerceAtLeast(10f)

            if (isLit) {
                paint.shader = RadialGradient(
                    cx, cy, radius * 1.55f,
                    intArrayOf(glowColor, Color.argb(120, Color.red(glowColor), Color.green(glowColor), Color.blue(glowColor)), Color.TRANSPARENT),
                    floatArrayOf(0f, 0.55f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawCircle(cx, cy, radius * 1.55f, paint)
                paint.shader = null
                paint.color = glowColor
                canvas.drawCircle(cx, cy, radius, paint)
                paint.color = Color.argb(150, 255, 255, 255)
                canvas.drawCircle(cx - radius * 0.28f, cy - radius * 0.28f, radius * 0.28f, paint)
            } else {
                paint.shader = null
                paint.color = SahlUi.color(context, R.color.sahl_surface_variant)
                canvas.drawCircle(cx, cy, radius, paint)
            }
            ringPaint.color = if (isLit) Color.WHITE else SahlUi.color(context, R.color.sahl_outline)
            canvas.drawCircle(cx, cy, radius, ringPaint)
        }
    }

    private class ChunkyToySwitch(
        context: Context,
        private val activeColor: Int,
        initialOn: Boolean,
        private val onToggle: (Boolean) -> Unit
    ) : FrameLayout(context) {
        private var checked = initialOn
        private val trackBg = GradientDrawable().apply { cornerRadius = SahlUi.dpF(context, 40f) }
        private val knobSize = SahlUi.dp(context, 62f)
        private val inset = SahlUi.dp(context, 10f)
        private val knob = View(context).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.WHITE)
                setStroke(SahlUi.dp(context, 3f), SahlUi.color(context, R.color.sahl_gold))
            }
            elevation = SahlUi.dpF(context, 4f)
        }

        init {
            background = trackBg
            isClickable = true
            isFocusable = true
            addView(
                knob,
                LayoutParams(knobSize, knobSize, Gravity.START or Gravity.CENTER_VERTICAL).apply {
                    marginStart = inset
                }
            )
            setOnClickListener {
                checked = !checked
                updateVisuals(animate = true)
                onToggle(checked)
            }
            addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> updateVisuals(animate = false) }
            updateVisuals(animate = false)
        }

        private fun updateVisuals(animate: Boolean) {
            trackBg.setColor(if (checked) activeColor else SahlUi.color(context, R.color.sahl_switch_track_off))
            trackBg.setStroke(
                SahlUi.dp(context, 2f),
                if (checked) SahlUi.color(context, R.color.sahl_gold) else SahlUi.color(context, R.color.sahl_outline)
            )
            val travel = (width - knobSize - inset * 2).coerceAtLeast(0).toFloat()
            val isRtl = layoutDirection == View.LAYOUT_DIRECTION_RTL
            val targetX = if (checked) (if (isRtl) -travel else travel) else 0f
            if (animate) {
                ObjectAnimator.ofFloat(knob, View.TRANSLATION_X, targetX).apply {
                    duration = 200L
                    interpolator = OvershootInterpolator(1.3f)
                    start()
                }
            } else {
                knob.translationX = targetX
            }
        }
    }

    private class ToySliderView(
        context: Context,
        private val startColor: Int,
        private val endColor: Int,
        private val audio: KidAudio
    ) : View(context) {
        private var fraction = 0.45f
        private var lastBucket = 4
        private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val knobPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        private val knobBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = SahlUi.dpF(context, 3f)
            color = SahlUi.color(context, R.color.sahl_gold)
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                    val pad = height / 2f
                    val usable = (width - pad * 2f).coerceAtLeast(1f)
                    fraction = ((event.x - pad) / usable).coerceIn(0f, 1f)
                    val bucket = (fraction * 7).toInt()
                    if (bucket != lastBucket) {
                        lastBucket = bucket
                        audio.tapHaptic()
                        audio.playNote(261.63 + bucket * 45.0, durationMs = 110, volume = 0.16)
                    }
                    invalidate()
                    return true
                }
            }
            return super.onTouchEvent(event)
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val cy = height / 2f
            val trackH = SahlUi.dpF(context, 22f)
            val r = trackH / 2f
            val pad = height / 2f
            val usable = (width - pad * 2f).coerceAtLeast(1f)
            val knobX = pad + usable * fraction
            val blended = blendColor(startColor, endColor, fraction)

            trackPaint.color = SahlUi.color(context, R.color.sahl_surface_variant)
            canvas.drawRoundRect(pad - r, cy - r, width - pad + r, cy + r, r, r, trackPaint)

            fillPaint.color = blended
            canvas.drawRoundRect(pad - r, cy - r, knobX + r, cy + r, r, r, fillPaint)

            val knobR = SahlUi.dpF(context, 21f)
            canvas.drawCircle(knobX, cy, knobR, knobPaint)
            canvas.drawCircle(knobX, cy, knobR, knobBorder)
        }

        private fun blendColor(c1: Int, c2: Int, t: Float): Int {
            val r = (Color.red(c1) + (Color.red(c2) - Color.red(c1)) * t).toInt()
            val g = (Color.green(c1) + (Color.green(c2) - Color.green(c1)) * t).toInt()
            val b = (Color.blue(c1) + (Color.blue(c2) - Color.blue(c1)) * t).toInt()
            return Color.rgb(r, g, b)
        }
    }
}
