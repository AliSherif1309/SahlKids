package com.sahl.kids

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Fake toddler Toy Phone: chunky colorful 0-9 musical buttons + big green Call button
 * that opens an animated "Calling..." screen cycling cute vector characters
 * (Baba, Mama, Cat, Car, Duck) with a soft ring chime and big red Hang Up button.
 */
class KidPhoneView(
    context: Context,
    private val audio: KidAudio,
    onHome: () -> Unit
) : FrameLayout(context) {

    private data class ToyCharacter(val nameRes: Int, val iconRes: Int, val bgColor: Int)

    private val characters = listOf(
        ToyCharacter(R.string.char_baba, R.drawable.ic_char_baba, Color.parseColor("#E3F4EC")),
        ToyCharacter(R.string.char_mama, R.drawable.ic_char_mama, Color.parseColor("#FFF4D9")),
        ToyCharacter(R.string.char_cat, R.drawable.ic_char_cat, Color.parseColor("#FDECE8")),
        ToyCharacter(R.string.char_car, R.drawable.ic_char_car, Color.parseColor("#E6F0FA")),
        ToyCharacter(R.string.char_duck, R.drawable.ic_char_duck, Color.parseColor("#E4F6F6"))
    )

    private val digitColors = intArrayOf(
        Color.parseColor("#1D7A62"), // 0
        Color.parseColor("#E05A47"), // 1
        Color.parseColor("#E89B2D"), // 2
        Color.parseColor("#2B8A6E"), // 3
        Color.parseColor("#2B78B8"), // 4
        Color.parseColor("#8B52B5"), // 5
        Color.parseColor("#D65A86"), // 6
        Color.parseColor("#2D9A9A"), // 7
        Color.parseColor("#D48A1E"), // 8
        Color.parseColor("#3D8B40")  // 9
    )

    private val handler = Handler(Looper.getMainLooper())
    private val dialedDigits = StringBuilder()
    private var characterIndex = 0
    private var calling = false
    private var pulseAnim: ObjectAnimator? = null

    private val dialerPanel: LinearLayout
    private val callingPanel: LinearLayout
    private val displayTv: TextView
    private val callerAvatar: ImageView
    private val callerNameTv: TextView
    private val callerRingRing: FrameLayout

    private val ringRunnable = object : Runnable {
        override fun run() {
            if (!calling) return
            audio.playRingChime()
            handler.postDelayed(this, 1900L)
        }
    }

    init {
        setBackgroundColor(SahlUi.color(context, R.color.sahl_surface))

        displayTv = TextView(context).apply {
            text = ""
            textSize = 32f
            letterSpacing = 0.14f
            gravity = Gravity.CENTER
            isSingleLine = true
            setTextColor(SahlUi.color(context, R.color.sahl_text_primary))
            SahlUi.applyFont(this, bold = true)
            background = SahlUi.roundedDrawable(
                fillColor = SahlUi.color(context, R.color.sahl_surface_card),
                radiusPx = SahlUi.dpF(context, 22f),
                strokeColor = SahlUi.color(context, R.color.sahl_gold),
                strokeWidthPx = SahlUi.dp(context, 1.5f)
            )
            minHeight = SahlUi.dp(context, 64f)
            setPadding(SahlUi.dp(context, 16f), SahlUi.dp(context, 10f), SahlUi.dp(context, 16f), SahlUi.dp(context, 10f))
        }

        dialerPanel = buildDialerPanel()
        addView(dialerPanel, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))

        callerAvatar = ImageView(context).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        callerNameTv = TextView(context).apply {
            textSize = 30f
            gravity = Gravity.CENTER
            setTextColor(SahlUi.color(context, R.color.sahl_text_primary))
            SahlUi.applyFont(this, bold = true)
        }
        callerRingRing = FrameLayout(context).apply {
            background = SahlUi.roundedDrawable(
                fillColor = SahlUi.color(context, R.color.sahl_emerald_container),
                radiusPx = SahlUi.dpF(context, 92f),
                strokeColor = SahlUi.color(context, R.color.sahl_gold),
                strokeWidthPx = SahlUi.dp(context, 3f)
            )
            addView(
                callerAvatar,
                LayoutParams(SahlUi.dp(context, 144f), SahlUi.dp(context, 144f), Gravity.CENTER)
            )
        }

        callingPanel = buildCallingPanel().apply { visibility = View.GONE }
        addView(callingPanel, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))

        addView(KidChrome.homePill(context, audio) {
            stopCalling()
            onHome()
        })
    }

    private fun buildDialerPanel(): LinearLayout {
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(
                SahlUi.dp(context, 20f),
                SahlUi.dp(context, 92f),
                SahlUi.dp(context, 20f),
                SahlUi.dp(context, 24f)
            )
        }

        root.addView(
            displayTv,
            LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = SahlUi.dp(context, 18f)
            }
        )

        val rows = listOf(
            listOf(1, 2, 3),
            listOf(4, 5, 6),
            listOf(7, 8, 9)
        )
        for (rowDigits in rows) {
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
            }
            for (d in rowDigits) {
                row.addView(
                    buildDigitButton(d),
                    LinearLayout.LayoutParams(0, SahlUi.dp(context, 78f), 1f).apply {
                        val m = SahlUi.dp(context, 6f)
                        setMargins(m, m, m, m)
                    }
                )
            }
            root.addView(row, LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        }

        // Bottom row: 0 button + giant green Call button
        val bottomRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        bottomRow.addView(
            buildDigitButton(0),
            LinearLayout.LayoutParams(0, SahlUi.dp(context, 82f), 1f).apply {
                val m = SahlUi.dp(context, 6f)
                setMargins(m, m, m, m)
            }
        )

        val callBtn = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = SahlUi.rippleDrawable(
                c = context,
                fillColor = Color.parseColor("#169C5E"),
                radiusDp = 28f,
                strokeColor = SahlUi.color(context, R.color.sahl_gold),
                strokeWidthDp = 2f
            )
            isClickable = true
            isFocusable = true
            setOnClickListener { v ->
                KidChrome.bounce(v)
                audio.tapHaptic(strong = true)
                startCalling()
            }
            addView(SahlUi.iconView(context, R.drawable.ic_phone, sizeDp = 34f, tintColor = Color.WHITE))
        }
        bottomRow.addView(
            callBtn,
            LinearLayout.LayoutParams(0, SahlUi.dp(context, 82f), 2f).apply {
                val m = SahlUi.dp(context, 6f)
                setMargins(m, m, m, m)
            }
        )
        root.addView(
            bottomRow,
            LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                topMargin = SahlUi.dp(context, 4f)
            }
        )

        return root
    }

    private fun buildDigitButton(digit: Int): TextView {
        return TextView(context).apply {
            text = digit.toString()
            textSize = 30f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            SahlUi.applyFont(this, bold = true)
            background = SahlUi.rippleDrawable(
                c = context,
                fillColor = digitColors[digit],
                radiusDp = 24f,
                strokeColor = Color.argb(65, 255, 255, 255),
                strokeWidthDp = 1.5f
            )
            isClickable = true
            isFocusable = true
            setOnClickListener { v ->
                KidChrome.bounce(v)
                audio.tapHaptic()
                audio.playKeypadTone(digit)
                if (dialedDigits.length >= 8) dialedDigits.clear()
                dialedDigits.append(digit)
                displayTv.text = dialedDigits.toString()
            }
        }
    }

    private fun buildCallingPanel(): LinearLayout {
        val panel = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(SahlUi.dp(context, 24f), SahlUi.dp(context, 88f), SahlUi.dp(context, 24f), SahlUi.dp(context, 36f))
        }

        val statusTv = TextView(context).apply {
            text = context.getString(R.string.calling_label)
            textSize = 20f
            setTextColor(SahlUi.color(context, R.color.sahl_emerald))
            SahlUi.applyFont(this, bold = true)
        }
        panel.addView(
            statusTv,
            LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = SahlUi.dp(context, 18f)
            }
        )

        // Tapping the avatar playfully cycles to the next cute character!
        callerRingRing.isClickable = true
        callerRingRing.setOnClickListener { v ->
            KidChrome.bounce(v)
            audio.tapHaptic()
            audio.playPop(high = true)
            characterIndex = (characterIndex + 1) % characters.size
            bindCharacter()
        }
        panel.addView(
            callerRingRing,
            LinearLayout.LayoutParams(SahlUi.dp(context, 184f), SahlUi.dp(context, 184f)).apply {
                bottomMargin = SahlUi.dp(context, 20f)
            }
        )

        panel.addView(
            callerNameTv,
            LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = SahlUi.dp(context, 42f)
            }
        )

        val hangUpBtn = FrameLayout(context).apply {
            background = SahlUi.rippleDrawable(
                c = context,
                fillColor = Color.parseColor("#D93838"),
                radiusDp = 44f,
                strokeColor = Color.WHITE,
                strokeWidthDp = 2.5f
            )
            isClickable = true
            isFocusable = true
            setOnClickListener { v ->
                KidChrome.bounce(v)
                audio.tapHaptic(strong = true)
                audio.playPop(high = false)
                stopCalling()
            }
            addView(
                SahlUi.iconView(context, R.drawable.ic_phone_end, sizeDp = 40f, tintColor = Color.WHITE),
                LayoutParams(SahlUi.dp(context, 40f), SahlUi.dp(context, 40f), Gravity.CENTER)
            )
        }
        panel.addView(hangUpBtn, LinearLayout.LayoutParams(SahlUi.dp(context, 148f), SahlUi.dp(context, 84f)))
        return panel
    }

    private fun startCalling() {
        calling = true
        bindCharacter()
        characterIndex = (characterIndex + 1) % characters.size
        dialerPanel.visibility = View.GONE
        callingPanel.visibility = View.VISIBLE
        callingPanel.alpha = 0f
        callingPanel.animate().alpha(1f).setDuration(220L).start()

        pulseAnim?.cancel()
        pulseAnim = ObjectAnimator.ofFloat(callerRingRing, View.SCALE_X, 1f, 1.08f).apply {
            duration = 650L
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            start()
        }
        handler.removeCallbacks(ringRunnable)
        handler.post(ringRunnable)
    }

    private fun bindCharacter() {
        val ch = characters[characterIndex]
        callerAvatar.setImageResource(ch.iconRes)
        callerNameTv.text = context.getString(ch.nameRes)
    }

    private fun stopCalling() {
        calling = false
        handler.removeCallbacks(ringRunnable)
        pulseAnim?.cancel()
        pulseAnim = null
        dialedDigits.clear()
        displayTv.text = ""
        callingPanel.visibility = View.GONE
        dialerPanel.visibility = View.VISIBLE
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        stopCalling()
    }
}
