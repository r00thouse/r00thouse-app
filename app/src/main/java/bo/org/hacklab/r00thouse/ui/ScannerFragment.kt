package bo.org.hacklab.r00thouse.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.ImageFormat
import android.graphics.Rect
import android.hardware.Camera
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.view.LayoutInflater
import android.view.MotionEvent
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
import bo.org.hacklab.r00thouse.scan.AspectFrameLayout
import bo.org.hacklab.r00thouse.scan.CameraChoice
import bo.org.hacklab.r00thouse.scan.FocusRingView
import bo.org.hacklab.r00thouse.scan.FocusTargets
import bo.org.hacklab.r00thouse.scan.PreviewImageView
import java.util.concurrent.Executors

/**
 * Camera1 + ZXing QR preview. The preview runs on its own buffers and is
 * never blocked by decoding: frames are copied, handed back to the camera
 * immediately, and decoded one at a time on a background thread. The camera
 * releases whenever the screen pauses.
 */
class ScannerFragment : Fragment(), MainActivity.BackHandler, SurfaceHolder.Callback {

    private var mode: String = MODE_LEND
    private var surfaceView: SurfaceView? = null
    private var status: TextView? = null
    private var permissionPanel: View? = null
    private var torchButton: View? = null
    private var cameraButton: TextView? = null
    private var previewView: PreviewImageView? = null
    private var enhanceButton: TextView? = null
    private var previewFrame: AspectFrameLayout? = null
    private var focusRing: FocusRingView? = null

    private val handler = Handler(Looper.getMainLooper())
    private val decodeExecutor = Executors.newSingleThreadExecutor()
    private val previewExecutor = Executors.newSingleThreadExecutor()
    private val pipeline = QrDecodePipeline()

    private var camera: Camera? = null
    private var cameraId = -1
    private var torchOn = false
    private var resumed = false
    private var surfaceReady = false
    private var handled = false
    @Volatile
    private var decoding = false
    @Volatile
    private var rendering = false
    private var renderScratch: ByteArray? = null
    private var enhancedPreview = false
    private var lastFrameAt = 0L
    private var lastCode: String? = null
    private var lastCodeAt = 0L
    private var previewWidth = 0
    private var previewHeight = 0
    private var previewRotation = 0
    private var mirrored = false
    private var statusReset: Runnable? = null
    private var autoFocusMode = false
    private var canFocus = false
    private var focusPending = false
    private var resumeFocusMode: String? = null
    private var frameCount = 0
    private var frameWindowStart = 0L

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
        previewView = view.findViewById(R.id.scan_preview)
        enhanceButton = view.findViewById(R.id.scan_enhance)
        previewFrame = view.findViewById(R.id.scan_frame)
        focusRing = view.findViewById(R.id.scan_focus_ring)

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
        // The visible preview can be the raw SurfaceView or our own contrast
        // stretched copy; decoding is unaffected either way.
        enhanceButton?.setOnClickListener {
            val store = (activity as? MainActivity)?.store ?: return@setOnClickListener
            store.previewEnhanced = !store.previewEnhanced
            applyPreviewMode()
        }
        // One tap handler for the whole frame: it covers the raw surface, the
        // enhanced preview and the overlay, so the same code maps the tap point
        // for the focus ring and for the camera's focus areas. Taps that land
        // on the chrome or the buttons are swallowed by the views above.
        previewFrame?.setOnTouchListener { tapView, event ->
            if (event.action == MotionEvent.ACTION_UP) onPreviewTap(tapView, event)
            true
        }
        applyPreviewMode()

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
        // The label is lit by the screen itself. With auto brightness the panel
        // dims in a quiet hacklab and the front camera then returns almost black
        // frames, so hold full brightness while scanning and hand it back on
        // pause.
        setScreenBrightness(1f)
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
        setScreenBrightness(-1f)
        stopCamera()
        super.onPause()
    }


    private fun setScreenBrightness(value: Float) {
        val activity = activity as? android.app.Activity ?: return
        try {
            val attributes = activity.window.attributes
            if (attributes.screenBrightness == value) return
            attributes.screenBrightness = value
            activity.window.attributes = attributes
        } catch (ignored: Exception) {
        }
    }

    override fun onDestroyView() {
        handler.removeCallbacksAndMessages(null)
        decodeExecutor.shutdownNow()
        // Release the preview bitmap after any in-flight frame finished with it.
        val view = previewView
        if (view != null) {
            previewExecutor.execute { view.release() }
        }
        previewExecutor.shutdown()
        rendering = false
        surfaceView?.visibility = View.GONE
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
        val devices = cameraDevices()
        val chosen = CameraChoice.pick(savedId, defaultFacing, devices)
        if (chosen == null) {
            showStatus(getString(R.string.scan_no_camera), error = true)
            return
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
            tuneFrameRate(parameters)
            chooseFocus(parameters)
            opened.parameters = parameters
            Log.d(
                TAG,
                "camera $chosen preview ${previewWidth}x$previewHeight focus ${parameters.focusMode}" +
                    " previews ${parameters.supportedPreviewSizes?.joinToString { "${it.width}x${it.height}" }}" +
                    " pictures ${parameters.supportedPictureSizes?.joinToString { "${it.width}x${it.height}" }}" +
                    " zoom ${parameters.maxZoom} fps ${parameters.supportedPreviewFpsRange?.joinToString { "${it[0]}-${it[1]}" }}" +
                    " flash ${parameters.supportedFlashModes}"
            )
            opened.setDisplayOrientation(displayOrientation(info.orientation, activity))
            previewRotation = displayOrientation(info.orientation, activity)
            mirrored = info.facing == Camera.CameraInfo.CAMERA_FACING_FRONT
            previewView?.rotationDegrees = previewRotation
            applyPreviewAspect()
            if (previewWidth > 0 && previewHeight > 0) {
                installFrameBuffers(opened)
                opened.setPreviewCallbackWithBuffer { data, cam -> onFrame(data, cam) }
            } else {
                opened.setPreviewCallback { data, cam -> onFrame(data, cam) }
            }
            opened.startPreview()
        } catch (e: Exception) {
            stopCamera()
            showStatus(getString(R.string.scan_no_camera), error = true)
            return
        }
        scheduleAutoFocus()
        updateTorchButton()
        updateCameraButton()
    }

    private fun bindPreviewToSurface() {
        val current = camera ?: return
        val holder = surfaceView?.holder ?: return
        if (!surfaceReady || holder.surface?.isValid != true) return
        try {
            current.setPreviewDisplay(holder)
            installFrameBuffers(current)
            current.startPreview()
        } catch (e: Exception) {
            stopCamera()
            handler.postDelayed({ if (resumed) startCamera() }, 150L)
        }
    }

    private fun installFrameBuffers(cam: Camera) {
        val frameBytes = previewWidth * previewHeight * 3 / 2
        if (frameBytes <= 0) return
        repeat(FRAME_BUFFERS) {
            cam.addCallbackBuffer(ByteArray(frameBytes))
        }
    }

    private fun stopCamera() {
        val current = camera ?: return
        camera = null
        handler.removeCallbacks(focusTick)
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
        focusPending = false
        canFocus = false
        resumeFocusMode = null
        focusRing?.clear()
    }

    /** Every camera on the device, as [CameraChoice] describes them. */
    private fun cameraDevices(): List<CameraChoice.Device> {
        return cameraIds().mapNotNull { id ->
            try {
                val info = Camera.CameraInfo()
                Camera.getCameraInfo(id, info)
                CameraChoice.Device(id, info.facing)
            } catch (e: Exception) {
                null
            }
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

    /**
     * Fixed-focus cameras cannot be sharpened by focusing, so pixels per QR
     * module is the lever that is left: take the largest preview the HAL
     * offers, capped so decoding stays affordable on the tablets' Atom CPU.
     * The preview stays smooth because frames are copied and handed straight
     * back while decoding runs off-thread.
     */
    private fun choosePreviewSize(parameters: Camera.Parameters): Camera.Size? {
        val sizes = parameters.supportedPreviewSizes ?: return null
        if (sizes.isEmpty()) return null
        val usable = sizes.filter { it.width * it.height >= 320 * 240 }
        val candidates = if (usable.isEmpty()) sizes else usable
        return candidates
            .filter { it.width.toLong() * it.height <= MAX_PREVIEW_PIXELS }
            .maxByOrNull { it.width.toLong() * it.height }
            ?: candidates.minByOrNull { it.width.toLong() * it.height }
    }

    /** Ask the HAL for a steady 30 fps range when it offers one. */
    private fun tuneFrameRate(parameters: Camera.Parameters) {
        try {
            val ranges = parameters.supportedPreviewFpsRange ?: return
            val best = ranges
                .filter { it[Camera.Parameters.PREVIEW_FPS_MAX_INDEX] >= 24000 }
                .maxByOrNull { it[Camera.Parameters.PREVIEW_FPS_MAX_INDEX] }
                ?: return
            parameters.setPreviewFpsRange(
                best[Camera.Parameters.PREVIEW_FPS_MIN_INDEX],
                best[Camera.Parameters.PREVIEW_FPS_MAX_INDEX]
            )
            // Helps some Camera1 HALs keep preview frames flowing while a
            // still capture or a slow decode is pending.
            parameters.setRecordingHint(true)
        } catch (ignored: Exception) {
        }
    }

    private fun chooseFocus(parameters: Camera.Parameters) {
        autoFocusMode = false
        canFocus = false
        try {
            val modes = parameters.supportedFocusModes ?: return
            val mode = when {
                modes.contains(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE) ->
                    Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE
                modes.contains(Camera.Parameters.FOCUS_MODE_CONTINUOUS_VIDEO) ->
                    Camera.Parameters.FOCUS_MODE_CONTINUOUS_VIDEO
                modes.contains(Camera.Parameters.FOCUS_MODE_AUTO) -> Camera.Parameters.FOCUS_MODE_AUTO
                // Close-range labels: macro focuses nearer than plain auto.
                modes.contains(Camera.Parameters.FOCUS_MODE_MACRO) -> Camera.Parameters.FOCUS_MODE_MACRO
                else -> null
            }
            if (mode != null) parameters.focusMode = mode
            // Auto and macro only focus when asked, so poll them while scanning.
            autoFocusMode = mode == Camera.Parameters.FOCUS_MODE_AUTO ||
                mode == Camera.Parameters.FOCUS_MODE_MACRO
            // Fixed focus cameras (the tablets' front camera) accept the call
            // but never move the lens, so the tap reports it instead of
            // pretending to hunt for focus.
            canFocus = mode == Camera.Parameters.FOCUS_MODE_AUTO ||
                mode == Camera.Parameters.FOCUS_MODE_MACRO ||
                mode == Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE ||
                mode == Camera.Parameters.FOCUS_MODE_CONTINUOUS_VIDEO
        } catch (ignored: Exception) {
        }
    }

    /**
     * A tap on the preview: focus there if the camera can, otherwise say so
     * once instead of leaving the tap silent on the fixed focus tablets.
     */
    private fun onPreviewTap(view: View, event: MotionEvent) {
        val current = camera ?: return
        // The frame letterboxes the preview, and the ring is laid out as its
        // sibling, so the ring's bounds are exactly the camera image's rect.
        val reference = focusRing ?: view
        val x = event.x - reference.left
        val y = event.y - reference.top
        if (x < 0f || y < 0f || x > reference.width || y > reference.height) return
        focusRing?.show(x, y)
        if (!canFocus) {
            // Fixed focus cameras: say so once instead of leaving the tap
            // silent, and drop the ring so it cannot look like it worked.
            focusRing?.confirm(false)
            reportNoAutofocus()
            return
        }
        val point = FocusTargets.center(
            x,
            y,
            reference.width,
            reference.height,
            previewRotation,
            mirrored
        )
        requestFocusAt(current, point)
    }

    private fun requestFocusAt(current: Camera, point: FocusTargets.Point?) {
        // A tap asks for one sweep, not for more hunting: continuous modes do
        // not report back and ignore focus areas on many HALs, so the sweep
        // itself runs in AUTO and the old mode comes back afterwards.
        val sweep = beginFocusSweep(current, point)
        // The app asks for focus itself from here on, so the tap must not land
        // on top of the scheduled sweep and leave two of them queued.
        handler.removeCallbacks(focusTick)
        focusPending = true
        // Some HALs never call back at all (the emulator's fake camera among
        // them), which would otherwise leave the periodic sweep off for good.
        handler.postDelayed(focusWatchdog, FOCUS_TIMEOUT_MS)
        try {
            current.autoFocus { success, cam -> handler.post { onFocusDone(sweep, cam, success) } }
        } catch (ignored: Exception) {
            onFocusDone(sweep, current, false)
        }
    }

    private fun onFocusDone(sweep: Boolean, cam: Camera, success: Boolean) {
        handler.removeCallbacks(focusWatchdog)
        focusPending = false
        if (sweep) endFocusSweep(cam)
        Log.d(TAG, "tap focus ${if (success) "ok" else "failed"}")
        focusRing?.confirm(success)
        if (!success) announceFocusFailed()
        scheduleAutoFocus()
    }

    /** Runs when a HAL accepted autoFocus() but never reported a result. */
    private val focusWatchdog = Runnable {
        if (!focusPending) return@Runnable
        focusPending = false
        focusRing?.clear()
        if (resumeFocusMode != null) camera?.let { endFocusSweep(it) }
        scheduleAutoFocus()
    }

    /**
     * Applies the tap point as the focus area and returns true when the camera
     * was switched out of a continuous mode for this one sweep.
     */
    private fun beginFocusSweep(current: Camera, point: FocusTargets.Point?): Boolean {
        var switched = false
        try {
            val parameters = current.parameters
            if (point != null) applyFocusArea(parameters, point)
            val mode = parameters.focusMode
            if (mode == Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE ||
                mode == Camera.Parameters.FOCUS_MODE_CONTINUOUS_VIDEO
            ) {
                val supported = parameters.supportedFocusModes ?: emptyList<String>()
                val sweepMode = when {
                    supported.contains(Camera.Parameters.FOCUS_MODE_AUTO) ->
                        Camera.Parameters.FOCUS_MODE_AUTO
                    supported.contains(Camera.Parameters.FOCUS_MODE_MACRO) ->
                        Camera.Parameters.FOCUS_MODE_MACRO
                    else -> null
                }
                if (sweepMode != null) {
                    resumeFocusMode = mode
                    parameters.focusMode = sweepMode
                    switched = true
                }
            }
            current.parameters = parameters
        } catch (ignored: Exception) {
        }
        return switched
    }

    private fun endFocusSweep(current: Camera) {
        val mode = resumeFocusMode ?: return
        resumeFocusMode = null
        try {
            val parameters = current.parameters
            parameters.focusMode = mode
            current.parameters = parameters
        } catch (ignored: Exception) {
        }
    }

    /**
     * Camera1 focus areas are worth a try but wildly inconsistent across HALs:
     * some throw while the focus mode is continuous, the old driver on the
     * tablets ignores them entirely. Any failure stays invisible.
     */
    private fun applyFocusArea(parameters: Camera.Parameters, point: FocusTargets.Point) {
        if ((parameters.maxNumFocusAreas ?: 0) <= 0) return
        val area = Camera.Area(
            Rect(
                (point.x - FOCUS_AREA_RADIUS).coerceIn(-1000, 1000),
                (point.y - FOCUS_AREA_RADIUS).coerceIn(-1000, 1000),
                (point.x + FOCUS_AREA_RADIUS).coerceIn(-1000, 1000),
                (point.y + FOCUS_AREA_RADIUS).coerceIn(-1000, 1000)
            ),
            FOCUS_AREA_WEIGHT
        )
        parameters.focusAreas = listOf(area)
        if (parameters.maxNumMeteringAreas > 0) {
            parameters.meteringAreas = listOf(area)
        }
    }

    private fun announceFocusFailed() {
        showStatus(getString(R.string.scan_focus_failed), error = true)
        resetStatusLater()
    }

    private fun reportNoAutofocus() {
        showStatus(getString(R.string.scan_no_autofocus))
        resetStatusLater()
    }

    /** Puts the status line back to "Scanner active" after a moment. */
    private fun resetStatusLater() {
        statusReset?.let { handler.removeCallbacks(it) }
        val reset = Runnable {
            if (!isAdded) return@Runnable
            status?.setText(R.string.scan_active)
            status?.setTextColor(requireContext().color(R.color.color_scanner_ink))
        }
        statusReset = reset
        handler.postDelayed(reset, 2_500L)
    }

    private fun scheduleAutoFocus() {
        handler.removeCallbacks(focusTick)
        if (autoFocusMode && camera != null) handler.postDelayed(focusTick, AUTO_FOCUS_MS)
    }

    private fun tickAutoFocus() {
        if (!resumed || handled) return
        val current = camera ?: return
        if (focusPending) {
            // A tap is still in flight; give it its own turn.
            if (camera === current) handler.postDelayed(focusTick, AUTO_FOCUS_MS)
            return
        }
        focusPending = true
        handler.postDelayed(focusWatchdog, FOCUS_TIMEOUT_MS)
        try {
            current.autoFocus { _, cam ->
                handler.post {
                    if (cam !== camera) return@post
                    handler.removeCallbacks(focusWatchdog)
                    focusPending = false
                }
            }
        } catch (ignored: Exception) {
            handler.removeCallbacks(focusWatchdog)
            focusPending = false
        }
        if (camera === current) handler.postDelayed(focusTick, AUTO_FOCUS_MS)
    }

    private val focusTick = Runnable { tickAutoFocus() }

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
        val wasOn = torchOn
        try {
            val parameters = current.parameters
            if (!supportsTorch(parameters)) {
                updateTorchButton()
                return
            }
            torchOn = !torchOn
            parameters.flashMode = if (torchOn) {
                Camera.Parameters.FLASH_MODE_TORCH
            } else {
                Camera.Parameters.FLASH_MODE_OFF
            }
            // Setting the parameters can fail on a HAL that accepts the mode
            // list but refuses to enter it; the icon must not then claim the
            // light is on.
            current.parameters = parameters
            torchOn = parameters.flashMode == Camera.Parameters.FLASH_MODE_TORCH
        } catch (ignored: Exception) {
            torchOn = wasOn
        }
        updateTorchButton()
    }

    /**
     * A torch is only worth a button when the camera says it can hold the flash
     * on: [Camera.Parameters.getSupportedFlashModes] is null or empty on devices
     * without a flash, which is what the ECS tablets report, and some front
     * cameras list no modes at all. Reading it through the parameters also
     * keeps this per camera, so switching to a lens without a light hides the
     * button again.
     */
    private fun supportsTorch(parameters: Camera.Parameters): Boolean = try {
        parameters.supportedFlashModes?.contains(Camera.Parameters.FLASH_MODE_TORCH) == true
    } catch (e: Exception) {
        false
    }

    private fun updateTorchButton() {
        val button = torchButton ?: return
        val parameters = try {
            camera?.parameters
        } catch (e: Exception) {
            null
        }
        val supported = parameters != null && supportsTorch(parameters)
        button.visibility = if (supported) View.VISIBLE else View.GONE
        // The light stays on only while the scanner that asked for it is up.
        button.isSelected = supported && torchOn
        button.contentDescription = getString(
            if (button.isSelected) R.string.scan_torch_on else R.string.scan_torch
        )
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
        if (data == null) return
        val now = System.currentTimeMillis()
        val width = previewWidth
        val height = previewHeight
        frameCount++
        if (frameWindowStart == 0L) frameWindowStart = now
        val window = now - frameWindowStart
        if (window >= 10000L) {
            Log.d(TAG, "preview ${width}x$height ${frameCount * 1000L / window} fps")
            frameCount = 0
            frameWindowStart = now
        }
        val yLength = width * height
        val sized = !handled && width > 0 && height > 0 && data.size >= yLength
        if (sized && enhancedPreview) renderPreview(data, yLength)
        val busy = handled || decoding || !sized ||
            now - lastFrameAt < MIN_DECODE_MS
        if (busy) {
            cam?.addCallbackBuffer(data)
            return
        }
        lastFrameAt = now
        decoding = true
        val luminance = ByteArray(yLength)
        System.arraycopy(data, 0, luminance, 0, yLength)
        // Give the buffer back before decoding: the preview keeps running at
        // full rate while the next frame is already in flight.
        cam?.addCallbackBuffer(data)
        decodeExecutor.execute {
            val text = decodeFrame(luminance, width, height)
            if (text != null) handler.post { onDecoded(text) }
        }
    }

    /**
     * Software preview: copy the Y plane and let [PreviewImageView] stretch it
     * on the render thread. Frames are dropped while a render is in flight, so
     * the camera callback never blocks; one 640x480 frame costs ~5 ms there.
     */
    private fun renderPreview(data: ByteArray, yLength: Int) {
        val view = previewView ?: return
        if (rendering) return
        val width = previewWidth
        val height = previewHeight
        var scratch = renderScratch
        if (scratch == null || scratch.size != yLength) {
            scratch = ByteArray(yLength)
            renderScratch = scratch
        }
        System.arraycopy(data, 0, scratch, 0, yLength)
        val frame = scratch
        rendering = true
        previewExecutor.execute {
            try {
                view.submit(frame, width, height)
            } finally {
                rendering = false
            }
        }
    }

    private fun applyPreviewMode() {
        val activity = activity as? MainActivity ?: return
        enhancedPreview = activity.store.previewEnhanced
        previewView?.visibility = if (enhancedPreview) View.VISIBLE else View.GONE
        enhanceButton?.setText(
            if (enhancedPreview) R.string.scan_preview_plain else R.string.scan_preview_enhanced
        )
        applyPreviewAspect()
    }

    private fun applyPreviewAspect() {
        if (previewWidth <= 0 || previewHeight <= 0) return
        // setDisplayOrientation rotates the frames, so a 90° preview is taller
        // than the sensor's landscape buffer.
        val rotated = previewRotation % 180 != 0
        previewFrame?.aspect = if (rotated) {
            previewHeight.toFloat() / previewWidth.toFloat()
        } else {
            previewWidth.toFloat() / previewHeight.toFloat()
        }
        previewFrame?.requestLayout()
    }

    /**
     * One decode attempt per frame, cycling the variants in [QrDecodePipeline].
     * The cameras here are washed out and fixed focus, so the variants differ
     * in how much local contrast the frame is given before binarizing. Each
     * frame does exactly one attempt, so the preview never waits on decoding.
     */
    private fun decodeFrame(luminance: ByteArray, width: Int, height: Int): String? {
        try {
            return pipeline.decodeNext(luminance, width, height)
        } finally {
            decoding = false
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
        // A SurfaceView has its own window layer: hide it before the fragment
        // switch so the last camera frame cannot stay on top of the next screen.
        surfaceView?.visibility = View.GONE
        previewView?.visibility = View.GONE
        (activity as? MainActivity)?.openCode(code, mode)
    }

    private fun invalid() {
        Sounds.error(requireContext())
        showStatus(getString(R.string.scan_invalid), error = true)
        resetStatusLater()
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
        const val MODE_REVIEW = "review"
        const val MODE_SETUP = "setup"
        const val MODE_TEST = "test"
        private const val ARG_MODE = "mode"
        private const val REQUEST_CAMERA = 41
        private const val TAG = "Scanner"

        /** Cap that keeps decoding affordable on the tablets' Clover Trail CPUs. */
        private const val MAX_PREVIEW_PIXELS = 1280L * 960L
        private const val FRAME_BUFFERS = 4
        private const val MIN_DECODE_MS = 80L
        private const val AUTO_FOCUS_MS = 1_800L

        /** Half-width of the tap focus box, in Camera1's -1000..1000 units. */
        private const val FOCUS_AREA_RADIUS = 250
        private const val FOCUS_AREA_WEIGHT = 1000

        /** How long a HAL may take before the focus sweep is written off. */
        private const val FOCUS_TIMEOUT_MS = 4_000L

        fun newInstance(mode: String): ScannerFragment {
            val fragment = ScannerFragment()
            fragment.arguments = Bundle().apply { putString(ARG_MODE, mode) }
            return fragment
        }
    }
}
