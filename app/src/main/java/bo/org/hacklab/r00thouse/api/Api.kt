package bo.org.hacklab.r00thouse.api

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import bo.org.hacklab.r00thouse.core.Store
import java.util.concurrent.Executors

/** Process-wide HTTP executor, client cache and photo memory cache. */
object Api {

    val io = Executors.newSingleThreadExecutor { r ->
        Thread(r, "cosas-http").apply { isDaemon = true }
    }
    private val main = Handler(Looper.getMainLooper())

    @Volatile
    private var cached: ApiClient? = null

    fun get(context: Context): ApiClient? {
        val store = Store(context)
        val base = store.apiBase
        val token = store.token
        if (base.isNullOrEmpty() || token.isNullOrEmpty()) return null
        val current = cached
        if (current != null && current.matches(base, token)) return current
        synchronized(this) {
            val again = cached
            if (again != null && again.matches(base, token)) return again
            val fresh = ApiClient(base, token)
            cached = fresh
            return fresh
        }
    }

    fun reset() {
        cached = null
    }

    fun <T> async(
        work: (ApiClient) -> ApiResult<T>,
        callback: (ApiResult<T>) -> Unit
    ) {
        io.execute {
            val api = cached
            if (api == null) {
                main.post { callback(ApiResult.Err(ApiError(ApiError.Kind.UNKNOWN))) }
                return@execute
            }
            val result = try {
                work(api)
            } catch (e: Exception) {
                ApiResult.Err(ApiError(ApiError.Kind.UNKNOWN))
            }
            main.post { callback(result) }
        }
    }

    fun main(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) block() else main.post(block)
    }
}

object PhotoCache {
    private val maxBytes = (Runtime.getRuntime().maxMemory() / 8).toInt().coerceAtMost(16 * 1024 * 1024)
    private val cache = object : LruCache<String, Bitmap>(maxBytes) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    fun get(code: String): Bitmap? = cache.get(code)
    fun put(code: String, bitmap: Bitmap) {
        cache.put(code, bitmap)
    }
    fun clear() = cache.evictAll()
}

object Photos {

    /**
     * Load the item's main photo. [mainPhotoUrl] comes from the item JSON, so
     * the usual path is a single image request; older servers that do not
     * send it still work through [ApiClient.firstPhotoUrl].
     */
    fun load(
        context: Context,
        code: String,
        mainPhotoUrl: String? = null,
        callback: (Bitmap?) -> Unit
    ) {
        val cached = PhotoCache.get(code)
        if (cached != null) {
            callback(cached)
            return
        }
        val api = Api.get(context) ?: run {
            callback(null)
            return
        }
        ioLoad(api, code, mainPhotoUrl, callback)
    }

    private fun ioLoad(
        api: ApiClient,
        code: String,
        mainPhotoUrl: String?,
        callback: (Bitmap?) -> Unit
    ) {
        Api.io.execute {
            var bitmap: Bitmap? = null
            try {
                var url = mainPhotoUrl
                if (url == null) {
                    val result = api.firstPhotoUrl(code)
                    if (result is ApiResult.Ok) url = result.value
                }
                if (url != null && api.isAllowedPhotoUrl(url)) {
                    api.httpClient().newCall(api.photoRequest(url)).execute().use { response ->
                        if (response.isSuccessful) {
                            val bytes = response.body()?.bytes()
                            if (bytes != null) bitmap = decodeSampled(bytes)
                        }
                    }
                }
            } catch (e: Exception) {
                bitmap = null
            }
            val result = bitmap
            if (result != null) PhotoCache.put(code, result)
            Api.main { callback(result) }
        }
    }

    private fun decodeSampled(bytes: ByteArray): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sample = 1
        val maxSide = 900
        while (bounds.outWidth / sample > maxSide || bounds.outHeight / sample > maxSide) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    }
}
