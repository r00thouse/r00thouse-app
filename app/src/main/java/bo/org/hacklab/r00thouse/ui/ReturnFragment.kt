package bo.org.hacklab.r00thouse.ui

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import bo.org.hacklab.r00thouse.MainActivity
import bo.org.hacklab.r00thouse.R
import bo.org.hacklab.r00thouse.api.Api
import bo.org.hacklab.r00thouse.api.ApiError
import bo.org.hacklab.r00thouse.api.ApiResult
import bo.org.hacklab.r00thouse.api.Item
import bo.org.hacklab.r00thouse.api.Lease
import bo.org.hacklab.r00thouse.api.Session
import bo.org.hacklab.r00thouse.core.CodeParser
import bo.org.hacklab.r00thouse.core.Diagnostics
import bo.org.hacklab.r00thouse.core.TimeFmt
import bo.org.hacklab.r00thouse.core.Typography

class ReturnFragment : Fragment(), MainActivity.BackHandler {

    private var code: String = ""
    private var item: Item? = null
    private var leases: List<Lease> = emptyList()
    private var selected: Lease? = null
    private var working = false
    private var leasesLoaded = false

    private val handler = Handler(Looper.getMainLooper())

    private lateinit var title: TextView
    private lateinit var itemCard: View
    private lateinit var banner: TextView
    private lateinit var loading: ProgressBar
    private lateinit var leasesBox: LinearLayout
    private lateinit var message: TextView
    private lateinit var confirm: View
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        code = arguments?.getString(ARG_CODE).orEmpty()
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? = inflater.inflate(R.layout.fragment_return, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        Typography.apply(view)
        title = view.findViewById(R.id.return_title)
        itemCard = view.findViewById(R.id.return_item_card)
        banner = view.findViewById(R.id.return_banner)
        loading = view.findViewById(R.id.return_loading)
        leasesBox = view.findViewById(R.id.return_leases)
        message = view.findViewById(R.id.return_message)
        confirm = view.findViewById(R.id.return_confirm)
        status = view.findViewById(R.id.return_status)

        title.text = getString(R.string.return_header, CodeParser.pretty(code))
        renderItemCard(itemCard, null, code)
        confirm.isEnabled = false
        view.findViewById<View>(R.id.return_back).setOnClickListener {
            (activity as? MainActivity)?.goHome()
        }
        confirm.setOnClickListener { selected?.let { askReturn(it) } }

        loadItem()
        loadLeases()
    }

    override fun onDestroyView() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroyView()
    }

    private fun loadItem() {
        Api.async({ api -> api.item(code) }) { result ->
            if (!isAdded) return@async
            when (result) {
                is ApiResult.Ok -> {
                    item = result.value
                    title.text = getString(
                        R.string.return_header,
                        result.value.codePretty.ifBlank { CodeParser.pretty(code) }
                    )
                    renderItemCard(itemCard, result.value, code)
                    itemCard.visibility = View.VISIBLE
                    view?.let { ItemPhotoPane.show(it, result.value) }
                }
                is ApiResult.Err -> {
                    itemCard.visibility = View.GONE
                    view?.let { ItemPhotoPane.show(it, null) }
                    banner.text = result.error.text(requireContext())
                    banner.visibility = View.VISIBLE
                    if (result.error.kind == ApiError.Kind.UNAUTHORIZED ||
                        result.error.kind == ApiError.Kind.FORBIDDEN
                    ) {
                        Session.refresh(requireContext(), force = true)
                    }
                }
            }
        }
    }

    private fun loadLeases() {
        leasesLoaded = false
        loading.visibility = View.VISIBLE
        message.setText(R.string.return_loading)
        message.show()
        Api.async({ api -> api.openLeases(code) }) { result ->
            if (!isAdded) return@async
            loading.visibility = View.GONE
            leasesLoaded = true
            when (result) {
                is ApiResult.Ok -> {
                    leases = result.value
                    renderLeases()
                }
                is ApiResult.Err -> {
                    message.setText(result.error.text(requireContext()))
                    message.show()
                    if (result.error.retryable) {
                        message.isClickable = true
                        message.setOnClickListener { loadLeases() }
                    }
                    if (result.error.kind == ApiError.Kind.OLD_SERVER) {
                        banner.setText(R.string.setup_old_server)
                        banner.visibility = View.VISIBLE
                    }
                }
            }
        }
    }

    private fun renderLeases() {
        leasesBox.removeAllViews()
        selected = null
        confirm.isEnabled = false
        if (leases.isEmpty()) {
            message.setText(R.string.return_none)
            message.show()
            val help = TextView(requireContext())
            help.text = getString(R.string.return_none_help)
            help.setTextColor(requireContext().color(R.color.color_text_dim))
            leasesBox.addView(help)
            handler.postDelayed({
                if (isAdded) (activity as? MainActivity)?.goHome()
            }, 3_000L)
            return
        }
        message.hide()
        for (lease in leases) {
            val row = layoutInflater.inflate(R.layout.row_lease, leasesBox, false)
            val member = row.findViewById<TextView>(R.id.lease_member)
            val qty = row.findViewById<TextView>(R.id.lease_qty)
            val since = row.findViewById<TextView>(R.id.lease_since)
            val due = row.findViewById<TextView>(R.id.lease_due)
            val overdue = row.findViewById<TextView>(R.id.lease_overdue)

            val name = lease.memberName?.takeIf { it.isNotBlank() }
                ?: lease.memberUsername?.takeIf { it.isNotBlank() }
                ?: getString(R.string.common_unknown)
            member.text = buildString {
                append(name)
                val username = lease.memberUsername
                if (!username.isNullOrBlank() && !name.equals(username, ignoreCase = true)) {
                    append("  @")
                    append(username)
                }
            }
            qty.text = getString(R.string.return_qty, lease.qty)
            since.text = getString(R.string.return_since, TimeFmt.format(lease.startedAt))
            due.text = lease.dueAt?.takeIf { it.isNotBlank() }?.let {
                getString(R.string.return_due, TimeFmt.format(it))
            } ?: getString(R.string.return_no_due)
            overdue.visibility = if (lease.overdue) View.VISIBLE else View.GONE
            overdue.setText(R.string.status_overdue)
            row.setOnClickListener { select(lease) }
            row.isClickable = true
            row.isFocusable = true
            leasesBox.addView(row)
        }
    }

    private fun select(lease: Lease) {
        selected = lease
        confirm.isEnabled = !working
        val count = leasesBox.childCount
        for (i in 0 until count) {
            val row = leasesBox.getChildAt(i)
            row.setBackgroundResource(
                if (row.tag == lease.id) R.drawable.bg_selected_row else 0
            )
        }
        // Tags are assigned below on each pass to keep rows independent.
        for (i in 0 until count) {
            val row = leasesBox.getChildAt(i)
            val mapped = leases.getOrNull(i)
            row.tag = mapped?.id
            row.setBackgroundResource(
                if (mapped?.id == lease.id) R.drawable.bg_selected_row else 0
            )
        }
    }

    private fun askReturn(lease: Lease) {
        val name = item?.name ?: getString(R.string.item_unnamed)
        val borrower = lease.memberName ?: lease.memberUsername ?: getString(R.string.common_unknown)
        AlertDialog.Builder(requireContext())
            .setMessage(getString(R.string.return_dialog, name, borrower))
            .setPositiveButton(R.string.return_confirm) { _, _ -> doReturn(lease, attempt = 1) }
            .setNegativeButton(R.string.common_cancel, null)
            .show()
    }

    private fun doReturn(lease: Lease, attempt: Int) {
        if (working) return
        working = true
        confirm.isEnabled = false
        status.setText(R.string.return_in_progress)
        status.show()
        Api.async({ api -> api.returnLease(lease.id) }) result@{ result ->
            if (!isAdded) return@result
            when (result) {
                is ApiResult.Ok -> success(lease, already = result.value)
                is ApiResult.Err -> {
                    val error = result.error
                    if (error.kind == ApiError.Kind.NETWORK || error.kind == ApiError.Kind.SERVER) {
                        verify(lease, attempt)
                    } else {
                        fail(error)
                    }
                }
            }
        }
    }

    /** After a lost response, a missing open lease proves the return landed. */
    private fun verify(lease: Lease, attempt: Int) {
        Api.async({ api -> api.openLeases(code) }) verify@{ result ->
            if (!isAdded) return@verify
            if (result is ApiResult.Err) {
                fail(ApiError(ApiError.Kind.UNCONFIRMED_RETURN))
                return@verify
            }
            val open = (result as ApiResult.Ok).value
            val stillOpen = open.any { it.id == lease.id }
            when {
                !stillOpen -> success(lease, already = false)
                attempt < 2 -> {
                    working = false
                    doReturn(lease, attempt = 2)
                }
                else -> fail(ApiError(ApiError.Kind.UNCONFIRMED_RETURN))
            }
        }
    }

    private fun success(lease: Lease, already: Boolean) {
        working = false
        val activity = activity as? MainActivity ?: return
        activity.showResult(
            ResultData(
                returned = true,
                itemName = item?.name,
                codePretty = item?.codePretty?.ifBlank { CodeParser.pretty(code) }
                    ?: CodeParser.pretty(code),
                memberName = lease.memberName ?: lease.memberUsername,
                dueAt = lease.dueAt,
                alreadyReturned = already,
                qty = lease.qty
            )
        )
    }

    private fun fail(error: ApiError) {
        Diagnostics.error("return", "${error.kind} ${error.detail.orEmpty()}".trim())
        working = false
        if (error.kind == ApiError.Kind.UNAUTHORIZED || error.kind == ApiError.Kind.FORBIDDEN) {
            Session.refresh(requireContext(), force = true)
        }
        status.text = if (error.kind == ApiError.Kind.FORBIDDEN || error.kind == ApiError.Kind.GONE) {
            getString(R.string.return_blocked)
        } else {
            error.text(requireContext())
        }
        status.show()
        confirm.isEnabled = error.retryable && selected != null
    }

    override fun onBack(): Boolean {
        (activity as? MainActivity)?.goHome()
        return true
    }

    companion object {
        private const val ARG_CODE = "code"

        fun newInstance(code: String): ReturnFragment {
            val fragment = ReturnFragment()
            fragment.arguments = Bundle().apply { putString(ARG_CODE, code) }
            return fragment
        }
    }
}
