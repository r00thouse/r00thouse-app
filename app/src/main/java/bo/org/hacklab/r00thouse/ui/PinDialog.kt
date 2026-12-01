package bo.org.hacklab.r00thouse.ui

import android.app.Dialog
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.DialogFragment
import bo.org.hacklab.r00thouse.MainActivity
import bo.org.hacklab.r00thouse.R
import bo.org.hacklab.r00thouse.core.PinManager
import bo.org.hacklab.r00thouse.core.Sounds
import bo.org.hacklab.r00thouse.core.Typography

/** PIN pad for staff actions. Five wrong tries trigger the persisted cooldown. */
class PinDialog : DialogFragment() {

    interface Listener {
        fun onPinVerified()
    }

    private val handler = Handler(Looper.getMainLooper())
    private val typed = StringBuilder()
    private var entries: TextView? = null
    private var message: TextView? = null
    private var submit: View? = null
    private var keypad: LinearLayout? = null
    private var cooldownRunnable: Runnable? = null

    private val activityRef: MainActivity?
        get() = activity as? MainActivity

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val view = requireActivity().layoutInflater.inflate(R.layout.dialog_pin, null)
        Typography.apply(view)
        entries = view.findViewById(R.id.pin_entries)
        message = view.findViewById(R.id.pin_message)
        submit = view.findViewById(R.id.pin_submit)
        keypad = view.findViewById(R.id.pin_keypad)

        view.findViewById<TextView>(R.id.pin_help).text = getString(R.string.pin_help)
        submit?.setOnClickListener { attempt() }
        submit?.isEnabled = false
        buildKeypad(keypad!!)
        render()
        startCooldownIfNeeded()

        return AlertDialog.Builder(requireContext())
            .setTitle(R.string.pin_title)
            .setView(view)
            .setNegativeButton(R.string.pin_cancel) { _, _ -> dismiss() }
            .create()
    }

    override fun onDestroyView() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroyView()
    }

    private fun buildKeypad(parent: LinearLayout) {
        parent.removeAllViews()
        val rows = listOf(
            listOf("1", "2", "3"),
            listOf("4", "5", "6"),
            listOf("7", "8", "9"),
            listOf("clear", "0", "back")
        )
        val density = resources.displayMetrics.density
        for (row in rows) {
            val line = LinearLayout(requireContext())
            line.orientation = LinearLayout.HORIZONTAL
            for (key in row) {
                val button = TextView(requireContext())
                button.gravity = Gravity.CENTER
                button.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 22f)
                button.setTextColor(requireContext().color(R.color.color_text))
                button.setBackgroundResource(R.drawable.bg_segment)
                button.isClickable = true
                button.isFocusable = true
                button.minHeight = (56 * density).toInt()
                button.contentDescription = when (key) {
                    "clear" -> getString(R.string.pin_clear)
                    "back" -> getString(R.string.pin_backspace)
                    else -> key
                }
                when (key) {
                    "clear" -> {
                        button.text = getString(R.string.pin_clear)
                        button.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 14f)
                        button.setOnClickListener { clear() }
                    }
                    "back" -> {
                        button.text = "⌫"
                        button.setOnClickListener { backspace() }
                    }
                    else -> {
                        button.text = key
                        button.setOnClickListener { append(key) }
                    }
                }
                val params = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                params.setMargins((3 * density).toInt(), (3 * density).toInt(), (3 * density).toInt(), (3 * density).toInt())
                line.addView(button, params)
            }
            parent.addView(line, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        }
    }

    private fun append(digit: String) {
        if (typed.length >= PinManager.MAX_PIN) return
        typed.append(digit)
        message?.text = ""
        render()
    }

    private fun backspace() {
        if (typed.isNotEmpty()) typed.deleteCharAt(typed.length - 1)
        render()
    }

    private fun clear() {
        typed.setLength(0)
        render()
    }

    private fun render() {
        entries?.text = buildString {
            repeat(typed.length) { append("•") }
        }
        entries?.contentDescription = getString(R.string.pin_length)
        submit?.isEnabled = typed.length >= PinManager.MIN_PIN
    }

    private fun startCooldownIfNeeded() {
        val pins = activityRef?.pins ?: return
        cooldownRunnable?.let { handler.removeCallbacks(it) }
        val seconds = pins.lockedSeconds()
        if (seconds <= 0) return
        setInputEnabled(false)
        message?.setText(getString(R.string.pin_cooldown, seconds))
        val runnable = object : Runnable {
            override fun run() {
                val left = activityRef?.pins?.lockedSeconds() ?: 0
                if (left <= 0) {
                    setInputEnabled(true)
                    message?.text = ""
                    return
                }
                message?.text = getString(R.string.pin_cooldown, left)
                handler.postDelayed(this, 1000L)
            }
        }
        cooldownRunnable = runnable
        handler.postDelayed(runnable, 1000L)
    }

    private fun setInputEnabled(enabled: Boolean) {
        keypad?.isEnabled = enabled
        val count = keypad?.childCount ?: 0
        for (i in 0 until count) {
            val row = keypad?.getChildAt(i) as? LinearLayout ?: continue
            for (j in 0 until row.childCount) row.getChildAt(j).isEnabled = enabled
        }
        submit?.isEnabled = enabled && typed.length >= PinManager.MIN_PIN
    }

    private fun attempt() {
        val pins = activityRef?.pins ?: return
        when (val result = pins.verify(typed.toString())) {
            is PinManager.Result.Ok -> {
                dismiss()
                (activity as? Listener)?.onPinVerified()
            }
            is PinManager.Result.Wrong -> {
                typed.setLength(0)
                render()
                message?.setText(R.string.pin_wrong)
                Sounds.error(requireContext())
            }
            is PinManager.Result.Locked -> {
                typed.setLength(0)
                render()
                message?.setText(getString(R.string.pin_cooldown, result.seconds))
                Sounds.error(requireContext())
                startCooldownIfNeeded()
            }
        }
    }

    companion object {
        fun newInstance(): PinDialog = PinDialog()
    }
}
