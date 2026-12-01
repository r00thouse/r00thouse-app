package bo.org.hacklab.r00thouse.ui

import android.graphics.Bitmap
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import bo.org.hacklab.r00thouse.R
import bo.org.hacklab.r00thouse.api.Item
import bo.org.hacklab.r00thouse.api.Photos
import bo.org.hacklab.r00thouse.core.CodeParser

/**
 * The fixed photo aside used by the landscape lend, return and review
 * screens. The bitmap is drawn at its own aspect ratio and never upscaled:
 * a low-resolution photo stays in a small box, while a large one grows until
 * it fills the pane, height first when it is portrait.
 */
object ItemPhotoPane {

    fun show(root: View, item: Item?) {
        val pane = root.findViewById<View>(R.id.item_photo_pane) ?: return
        if (item == null || (item.mainPhotoUrl == null && item.photoCount == 0)) {
            pane.hide()
            return
        }
        val holder = root.findViewById<View>(R.id.item_photo_pane_holder) ?: return
        val image = root.findViewById<ImageView>(R.id.item_photo_pane_image) ?: return
        val placeholder = root.findViewById<View>(R.id.item_photo_pane_placeholder) ?: return
        val caption = root.findViewById<TextView>(R.id.item_photo_pane_caption)
        val label = item.name ?: item.codePretty.ifBlank { CodeParser.pretty(item.code) }

        pane.show()
        caption?.text = label
        image.tag = item.code
        image.setImageDrawable(null)
        image.contentDescription = root.context.getString(R.string.item_photo, label)
        placeholder.show()
        // The compact item card sits next to this pane; drop its thumbnail so
        // the same photo is not shown twice.
        root.findViewById<View>(R.id.item_photo)?.visibility = View.GONE

        Photos.load(root.context, item.code, item.mainPhotoUrl) panePhoto@{ bitmap ->
            if (bitmap == null || image.tag != item.code) return@panePhoto
            placeholder.hide()
            image.setImageBitmap(bitmap)
            // Wait for the pane to have its final size after the layout pass.
            holder.post { fitWithoutUpscale(holder, image, bitmap) }
        }
    }

    private fun fitWithoutUpscale(holder: View, image: ImageView, bitmap: Bitmap) {
        val maxWidth = holder.width
        val maxHeight = holder.height
        if (maxWidth <= 0 || maxHeight <= 0) return
        val scale = minOf(
            maxWidth.toFloat() / bitmap.width,
            maxHeight.toFloat() / bitmap.height,
            1f
        )
        val width = (bitmap.width * scale).toInt().coerceAtLeast(1)
        val height = (bitmap.height * scale).toInt().coerceAtLeast(1)
        image.layoutParams = FrameLayout.LayoutParams(width, height, Gravity.CENTER)
    }
}
