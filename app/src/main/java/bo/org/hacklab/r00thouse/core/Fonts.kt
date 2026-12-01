package bo.org.hacklab.r00thouse.core

import android.content.Context
import android.graphics.Typeface
import android.os.Build
import android.text.TextUtils
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import java.util.HashMap

/** Bundled El Aguayo typefaces, loaded from assets once for the whole process. */
object Fonts {
    private val cache = HashMap<String, Typeface>()
    private val lock = Any()

    fun mono(context: Context, weight: Int = 700): Typeface =
        asset(context, "fonts/JetBrainsMono-$weight.ttf")

    fun body(context: Context, weight: Int = 400): Typeface =
        asset(context, "fonts/Archivo-$weight.ttf")

    private fun asset(context: Context, path: String): Typeface {
        synchronized(lock) {
            cache[path]?.let { return it }
            val tf = try {
                Typeface.createFromAsset(context.assets, path)
            } catch (e: Exception) {
                if (path.contains("JetBrainsMono")) Typeface.MONOSPACE else Typeface.SANS_SERIF
            }
            cache[path] = tf
            return tf
        }
    }
}

/**
 * Applies the El Aguayo voice to an inflated view tree.
 *
 * Views tagged `mono` (or `mono500`, `mono700`, `mono800`) get JetBrains Mono;
 * everything else gets Archivo. Tags are used so the XML stays free of custom
 * view classes and works on API 19.
 */
object Typography {
    fun apply(root: View) {
        when (root) {
            is TextView -> applyToText(root)
            is ViewGroup -> for (i in 0 until root.childCount) apply(root.getChildAt(i))
        }
    }

    private fun applyToText(view: TextView) {
        val tag = view.tag?.toString().orEmpty()
        val tf = when {
            tag.startsWith("mono") -> {
                val digits = tag.filter { it.isDigit() }
                val weight = if (digits.isEmpty()) 700 else digits.toIntOrNull() ?: 700
                Fonts.mono(view.context, weight)
            }
            else -> Fonts.body(view.context, 400)
        }
        view.typeface = tf
        if (tag.contains("mono") && view.text != null && Build.VERSION.SDK_INT >= 21) {
            view.letterSpacing = 0.02f
        }
    }
}
