package bo.org.hacklab.r00thouse.ui

import android.os.Bundle
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.Fragment
import bo.org.hacklab.r00thouse.MainActivity
import bo.org.hacklab.r00thouse.R
import bo.org.hacklab.r00thouse.api.Api
import bo.org.hacklab.r00thouse.api.ApiError
import bo.org.hacklab.r00thouse.api.ApiResult
import bo.org.hacklab.r00thouse.api.Item
import bo.org.hacklab.r00thouse.api.Photos
import bo.org.hacklab.r00thouse.api.Session
import bo.org.hacklab.r00thouse.core.CodeParser
import bo.org.hacklab.r00thouse.core.TimeFmt
import bo.org.hacklab.r00thouse.core.Typography

/**
 * Read-only view of everything the API knows about an item. Reached by
 * scanning ("Revisar algo") or by typing a code; it performs no writes, so
 * the idle timeout can still take the device back home.
 */
class ReviewFragment : Fragment(), MainActivity.BackHandler {

    private var code: String = ""

    private lateinit var title: TextView
    private lateinit var message: TextView
    private lateinit var retry: Button
    private var photoFrame: View? = null
    private var photo: ImageView? = null
    private var photoPlaceholder: View? = null
    private lateinit var body: View
    private lateinit var nameView: TextView
    private lateinit var codeView: TextView
    private lateinit var statusView: TextView
    private lateinit var qtyView: TextView
    private lateinit var details: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        code = CodeParser.normalize(arguments?.getString(ARG_CODE).orEmpty()).orEmpty()
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.fragment_review, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        Typography.apply(view)

        title = view.findViewById(R.id.review_title)
        message = view.findViewById(R.id.review_message)
        retry = view.findViewById(R.id.review_retry)
        photoFrame = view.findViewById(R.id.review_photo_frame)
        photo = view.findViewById(R.id.review_photo)
        photoPlaceholder = view.findViewById(R.id.review_photo_placeholder)
        body = view.findViewById(R.id.review_body)
        nameView = view.findViewById(R.id.review_name)
        codeView = view.findViewById(R.id.review_code)
        statusView = view.findViewById(R.id.review_status)
        qtyView = view.findViewById(R.id.review_qty)
        details = view.findViewById(R.id.review_details)

        title.text = getString(R.string.review_header, CodeParser.pretty(code))
        view.findViewById<ImageButton>(R.id.review_back).setOnClickListener {
            (activity as? MainActivity)?.goHome()
        }
        retry.setOnClickListener { loadItem() }

        loadItem()
    }

    override fun onBack(): Boolean {
        (activity as? MainActivity)?.goHome()
        return true
    }

    private fun loadItem() {
        message.text = getString(R.string.item_loading)
        message.show()
        retry.hide()
        photoFrame?.hide()
        body.hide()
        details.removeAllViews()
        view?.let { ItemPhotoPane.show(it, null) }

        Api.async({ api -> api.item(code) }) { result ->
            if (!isAdded) return@async
            when (result) {
                is ApiResult.Ok -> {
                    render(result.value)
                    blockActorErrors(result)
                }
                is ApiResult.Err -> {
                    message.text = result.error.text(requireContext())
                    message.show()
                    retry.show()
                    view?.let { ItemPhotoPane.show(it, null) }
                    blockActorErrors(result)
                }
            }
        }
    }

    private fun render(item: Item) {
        message.hide()
        retry.hide()
        body.show()

        title.text = getString(R.string.review_header, item.codePretty.ifBlank { item.code })
        nameView.text = item.name ?: getString(R.string.item_unnamed)
        codeView.text = item.codePretty.ifBlank { CodeParser.pretty(item.code) }

        statusView.text = getString(statusLabelRes(item.status))
        statusView.setTextColor(statusTextColor(requireContext(), item.status))
        statusView.setBackgroundResource(statusBackground(item.status))

        val qtyText = when {
            item.qty <= 0 -> null
            item.qtyMode == "bin" -> getString(R.string.review_qty_in_bin, item.qty)
            else -> getString(R.string.item_quantity_shelf, item.qty)
        }
        qtyView.textOrGone(qtyText)

        view?.let { ItemPhotoPane.show(it, item) }
        renderPhoto(item)

        details.removeAllViews()
        addDetail(R.string.review_field_location, item.location)
        addDetail(R.string.review_field_category, item.category)
        addDetail(R.string.review_field_model, item.model)
        addDetail(R.string.review_field_serial, item.serial)
        addDetail(R.string.review_field_held_by, item.heldBy)
        addDetail(R.string.review_field_thanks_to, item.thanksTo)
        addDetail(
            R.string.review_field_for_sale,
            getString(if (item.forSale) R.string.common_yes else R.string.common_no)
        )
        addDetail(
            R.string.review_field_leaseable,
            getString(if (item.leaseable) R.string.common_yes else R.string.common_no)
        )
        addDetail(R.string.review_field_photos, item.photoCount.toString())
        addDetail(R.string.review_field_created, TimeFmt.format(item.createdAt))
        addDetail(R.string.review_field_updated, TimeFmt.format(item.updatedAt))
        if (!item.notes.isNullOrBlank()) {
            addDetail(R.string.review_field_notes, item.notes)
        }
        if (item.deleted) {
            addDetail(R.string.review_field_deleted, getString(R.string.common_yes))
        }
    }

    private fun renderPhoto(item: Item) {
        val frame = photoFrame ?: return
        val image = photo ?: return
        val placeholder = photoPlaceholder ?: return
        val hasPhoto = item.mainPhotoUrl != null || item.photoCount > 0
        if (!hasPhoto) {
            frame.hide()
            return
        }
        frame.show()
        placeholder.show()
        image.tag = item.code
        image.setImageDrawable(null)
        image.contentDescription =
            getString(R.string.item_photo, item.name ?: getString(R.string.item_unnamed))

        Photos.load(requireContext(), item.code, item.mainPhotoUrl) photo@{ bitmap ->
            if (!isAdded || bitmap == null || image.tag != item.code) return@photo
            image.setImageBitmap(bitmap)
            placeholder.hide()
        }
    }

    private fun addDetail(labelRes: Int, value: CharSequence?) {
        val ctx = requireContext()
        val row = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }

        val label = TextView(ctx).apply {
            setText(labelRes)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setTextColor(ctx.color(R.color.color_text_dim))
        }
        val body = TextView(ctx).apply {
            text = value?.takeIf { it.isNotBlank() } ?: getString(R.string.common_none)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            setTextColor(ctx.color(R.color.color_text))
            setLineSpacing(0f, 1.35f)
        }

        row.addView(label)
        row.addView(body)
        val params = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        params.topMargin = dp(ctx, 16f)
        details.addView(row, params)
        // Gives the label the mono face and the value the body face.
        label.tag = "mono500"
        Typography.apply(row)
    }

    private fun blockActorErrors(result: ApiResult<*>) {
        val err = (result as? ApiResult.Err)?.error ?: return
        if (err.kind == ApiError.Kind.UNAUTHORIZED || err.kind == ApiError.Kind.FORBIDDEN) {
            Session.refresh(requireContext(), force = true)
        }
    }

    companion object {
        private const val ARG_CODE = "code"

        fun newInstance(code: String): ReviewFragment =
            ReviewFragment().apply {
                arguments = Bundle().apply { putString(ARG_CODE, code) }
            }
    }
}
