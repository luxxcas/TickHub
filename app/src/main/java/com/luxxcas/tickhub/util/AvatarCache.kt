package com.luxxcas.tickhub.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.File
import java.security.MessageDigest

/** Two-tier avatar cache shared by the avatar composable and account cleanup. */
/** Two-tier avatar cache: bounded memory LRU + a small on-disk copy. */
internal object AvatarCache {
    private const val CURRENT_AVATAR_KEY = "__current__"
    private const val TARGET_PX = 128
    private const val DISK_DIR = "avatar_cache"
    private const val CURRENT_FILE = "current.png"
    private const val MAX_DISK_FILES = 12
    private const val TTL_MS = 30L * 24 * 60 * 60 * 1000
    private val maxKb = (Runtime.getRuntime().maxMemory() / 1024 / 16).toInt().coerceAtMost(2 * 1024)
    private val lru = object : android.util.LruCache<String, Bitmap>(maxKb) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }

    fun get(url: String): Bitmap? = synchronized(lru) { lru.get(url) }
    fun put(url: String, bmp: Bitmap) = synchronized(lru) { lru.put(url, bmp) }

    private fun diskDir(context: Context) = File(context.filesDir, DISK_DIR)

    /** Stable on-disk name for a URL (no slashes / query characters). */
    private fun diskFile(context: Context, url: String): File {
        val hex = MessageDigest.getInstance("SHA-256")
            .digest(url.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it.toInt() and 0xff) }
        return File(diskDir(context), "$hex.png")
    }

    private fun currentFile(context: Context) = File(diskDir(context), CURRENT_FILE)

    /** Exact URL cache: used when DataStore has already supplied avatarUrl. */
    fun diskGet(context: Context, url: String): Bitmap? = runCatching {
        diskFile(context, url).takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.absolutePath) }
    }.getOrNull()

    /**
     * Stable fallback: readable even when the cold DataStore Flow has not
     * emitted avatarUrl yet, so the first frame can show the real avatar.
     */
    fun currentGet(context: Context): Bitmap? = runCatching {
        currentFile(context).takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.absolutePath) }
    }.getOrNull()?.also { put(CURRENT_AVATAR_KEY, it) }

    private fun write(bmp: Bitmap, file: File) = runCatching {
        file.parentFile?.mkdirs()
        file.outputStream().use { out -> bmp.compress(Bitmap.CompressFormat.PNG, 100, out) }
    }

    fun diskPut(context: Context, url: String, bmp: Bitmap) = runCatching {
        write(bmp, diskFile(context, url))
        write(bmp, currentFile(context))
        pruneDisk(context)
    }

    /** Keep only the current avatar plus a small bounded, recent URL cache. */
    private fun pruneDisk(context: Context) = runCatching {
        val files = diskDir(context).listFiles()?.filter { it.isFile }.orEmpty()
        val cutoff = System.currentTimeMillis() - TTL_MS
        // 先按 TTL 清过期文件，再按数量裁剪：即使总数未达上限，过期头像也不长期滞留。
        val expired = files.filter { it.name != CURRENT_FILE && it.lastModified() < cutoff }
        expired.forEach { file -> try { file.delete() } catch (_: Exception) { } }
        val remaining = files - expired.toSet()
        if (remaining.size <= MAX_DISK_FILES) return@runCatching
        val keepNames: Set<String> = remaining
            .sortedWith(
                compareByDescending<File> { it.name == CURRENT_FILE }
                    .thenByDescending { it.lastModified() }
            )
            .take(MAX_DISK_FILES)
            .map { it.name }
            .toSet()
        remaining.forEach { file ->
            if (file.name !in keepNames) try { file.delete() } catch (_: Exception) { }
        }
    }

    fun clearMemory() = synchronized(lru) { lru.evictAll() }

    fun clearDisk(context: Context) = runCatching { diskDir(context).deleteRecursively() }

    /** Full clear for logout or account switch. */
    fun clear(context: Context) {
        clearMemory()
        clearDisk(context)
    }

    /** Decode with inSampleSize so a 460px GitHub avatar never fills memory. */
    fun decodeSampled(bytes: ByteArray): Bitmap? {
        val boundsStream = java.io.ByteArrayInputStream(bytes)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeStream(boundsStream, null, bounds)
        var sample = 1
        val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
        while (maxDim / sample > TARGET_PX) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        return BitmapFactory.decodeStream(java.io.ByteArrayInputStream(bytes), null, opts)
    }
}
