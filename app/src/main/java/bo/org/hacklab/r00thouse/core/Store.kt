package bo.org.hacklab.r00thouse.core

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

data class RecentMember(val id: Long, val displayName: String, val username: String)

/**
 * Single private preference store. The file is excluded from backup and the
 * token is never written anywhere else.
 */
class Store(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    // ---- Provisioning -----------------------------------------------------
    var apiBase: String?
        get() = prefs.getString(KEY_API, null)
        set(value) = prefs.edit().putString(KEY_API, value).apply()

    var token: String?
        get() = prefs.getString(KEY_TOKEN, null)
        set(value) = prefs.edit().putString(KEY_TOKEN, value).apply()

    var tokenName: String
        get() = prefs.getString(KEY_TOKEN_NAME, "") ?: ""
        set(value) = prefs.edit().putString(KEY_TOKEN_NAME, value).apply()

    var tokenScope: String
        get() = prefs.getString(KEY_TOKEN_SCOPE, "") ?: ""
        set(value) = prefs.edit().putString(KEY_TOKEN_SCOPE, value).apply()

    var serverVersion: String
        get() = prefs.getString(KEY_SERVER_VERSION, "") ?: ""
        set(value) = prefs.edit().putString(KEY_SERVER_VERSION, value).apply()

    fun hasConfig(): Boolean = !apiBase.isNullOrEmpty() && !token.isNullOrEmpty()

    fun saveConfig(base: String, token: String, name: String, scope: String) {
        prefs.edit()
            .putString(KEY_API, base)
            .putString(KEY_TOKEN, token)
            .putString(KEY_TOKEN_NAME, name)
            .putString(KEY_TOKEN_SCOPE, scope)
            .apply()
    }

    /** Re-provisioning replaces the secret and everything derived from it. */
    fun clearProvisioning() {
        prefs.edit()
            .remove(KEY_API).remove(KEY_TOKEN).remove(KEY_TOKEN_NAME)
            .remove(KEY_TOKEN_SCOPE).remove(KEY_SERVER_VERSION)
            .remove(KEY_PIN_HASH).remove(KEY_PIN_SALT).remove(KEY_PIN_ITER)
            .remove(KEY_FAILED).remove(KEY_LOCKOUT).remove(KEY_RECENTS)
            .remove(KEY_SETUP_CAMERA_ID)
            .apply()
    }

    // ---- Staff PIN --------------------------------------------------------
    var pinHash: String
        get() = prefs.getString(KEY_PIN_HASH, "") ?: ""
        set(value) = prefs.edit().putString(KEY_PIN_HASH, value).apply()

    var pinSalt: String
        get() = prefs.getString(KEY_PIN_SALT, "") ?: ""
        set(value) = prefs.edit().putString(KEY_PIN_SALT, value).apply()

    var pinIterations: Int
        get() = prefs.getInt(KEY_PIN_ITER, 0)
        set(value) = prefs.edit().putInt(KEY_PIN_ITER, value).apply()

    fun hasPin(): Boolean = pinHash.isNotEmpty() && pinSalt.isNotEmpty() && pinIterations > 0

    var failedAttempts: Int
        get() = prefs.getInt(KEY_FAILED, 0)
        set(value) = prefs.edit().putInt(KEY_FAILED, value).apply()

    var lockoutUntil: Long
        get() = prefs.getLong(KEY_LOCKOUT, 0L)
        set(value) = prefs.edit().putLong(KEY_LOCKOUT, value).apply()

    // ---- Device settings --------------------------------------------------
    var kiosk: Boolean
        get() = prefs.getBoolean(KEY_KIOSK, false)
        set(value) = prefs.edit().putBoolean(KEY_KIOSK, value).apply()

    /** "front" or "back" — remembered after the user flips the camera. */
    var cameraFacing: String
        get() = prefs.getString(KEY_CAMERA_FACING, "front") ?: "front"
        set(value) = prefs.edit().putString(KEY_CAMERA_FACING, value).apply()

    var cameraId: Int
        get() = prefs.getInt(KEY_CAMERA_ID, -1)
        set(value) = prefs.edit().putInt(KEY_CAMERA_ID, value).apply()

    /**
     * Draw the camera frames ourselves with a contrast curve instead of letting
     * the SurfaceView show the raw preview. Costs a little CPU per frame; the
     * decoding path is the same in both modes.
     */
    var previewEnhanced: Boolean
        get() = prefs.getBoolean(KEY_PREVIEW_ENHANCED, false)
        set(value) = prefs.edit().putBoolean(KEY_PREVIEW_ENHANCED, value).apply()

    /**
     * Camera chosen while scanning a provisioning QR. Kept apart from the
     * lending preference so setup defaults to the back camera without
     * changing which camera the item scanners use.
     */
    var setupCameraId: Int
        get() = prefs.getInt(KEY_SETUP_CAMERA_ID, -1)
        set(value) = prefs.edit().putInt(KEY_SETUP_CAMERA_ID, value).apply()

    /** "system", "es", "en" */
    var language: String
        get() = prefs.getString(KEY_LANGUAGE, "system") ?: "system"
        set(value) = prefs.edit().putString(KEY_LANGUAGE, value).apply()

    /** "system", "light", "dark" */
    var theme: String
        get() = prefs.getString(KEY_THEME, "light") ?: "light"
        set(value) = prefs.edit().putString(KEY_THEME, value).apply()

    // ---- Recent members ---------------------------------------------------
    fun recentMembers(): List<RecentMember> {
        val raw = prefs.getString(KEY_RECENTS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            val out = ArrayList<RecentMember>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                out.add(RecentMember(o.getLong("id"), o.getString("name"), o.optString("username", "")))
            }
            out
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun rememberMember(id: Long, displayName: String, username: String) {
        val list = ArrayList<RecentMember>()
        list.add(RecentMember(id, displayName, username))
        for (m in recentMembers()) {
            if (m.id != id && list.size < MAX_RECENTS) list.add(m)
        }
        val arr = JSONArray()
        for (m in list) {
            arr.put(JSONObject().put("id", m.id).put("name", m.displayName).put("username", m.username))
        }
        prefs.edit().putString(KEY_RECENTS, arr.toString()).apply()
    }

    fun clearRecents() {
        prefs.edit().remove(KEY_RECENTS).apply()
    }

    companion object {
        private const val FILE = "r00thouse.private"
        private const val KEY_API = "api_base"
        private const val KEY_TOKEN = "token"
        private const val KEY_TOKEN_NAME = "token_name"
        private const val KEY_TOKEN_SCOPE = "token_scope"
        private const val KEY_SERVER_VERSION = "server_version"
        private const val KEY_PIN_HASH = "pin_hash"
        private const val KEY_PIN_SALT = "pin_salt"
        private const val KEY_PIN_ITER = "pin_iterations"
        private const val KEY_FAILED = "pin_failed"
        private const val KEY_LOCKOUT = "pin_lockout"
        private const val KEY_KIOSK = "kiosk"
        private const val KEY_CAMERA_FACING = "camera_facing"
        private const val KEY_CAMERA_ID = "camera_id"
        private const val KEY_PREVIEW_ENHANCED = "preview_enhanced"
        private const val KEY_SETUP_CAMERA_ID = "setup_camera_id"
        private const val KEY_LANGUAGE = "language"
        private const val KEY_THEME = "theme"
        private const val KEY_RECENTS = "recents"
        private const val MAX_RECENTS = 12
    }
}
