package bo.org.hacklab.r00thouse.ui.widget

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import android.view.View
import bo.org.hacklab.r00thouse.R
import bo.org.hacklab.r00thouse.core.Fonts

/** 8 dp diagonal selvedge: green and ink stripes at 45°. */
class SelvedgeView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val green = context.getColorCompat(R.color.verde)
    private val ink = context.getColorCompat(R.color.negro)

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val h = height.toFloat()
        val stripe = h * 1.5f
        var x = -h
        var i = 0
        while (x < width + h) {
            paint.color = if (i % 2 == 0) green else ink
            val path = Path()
            path.moveTo(x, h)
            path.lineTo(x + stripe, h)
            path.lineTo(x + stripe + h, 0f)
            path.lineTo(x + h, 0f)
            path.close()
            canvas.drawPath(path, paint)
            x += stripe
            i++
        }
    }

    private fun Context.getColorCompat(id: Int): Int {
        return if (android.os.Build.VERSION.SDK_INT >= 23) getColor(id)
        else resources.getColor(id)
    }
}

/** Pointy-top hexagon stamp, optionally carrying a short glyph or number. */
class HexagonView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(2f)
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Fonts.mono(context, 800)
    }

    var fillColor: Int = colorCompat(R.color.color_primary)
        set(value) { field = value; invalidate() }
    var strokeColor: Int = colorCompat(R.color.color_border)
        set(value) { field = value; invalidate() }
    var glyph: String = ""
        set(value) { field = value; invalidate() }
    var glyphColor: Int = colorCompat(R.color.color_on_primary)
        set(value) { field = value; invalidate() }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val pad = dp(2f)
        val w = width - pad * 2
        val h = height - pad * 2
        val x = pad
        val y = pad
        val path = Path()
        path.moveTo(x + w / 2f, y)
        path.lineTo(x + w, y + h * 0.25f)
        path.lineTo(x + w, y + h * 0.75f)
        path.lineTo(x + w / 2f, y + h)
        path.lineTo(x, y + h * 0.75f)
        path.lineTo(x, y + h * 0.25f)
        path.close()
        fillPaint.color = fillColor
        canvas.drawPath(path, fillPaint)
        strokePaint.color = strokeColor
        canvas.drawPath(path, strokePaint)
        if (glyph.isNotEmpty()) {
            textPaint.color = glyphColor
            textPaint.textSize = h * 0.5f
            val metrics = textPaint.fontMetrics
            val baseline = y + h / 2f - (metrics.ascent + metrics.descent) / 2f
            canvas.drawText(glyph, x + w / 2f, baseline, textPaint)
        }
    }

    private fun dp(v: Float) = v * resources.displayMetrics.density
    private fun colorCompat(id: Int): Int =
        if (android.os.Build.VERSION.SDK_INT >= 23) context.getColor(id)
        else context.resources.getColor(id)
}

/** Square track and thumb switch: no pill, no circular thumb. */
class SquareSwitch @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = dp(2f)
        color = colorCompat(R.color.color_border)
    }
    private val trackOff = colorCompat(R.color.color_bg)
    private val trackOn = colorCompat(R.color.color_primary)
    private val thumbColor = colorCompat(R.color.negro)

    var checked: Boolean = false
        set(value) {
            if (field == value) return
            field = value
            contentDescription = if (value) "on" else "off"
            invalidate()
        }
    var onCheckedChange: ((Boolean) -> Unit)? = null

    init {
        isClickable = true
        isFocusable = true
        contentDescription = "off"
        setOnClickListener {
            checked = !checked
            onCheckedChange?.invoke(checked)
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(resolve(widthMeasureSpec, dp(48f).toInt()), resolve(heightMeasureSpec, dp(28f).toInt()))
    }

    private fun resolve(spec: Int, fallback: Int): Int {
        val mode = MeasureSpec.getMode(spec)
        val size = MeasureSpec.getSize(spec)
        return when (mode) {
            MeasureSpec.EXACTLY -> size
            MeasureSpec.AT_MOST -> minOf(size, fallback)
            else -> fallback
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val inset = dp(2f)
        paint.color = if (checked) trackOn else trackOff
        canvas.drawRect(inset, inset, width - inset, height - inset, paint)
        canvas.drawRect(inset, inset, width - inset, height - inset, border)
        val thumb = dp(20f)
        val left = if (checked) width - thumb - dp(4f) else dp(4f)
        paint.color = thumbColor
        canvas.drawRect(left, (height - thumb) / 2f, left + thumb, (height + thumb) / 2f, paint)
    }

    private fun dp(v: Float) = v * resources.displayMetrics.density
    private fun colorCompat(id: Int): Int =
        if (android.os.Build.VERSION.SDK_INT >= 23) context.getColor(id)
        else context.resources.getColor(id)
}

/** Dashed horizontal seam. */
class SeamView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = resources.displayMetrics.density
        color = colorCompat(R.color.color_seam)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val y = height / 2f
        var x = 0f
        while (x < width) {
            val end = minOf(x + dp(6f), width.toFloat())
            canvas.drawLine(x, y, end, y, paint)
            x += dp(10f)
        }
    }

    private fun dp(v: Float) = v * resources.displayMetrics.density
    private fun colorCompat(id: Int): Int =
        if (android.os.Build.VERSION.SDK_INT >= 23) context.getColor(id)
        else context.resources.getColor(id)
}
