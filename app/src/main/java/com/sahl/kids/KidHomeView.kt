package com.sahl.kids

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import kotlin.random.Random

/**
 * Shared chrome for Kid Mode: cutout-safe Home pill, gentle bounce animation,
 * and the 3-second continuous-hold Parent Exit Lock button.
 */
object KidChrome {
    fun bounce(v: View, scale: Float = 0.92f) {
        v.animate().cancel()
        v.animate()
            .scaleX(scale)
            .scaleY(scale)
            .setDuration(85L)
            .withEndAction {
                v.animate().scaleX(1f).scaleY(1f).setDuration(140L).start()
            }
            .start()
    }

    fun homePill(context: Context, audio: KidAudio, onHome: () -> Unit): View {
        val emerald = SahlUi.color(context, R.color.sahl_emerald)
        val gold = SahlUi.color(context, R.color.sahl_gold)
        val pill = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = SahlUi.rippleDrawable(
                c = context,
                fillColor = emerald,
                radiusDp = 28f,
                strokeColor = gold,
                strokeWidthDp = 2f
            )
            elevation = SahlUi.dpF(context, 6f)
            setPadding(SahlUi.dp(context, 16f), SahlUi.dp(context, 11f), SahlUi.dp(context, 18f), SahlUi.dp(context, 11f))
            isClickable = true
            isFocusable = true
            setOnClickListener { v ->
                bounce(v)
                audio.tapHaptic()
                audio.playPop(high = false)
                onHome()
            }
            addView(
                SahlUi.iconView(context, R.drawable.ic_home, sizeDp = 22f, tintColor = Color.WHITE).apply {
                    (layoutParams as LinearLayout.LayoutParams).marginEnd = SahlUi.dp(context, 8f)
                }
            )
            addView(TextView(context).apply {
                text = context.getString(R.string.kid_home_button)
                textSize = 15.5f
                isSingleLine = true
                maxLines = 1
                setTextColor(Color.WHITE)
                SahlUi.applyFont(this, bold = true)
            })
        }

        val lp = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.TOP or Gravity.START
        ).apply {
            topMargin = SahlUi.dp(context, 24f)
            marginStart = SahlUi.dp(context, 18f)
        }
        pill.layoutParams = lp

        ViewCompat.setOnApplyWindowInsetsListener(pill) { v, insets ->
            val cut = insets.getInsets(WindowInsetsCompat.Type.displayCutout() or WindowInsetsCompat.Type.statusBars())
            val p = v.layoutParams as FrameLayout.LayoutParams
            p.topMargin = SahlUi.dp(context, 18f) + cut.top
            p.marginStart = SahlUi.dp(context, 16f) + cut.left
            v.layoutParams = p
            insets
        }
        return pill
    }
}

/**
 * Low-contrast lock icon in the top corner of Kid Home / Sleep Screen.
 * Single taps do nothing; holding continuously for 3 full seconds fills a gold
 * circular progress ring and triggers parent authentication.
 */
class ParentHoldLockView(
    context: Context,
    private val tintColor: Int,
    private val onHoldCompleted: () -> Unit
) : FrameLayout(context) {

    private var progress = 0f
    private var holding = false
    private var animator: ValueAnimator? = null
    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeWidth = SahlUi.dpF(context, 3.5f)
        color = SahlUi.color(context, R.color.sahl_gold)
    }
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(38, 128, 128, 128)
    }
    private val arcRect = RectF()

    init {
        setWillNotDraw(false)
        contentDescription = context.getString(R.string.kid_exit_hint)
        val icon = SahlUi.iconView(context, R.drawable.ic_lock, sizeDp = 20f, tintColor = tintColor).apply {
            alpha = 0.55f
        }
        addView(icon, LayoutParams(SahlUi.dp(context, 20f), SahlUi.dp(context, 20f), Gravity.CENTER))
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                startHold()
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                cancelHold()
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (event.x < -24f || event.y < -24f || event.x > width + 24f || event.y > height + 24f) {
                    cancelHold()
                }
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private fun startHold() {
        cancelHold()
        holding = true
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = HOLD_DURATION_MS
            interpolator = DecelerateInterpolator(1.0f)
            addUpdateListener { anim ->
                progress = anim.animatedValue as Float
                invalidate()
                if (holding && progress >= 1f) {
                    holding = false
                    progress = 0f
                    invalidate()
                    onHoldCompleted()
                }
            }
            start()
        }
    }

    private fun cancelHold() {
        holding = false
        animator?.cancel()
        animator = null
        if (progress != 0f) {
            progress = 0f
            invalidate()
        }
    }

    override fun onDraw(canvas: Canvas) {
        val cx = width / 2f
        val cy = height / 2f
        val radius = (minOf(width, height) / 2f) - SahlUi.dpF(context, 4f)
        canvas.drawCircle(cx, cy, radius, bgPaint)
        if (progress > 0f) {
            arcRect.set(cx - radius, cy - radius, cx + radius, cy + radius)
            canvas.drawArc(arcRect, -90f, 360f * progress, false, ringPaint)
        }
        super.onDraw(canvas)
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        cancelHold()
    }

    companion object {
        const val HOLD_DURATION_MS = 3000L
    }
}

/**
 * Distraction-free 2-column Kid Home grid showing only parent-enabled mini-apps.
 */
class KidHomeView(
    context: Context,
    config: ParentConfig,
    private val audio: KidAudio,
    private val onSelectApp: (KidMiniApp) -> Unit,
    private val onParentExitRequested: () -> Unit
) : FrameLayout(context) {

    private data class TileSpec(
        val app: KidMiniApp,
        val titleRes: Int,
        val iconRes: Int,
        val bgRes: Int,
        val accentRes: Int
    )

    private val allSpecs = listOf(
        TileSpec(KidMiniApp.PHOTOS, R.string.app_photos, R.drawable.ic_photos, R.color.kid_tile_photos, R.color.kid_tile_photos_accent),
        TileSpec(KidMiniApp.PHONE, R.string.app_phone, R.drawable.ic_phone, R.color.kid_tile_phone, R.color.kid_tile_phone_accent),
        TileSpec(KidMiniApp.CAMERA, R.string.app_camera, R.drawable.ic_camera, R.color.kid_tile_camera, R.color.kid_tile_camera_accent),
        TileSpec(KidMiniApp.SWITCHES, R.string.app_switches, R.drawable.ic_switches, R.color.kid_tile_switches, R.color.kid_tile_switches_accent),
        TileSpec(KidMiniApp.DOODLE, R.string.app_doodle, R.drawable.ic_doodle, R.color.kid_tile_doodle, R.color.kid_tile_doodle_accent),
        TileSpec(KidMiniApp.MUSIC, R.string.app_music, R.drawable.ic_music, R.color.kid_tile_music, R.color.kid_tile_music_accent)
    )

    init {
        setBackgroundColor(SahlUi.color(context, R.color.sahl_surface))

        val enabledSpecs = allSpecs.filter { config.isEnabled(it.app) }

        val content = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(SahlUi.dp(context, 18f), SahlUi.dp(context, 36f), SahlUi.dp(context, 18f), SahlUi.dp(context, 28f))
        }

        // Top bar with playful title and subtle 3-second hold Parent Lock button
        val topBar = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(SahlUi.dp(context, 6f), SahlUi.dp(context, 4f), SahlUi.dp(context, 2f), SahlUi.dp(context, 16f))
        }
        topBar.addView(
            TextView(context).apply {
                text = context.getString(R.string.kid_home_title)
                textSize = 28f
                setTextColor(SahlUi.color(context, R.color.sahl_emerald))
                SahlUi.applyFont(this, bold = true)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
        )
        topBar.addView(
            ParentHoldLockView(
                context = context,
                tintColor = SahlUi.color(context, R.color.sahl_text_secondary),
                onHoldCompleted = onParentExitRequested
            ),
            LinearLayout.LayoutParams(SahlUi.dp(context, 46f), SahlUi.dp(context, 46f))
        )
        content.addView(topBar)

        if (enabledSpecs.isEmpty()) {
            content.addView(TextView(context).apply {
                text = context.getString(R.string.kid_no_apps)
                textSize = 18f
                gravity = Gravity.CENTER
                setTextColor(SahlUi.color(context, R.color.sahl_text_secondary))
                SahlUi.applyFont(this, bold = true)
                setPadding(0, SahlUi.dp(context, 80f), 0, 0)
            })
        } else {
            val rows = enabledSpecs.chunked(2)
            for (pair in rows) {
                val row = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER
                }
                for (spec in pair) {
                    row.addView(
                        buildTile(spec),
                        LinearLayout.LayoutParams(0, SahlUi.dp(context, 174f), 1f).apply {
                            val m = SahlUi.dp(context, 8f)
                            setMargins(m, m, m, m)
                        }
                    )
                }
                if (pair.size == 1) {
                    row.addView(
                        View(context),
                        LinearLayout.LayoutParams(0, SahlUi.dp(context, 174f), 1f).apply {
                            val m = SahlUi.dp(context, 8f)
                            setMargins(m, m, m, m)
                        }
                    )
                }
                content.addView(row)
            }
        }

        val scroll = ScrollView(context).apply {
            isVerticalScrollBarEnabled = false
            addView(content)
        }
        ViewCompat.setOnApplyWindowInsetsListener(content) { v, insets ->
            val cut = insets.getInsets(WindowInsetsCompat.Type.displayCutout() or WindowInsetsCompat.Type.statusBars())
            v.setPadding(
                SahlUi.dp(context, 18f) + cut.left,
                SahlUi.dp(context, 24f) + cut.top,
                SahlUi.dp(context, 18f) + cut.right,
                SahlUi.dp(context, 28f)
            )
            insets
        }
        addView(scroll, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
    }

    private fun buildTile(spec: TileSpec): View {
        val tileBg = SahlUi.color(context, spec.bgRes)
        val accent = SahlUi.color(context, spec.accentRes)
        val gold = SahlUi.color(context, R.color.sahl_gold)

        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = SahlUi.rippleDrawable(
                c = context,
                fillColor = tileBg,
                radiusDp = 24f,
                strokeColor = gold,
                strokeWidthDp = 1.75f,
                rippleColor = Color.argb(40, Color.red(accent), Color.green(accent), Color.blue(accent))
            )
            elevation = SahlUi.dpF(context, 2f)
            setPadding(SahlUi.dp(context, 14f), SahlUi.dp(context, 18f), SahlUi.dp(context, 14f), SahlUi.dp(context, 16f))
            isClickable = true
            isFocusable = true
            setOnClickListener { v ->
                KidChrome.bounce(v)
                audio.tapHaptic()
                audio.playPop(high = true)
                onSelectApp(spec.app)
            }

            val iconCircle = FrameLayout(context).apply {
                background = SahlUi.roundedDrawable(accent, SahlUi.dpF(context, 36f))
                addView(
                    SahlUi.iconView(context, spec.iconRes, sizeDp = 36f, tintColor = Color.WHITE),
                    LayoutParams(SahlUi.dp(context, 36f), SahlUi.dp(context, 36f), Gravity.CENTER)
                )
            }
            addView(
                iconCircle,
                LinearLayout.LayoutParams(SahlUi.dp(context, 72f), SahlUi.dp(context, 72f)).apply {
                    bottomMargin = SahlUi.dp(context, 14f)
                }
            )

            addView(TextView(context).apply {
                text = context.getString(spec.titleRes)
                textSize = 18f
                gravity = Gravity.CENTER
                setTextColor(SahlUi.color(context, R.color.sahl_text_primary))
                SahlUi.applyFont(this, bold = true)
            })
        }
    }
}

/**
 * Calm dark starry-moon "Time to Rest" screen shown when the optional sleep timer expires.
 * Remains pinned with zero alarms until the parent holds the lock button for 3 seconds.
 */
class KidSleepView(
    context: Context,
    onParentExitRequested: () -> Unit
) : FrameLayout(context) {

    private val starCanvas: StarrySkyView

    init {
        setBackgroundColor(SahlUi.color(context, R.color.kid_sleep_bg))
        starCanvas = StarrySkyView(context)
        addView(starCanvas, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))

        val centerBox = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(SahlUi.dp(context, 32f), 0, SahlUi.dp(context, 32f), 0)
            addView(
                SahlUi.iconView(
                    context,
                    R.drawable.ic_moon,
                    sizeDp = 84f,
                    tintColor = Color.parseColor("#E8D382")
                ).apply {
                    (layoutParams as LinearLayout.LayoutParams).bottomMargin = SahlUi.dp(context, 24f)
                }
            )
            addView(TextView(context).apply {
                text = context.getString(R.string.sleep_title)
                textSize = 28f
                gravity = Gravity.CENTER
                setTextColor(SahlUi.color(context, R.color.kid_sleep_text))
                SahlUi.applyFont(this, bold = true)
                setPadding(0, 0, 0, SahlUi.dp(context, 8f))
            })
            addView(TextView(context).apply {
                text = context.getString(R.string.sleep_subtitle)
                textSize = 16f
                gravity = Gravity.CENTER
                setTextColor(Color.argb(170, 230, 237, 242))
                SahlUi.applyFont(this)
            })
        }
        addView(centerBox, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))

        val lockBtn = ParentHoldLockView(
            context = context,
            tintColor = Color.argb(150, 230, 237, 242),
            onHoldCompleted = onParentExitRequested
        )
        val lockLp = LayoutParams(SahlUi.dp(context, 46f), SahlUi.dp(context, 46f), Gravity.TOP or Gravity.END).apply {
            topMargin = SahlUi.dp(context, 24f)
            marginEnd = SahlUi.dp(context, 18f)
        }
        addView(lockBtn, lockLp)
        ViewCompat.setOnApplyWindowInsetsListener(lockBtn) { v, insets ->
            val cut = insets.getInsets(WindowInsetsCompat.Type.displayCutout() or WindowInsetsCompat.Type.statusBars())
            val p = v.layoutParams as LayoutParams
            p.topMargin = SahlUi.dp(context, 18f) + cut.top
            p.marginEnd = SahlUi.dp(context, 16f) + cut.right
            v.layoutParams = p
            insets
        }
    }

    private class StarrySkyView(context: Context) : View(context) {
        private data class Star(val fx: Float, val fy: Float, val r: Float, val phase: Float)

        private val stars = List(34) {
            Star(
                fx = Random.nextFloat(),
                fy = Random.nextFloat(),
                r = SahlUi.dpF(context, Random.nextFloat() * 2.2f + 1.1f),
                phase = Random.nextFloat() * 6.28f
            )
        }
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val handler = Handler(Looper.getMainLooper())
        private var tickCount = 0f
        private val loop = object : Runnable {
            override fun run() {
                tickCount += 0.08f
                invalidate()
                handler.postDelayed(this, 80L)
            }
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            for (s in stars) {
                val twinkle = 0.35f + 0.65f * ((kotlin.math.sin(tickCount + s.phase) + 1f) / 2f).toFloat()
                paint.color = Color.argb((twinkle * 210).toInt(), 245, 236, 195)
                canvas.drawCircle(s.fx * width, s.fy * height, s.r, paint)
            }
        }

        override fun onAttachedToWindow() {
            super.onAttachedToWindow()
            handler.post(loop)
        }

        override fun onDetachedFromWindow() {
            super.onDetachedFromWindow()
            handler.removeCallbacks(loop)
        }
    }
}
