package bo.org.hacklab.r00thouse.scan

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import bo.org.hacklab.r00thouse.R

/** Dim viewfinder with El Aguayo corner marks. Kept deliberately plain. */
class ScanOverlayView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyle: Int = 0
) : View(context, attrs, defStyle) {

    private val dim = Paint().apply { color = 0x99000000.toInt() }
    private val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = context.resources.displayMetrics.density * 2f
        color = ContextCompat.getColor(context, R.color.color_scanner_ink)
    }
    private val accent = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = context.resources.displayMetrics.density * 5f
        color = ContextCompat.getColor(context, R.color.color_scanner_ink)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val side = (minOf(width, height) * 0.72f).toInt()
        val left = (width - side) / 2
        val top = (height - side) / 2
        val right = left + side
        val bottom = top + side

        canvas.drawRect(0f, 0f, width.toFloat(), top.toFloat(), dim)
        canvas.drawRect(0f, bottom.toFloat(), width.toFloat(), height.toFloat(), dim)
        canvas.drawRect(0f, top.toFloat(), left.toFloat(), bottom.toFloat(), dim)
        canvas.drawRect(right.toFloat(), top.toFloat(), width.toFloat(), bottom.toFloat(), dim)
        canvas.drawRect(left.toFloat(), top.toFloat(), right.toFloat(), bottom.toFloat(), border)

        val arm = side * 0.14f
        canvas.drawLine(left.toFloat(), top.toFloat(), left + arm, top.toFloat(), accent)
        canvas.drawLine(left.toFloat(), top.toFloat(), left.toFloat(), top + arm, accent)
        canvas.drawLine(right.toFloat(), top.toFloat(), right - arm, top.toFloat(), accent)
        canvas.drawLine(right.toFloat(), top.toFloat(), right.toFloat(), top + arm, accent)
        canvas.drawLine(left.toFloat(), bottom.toFloat(), left + arm, bottom.toFloat(), accent)
        canvas.drawLine(left.toFloat(), bottom.toFloat(), left.toFloat(), bottom - arm, accent)
        canvas.drawLine(right.toFloat(), bottom.toFloat(), right - arm, bottom.toFloat(), accent)
        canvas.drawLine(right.toFloat(), bottom.toFloat(), right.toFloat(), bottom - arm, accent)
    }
}
