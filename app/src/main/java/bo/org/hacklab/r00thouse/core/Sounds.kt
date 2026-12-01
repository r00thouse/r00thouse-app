package bo.org.hacklab.r00thouse.core

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator

/** Short operational tones and vibrations; no media playback. */
object Sounds {

    @Volatile
    private var tones: ToneGenerator? = null

    private fun generator(): ToneGenerator? {
        var t = tones
        if (t == null) {
            synchronized(this) {
                t = tones
                if (t == null) {
                    t = try {
                        ToneGenerator(AudioManager.STREAM_NOTIFICATION, 75)
                    } catch (e: Exception) {
                        null
                    }
                    tones = t
                }
            }
        }
        return t
    }

    fun scan(context: Context) {
        generator()?.startTone(ToneGenerator.TONE_PROP_BEEP, 80)
        vibrate(context, 20L)
    }

    fun success(context: Context) {
        val t = generator()
        t?.startTone(ToneGenerator.TONE_PROP_ACK, 120)
        vibrate(context, 40L)
    }

    fun error(context: Context) {
        val t = generator()
        t?.startTone(ToneGenerator.TONE_PROP_NACK, 160)
        vibrate(context, 120L)
    }

    fun vibrate(context: Context, ms: Long) {
        val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator ?: return
        if (!vibrator.hasVibrator()) return
        try {
            if (Build.VERSION.SDK_INT >= 26) {
                vibrator.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(ms)
            }
        } catch (e: Exception) {
            // Haptics are best effort.
        }
    }
}
