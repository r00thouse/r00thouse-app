package bo.org.hacklab.r00thouse.ui

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.ContextCompat
import bo.org.hacklab.r00thouse.R
import bo.org.hacklab.r00thouse.api.Item
import bo.org.hacklab.r00thouse.api.Photos
import bo.org.hacklab.r00thouse.core.CodeParser

fun Context.color(id: Int): Int = ContextCompat.getColor(this, id)

fun View.show() {
    visibility = View.VISIBLE
}

fun View.hide() {
    visibility = View.GONE
}

fun TextView.textOrGone(value: CharSequence?) {
    if (value.isNullOrBlank()) {
        text = ""
        hide()
    } else {
        text = value
        show()
    }
}

fun TextView.errorOrGone(value: CharSequence?) {
    if (value.isNullOrBlank()) {
        text = ""
        hide()
    } else {
        text = value
        setTextColor(context.color(R.color.color_danger_text))
        show()
    }
}

fun statusLabelRes(status: String): Int = when (status) {
    "available" -> R.string.status_available
    "in_use" -> R.string.status_in_use
    "broken" -> R.string.status_broken
    "missing" -> R.string.status_missing
    else -> R.string.status_unknown
}

fun statusTextColor(context: Context, status: String): Int = when (status) {
    "available" -> context.color(R.color.color_primary_text)
    "in_use" -> context.color(R.color.color_pending_text)
    "broken", "missing" -> context.color(R.color.color_danger_text)
    else -> context.color(R.color.color_text_dim)
}

fun statusBackground(status: String): Int = when (status) {
    "in_use" -> R.drawable.bg_chip_pending
    "broken", "missing" -> R.drawable.bg_chip_danger
    else -> R.drawable.bg_chip
}

/** Fill the shared item card. Passing null shows the loading state. */
fun renderItemCard(root: View, item: Item?, code: String) {
    val context = root.context
    val photo = root.findViewById<ImageView>(R.id.item_photo)
    val name = root.findViewById<TextView>(R.id.item_name)
    val codeView = root.findViewById<TextView>(R.id.item_code)
    val location = root.findViewById<TextView>(R.id.item_location)
    val status = root.findViewById<TextView>(R.id.item_status)
    val shelf = root.findViewById<TextView>(R.id.item_shelf)

    val pretty = if (item != null) {
        item.codePretty.ifBlank { CodeParser.pretty(item.code) }
    } else {
        CodeParser.pretty(code)
    }
    if (item == null) {
        name.text = context.getString(R.string.item_loading)
        codeView.text = pretty
        location.text = context.getString(R.string.item_location, context.getString(R.string.item_location_none))
        status.text = context.getString(R.string.status_unknown)
        status.setTextColor(context.color(R.color.color_text_dim))
        status.setBackgroundResource(R.drawable.bg_chip)
        shelf.visibility = View.GONE
        photo.setImageResource(R.drawable.logo_mark)
        photo.setPadding(dp(context, 20f), dp(context, 20f), dp(context, 20f), dp(context, 20f))
        photo.tag = null
        return
    }

    name.text = item.name ?: context.getString(R.string.item_unnamed)
    codeView.text = pretty
    location.text = context.getString(
        R.string.item_location,
        item.location ?: context.getString(R.string.item_location_none)
    )
    status.text = context.getString(statusLabelRes(item.status))
    status.setTextColor(statusTextColor(context, item.status))
    status.setBackgroundResource(statusBackground(item.status))
    shelf.text = context.getString(R.string.item_shelf, item.qty)
    shelf.visibility = View.VISIBLE

    if (item.photoCount > 0) {
        photo.tag = item.code
        photo.scaleType = ImageView.ScaleType.CENTER_CROP
        photo.setPadding(0, 0, 0, 0)
        photo.contentDescription = context.getString(
            R.string.item_photo,
            item.name ?: context.getString(R.string.item_unnamed)
        )
        Photos.load(context, item.code, item.mainPhotoUrl) { bitmap ->
            if (bitmap != null && photo.tag == item.code) {
                photo.setImageBitmap(bitmap)
            }
        }
    } else {
        photo.tag = null
        photo.setImageResource(R.drawable.logo_mark)
        photo.scaleType = ImageView.ScaleType.CENTER_INSIDE
        photo.setPadding(dp(context, 20f), dp(context, 20f), dp(context, 20f), dp(context, 20f))
        photo.contentDescription = null
    }
}

fun dp(context: Context, value: Float): Int = (value * context.resources.displayMetrics.density).toInt()

/**
 * Three-second (or caller-chosen) long press. The stock long-press timeout is
 * too short for the Home title gesture, so the timer is explicit.
 */
fun View.attachLongPress(durationMs: Long, action: () -> Unit) {
    val handler = Handler(Looper.getMainLooper())
    var fired = false
    val runnable = Runnable {
        fired = true
        action()
    }
    isClickable = true
    setOnTouchListener { _, event ->
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                fired = false
                handler.postDelayed(runnable, durationMs)
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                handler.removeCallbacks(runnable)
                if (event.actionMasked == MotionEvent.ACTION_UP && fired) {
                    performClick()
                }
            }
        }
        false
    }
    // Consume the platform long-press; the action fires only after [durationMs].
    setOnLongClickListener { true }
}
