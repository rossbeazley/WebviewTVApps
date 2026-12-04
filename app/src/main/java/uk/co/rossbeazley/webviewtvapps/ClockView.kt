package uk.co.rossbeazley.webviewtvapps

import android.content.Context
import android.graphics.Typeface
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import androidx.core.content.ContextCompat

class ClockView(context: Context) : FrameLayout(context) {

    private val resources = context.resources

    private val textView = TextView(context).apply {
        visibility = GONE
        setTextColor(ContextCompat.getColor(context, R.color.clock_phosphor_green))
        setTypeface(Typeface.MONOSPACE, Typeface.BOLD)
        setTextSize(TypedValue.COMPLEX_UNIT_PX, resources.getDimension(R.dimen.clock_text_size))
        val glow = resources.getDimension(R.dimen.clock_glow_radius)
        setShadowLayer(glow, 0f, 0f,
                ContextCompat.getColor(context, R.color.clock_phosphor_green))
        val breathingRoom = (glow * 2).toInt()
        setPadding(breathingRoom, glow.toInt(), breathingRoom, breathingRoom)
    }

    init {
        val screenPadding = resources.getDimensionPixelSize(R.dimen.clock_screen_padding)
        setPadding(screenPadding, screenPadding, screenPadding, screenPadding)
        addView(textView, LayoutParams(
                LayoutParams.WRAP_CONTENT,
                LayoutParams.WRAP_CONTENT,
                Gravity.TOP or Gravity.END
        ))
    }

    fun show(wallClockText: String) {
        if(textView.visibility!=VISIBLE) {
            logI("clock show $wallClockText")
            textView.text = wallClockText
            textView.visibility = VISIBLE
        } else {
            if(textView.text.toString() != wallClockText) {
                textView.text = wallClockText
            }
        }
    }

    fun hide() {
        if(textView.visibility!=GONE) {
            logI("clock hide")
            textView.text = ""
            textView.visibility = GONE
        }
    }
}
