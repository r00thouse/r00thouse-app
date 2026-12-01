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
import android.widget.TextView
import androidx.fragment.app.Fragment
import bo.org.hacklab.r00thouse.BuildConfig
import bo.org.hacklab.r00thouse.MainActivity
import bo.org.hacklab.r00thouse.R
import bo.org.hacklab.r00thouse.api.ApiClient
import bo.org.hacklab.r00thouse.api.ApiResult
import bo.org.hacklab.r00thouse.api.Me
import bo.org.hacklab.r00thouse.core.Diagnostics
import bo.org.hacklab.r00thouse.core.PinManager
import bo.org.hacklab.r00thouse.core.SetupUri
import bo.org.hacklab.r00thouse.core.Typography
import bo.org.hacklab.r00thouse.core.UrlRules
import bo.org.hacklab.r00thouse.ui.widget.SquareSwitch
import java.util.concurrent.Executors

/**
 * Three steps: server + token, staff PIN, optional kiosk. Validation happens
 * before anything is persisted, and the provisioning QR can skip the typing.
 */
class SetupFragment : Fragment() {

    private var pinOnly = false
    private val handler = Handler(Looper.getMainLooper())
    private val executor = Executors.newSingleThreadExecutor()

    private var validatedBase: String? = null
    private var validatedToken: String? = null
    private var validatedName: String = ""
    private var validatedScope: String = ""
    private var validating = false
    private var suggestedKiosk: Boolean? = null

    private lateinit var pageConnect: View
    private lateinit var pagePin: View
    private lateinit var pageKiosk: View
    private lateinit var urlInput: EditText
    private lateinit var tokenInput: EditText
    private lateinit var connectStatus: TextView
    private lateinit var nextConnect: View
    private lateinit var validateButton: View
    private lateinit var pinFirst: EditText
    private lateinit var pinSecond: EditText
    private lateinit var pinError: TextView
    private lateinit var kioskSwitch: SquareSwitch

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pinOnly = arguments?.getBoolean(ARG_PIN_ONLY) ?: false
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? = inflater.inflate(R.layout.fragment_setup, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        Typography.apply(view)
        val activity = requireActivity() as MainActivity

        pageConnect = view.findViewById(R.id.setup_page_connect)
        pagePin = view.findViewById(R.id.setup_page_pin)
        pageKiosk = view.findViewById(R.id.setup_page_kiosk)
        urlInput = view.findViewById(R.id.setup_url)
        tokenInput = view.findViewById(R.id.setup_token)
        connectStatus = view.findViewById(R.id.setup_connect_status)
        nextConnect = view.findViewById(R.id.setup_next_connect)
        validateButton = view.findViewById(R.id.setup_validate)
        pinFirst = view.findViewById(R.id.setup_pin_first)
        pinSecond = view.findViewById(R.id.setup_pin_second)
        pinError = view.findViewById(R.id.setup_pin_error)
        kioskSwitch = view.findViewById(R.id.setup_kiosk_switch)

        view.findViewById<View>(R.id.setup_scan).setOnClickListener {
            activity.openSetupScanner()
        }
        validateButton.setOnClickListener { validate() }
        nextConnect.setOnClickListener { showPinPage() }
        view.findViewById<View>(R.id.setup_next_pin).setOnClickListener { onPinContinue() }
        view.findViewById<View>(R.id.setup_back_pin).setOnClickListener {
            showConnectPage()
        }
        view.findViewById<View>(R.id.setup_back_kiosk).setOnClickListener {
            pageKiosk.visibility = View.GONE
            pagePin.visibility = View.VISIBLE
        }
        view.findViewById<View>(R.id.setup_finish).setOnClickListener { finishSetup() }

        val invalidate = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                validatedBase = null
                validatedToken = null
                nextConnect.isEnabled = false
                connectStatus.text = ""
            }
        }
        urlInput.addTextChangedListener(invalidate)
        tokenInput.addTextChangedListener(invalidate)

        val store = activity.store
        if (pinOnly) {
            validatedBase = store.apiBase
            validatedToken = store.token
            pageConnect.visibility = View.GONE
            pageKiosk.visibility = View.GONE
            pagePin.visibility = View.VISIBLE
            view.findViewById<View>(R.id.setup_back_pin).visibility = View.GONE
        } else {
            validateButton.isEnabled = true
            renderPages()
        }
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        executor.shutdownNow()
        super.onDestroy()
    }

    /** Called by MainActivity when the setup QR was scanned. */
    fun onSetupQr(raw: String) {
        if (!isAdded) return
        val payload = SetupUri.parse(raw) ?: run {
            setConnectStatus(getString(R.string.setup_bad_qr), error = true)
            return
        }
        urlInput.setText(payload.baseUrl)
        tokenInput.setText(payload.token)
        suggestedKiosk = payload.kiosk
        validate()
    }

    private fun validate() {
        if (validating) return
        val base = UrlRules.normalize(urlInput.text.toString(), allowHttp = BuildConfig.DEBUG)
        if (base == null) {
            setConnectStatus(getString(R.string.setup_bad_url), error = true)
            return
        }
        val token = tokenInput.text.toString().trim()
        if (token.isEmpty() || !token.startsWith("cosas_")) {
            setConnectStatus(getString(R.string.setup_bad_token), error = true)
            return
        }
        validating = true
        validateButton.isEnabled = false
        nextConnect.isEnabled = false
        setConnectStatus(getString(R.string.setup_validating), error = false)
        val client = ApiClient(base, token)
        executor.execute {
            val meResult = client.me()
            if (meResult is ApiResult.Err) {
                handler.post { validationFailed(meResult.error) }
                return@execute
            }
            val me = (meResult as ApiResult.Ok).value
            if (!me.isKiosk) {
                handler.post {
                    validating = false
                    validateButton.isEnabled = true
                    setConnectStatus(getString(R.string.setup_bad_scope), error = true)
                }
                return@execute
            }
            val membersResult = client.members(null, 1, 1)
            handler.post {
                validating = false
                validateButton.isEnabled = true
                when (membersResult) {
                    is ApiResult.Err -> validationFailed(membersResult.error)
                    is ApiResult.Ok -> validationPassed(base, token, me)
                }
            }
        }
    }

    private fun validationFailed(error: bo.org.hacklab.r00thouse.api.ApiError) {
        if (!isAdded) return
        validating = false
        validateButton.isEnabled = true
        nextConnect.isEnabled = false
        val message = when (error.kind) {
            bo.org.hacklab.r00thouse.api.ApiError.Kind.OLD_SERVER ->
                getString(R.string.setup_old_server)
            bo.org.hacklab.r00thouse.api.ApiError.Kind.FORBIDDEN ->
                getString(R.string.setup_bad_scope)
            bo.org.hacklab.r00thouse.api.ApiError.Kind.UNAUTHORIZED ->
                getString(R.string.setup_bad_token)
            else -> error.text(requireContext())
        }
        val detail = error.detail?.trim()
        Diagnostics.error("setup", if (detail.isNullOrEmpty()) message else "$message · $detail")
        setConnectStatus(
            if (detail.isNullOrEmpty()) message else "$message\n$detail",
            error = true
        )
    }

    private fun validationPassed(base: String, token: String, me: Me) {
        if (!isAdded) return
        validatedBase = base
        validatedToken = token
        validatedName = me.name
        validatedScope = me.scope
        nextConnect.isEnabled = true
        setConnectStatus(getString(R.string.setup_server_ok, base, me.name), error = false)
    }

    private fun setConnectStatus(message: String, error: Boolean) {
        connectStatus.text = message
        connectStatus.setTextColor(
            requireContext().color(
                if (error) R.color.color_danger_text else R.color.color_primary_text
            )
        )
    }

    private fun showPinPage() {
        if (validatedBase == null || validatedToken == null) {
            setConnectStatus(getString(R.string.setup_bad_url), error = true)
            return
        }
        pageConnect.visibility = View.GONE
        pageKiosk.visibility = View.GONE
        pagePin.visibility = View.VISIBLE
        pinFirst.requestFocus()
    }

    private fun showConnectPage() {
        pagePin.visibility = View.GONE
        pageKiosk.visibility = View.GONE
        pageConnect.visibility = View.VISIBLE
    }

    private fun onPinContinue() {
        val first = pinFirst.text.toString()
        val second = pinSecond.text.toString()
        if (!PinManager.isValidPin(first)) {
            pinError.errorOrGone(getString(R.string.setup_pin_length))
            return
        }
        if (first != second) {
            pinError.errorOrGone(getString(R.string.setup_pin_mismatch))
            return
        }
        pinError.errorOrGone(null)
        (requireActivity() as MainActivity).pins.setPin(first)
        if (pinOnly) {
            (requireActivity() as MainActivity).onSetupComplete()
            return
        }
        pagePin.visibility = View.GONE
        pageKiosk.visibility = View.VISIBLE
        suggestedKiosk?.let { kioskSwitch.checked = it }
    }

    private fun finishSetup() {
        val activity = requireActivity() as MainActivity
        val base = validatedBase
        val token = validatedToken
        if (base == null || token == null) {
            setConnectStatus(getString(R.string.setup_bad_url), error = true)
            return
        }
        if (!activity.store.hasPin()) {
            pageKiosk.visibility = View.GONE
            pagePin.visibility = View.VISIBLE
            pinError.errorOrGone(getString(R.string.setup_pin_help))
            return
        }
        activity.store.saveConfig(base, token, validatedName, validatedScope)
        activity.store.kiosk = kioskSwitch.checked
        activity.applyKiosk()
        activity.onSetupComplete()
    }

    private fun renderPages() {
        pageConnect.visibility = View.VISIBLE
        pagePin.visibility = View.GONE
        pageKiosk.visibility = View.GONE
    }

    companion object {
        private const val ARG_PIN_ONLY = "pin_only"

        fun newInstance(pinOnly: Boolean): SetupFragment {
            val fragment = SetupFragment()
            fragment.arguments = Bundle().apply { putBoolean(ARG_PIN_ONLY, pinOnly) }
            return fragment
        }
    }
}
