package com.luxxcas.tickhub.ui
/**
 * Avatar loading/caching composable with a deterministic initial-letter fallback.
 */

import android.graphics.Bitmap
import com.luxxcas.tickhub.util.AvatarCache
import com.luxxcas.tickhub.util.t

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import okhttp3.Request

/** exact=true 表示这张图确实来自当前 url 的缓存，不需要再走网络。 */
private data class AvatarSnapshot(val bitmap: Bitmap?, val exact: Boolean)

private fun initialAvatar(url: String?): AvatarSnapshot {
    if (url.isNullOrBlank()) return AvatarSnapshot(null, false)
    // Only the memory LRU is read on the main thread; disk decode happens in IO.
    val exact = AvatarCache.get(url)
    return if (exact != null) AvatarSnapshot(exact, true) else AvatarSnapshot(null, false)
}

/** Avatar with letter fallback. Memory cache, disk cache, then network (all disk IO off-main). */
@Composable
fun AvatarImage(url: String?, name: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current.applicationContext
    val state = remember(url) { mutableStateOf(initialAvatar(url)) }

    LaunchedEffect(url) {
        if (url.isNullOrBlank()) return@LaunchedEffect
        if (state.value.exact) return@LaunchedEffect
        val snapshot = withContext(Dispatchers.IO) {
            val exactDisk = AvatarCache.diskGet(context, url)
            if (exactDisk != null) {
                AvatarCache.put(url, exactDisk)
                return@withContext AvatarSnapshot(exactDisk, true)
            }
            val networkBitmap = runCatching {
                val request = Request.Builder().url(url).build()
                com.luxxcas.tickhub.network.GitHubApi.sharedClient()
                    .newCall(request).execute().use { resp ->
                    if (!resp.isSuccessful) null
                    else resp.body?.bytes()?.let { AvatarCache.decodeSampled(it) }
                }
            }.getOrNull()?.also { decoded -> AvatarCache.diskPut(context, url, decoded) }
            if (networkBitmap != null) {
                AvatarSnapshot(networkBitmap, true)
            } else {
                // Last account's avatar; not exact, so a later url arrival still refreshes.
                AvatarSnapshot(AvatarCache.currentGet(context), false)
            }
        }
        // url may have changed while decoding: cancelled coroutine must not write state.
        if (!isActive) return@LaunchedEffect
        snapshot.bitmap?.let { AvatarCache.put(url, it) }
        state.value = snapshot
    }

    Box(
        modifier = modifier.size(36.dp).clip(CircleShape).background(MiuixTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center
    ) {
        val imageBitmap = remember(state.value.bitmap) { state.value.bitmap?.asImageBitmap() }
        if (imageBitmap != null) {
            Image(
                bitmap = imageBitmap,
                contentDescription = t("头像"),
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(36.dp).clip(CircleShape)
            )
        } else {
            Text(
                name.take(1).uppercase(),
                color = MiuixTheme.colorScheme.onPrimaryContainer,
                style = MiuixTheme.textStyles.title3
            )
        }
    }
}
