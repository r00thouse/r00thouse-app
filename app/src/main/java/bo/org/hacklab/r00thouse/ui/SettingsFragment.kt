package bo.org.hacklab.r00thouse.ui

import android.os.Build
import android.os.Bundle
import android.hardware.Camera
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatDelegate
import androidx.fragment.app.Fragment
import bo.org.hacklab.r00thouse.BuildConfig
import bo.org.hacklab.r00thouse.MainActivity
import bo.org.hacklab.r00thouse.R
import bo.org.hacklab.r00thouse.api.Api
import bo.org.hacklab.r00thouse.api.ApiResult
import bo.org.hacklab.r00thouse.api.Session
import bo.org.hacklab.r00thouse.core.Diagnostics
import bo.org.hacklab.r00thouse.core.LocaleHelper
import bo.org.hacklab.r00thouse.core.Typography
import bo.org.hacklab.r00thouse.scan.CameraChoice
import bo.org.hacklab.r00thouse.ui.widget.SquareSwitch

class SettingsFragment : Fragment(), MainActivity.BackHandler {

    private lateinit var host: MainActivity
    private lateinit var store: bo.org.hacklab.r00thouse.core.Store

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? = inflater.inflate(R.layout.fragment_settings, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        host = requireActivity() as MainActivity
        store = host.store
        Typography.apply(view)

        view.findViewById<View>(R.id.settings_close).setOnClickListener {
            host.goHome()
        }

        view.findViewById<TextView>(R.id.settings_host).text =
            store.apiBase ?: getString(R.string.common_none)
        view.findViewById<TextView>(R.id.settings_token).text =
            store.tokenName.ifBlank { getString(R.string.common_none) }
        view.findViewById<TextView>(R.id.settings_scope).text =
            store.tokenScope.ifBlank { getString(R.string.common_none) }

        val testStatus = view.findViewById<TextView>(R.id.settings_test_status)
        view.findViewById<View>(R.id.settings_test).setOnClickListener {
            testStatus.setText(R.string.common_loading)
            testStatus.show()
            Api.get(requireContext())
            Api.async({ api -> api.me() }) { result ->
                if (!isAdded) return@async
                when (result) {
                    is ApiResult.Ok -> {
                        val name = result.value.name.ifBlank { store.apiBase.orEmpty() }
                        testStatus.text = getString(R.string.settings_test_ok, name)
                        Session.refresh(requireContext(), force = true)
                    }
                    is ApiResult.Err -> {
                        val detail = result.error.verboseText(requireContext())
                        Diagnostics.error("settings", detail)
                        testStatus.text = detail
                    }
                }
            }
        }

        val kioskSwitch = view.findViewById<SquareSwitch>(R.id.settings_kiosk_switch)
        kioskSwitch.checked = store.kiosk
        kioskSwitch.onCheckedChange = { checked ->
            if (checked) {
                host.setKioskEnabled(true)
            } else {
                host.exitKiosk()
            }
        }

        view.findViewById<View>(R.id.settings_home_app).setOnClickListener {
            host.setHomeAliasEnabled(true)
            Toast.makeText(requireContext(), R.string.kiosk_home_chooser, Toast.LENGTH_LONG).show()
            host.openHomeSettings()
        }

        val camFront = view.findViewById<TextView>(R.id.settings_cam_front)
        val camBack = view.findViewById<TextView>(R.id.settings_cam_back)
        renderCamera()
        camFront.setOnClickListener {
            store.cameraFacing = "front"
            store.cameraId = -1
            renderCamera()
        }
        camBack.setOnClickListener {
            store.cameraFacing = "back"
            store.cameraId = -1
            renderCamera()
        }
        view.findViewById<View>(R.id.settings_cam_test).setOnClickListener {
            host.openCameraTest()
        }

        val langSystem = view.findViewById<TextView>(R.id.settings_lang_system)
        val langEs = view.findViewById<TextView>(R.id.settings_lang_es)
        val langEn = view.findViewById<TextView>(R.id.settings_lang_en)
        renderLanguage()
        langSystem.setOnClickListener { setLanguage("system") }
        langEs.setOnClickListener { setLanguage("es") }
        langEn.setOnClickListener { setLanguage("en") }

        val themeSystem = view.findViewById<TextView>(R.id.settings_theme_system)
        val themeLight = view.findViewById<TextView>(R.id.settings_theme_light)
        val themeDark = view.findViewById<TextView>(R.id.settings_theme_dark)
        renderTheme()
        themeSystem.setOnClickListener { setTheme("system") }
        themeLight.setOnClickListener { setTheme("light") }
        themeDark.setOnClickListener { setTheme("dark") }

        view.findViewById<View>(R.id.settings_change_pin).setOnClickListener {
            host.changePinFlow()
        }

        view.findViewById<View>(R.id.settings_reprovision).setOnClickListener {
            AlertDialog.Builder(requireContext())
                .setMessage(R.string.setup_reprovision_confirm)
                .setPositiveButton(R.string.setup_reprovision) { _, _ -> host.onReprovision() }
                .setNegativeButton(R.string.common_cancel, null)
                .show()
        }

        view.findViewById<TextView>(R.id.settings_about_version).text = BuildConfig.VERSION_NAME
        view.findViewById<TextView>(R.id.settings_about_build).text =
            "${BuildConfig.BUILD_TYPE} (${BuildConfig.VERSION_CODE})"
        view.findViewById<TextView>(R.id.settings_about_api).text =
            store.apiBase ?: getString(R.string.common_none)
        view.findViewById<TextView>(R.id.settings_about_sdk).text =
            Build.VERSION.SDK_INT.toString()
        view.findViewById<TextView>(R.id.settings_about_device).text =
            "${Build.MANUFACTURER} ${Build.MODEL}"
        view.findViewById<TextView>(R.id.settings_about_server).text =
            store.serverVersion.ifBlank { getString(R.string.about_server_unknown) }

        val aboutServer = view.findViewById<TextView>(R.id.settings_about_server)
        Api.get(requireContext())
        Api.async({ api -> api.serverInfo() }) { result ->
            if (!isAdded) return@async
            val info = (result as? ApiResult.Ok)?.value ?: return@async
            val version = info.version ?: return@async
            if (version.isNotBlank()) {
                store.serverVersion = version
                aboutServer.text = version
            }
        }

        view.findViewById<View>(R.id.settings_diagnostics_view).setOnClickListener {
            showDiagnostics()
        }
        view.findViewById<View>(R.id.settings_diagnostics_clear).setOnClickListener {
            Diagnostics.clear()
        }
    }

    /**
     * Offers only the cameras the device has: a phone with a single back
     * camera must not present a Front choice that silently opens the back one.
     */
    private fun renderCamera() {
        val front = view?.findViewById<TextView>(R.id.settings_cam_front) ?: return
        val back = view?.findViewById<TextView>(R.id.settings_cam_back) ?: return
        val devices = cameraDevices()
        val hasFront = CameraChoice.hasFacing(Camera.CameraInfo.CAMERA_FACING_FRONT, devices)
        val hasBack = CameraChoice.hasFacing(Camera.CameraInfo.CAMERA_FACING_BACK, devices)
        front.visibility = if (hasFront) View.VISIBLE else View.GONE
        back.visibility = if (hasBack) View.VISIBLE else View.GONE
        val isBack = store.cameraFacing == "back"
        front.isSelected = !isBack
        back.isSelected = isBack
    }

    private fun cameraDevices(): List<CameraChoice.Device> {
        return try {
            (0 until Camera.getNumberOfCameras()).mapNotNull { id ->
                val info = Camera.CameraInfo()
                Camera.getCameraInfo(id, info)
                CameraChoice.Device(id, info.facing)
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun renderLanguage() {
        val root = view ?: return
        val current = store.language
        root.findViewById<TextView>(R.id.settings_lang_system).isSelected = current == "system"
        root.findViewById<TextView>(R.id.settings_lang_es).isSelected = current == "es"
        root.findViewById<TextView>(R.id.settings_lang_en).isSelected = current == "en"
    }

    private fun setLanguage(value: String) {
        if (store.language == value) return
        store.language = value
        host.recreate()
    }

    private fun renderTheme() {
        val root = view ?: return
        val current = store.theme
        root.findViewById<TextView>(R.id.settings_theme_system).isSelected = current == "system"
        root.findViewById<TextView>(R.id.settings_theme_light).isSelected = current == "light"
        root.findViewById<TextView>(R.id.settings_theme_dark).isSelected = current == "dark"
    }

    private fun setTheme(value: String) {
        if (store.theme == value) return
        store.theme = value
        AppCompatDelegate.setDefaultNightMode(LocaleHelper.nightMode(value))
        host.recreate()
    }

    private fun showDiagnostics() {
        val events = Diagnostics.snapshot()
        val body = if (events.isEmpty()) {
            getString(R.string.diagnostics_empty)
        } else {
            events.joinToString("\n") { "${it.time}  ${it.tag}  ${it.message}" }
        }
        AlertDialog.Builder(requireContext())
            .setTitle(R.string.diagnostics_title)
            .setMessage(body)
            .setPositiveButton(R.string.common_close, null)
            .show()
    }

    override fun onBack(): Boolean {
        (host as? MainActivity)?.goHome()
        return true
    }
}
