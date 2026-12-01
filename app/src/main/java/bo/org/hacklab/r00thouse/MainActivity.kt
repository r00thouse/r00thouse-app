package bo.org.hacklab.r00thouse

import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import bo.org.hacklab.r00thouse.api.Api
import bo.org.hacklab.r00thouse.api.LoanPresets
import bo.org.hacklab.r00thouse.api.MemberCache
import bo.org.hacklab.r00thouse.api.PhotoCache
import bo.org.hacklab.r00thouse.api.Session
import bo.org.hacklab.r00thouse.core.LocaleHelper
import bo.org.hacklab.r00thouse.core.PinManager
import bo.org.hacklab.r00thouse.core.Store
import bo.org.hacklab.r00thouse.ui.HomeFragment
import bo.org.hacklab.r00thouse.ui.LendFragment
import bo.org.hacklab.r00thouse.ui.ManualFragment
import bo.org.hacklab.r00thouse.ui.NewPinDialog
import bo.org.hacklab.r00thouse.ui.PinDialog
import bo.org.hacklab.r00thouse.ui.ResultData
import bo.org.hacklab.r00thouse.ui.ResultFragment
import bo.org.hacklab.r00thouse.ui.ReturnFragment
import bo.org.hacklab.r00thouse.ui.ReviewFragment
import bo.org.hacklab.r00thouse.ui.ScannerFragment
import bo.org.hacklab.r00thouse.ui.SettingsFragment
import bo.org.hacklab.r00thouse.ui.SetupFragment

class MainActivity : AppCompatActivity(), PinDialog.Listener {

    lateinit var store: Store
        private set
    lateinit var pins: PinManager
        private set

    private val handler = Handler(Looper.getMainLooper())
    private var idleEnabled = false
    private var lastInteraction = 0L
    private var pinSuccess: (() -> Unit)? = null

    private val idleRunnable = object : Runnable {
        override fun run() {
            if (!idleEnabled) return
            val left = LoanPresets.IDLE_MS - (System.currentTimeMillis() - lastInteraction)
            if (left <= 0) {
                goHome()
            } else {
                handler.postDelayed(this, left.coerceAtLeast(250L))
            }
        }
    }

    private val refreshRunnable = object : Runnable {
        override fun run() {
            Session.refresh(this@MainActivity)
            handler.postDelayed(this, 60_000L)
        }
    }

    override fun attachBaseContext(newBase: android.content.Context) {
        val store = Store(newBase)
        super.attachBaseContext(LocaleHelper.wrap(newBase, store.language))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = Store(this)
        pins = PinManager(store)
        setContentView(R.layout.activity_main)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (handleBack()) return
                isEnabled = false
                onBackPressedDispatcher.onBackPressed()
                isEnabled = true
            }
        })
        if (savedInstanceState == null) {
            processFlag().started = true
            route()
        } else if (!processFlag().started) {
            // A fresh ViewModel plus saved state means the process was killed:
            // never restore a half-finished lend/return form.
            processFlag().started = true
            clearFlow()
            route()
        }
        applyKiosk()
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        if (store.hasConfig() && store.hasPin()) goHome()
    }

    override fun onResume() {
        super.onResume()
        applyKiosk()
        if (store.hasConfig()) Session.refresh(this, force = true)
        handler.removeCallbacks(refreshRunnable)
        handler.postDelayed(refreshRunnable, 60_000L)
        resetIdle()
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(refreshRunnable)
        handler.removeCallbacks(idleRunnable)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) applyKiosk()
    }

    // ---- Routing ----------------------------------------------------------

    private fun route() {
        when {
            !store.hasConfig() -> showSetup(pinOnly = false)
            !store.hasPin() -> showSetup(pinOnly = true)
            else -> showHome()
        }
    }

    fun showSetup(pinOnly: Boolean) {
        setSecure(true)
        setIdleEnabled(false)
        supportFragmentManager.beginTransaction()
            .replace(R.id.container, SetupFragment.newInstance(pinOnly), SETUP_TAG)
            .commit()
    }

    fun showHome() {
        goHome()
    }

    private fun showHomeInternal() {
        setSecure(false)
        setIdleEnabled(false)
        supportFragmentManager.beginTransaction()
            .replace(R.id.container, HomeFragment())
            .commit()
    }

    fun goHome() {
        val manager = supportFragmentManager
        manager.popBackStack(
            null,
            androidx.fragment.app.FragmentManager.POP_BACK_STACK_INCLUSIVE
        )
        // Drop the old screen now, not after the next frame, so its views (a
        // camera surface, for instance) cannot outlive the navigation.
        if (!manager.isDestroyed) manager.executePendingTransactions()
        val current = currentFragment()
        if (current is HomeFragment) {
            setIdleEnabled(false)
            setSecure(false)
            return
        }
        showHomeInternal()
    }

    fun openSettings() {
        setSecure(true)
        setIdleEnabled(false)
        push(SettingsFragment())
    }

    fun openScanner(mode: String) {
        setSecure(false)
        setIdleEnabled(true)
        push(ScannerFragment.newInstance(mode))
    }

    fun openSetupScanner() {
        setSecure(false)
        setIdleEnabled(false)
        push(ScannerFragment.newInstance(ScannerFragment.MODE_SETUP))
    }

    /** Preview-only camera check from Settings; Back returns there. */
    fun openCameraTest() {
        setIdleEnabled(false)
        push(ScannerFragment.newInstance(ScannerFragment.MODE_TEST))
    }

    fun openManual(mode: String) {
        setSecure(false)
        setIdleEnabled(true)
        push(ManualFragment.newInstance(mode))
    }

    /** Called by the scanner after a valid item code. */
    fun openCode(code: String, mode: String) {
        clearFlow()
        setSecure(false)
        setIdleEnabled(true)
        val fragment = when (mode) {
            ScannerFragment.MODE_RETURN -> ReturnFragment.newInstance(code)
            ScannerFragment.MODE_REVIEW -> ReviewFragment.newInstance(code)
            else -> LendFragment.newInstance(code)
        }
        push(fragment)
    }

    fun showResult(data: ResultData) {
        clearFlow()
        setSecure(false)
        setIdleEnabled(false)
        push(ResultFragment.newInstance(data))
    }

    private fun clearFlow() {
        val manager = supportFragmentManager
        manager.popBackStack(
            null,
            androidx.fragment.app.FragmentManager.POP_BACK_STACK_INCLUSIVE
        )
        // Fragments and their surfaces must be gone before the next screen is
        // pushed; otherwise a camera preview can linger above it.
        if (!manager.isDestroyed) manager.executePendingTransactions()
    }

    fun onSetupComplete() {
        Api.reset()
        MemberCache.clear()
        PhotoCache.clear()
        Session.refresh(this, force = true)
        setSecure(false)
        goHome()
    }

    fun onReprovision() {
        Api.reset()
        MemberCache.clear()
        PhotoCache.clear()
        store.clearProvisioning()
        store.kiosk = false
        applyKiosk()
        goHome()
        showSetup(pinOnly = false)
    }

    private fun push(fragment: Fragment) {
        supportFragmentManager.beginTransaction()
            .replace(R.id.container, fragment)
            .addToBackStack(fragment.javaClass.simpleName)
            .commitAllowingStateLoss()
    }

    fun currentFragment(): Fragment? = supportFragmentManager.findFragmentById(R.id.container)

    // ---- Idle -------------------------------------------------------------

    fun setIdleEnabled(enabled: Boolean) {
        idleEnabled = enabled
        resetIdle()
    }

    fun resetIdle() {
        lastInteraction = System.currentTimeMillis()
        handler.removeCallbacks(idleRunnable)
        if (idleEnabled) handler.postDelayed(idleRunnable, LoanPresets.IDLE_MS)
    }

    override fun dispatchTouchEvent(ev: MotionEvent?): Boolean {
        if (ev?.action == MotionEvent.ACTION_DOWN) resetIdle()
        return super.dispatchTouchEvent(ev)
    }

    // ---- Kiosk ------------------------------------------------------------

    fun applyKiosk() {
        // Rebuilding systemUiVisibility from scratch drops the light status and
        // navigation bar flags the theme set, which would leave white icons on
        // a light bar. On the versions that have them, keep them lit.
        @Suppress("DEPRECATION")
        val light = if (Build.VERSION.SDK_INT >= 23 &&
            resources.getBoolean(R.bool.system_bars_light_icons)
        ) {
            View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
        } else {
            0
        }
        if (store.kiosk) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = (
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                    or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    or View.SYSTEM_UI_FLAG_FULLSCREEN
                    or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    or light
                )
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_VISIBLE or light
        }
    }

    fun exitKiosk() {
        store.kiosk = false
        applyKiosk()
        Toast.makeText(this, R.string.kiosk_exit, Toast.LENGTH_SHORT).show()
    }

    fun setKioskEnabled(enabled: Boolean) {
        store.kiosk = enabled
        applyKiosk()
    }

    fun setHomeAliasEnabled(enabled: Boolean) {
        val component = android.content.ComponentName(this, "$packageName.HomeAlias")
        val state = if (enabled) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        } else {
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        }
        packageManager.setComponentEnabledSetting(component, state, PackageManager.DONT_KILL_APP)
    }

    fun openHomeSettings() {
        val intent = if (Build.VERSION.SDK_INT >= 21) {
            Intent(Settings.ACTION_HOME_SETTINGS)
        } else {
            Intent(Settings.ACTION_SETTINGS)
        }
        try {
            startActivity(intent)
        } catch (e: Exception) {
            try {
                startActivity(Intent(Settings.ACTION_SETTINGS))
            } catch (ignored: Exception) {
                // Nothing else to open.
            }
        }
    }

    // ---- Secure + PIN -----------------------------------------------------

    fun setSecure(secure: Boolean) {
        if (secure) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    /** Long-press Home title: exit kiosk, or enter Settings when not in kiosk. */
    fun requestStaffAction() {
        if (store.kiosk) {
            requestPin { exitKiosk() }
        } else {
            requestPin { openSettings() }
        }
    }

    fun requestPin(onSuccess: () -> Unit) {
        pinSuccess = onSuccess
        PinDialog.newInstance().show(supportFragmentManager, "pin")
    }

    override fun onPinVerified() {
        val action = pinSuccess
        pinSuccess = null
        action?.invoke()
    }

    fun requestNewPin(onPin: (String) -> Unit) {
        NewPinDialog.newInstance(getString(R.string.pin_new_title), getString(R.string.pin_new_help))
            .withCallback(onPin)
            .show(supportFragmentManager, "new_pin")
    }

    fun changePinFlow() {
        requestPin {
            requestNewPin { pin ->
                pins.setPin(pin)
                Toast.makeText(this, R.string.pin_changed, Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun applyTheme() {
        recreate()
    }

    // ---- Setup scanner ----------------------------------------------------

    fun onSetupQr(raw: String) {
        supportFragmentManager.popBackStackImmediate()
        val setup = supportFragmentManager.findFragmentById(R.id.container) as? SetupFragment
            ?: supportFragmentManager.findFragmentByTag(SETUP_TAG) as? SetupFragment
        setSecure(true)
        setup?.onSetupQr(raw)
    }

    private fun handleBack(): Boolean {
        val current = currentFragment()
        if (current is BackHandler && current.onBack()) return true
        if (store.kiosk) {
            if (supportFragmentManager.backStackEntryCount > 0) {
                supportFragmentManager.popBackStack()
            }
            return true
        }
        return false
    }

    private fun processFlag(): ProcessFlag =
        ViewModelProvider(this)[ProcessFlag::class.java]

    interface BackHandler {
        /** @return true when the fragment consumed Back. */
        fun onBack(): Boolean
    }

    companion object {
        const val SETUP_TAG = "setup"
    }
}

/** Survives rotation but not process death; used to tell the two apart. */
class ProcessFlag : ViewModel() {
    var started = false
}
