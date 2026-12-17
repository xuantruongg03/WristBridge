package io.github.xuantruongg03.wristbridge

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.AtomicFile
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal data class Tile(val z: Int, val x: Int, val y: Int)

// Only fetch the requested viewport. Keep a small, app-private, evictable cache separate
// from user history. Never send a device identifier or a list of GPS observations.
internal object StreetTiles {
    private val network = Dispatchers.IO.limitedParallelism(3)
    private val locks = Array(19) { Any() }
    private const val WEEK = 7 * 86_400_000L
    private const val LIMIT = 32 * 1024 * 1024L

    suspend fun load(context: Context, tile: Tile): Bitmap? = withContext(network) {
        synchronized(locks[Math.floorMod(tile.hashCode(), locks.size)]) {
            try { loadTile(context, tile) } catch (_: Exception) { null }
        }
    }

    private fun loadTile(context: Context, tile: Tile): Bitmap? {
        val (z, x, y) = tile
        val dir = File(context.cacheDir, "osm").apply { mkdirs() }
        val file = File(dir, "$z-$x-$y.png")
        val cached = if (file.exists()) BitmapFactory.decodeFile(file.path) else null
        if (cached != null && file.lastModified() > System.currentTimeMillis()) return cached
        val http = URL("https://tile.openstreetmap.org/$z/$x/$y.png").openConnection() as HttpURLConnection
        try {
            http.connectTimeout = 6000
            http.readTimeout = 8000
            http.instanceFollowRedirects = false
            http.setRequestProperty("User-Agent",
                "WristBridge/${BuildConfig.VERSION_NAME} (Android, https://github.com/xuantruongg03/WristBridge)")
            if (http.responseCode != 200) return cached
            val bytes = http.inputStream.use { it.readBytes() }
            val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return cached
            val control = http.getHeaderField("Cache-Control").orEmpty()
            if (!control.contains("no-store") && !control.contains("no-cache")) {
                val ttl = Regex("max-age=([0-9]+)").find(control)?.groupValues?.get(1)?.toLongOrNull()
                val expires = maxOf(http.expiration, System.currentTimeMillis() + maxOf(WEEK, (ttl ?: 0L) * 1000))
                runCatching {
                    val atomic = AtomicFile(file)
                    val output = atomic.startWrite()
                    try {
                        output.write(bytes)
                        atomic.finishWrite(output)
                    } catch (e: Exception) {
                        atomic.failWrite(output)
                        throw e
                    }
                    file.setLastModified(expires)
                    trim(dir)
                }
            }
            return bitmap
        } catch (_: Exception) {
            return cached
        } finally {
            http.disconnect()
        }
    }

    @Synchronized private fun trim(dir: File) {
        val entries = dir.listFiles()?.filter { it.name.endsWith(".png") } ?: return
        var total = entries.sumOf { it.length() }
        if (total <= LIMIT) return
        for (entry in entries.sortedBy { it.lastModified() }) {
            val size = entry.length()
            if (entry.delete()) total -= size
            if (total <= LIMIT * 7 / 8) break
        }
    }
}
