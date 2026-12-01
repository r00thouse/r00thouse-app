package bo.org.hacklab.r00thouse.ui

import android.app.Dialog
import android.os.Bundle
import android.view.View
import android.widget.EditText
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.DialogFragment
import bo.org.hacklab.r00thouse.R
import bo.org.hacklab.r00thouse.core.PinManager
import bo.org.hacklab.r00thouse.core.Typography

/** Choose a new 4-6 digit PIN, entered twice. */
class NewPinDialog : DialogFragment() {

    private var callback: ((String) -> Unit)? = null
    private var first: EditText? = null
    private var second: EditText? = null
    private var error: TextView? = null

    fun withCallback(callback: (String) -> Unit): NewPinDialog {
        this.callback = callback
        return this
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val view = requireActivity().layoutInflater.inflate(R.layout.dialog_new_pin, null)
        Typography.apply(view)
        val title = arguments?.getString(ARG_TITLE) ?: getString(R.string.pin_new_title)
        val help = arguments?.getString(ARG_HELP) ?: getString(R.string.pin_new_help)
        view.findViewById<TextView>(R.id.new_pin_title).text = title
        view.findViewById<TextView>(R.id.new_pin_help).text = help
        first = view.findViewById(R.id.new_pin_first)
        second = view.findViewById(R.id.new_pin_second)
        error = view.findViewById(R.id.new_pin_error)

        val dialog = AlertDialog.Builder(requireContext())
            .setView(view)
            .setPositiveButton(R.string.common_ok, null)
            .setNegativeButton(R.string.common_cancel) { _, _ -> dismiss() }
            .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener { save() }
        }
        return dialog
    }

    private fun save() {
        val a = first?.text?.toString().orEmpty()
        val b = second?.text?.toString().orEmpty()
        if (!PinManager.isValidPin(a)) {
            error?.errorOrGone(getString(R.string.setup_pin_length))
            return
        }
        if (a != b) {
            error?.errorOrGone(getString(R.string.setup_pin_mismatch))
            return
        }
        callback?.invoke(a)
        dismiss()
    }

    companion object {
        private const val ARG_TITLE = "title"
        private const val ARG_HELP = "help"

        fun newInstance(title: String, help: String): NewPinDialog {
            val dialog = NewPinDialog()
            dialog.arguments = Bundle().apply {
                putString(ARG_TITLE, title)
                putString(ARG_HELP, help)
            }
            return dialog
        }
    }
}
