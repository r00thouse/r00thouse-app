package bo.org.hacklab.r00thouse.ui

import android.graphics.PorterDuff
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import bo.org.hacklab.r00thouse.BuildConfig
import bo.org.hacklab.r00thouse.MainActivity
import bo.org.hacklab.r00thouse.R
import bo.org.hacklab.r00thouse.api.Session
import bo.org.hacklab.r00thouse.core.Typography

class HomeFragment : Fragment() {

    private var footerText: TextView? = null
    private var footerDot: View? = null

    private val sessionListener: (Session.Connection) -> Unit = { renderConnection(it) }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? = inflater.inflate(R.layout.fragment_home, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        Typography.apply(view)
        val activity = requireActivity() as MainActivity
        val inKiosk = activity.store.kiosk

        view.findViewById<ImageButton>(R.id.home_settings).apply {
            visibility = if (inKiosk) View.GONE else View.VISIBLE
            setOnClickListener { activity.requestStaffAction() }
        }

        view.findViewById<View>(R.id.home_review).setOnClickListener {
            activity.openScanner(ScannerFragment.MODE_REVIEW)
        }
        view.findViewById<View>(R.id.home_lend).setOnClickListener {
            activity.openScanner(ScannerFragment.MODE_LEND)
        }
        view.findViewById<View>(R.id.home_return).setOnClickListener {
            activity.openScanner(ScannerFragment.MODE_RETURN)
        }
        view.findViewById<View>(R.id.home_manual).setOnClickListener {
            AlertDialog.Builder(requireContext())
                .setTitle(R.string.home_manual)
                .setItems(
                    arrayOf(
                        getString(R.string.home_review),
                        getString(R.string.home_lend),
                        getString(R.string.home_return)
                    )
                ) { _, which ->
                    activity.openManual(
                        when (which) {
                            0 -> ScannerFragment.MODE_REVIEW
                            1 -> ScannerFragment.MODE_LEND
                            else -> ScannerFragment.MODE_RETURN
                        }
                    )
                }
                .show()
        }
        view.findViewById<View>(R.id.home_wordmark)
            .attachLongPress(3_000L) { activity.requestStaffAction() }

        footerText = view.findViewById(R.id.home_footer_text)
        footerDot = view.findViewById(R.id.home_footer_dot)
        if (!inKiosk) {
            footerText?.setOnClickListener { showConnectionDetails() }
        }
        view.findViewById<TextView>(R.id.home_version).text =
            getString(R.string.home_footer_version, BuildConfig.VERSION_NAME)
        renderConnection(Session.connection)
    }

    override fun onStart() {
        super.onStart()
        Session.observe(sessionListener)
        renderConnection(Session.connection)
    }

    override fun onStop() {
        Session.unobserve(sessionListener)
        super.onStop()
    }

    private fun showConnectionDetails() {
        val context = context ?: return
        val store = (activity as? MainActivity)?.store ?: return
        if (store.kiosk) return
        val status = getString(
            when (Session.connection) {
                Session.Connection.OK -> R.string.home_footer_ok
                Session.Connection.OFFLINE -> R.string.home_footer_offline
                Session.Connection.REVOKED -> R.string.home_footer_revoked
                Session.Connection.CHECKING -> R.string.home_footer_checking
            }
        )
        val message = StringBuilder(status)
        Session.lastError?.let { error ->
            message.append("\n\n").append(error.verboseText(context))
        }
        store?.apiBase?.takeIf { it.isNotBlank() }?.let { base ->
            message.append("\n\n").append(base)
        }
        AlertDialog.Builder(context)
            .setTitle(R.string.home_footer_details)
            .setMessage(message)
            .setPositiveButton(R.string.common_ok, null)
            .show()
    }

    private fun renderConnection(connection: Session.Connection) {
        val text = footerText ?: return
        val dot = footerDot ?: return
        val (label, color) = when (connection) {
            Session.Connection.OK -> R.string.home_footer_ok to R.color.color_primary_text
            Session.Connection.OFFLINE -> R.string.home_footer_offline to R.color.color_text_dim
            Session.Connection.REVOKED -> R.string.home_footer_revoked to R.color.color_danger_text
            Session.Connection.CHECKING -> R.string.home_footer_checking to R.color.color_text_dim
        }
        text.setText(label)
        text.setTextColor(requireContext().color(
            if (connection == Session.Connection.REVOKED) R.color.color_danger_text
            else R.color.color_text_dim
        ))
        val resolved = requireContext().color(color)
        dot.background?.mutate()?.setColorFilter(resolved, PorterDuff.Mode.SRC_IN)
        dot.contentDescription = text.text
    }
}
