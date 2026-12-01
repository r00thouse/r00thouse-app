package bo.org.hacklab.r00thouse.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.ImageFormat
import android.hardware.Camera
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.LayoutInflater
import android.view.Surface
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import bo.org.hacklab.r00thouse.MainActivity
import bo.org.hacklab.r00thouse.R
import bo.org.hacklab.r00thouse.api.LoanPresets
import bo.org.hacklab.r00thouse.core.CodeParser
import bo.org.hacklab.r00thouse.core.SetupUri
import bo.org.hacklab.r00thouse.core.Sounds
import bo.org.hacklab.r00thouse.core.Typography
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import java.util.concurrent.Executors

/**
 * Camera1 + ZXing QR preview. Frames live only in memory, decode at most four
 * times a second, and the camera is released whenever the screen pauses.
 */
class ScannerFragment : Fragment(), MainActivity.BackHandler, SurfaceHolder.Callback {

    private var mode: String = MODE_LEND
    private var surfaceView: SurfaceView? = null
    private var status: TextView? = null
    private var permissionPanel: View? = null
    private var torchButton: View? = null
    private var cameraButton: TextView? = null

    private val handler = Handler(Looper.getMainLooper())
    private val decodeExecutor = Executors.newSingleThreadExecutor()
    private val reader = MultiFormatReader().apply {
        setHints(
            mapOf(
                DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
                DecodeHintType.TRY_HARDER to true
            )
        )
    }

    private var camera: Camera? = null
    private var cameraId = -1
    private var torchOn = false
    private var resumed = false
    private var surfaceReady = false
    private var handled = false
    @Volatile
    private var decoding = false
    private var lastFrameAt = 0L
    private var lastCode: String? = null
    private var lastCodeAt = 0L
    private var previewWidth = 0
    private var previewHeight = 0
    private var statusReset: Runnable? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        mode = arguments?.getString(ARG_MODE) ?: MODE_LEND
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? = inflater.inflate(R.layout.fragment_scanner, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        Typography.apply(view)
        val activity = requireActivity() as MainActivity
        surfaceView = view.findViewById(R.id.scan_surface)
        status = view.findViewById(R.id.scan_status)
        permissionPanel = view.findViewById(R.id.scan_permission)
        torchButton = view.findViewById(R.id.scan_torch)
        cameraButton = view.findViewById(R.id.scan_camera)

        view.findViewById<TextView>(R.id.scan_title).text = when (mode) {
            MODE_SETUP -> getString(R.string.setup_scan)
            MODE_RETURN, MODE_LEND -> getString(R.string.scan_title)
            MODE_TEST -> getString(R.string.camera_test)
            else -> getString(R.string.scan_title)
        }
        val manualEnabled = mode != MODE_SETUP && mode != MODE_TEST
        view.findViewById<View>(R.id.scan_cancel).setOnClickListener { cancel() }
        view.findViewById<View>(R.id.scan_manual).apply {
            visibility = if (manualEnabled) View.VISIBLE else View.GONE
            setOnClickListener { activity.openManual(mode) }
        }
        view.findViewById<View>(R.id.scan_permission_settings).setOnClickListener {
            openAppSettings()
        }
        view.findViewById<View>(R.id.scan_permission_manual).apply {
            visibility = if (manualEnabled) View.VISIBLE else View.GONE
            setOnClickListener { activity.openManual(mode) }
        }
        torchButton?.setOnClickListener { toggleTorch() }
        cameraButton?.setOnClickListener { cycleCamera() }

        val holder = surfaceView?.holder
        holder?.addCallback(this)
        @Suppress("DEPRECATION")
        holder?.setType(SurfaceHolder.SURFACE_TYPE_PUSH_BUFFERS)
        surfaceView?.keepScreenOn = true

        if (hasPermission()) {
            // The camera must wait for surfaceCreated(); opening against a
            // SurfaceHolder without a surface leaves a black preview on some
            // Camera1 HALs (seen on the Intel KitKat tablet).
            if (surfaceReady) startCamera()
        } else if (Build.VERSION.SDK_INT >= 23) {
            requestPermissions(arrayOf(Manifest.permission.CAMERA), REQUEST_CAMERA)
        } else {
            showPermissionPanel()
        }
    }

    override fun onResume() {
        super.onResume()
        resumed = true
        if (hasPermission()) {
            hidePermissionPanel()
            if (surfaceReady) startCamera()
        } else if (Build.VERSION.SDK_INT >= 23 &&
            !shouldShowRequestPermissionRationale(Manifest.permission.CAMERA)
        ) {
            // Asked once already and denied.
            showPermissionPanel()
        }
    }

    override fun onPause() {
        resumed = false
        stopCamera()
        super.onPause()
    }

    override fun onDestroyView() {
        handler.removeCallbacksAndMessages(null)
        decodeExecutor.shutdownNow()
        surfaceView?.holder?.removeCallback(this)
        super.onDestroyView()
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != REQUEST_CAMERA) return
        if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            hidePermissionPanel()
            if (surfaceReady) startCamera()
        } else {
            showPermissionPanel()
        }
    }

    // ---- Camera ----------------------------------------------------------

    private fun startCamera() {
        if (handled || camera != null || !resumed || !surfaceReady) return
        val holder = surfaceView?.holder ?: return
        if (holder.surface?.isValid != true) {
            surfaceReady = false
            return
        }
        val activity = activity ?: return
        val store = (activity as? MainActivity)?.store ?: return
        val defaultFacing = if (mode == MODE_SETUP) {
            Camera.CameraInfo.CAMERA_FACING_BACK
        } else {
            if (store.cameraFacing == "back") {
                Camera.CameraInfo.CAMERA_FACING_BACK
            } else {
                Camera.CameraInfo.CAMERA_FACING_FRONT
            }
        }
        val savedId = if (mode == MODE_SETUP) store.setupCameraId else store.cameraId
        val preferred = findCamera(defaultFacing)
        val chosen = savedId.takeIf { cameraExists(it) }
            ?: preferred
            ?: findCamera(
                if (defaultFacing == Camera.CameraInfo.CAMERA_FACING_FRONT) {
                    Camera.CameraInfo.CAMERA_FACING_BACK
                } else {
                    Camera.CameraInfo.CAMERA_FACING_FRONT
                }
            )
        if (chosen == null) {
            showStatus(getString(R.string.scan_no_camera), error = true)
            return
        }
        if (savedId < 0 && preferred == null) {
            showStatus(getString(R.string.scan_camera_fallback))
        }
        val info = Camera.CameraInfo()
        Camera.getCameraInfo(chosen, info)
        val opened = try {
            Camera.open(chosen)
        } catch (e: Exception) {
            null
        }
        if (opened == null) {
            showStatus(getString(R.string.scan_no_camera), error = true)
            return
        }
        camera = opened
        cameraId = chosen
        try {
            opened.setPreviewDisplay(holder)
            val parameters = opened.parameters
            parameters.previewFormat = ImageFormat.NV21
            choosePreviewSize(parameters)?.let {
                parameters.setPreviewSize(it.width, it.height)
                previewWidth = it.width
                previewHeight = it.height
            }
            chooseFocus(parameters)
            opened.parameters = parameters
            opened.setDisplayOrientation(displayOrientation(info.orientation, activity))
            opened.setPreviewCallback { data, cam ->
                onFrame(data, cam)
            }
            opened.startPreview()
        } catch (e: Exception) {
            stopCamera()
            showStatus(getString(R.string.scan_no_camera), error = true)
            return
        }
        updateTorchButton()
        updateCameraButton()
    }

    private fun bindPreviewToSurface() {
        val current = camera ?: return
        val holder = surfaceView?.holder ?: return
        if (!surfaceReady || holder.surface?.isValid != true) return
        try {
            current.setPreviewDisplay(holder)
            current.startPreview()
        } catch (e: Exception) {
            stopCamera()
            handler.postDelayed({ if (resumed) startCamera() }, 150L)
        }
    }

    private fun stopCamera() {
        val current = camera ?: return
        camera = null
        try {
            current.setPreviewCallback(null)
            current.stopPreview()
        } catch (ignored: Exception) {
        }
        try {
            current.release()
        } catch (ignored: Exception) {
        }
        torchOn = false
        previewWidth = 0
        previewHeight = 0
    }

    private fun findCamera(facing: Int): Int? {
        return try {
            cameraIds().firstOrNull { id ->
                val info = Camera.CameraInfo()
                Camera.getCameraInfo(id, info)
                info.facing == facing
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun cameraIds(): List<Int> {
        return try {
            val count = Camera.getNumberOfCameras()
            (0 until count).toList()
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun cameraExists(id: Int): Boolean = id >= 0 && id in cameraIds()

    private fun cameraLabel(id: Int): String {
        return try {
            val info = Camera.CameraInfo()
            Camera.getCameraInfo(id, info)
            when (info.facing) {
                Camera.CameraInfo.CAMERA_FACING_BACK -> getString(R.string.camera_back)
                Camera.CameraInfo.CAMERA_FACING_FRONT -> getString(R.string.camera_front)
                else -> getString(R.string.scan_camera_number, id + 1)
            }
        } catch (e: Exception) {
            getString(R.string.scan_camera_number, id + 1)
        }
    }

    private fun choosePreviewSize(parameters: Camera.Parameters): Camera.Size? {
        val sizes = parameters.supportedPreviewSizes ?: return null
        return sizes.filter { it.width * it.height >= 320 * 240 }
            .minByOrNull { Math.abs(it.width * it.height - 640 * 480) }
            ?: sizes.firstOrNull()
    }

    private fun chooseFocus(parameters: Camera.Parameters) {
        try {
            val modes = parameters.supportedFocusModes ?: return
            val mode = when {
                modes.contains(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE) ->
                    Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE
                modes.contains(Camera.Parameters.FOCUS_MODE_CONTINUOUS_VIDEO) ->
                    Camera.Parameters.FOCUS_MODE_CONTINUOUS_VIDEO
                modes.contains(Camera.Parameters.FOCUS_MODE_AUTO) -> Camera.Parameters.FOCUS_MODE_AUTO
                else -> null
            }
            if (mode != null) parameters.focusMode = mode
        } catch (ignored: Exception) {
        }
    }

    private fun displayOrientation(cameraOrientation: Int, activity: android.app.Activity): Int {
        val rotation = if (Build.VERSION.SDK_INT >= 8) {
            @Suppress("DEPRECATION")
            activity.windowManager.defaultDisplay.rotation
        } else {
            Surface.ROTATION_0
        }
        val degrees = when (rotation) {
            Surface.ROTATION_90 -> 90
            Surface.ROTATION_180 -> 180
            Surface.ROTATION_270 -> 270
            else -> 0
        }
        return (cameraOrientation - degrees + 360) % 360
    }

    private fun toggleTorch() {
        val current = camera ?: return
        try {
            val parameters = current.parameters
            val supported = parameters.supportedFlashModes ?: emptyList<String>()
            if (!supported.contains(Camera.Parameters.FLASH_MODE_TORCH)) return
            torchOn = !torchOn
            parameters.flashMode = if (torchOn) {
                Camera.Parameters.FLASH_MODE_TORCH
            } else {
                Camera.Parameters.FLASH_MODE_OFF
            }
            current.parameters = parameters
            updateTorchButton()
        } catch (ignored: Exception) {
        }
    }

    private fun updateTorchButton() {
        val button = torchButton ?: return
        val supported = try {
            camera?.parameters?.supportedFlashModes?.contains(Camera.Parameters.FLASH_MODE_TORCH) == true
        } catch (e: Exception) {
            false
        }
        button.visibility = if (supported) View.VISIBLE else View.GONE
    }

    private fun updateCameraButton() {
        val button = cameraButton ?: return
        val ids = cameraIds()
        button.visibility = if (ids.size > 1) View.VISIBLE else View.GONE
        if (cameraId >= 0) {
            button.text = getString(R.string.scan_camera_label, cameraLabel(cameraId))
        }
    }

    private fun cycleCamera() {
        val ids = cameraIds()
        if (ids.size < 2) return
        val index = ids.indexOf(cameraId)
        val next = ids[if (index < 0) 0 else (index + 1) % ids.size]
        val info = try {
            Camera.CameraInfo().also { Camera.getCameraInfo(next, it) }
        } catch (e: Exception) {
            return
        }
        val activity = activity as? MainActivity ?: return
        if (mode == MODE_SETUP) {
            activity.store.setupCameraId = next
        } else {
            activity.store.cameraId = next
            when (info.facing) {
                Camera.CameraInfo.CAMERA_FACING_BACK -> activity.store.cameraFacing = "back"
                Camera.CameraInfo.CAMERA_FACING_FRONT -> activity.store.cameraFacing = "front"
            }
        }
        stopCamera()
        cameraId = next
        updateCameraButton()
        handler.postDelayed({ if (resumed) startCamera() }, 150L)
    }

    // ---- Decode ----------------------------------------------------------

    private fun onFrame(data: ByteArray?, cam: Camera?) {
        if (data == null || handled) return
        val now = System.currentTimeMillis()
        if (now - lastFrameAt < 250L) return
        lastFrameAt = now
        val width = previewWidth
        val height = previewHeight
        if (width <= 0 || height <= 0 || data.size < width * height) return
        if (decoding) return
        decoding = true
        val luminance = data.copyOf(width * height)
        decodeExecutor.execute {
            val text = try {
                val source = PlanarYUVLuminanceSource(luminance, width, height, 0, 0, width, height, false)
                val bitmap = BinaryBitmap(HybridBinarizer(source))
                val result = reader.decodeWithState(bitmap)
                result.text
            } catch (e: Exception) {
                null
            } finally {
                reader.reset()
                decoding = false
            }
            if (text != null) {
                handler.post { onDecoded(text) }
            }
        }
    }

    private fun onDecoded(raw: String) {
        if (handled || !isAdded) return
        if (mode == MODE_TEST) return
        if (mode == MODE_SETUP) {
            val payload = SetupUri.parse(raw)
            if (payload == null) {
                invalid()
                return
            }
            handled = true
            Sounds.scan(requireContext())
            (activity as? MainActivity)?.onSetupQr(raw)
            return
        }
        val code = CodeParser.normalize(raw)
        if (code == null) {
            invalid()
            return
        }
        val now = System.currentTimeMillis()
        if (code == lastCode && now - lastCodeAt < LoanPresets.DUPLICATE_SCAN_MS) return
        lastCode = code
        lastCodeAt = now
        handled = true
        Sounds.scan(requireContext())
        stopCamera()
        (activity as? MainActivity)?.openCode(code, mode)
    }

    private fun invalid() {
        Sounds.error(requireContext())
        showStatus(getString(R.string.scan_invalid), error = true)
        statusReset?.let { handler.removeCallbacks(it) }
        val reset = Runnable {
            if (!isAdded) return@Runnable
            status?.setText(R.string.scan_active)
            status?.setTextColor(requireContext().color(R.color.color_scanner_ink))
        }
        statusReset = reset
        handler.postDelayed(reset, 2_500L)
    }

    private fun showStatus(message: String, error: Boolean = false) {
        val view = status ?: return
        view.text = message
        view.setTextColor(
            requireContext().color(
                if (error) R.color.color_danger_text else R.color.color_scanner_ink
            )
        )
    }

    // ---- Permission + navigation -----------------------------------------

    private fun hasPermission(): Boolean = ContextCompat.checkSelfPermission(
        requireContext(),
        Manifest.permission.CAMERA
    ) == PackageManager.PERMISSION_GRANTED

    private fun showPermissionPanel() {
        stopCamera()
        permissionPanel?.visibility = View.VISIBLE
    }

    private fun hidePermissionPanel() {
        permissionPanel?.visibility = View.GONE
    }

    private fun openAppSettings() {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", requireContext().packageName, null)
        )
        try {
            startActivity(intent)
        } catch (ignored: Exception) {
        }
    }

    private fun cancel() {
        val activity = activity as? MainActivity ?: return
        if (mode == MODE_SETUP || mode == MODE_TEST) {
            activity.supportFragmentManager.popBackStack()
        } else {
            activity.goHome()
        }
    }

    override fun onBack(): Boolean {
        cancel()
        return true
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        surfaceReady = true
        if (resumed && hasPermission()) startCamera()
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
        surfaceReady = holder.surface?.isValid == true
        if (!surfaceReady) return
        if (!resumed || !hasPermission()) return
        if (camera == null) startCamera() else bindPreviewToSurface()
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        surfaceReady = false
        stopCamera()
    }

    companion object {
        const val MODE_LEND = "lend"
        const val MODE_RETURN = "return"
        const val MODE_SETUP = "setup"
        const val MODE_TEST = "test"
        private const val ARG_MODE = "mode"
        private const val REQUEST_CAMERA = 41

        fun newInstance(mode: String): ScannerFragment {
            val fragment = ScannerFragment()
            fragment.arguments = Bundle().apply { putString(ARG_MODE, mode) }
            return fragment
        }
    }
}
