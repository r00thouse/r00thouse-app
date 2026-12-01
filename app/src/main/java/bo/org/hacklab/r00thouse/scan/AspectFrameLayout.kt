package bo.org.hacklab.r00thouse.scan

import android.content.Context
import android.util.AttributeSet
import android.view.View
import android.widget.FrameLayout

/**
 * Keeps the camera image at the sensor's aspect ratio inside whatever space
 * the layout gives it, so the preview is letterboxed instead of stretched or
 * cropped. The aspect follows the chosen preview size, which differs between
 * the front (4:3) and back (16:9) cameras of the tablets.
 */
class AspectFrameLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyle: Int = 0
) : FrameLayout(context, attrs, defStyle) {

    var aspect: Float = 4f / 3f
        set(value) {
            if (value > 0f && value != field) {
                field = value
                requestLayout()
            }
        }

    private val childWidth: Int
        get() {
            val availableWidth = measuredWidth
            val availableHeight = measuredHeight
            if (availableWidth <= 0 || availableHeight <= 0) return 0
            val byWidth = availableWidth
            val byWidthHeight = (byWidth / aspect).toInt()
            return if (byWidthHeight <= availableHeight) byWidth else (availableHeight * aspect).toInt()
        }

    private val childHeight: Int
        get() {
            val availableWidth = measuredWidth
            val availableHeight = measuredHeight
            if (availableWidth <= 0 || availableHeight <= 0) return 0
            val byWidthHeight = (availableWidth / aspect).toInt()
            return if (byWidthHeight <= availableHeight) byWidthHeight else availableHeight
        }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(
            MeasureSpec.getSize(widthMeasureSpec),
            MeasureSpec.getSize(heightMeasureSpec)
        )
        val width = childWidth
        val height = childHeight
        for (index in 0 until childCount) {
            val child = getChildAt(index)
            if (child.visibility == View.GONE) continue
            child.measure(
                MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY)
            )
        }
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        val width = childWidth
        val height = childHeight
        val x = (measuredWidth - width) / 2
        val y = (measuredHeight - height) / 2
        for (index in 0 until childCount) {
            val child = getChildAt(index)
            if (child.visibility == View.GONE) continue
            child.layout(x, y, x + width, y + height)
        }
    }
}
