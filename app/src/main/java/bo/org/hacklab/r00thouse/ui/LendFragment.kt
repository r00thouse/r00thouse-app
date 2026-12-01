package bo.org.hacklab.r00thouse.ui

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import bo.org.hacklab.r00thouse.MainActivity
import bo.org.hacklab.r00thouse.R
import bo.org.hacklab.r00thouse.api.Api
import bo.org.hacklab.r00thouse.api.ApiError
import bo.org.hacklab.r00thouse.api.ApiResult
import bo.org.hacklab.r00thouse.api.Item
import bo.org.hacklab.r00thouse.api.Lease
import bo.org.hacklab.r00thouse.api.LoanPresets
import bo.org.hacklab.r00thouse.api.Member
import bo.org.hacklab.r00thouse.api.MemberCache
import bo.org.hacklab.r00thouse.api.MemberFilter
import bo.org.hacklab.r00thouse.api.Session
import bo.org.hacklab.r00thouse.core.CodeParser
import bo.org.hacklab.r00thouse.core.Diagnostics
import bo.org.hacklab.r00thouse.core.Typography
import bo.org.hacklab.r00thouse.core.Store

class LendFragment : Fragment(), MainActivity.BackHandler {

    private var code: String = ""
    private var item: Item? = null
    private var selected: Member? = null
    private var directory: List<Member> = emptyList()
    private var directoryHasMore = false
    private var directoryLoaded = false
    private var hours = LoanPresets.DEFAULT_HOURS
    private var qty = 1
    private var working = false
    private var searchSeq = 0

    private val handler = Handler(Looper.getMainLooper())
    private val adapter = MemberAdapter { selectMember(it) }
    private var searchRunnable: Runnable? = null

    private lateinit var title: TextView
    private lateinit var itemCard: View
    private lateinit var banner: TextView
    private lateinit var search: EditText
    private lateinit var recentLabel: TextView
    private lateinit var recentScroll: View
    private lateinit var recentRow: LinearLayout
    private lateinit var results: RecyclerView
    private lateinit var memberMessage: TextView
    private lateinit var memberChip: View
    private lateinit var memberChipName: TextView
    private lateinit var hoursRow: LinearLayout
    private lateinit var qtyRow: View
    private lateinit var qtyValue: TextView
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
    ): View? = inflater.inflate(R.layout.fragment_lend, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        Typography.apply(view)
        title = view.findViewById(R.id.lend_title)
        itemCard = view.findViewById(R.id.lend_item_card)
        banner = view.findViewById(R.id.lend_banner)
        search = view.findViewById(R.id.lend_search)
        recentLabel = view.findViewById(R.id.lend_recent_label)
        recentScroll = view.findViewById(R.id.lend_recent_scroll)
        recentRow = view.findViewById(R.id.lend_recent)
        results = view.findViewById(R.id.lend_results)
        memberMessage = view.findViewById(R.id.lend_member_message)
        memberChip = view.findViewById(R.id.lend_member_chip)
        memberChipName = view.findViewById(R.id.lend_member_name)
        hoursRow = view.findViewById(R.id.lend_hours)
        qtyRow = view.findViewById(R.id.lend_qty_row)
        qtyValue = view.findViewById(R.id.lend_qty_value)
        confirm = view.findViewById(R.id.lend_confirm)
        status = view.findViewById(R.id.lend_status)

        val pretty = CodeParser.pretty(code)
        title.text = getString(R.string.lend_header, pretty)
        renderItemCard(itemCard, null, code)
        results.layoutManager = LinearLayoutManager(requireContext())
        results.adapter = adapter

        view.findViewById<View>(R.id.lend_back).setOnClickListener {
            (activity as? MainActivity)?.goHome()
        }
        view.findViewById<View>(R.id.lend_member_change).setOnClickListener { changeMember() }
        view.findViewById<View>(R.id.lend_qty_minus).setOnClickListener { changeQty(-1) }
        view.findViewById<View>(R.id.lend_qty_plus).setOnClickListener { changeQty(1) }
        confirm.setOnClickListener { lend() }

        buildDuration()
        buildRecents()
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                onQueryChanged(s?.toString().orEmpty())
            }
        })
        loadItem()
        loadMembers()
        updateConfirm()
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
                    title.text = getString(R.string.lend_header, result.value.codePretty.ifBlank { CodeParser.pretty(code) })
                    renderItemCard(itemCard, result.value, code)
                    itemCard.visibility = View.VISIBLE
                    view?.let { ItemPhotoPane.show(it, result.value) }
                    configureQty()
                    if (result.value.canLend) {
                        setBanner(null)
                    } else {
                        val message = if (result.value.qty <= 0) {
                            getString(R.string.error_no_qty)
                        } else {
                            getString(R.string.item_not_lendable)
                        }
                        setBanner(message)
                    }
                }
                is ApiResult.Err -> {
                    item = null
                    itemCard.visibility = View.GONE
                    setBanner(result.error.text(requireContext()))
                    view?.let { ItemPhotoPane.show(it, null) }
                    blockAction(result.error)
                }
            }
            updateConfirm()
        }
    }

    private fun loadMembers(force: Boolean = false) {
        val cached = if (force) null else MemberCache.get()
        if (cached != null) {
            directory = cached.members
            directoryHasMore = cached.total > cached.members.size
            directoryLoaded = true
            applyFilter("")
            return
        }
        memberMessage.setText(R.string.lend_members_loading)
        memberMessage.show()
        Api.async({ api -> api.members(null, 1, 200) }) { result ->
            if (!isAdded) return@async
            directoryLoaded = true
            when (result) {
                is ApiResult.Ok -> {
                    directory = result.value.members
                    directoryHasMore = result.value.hasMore
                    MemberCache.put(result.value.members, result.value.total)
                    memberMessage.hide()
                    applyFilter(search.text.toString())
                }
                is ApiResult.Err -> {
                    memberMessage.setText(R.string.lend_members_error)
                    memberMessage.show()
                    memberMessage.setOnClickListener { loadMembers(force = true) }
                }
            }
        }
    }

    private fun buildRecents() {
        val store = Store(requireContext())
        val recents = store.recentMembers()
        recentRow.removeAllViews()
        if (recents.isEmpty()) {
            recentLabel.visibility = View.GONE
            recentScroll.visibility = View.GONE
            return
        }
        recentLabel.visibility = View.VISIBLE
        recentScroll.visibility = View.VISIBLE
        val density = resources.displayMetrics.density
        for (recent in recents) {
            val chip = TextView(requireContext())
            chip.text = recent.displayName
            chip.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 16f)
            chip.setTextColor(requireContext().color(R.color.color_text))
            chip.setBackgroundResource(R.drawable.bg_recent_chip)
            chip.setPadding(
                (12 * density).toInt(),
                (10 * density).toInt(),
                (12 * density).toInt(),
                (10 * density).toInt()
            )
            chip.isClickable = true
            chip.isFocusable = true
            chip.contentDescription = recent.displayName
            chip.setOnClickListener {
                selectMember(Member(recent.id, recent.displayName, recent.username, true))
            }
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            params.setMargins(0, 0, (8 * density).toInt(), 0)
            recentRow.addView(chip, params)
        }
    }

    private fun onQueryChanged(query: String) {
        val showRecent = query.isBlank() && recentRow.childCount > 0
        recentLabel.visibility = if (showRecent) View.VISIBLE else View.GONE
        recentScroll.visibility = if (showRecent) View.VISIBLE else View.GONE
        applyFilter(query)
        searchRunnable?.let { handler.removeCallbacks(it) }
        val seq = ++searchSeq
        if (directoryHasMore && query.isNotBlank()) {
            val runnable = Runnable { serverSearch(query, seq) }
            searchRunnable = runnable
            handler.postDelayed(runnable, 300L)
        }
    }

    private fun applyFilter(query: String) {
        if (!directoryLoaded) return
        val local = MemberFilter.search(directory, query)
        adapter.submit(local)
        if (local.isEmpty() && query.isNotBlank() && !directoryHasMore) {
            memberMessage.setText(R.string.lend_no_results)
            memberMessage.show()
        } else if (local.isEmpty() && query.isBlank()) {
            memberMessage.setText(R.string.lend_no_results)
            memberMessage.show()
        } else {
            memberMessage.hide()
        }
    }

    private fun serverSearch(query: String, seq: Int) {
        if (!isAdded) return
        Api.async({ api -> api.members(query, 1, 200) }) { result ->
            if (!isAdded || seq != searchSeq) return@async
            if (result is ApiResult.Ok) {
                val members = result.value.members
                adapter.submit(members)
                if (members.isEmpty()) {
                    memberMessage.setText(R.string.lend_no_results)
                    memberMessage.show()
                } else {
                    memberMessage.hide()
                }
            }
        }
    }

    private fun buildDuration() {
        val views = listOf(
            LoanPresets.HOURS[0] to R.id.lend_hours_1,
            LoanPresets.HOURS[1] to R.id.lend_hours_4,
            LoanPresets.HOURS[2] to R.id.lend_hours_24,
            LoanPresets.HOURS[3] to R.id.lend_hours_168
        )
        for ((value, id) in views) {
            val button = hoursRow.findViewById<TextView>(id)
            button.setOnClickListener {
                hours = value
                renderDuration()
            }
        }
        renderDuration()
    }

    private fun renderDuration() {
        val ids = listOf(
            LoanPresets.HOURS[0] to R.id.lend_hours_1,
            LoanPresets.HOURS[1] to R.id.lend_hours_4,
            LoanPresets.HOURS[2] to R.id.lend_hours_24,
            LoanPresets.HOURS[3] to R.id.lend_hours_168
        )
        for ((value, id) in ids) {
            val button = hoursRow.findViewById<TextView>(id)
            button.isSelected = value == hours
        }
    }

    private fun configureQty() {
        val current = item ?: return
        qty = qty.coerceIn(1, current.qty.coerceAtLeast(1))
        qtyRow.visibility = if (current.qty > 1) View.VISIBLE else View.GONE
        qtyValue.text = qty.toString()
    }

    private fun changeQty(delta: Int) {
        val max = item?.qty ?: 1
        qty = (qty + delta).coerceIn(1, max.coerceAtLeast(1))
        qtyValue.text = qty.toString()
    }

    private fun selectMember(member: Member) {
        if (!member.canBorrow) {
            memberMessage.setText(R.string.member_inactive)
            memberMessage.show()
            return
        }
        selected = member
        memberChipName.text = buildString {
            append(member.displayName)
            if (member.username.isNotBlank() &&
                !member.displayName.equals(member.username, ignoreCase = true)
            ) {
                append("  @")
                append(member.username)
            }
        }
        memberChip.visibility = View.VISIBLE
        search.visibility = View.GONE
        results.visibility = View.GONE
        recentLabel.visibility = View.GONE
        recentScroll.visibility = View.GONE
        memberMessage.hide()
        updateConfirm()
    }

    private fun changeMember() {
        selected = null
        memberChip.visibility = View.GONE
        search.visibility = View.VISIBLE
        results.visibility = View.VISIBLE
        search.setText("")
        val showRecent = recentRow.childCount > 0
        recentLabel.visibility = if (showRecent) View.VISIBLE else View.GONE
        recentScroll.visibility = if (showRecent) View.VISIBLE else View.GONE
        applyFilter("")
        updateConfirm()
    }

    private fun updateConfirm() {
        val ready = !working && item?.canLend == true && selected != null
        confirm.isEnabled = ready
        if (working) {
            status.setText(R.string.lend_in_progress)
            status.show()
        }
    }

    private fun setBanner(message: String?) {
        if (message == null) {
            banner.text = ""
            banner.visibility = View.GONE
        } else {
            banner.text = message
            banner.visibility = View.VISIBLE
        }
    }

    private fun blockAction(error: ApiError) {
        working = false
        confirm.isEnabled = false
        if (error.kind == ApiError.Kind.UNAUTHORIZED || error.kind == ApiError.Kind.FORBIDDEN) {
            Session.refresh(requireContext(), force = true)
        }
    }

    private fun lend() {
        val currentItem = item ?: return
        val member = selected ?: return
        if (working || !currentItem.canLend) return
        working = true
        updateConfirm()
        status.setText(R.string.lend_in_progress)
        status.show()
        val memberId = member.id
        val lendQty = qty
        val lendHours = hours

        Api.async({ api -> api.openLeases(code) }) before@{ before ->
            if (!isAdded) return@before
            if (before is ApiResult.Err) {
                // Do not write without a safe reconciliation baseline.
                fail(before.error, canRetry = before.error.retryable)
                return@before
            }
            val beforeIds = (before as ApiResult.Ok).value.map { it.id }.toSet()
            Api.async({ api -> api.createLease(code, memberId, lendHours, lendQty) }) created@{ created ->
                if (!isAdded) return@created
                when (created) {
                    is ApiResult.Ok -> success(created.value, currentItem, member, lendQty)
                    is ApiResult.Err -> {
                        val error = created.error
                        if (error.kind == ApiError.Kind.NETWORK || error.kind == ApiError.Kind.SERVER) {
                            reconcile(beforeIds, currentItem, member, memberId, lendQty)
                        } else {
                            fail(error, canRetry = error.retryable)
                        }
                    }
                }
            }
        }
    }

    private fun reconcile(
        beforeIds: Set<Long>,
        currentItem: Item,
        member: Member,
        memberId: Long,
        lendQty: Int
    ) {
        Api.async({ api -> api.openLeases(code) }) { after ->
            if (!isAdded) return@async
            if (after is ApiResult.Err) {
                fail(ApiError(ApiError.Kind.UNCONFIRMED_LEND), canRetry = true)
                return@async
            }
            val candidates = (after as ApiResult.Ok).value.filter {
                it.id !in beforeIds &&
                    it.memberId == memberId &&
                    it.qty == lendQty &&
                    (it.code.isNullOrBlank() || it.code.equals(code, ignoreCase = true))
            }
            when {
                candidates.size == 1 -> success(candidates[0], currentItem, member, lendQty)
                candidates.isEmpty() -> fail(ApiError(ApiError.Kind.UNCONFIRMED_LEND), canRetry = true)
                else -> fail(ApiError(ApiError.Kind.REVIEW_LOANS), canRetry = false)
            }
        }
    }

    private fun success(lease: Lease, currentItem: Item, member: Member, lendQty: Int) {
        working = false
        Store(requireContext()).rememberMember(member.id, member.displayName, member.username)
        val activity = activity as? MainActivity ?: return
        activity.showResult(
            ResultData(
                returned = false,
                itemName = currentItem.name,
                codePretty = currentItem.codePretty.ifBlank { CodeParser.pretty(code) },
                memberName = lease.memberName ?: member.displayName,
                dueAt = lease.dueAt,
                qty = lendQty
            )
        )
    }

    private fun fail(error: ApiError, canRetry: Boolean) {
        Diagnostics.error("lend", "${error.kind} ${error.detail.orEmpty()}".trim())
        working = false
        if (error.kind == ApiError.Kind.UNAUTHORIZED || error.kind == ApiError.Kind.FORBIDDEN) {
            Session.refresh(requireContext(), force = true)
        }
        status.text = error.text(requireContext())
        status.show()
        confirm.isEnabled = canRetry && item?.canLend == true && selected != null
        if (!canRetry && error.kind == ApiError.Kind.REVIEW_LOANS) {
            confirm.isEnabled = false
        }
    }

    override fun onBack(): Boolean {
        (activity as? MainActivity)?.goHome()
        return true
    }

    private class MemberAdapter(
        private val onSelect: (Member) -> Unit
    ) : RecyclerView.Adapter<MemberAdapter.Holder>() {

        private val members = ArrayList<Member>()

        fun submit(next: List<Member>) {
            members.clear()
            members.addAll(next)
            notifyDataSetChanged()
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.row_member, parent, false)
            return Holder(view)
        }

        override fun getItemCount(): Int = members.size

        override fun onBindViewHolder(holder: Holder, position: Int) {
            val member = members[position]
            holder.name.text = member.displayName
            if (member.username.isNotBlank() &&
                !member.displayName.equals(member.username, ignoreCase = true)
            ) {
                holder.username.text = "@${member.username}"
                holder.username.show()
            } else {
                holder.username.hide()
            }
            if (!member.canBorrow) {
                holder.note.setText(R.string.member_inactive)
                holder.note.show()
                holder.itemView.alpha = 0.55f
                holder.itemView.isEnabled = false
                holder.itemView.setOnClickListener(null)
            } else {
                holder.note.hide()
                holder.itemView.alpha = 1f
                holder.itemView.isEnabled = true
                holder.itemView.setOnClickListener { onSelect(member) }
            }
        }

        class Holder(view: View) : RecyclerView.ViewHolder(view) {
            val name: TextView = view.findViewById(R.id.member_name)
            val username: TextView = view.findViewById(R.id.member_username)
            val note: TextView = view.findViewById(R.id.member_note)
        }
    }

    companion object {
        private const val ARG_CODE = "code"

        fun newInstance(code: String): LendFragment {
            val fragment = LendFragment()
            fragment.arguments = Bundle().apply { putString(ARG_CODE, code) }
            return fragment
        }
    }
}
