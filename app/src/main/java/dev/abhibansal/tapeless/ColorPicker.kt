package dev.abhibansal.tapeless

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.PopupWindow
import androidx.core.content.ContextCompat
import kotlin.math.roundToInt

/** A popup row keeps the measurements in view, so a new colour shows on them at once. Returns the shown popup. */
fun pickColor(anchor: View, current: LineColor, onPick: (LineColor) -> Unit): PopupWindow {
    val context = anchor.context
    val row = LinearLayout(context).apply {
        background = ContextCompat.getDrawable(context, R.drawable.bg_pill)
        setPadding(context.dp(4), context.dp(4), context.dp(4), context.dp(4))
    }
    val popup = PopupWindow(row, ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, true)
    val ripple = TypedValue().also { context.theme.resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, it, true) }.resourceId
    for (c in LineColor.entries) {
        val isCurrent = c == current
        val item = ImageButton(context).apply {
            setImageDrawable(swatch(context, c, 28))
            scaleType = ImageView.ScaleType.CENTER
            // The ripple shows touch and keyboard focus. A ring with a gap marks the current colour on top, so it shows around white too.
            background = ContextCompat.getDrawable(context, ripple)
            foreground = if (isCurrent) InsetDrawable(GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setStroke(context.dp(2), Color.WHITE)
            }, context.dp(4)) else null
            contentDescription = context.getString(c.label)
            isSelected = isCurrent
            setOnClickListener {
                onPick(c)
                popup.dismiss()
            }
        }
        row.addView(item, context.dp(48), context.dp(48))
    }
    row.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED)
    popup.width = row.measuredWidth
    // Centred under the button. Right-to-left layouts align the popup's right edge to the button's, so the offset flips.
    val shift = (anchor.width - popup.width) / 2
    popup.showAsDropDown(anchor, if (anchor.layoutDirection == View.LAYOUT_DIRECTION_RTL) -shift else shift, 0)
    return popup
}

fun swatch(context: Context, c: LineColor, sizeDp: Int) = GradientDrawable().apply {
    shape = GradientDrawable.OVAL
    setColor(c.argb)
    setSize(context.dp(sizeDp), context.dp(sizeDp))
}

private fun Context.dp(v: Int) = (v * resources.displayMetrics.density).roundToInt()
