package bo.org.hacklab.r00thouse.ui

import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.GridLayout
import android.widget.TextView
import androidx.fragment.app.Fragment
import bo.org.hacklab.r00thouse.MainActivity
import bo.org.hacklab.r00thouse.R
import bo.org.hacklab.r00thouse.core.CodeParser
import bo.org.hacklab.r00thouse.core.Typography

/** Crockford keypad fallback when a sticker will not scan. */
class ManualFragment : Fragment(), MainActivity.BackHandler {

    private var mode: String = ScannerFragment.MODE_LEND
    private val typed = StringBuilder()
    private var codeView: TextView? = null
    private var message: TextView? = null
    private var continueButton: View? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        mode = arguments?.getString(ARG_MODE) ?: ScannerFragment.MODE_LEND
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? = inflater.inflate(R.layout.fragment_manual, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        Typography.apply(view)
        val activity = requireActivity() as MainActivity
        val title = view.findViewById<TextView>(R.id.manual_title)
        title.text = getString(R.string.manual_title)
        codeView = view.findViewById(R.id.manual_code)
        message = view.findViewById(R.id.manual_message)
        continueButton = view.findViewById(R.id.manual_continue)

        view.findViewById<View>(R.id.manual_back).setOnClickListener { activity.goHome() }
        view.findViewById<View>(R.id.manual_backspace).setOnClickListener { backspace() }
        view.findViewById<View>(R.id.manual_clear).setOnClickListener { clear() }
        view.findViewById<View>(R.id.manual_paste).setOnClickListener { paste() }
        continueButton?.setOnClickListener { submit() }

        buildKeypad(view.findViewById(R.id.manual_keypad))
        render()
    }

    private fun buildKeypad(grid: GridLayout) {
        grid.removeAllViews()
        val columns = if (resources.configuration.screenWidthDp >= 600) 6 else 4
        grid.columnCount = columns
        val gap = dp(requireContext(), 6f)
        val available = resources.displayMetrics.widthPixels -
            dp(requireContext(), 48f) - gap * columns
        val size = minOf(dp(requireContext(), 56f), available / columns)
        val keypad = CodeParser.canonicalKeypad()
        for ((index, char) in keypad.withIndex()) {
            val key = TextView(requireContext())
            key.text = char.toString()
            key.gravity = Gravity.CENTER
            key.setTextColor(requireContext().color(R.color.color_text))
            key.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 20f)
            key.setBackgroundResource(R.drawable.bg_segment)
            key.isClickable = true
            key.isFocusable = true
            key.minWidth = size
            key.minHeight = size
            key.contentDescription = char.toString()
            key.setOnClickListener { append(char) }
            val params = GridLayout.LayoutParams()
            params.width = size
            params.height = size
            params.columnSpec = GridLayout.spec(index % columns)
            params.rowSpec = GridLayout.spec(index / columns)
            val margin = dp(requireContext(), 3f)
            params.setMargins(margin, margin, margin, margin)
            grid.addView(key, params)
        }
    }

    private fun append(char: Char) {
        if (typed.length >= 16) return
        typed.append(char)
        message?.hide()
        render()
    }

    private fun backspace() {
        if (typed.isNotEmpty()) typed.deleteCharAt(typed.length - 1)
        message?.hide()
        render()
    }

    private fun clear() {
        typed.setLength(0)
        message?.hide()
        render()
    }

    private fun paste() {
        val clipboard = requireContext().getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val raw = clipboard?.primaryClip?.takeIf { it.itemCount > 0 }
            ?.getItemAt(0)?.coerceToText(requireContext())?.toString()
        val code = raw?.let { CodeParser.normalize(it) }
        if (code == null) {
            message?.setText(R.string.manual_invalid)
            message?.errorOrGone(getString(R.string.manual_invalid))
            return
        }
        typed.setLength(0)
        typed.append(code.uppercase())
        message?.hide()
        render()
    }

    private fun render() {
        codeView?.text = if (typed.isEmpty()) "" else CodeParser.pretty(typed.toString())
        val valid = typed.length == 16 && CodeParser.normalize(typed.toString()) != null
        continueButton?.isEnabled = valid
        codeView?.contentDescription = codeView?.text
    }

    private fun submit() {
        val code = CodeParser.normalize(typed.toString()) ?: run {
            message?.errorOrGone(getString(if (typed.length < 16) R.string.manual_incomplete else R.string.manual_invalid))
            return
        }
        (requireActivity() as MainActivity).openCode(code, mode)
    }

    override fun onBack(): Boolean {
        (activity as? MainActivity)?.goHome()
        return true
    }

    companion object {
        private const val ARG_MODE = "mode"

        fun newInstance(mode: String): ManualFragment {
            val fragment = ManualFragment()
            fragment.arguments = Bundle().apply { putString(ARG_MODE, mode) }
            return fragment
        }
    }
}
