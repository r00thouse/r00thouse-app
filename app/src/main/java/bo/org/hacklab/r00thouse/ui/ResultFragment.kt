package bo.org.hacklab.r00thouse.ui

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ProgressBar
import android.widget.TextView
import androidx.fragment.app.Fragment
import bo.org.hacklab.r00thouse.MainActivity
import bo.org.hacklab.r00thouse.R
import bo.org.hacklab.r00thouse.api.LoanPresets
import bo.org.hacklab.r00thouse.core.TimeFmt
import bo.org.hacklab.r00thouse.core.Typography
import bo.org.hacklab.r00thouse.ui.widget.HexagonView

class ResultFragment : Fragment(), MainActivity.BackHandler {

    private val handler = Handler(Looper.getMainLooper())
    private var deadline = 0L
    private var finished = false
    private var countdown: TextView? = null
    private var progress: ProgressBar? = null
    private var data: ResultData? = null

    private val tick = object : Runnable {
        override fun run() {
            val left = deadline - System.currentTimeMillis()
            if (left <= 0) {
                finish()
                return
            }
            progress?.progress = left.toInt()
            countdown?.text = getString(R.string.result_countdown, ((left + 999) / 1000).toInt())
            handler.postDelayed(this, 50L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        @Suppress("DEPRECATION")
        data = arguments?.getSerializable(ARG_DATA) as? ResultData
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? = inflater.inflate(R.layout.fragment_result, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        Typography.apply(view)
        val result = data ?: run {
            (activity as? MainActivity)?.goHome()
            return
        }
        val stamp = view.findViewById<HexagonView>(R.id.result_stamp)
        stamp.glyph = "✓"
        stamp.fillColor = requireContext().color(R.color.color_primary)
        stamp.strokeColor = requireContext().color(R.color.color_border)
        stamp.glyphColor = requireContext().color(R.color.color_on_primary)

        view.findViewById<TextView>(R.id.result_outcome).apply {
            text = getString(if (result.returned) R.string.result_returned else R.string.result_lent)
            contentDescription = text
        }
        view.findViewById<TextView>(R.id.result_item).text =
            result.itemName ?: getString(R.string.item_unnamed)
        view.findViewById<TextView>(R.id.result_code).text = result.codePretty
        view.findViewById<TextView>(R.id.result_member).text = result.memberName
            ?.let { getString(R.string.result_member, it) }
            ?: getString(R.string.common_none)

        view.findViewById<TextView>(R.id.result_quantity).apply {
            if (result.qty > 1) {
                text = getString(R.string.result_quantity, result.qty)
                show()
            } else {
                hide()
            }
        }

        view.findViewById<TextView>(R.id.result_due).apply {
            if (!result.returned && !result.dueAt.isNullOrBlank()) {
                text = getString(R.string.result_due, TimeFmt.format(result.dueAt))
                show()
            } else {
                hide()
            }
        }

        view.findViewById<TextView>(R.id.result_note).apply {
            if (result.alreadyReturned) {
                setText(R.string.result_already)
                show()
            } else {
                hide()
            }
        }

        view.findViewById<View>(R.id.result_again).setOnClickListener { finish() }
        countdown = view.findViewById(R.id.result_countdown)
        progress = view.findViewById(R.id.result_progress)
        deadline = System.currentTimeMillis() + LoanPresets.RESULT_MS
        progress?.max = LoanPresets.RESULT_MS.toInt()
        progress?.progress = LoanPresets.RESULT_MS.toInt()
        handler.post(tick)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(tick)
    }

    override fun onResume() {
        super.onResume()
        if (!finished && deadline > 0L) {
            deadline = System.currentTimeMillis() + LoanPresets.RESULT_MS
            handler.post(tick)
        }
    }

    override fun onBack(): Boolean {
        finish()
        return true
    }

    private fun finish() {
        if (finished) return
        finished = true
        handler.removeCallbacks(tick)
        (activity as? MainActivity)?.goHome()
    }

    companion object {
        private const val ARG_DATA = "data"

        fun newInstance(data: ResultData): ResultFragment {
            val fragment = ResultFragment()
            fragment.arguments = Bundle().apply { putSerializable(ARG_DATA, data) }
            return fragment
        }
    }
}
