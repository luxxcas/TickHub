package com.luxxcas.tickhub.ui

import com.luxxcas.tickhub.network.GitHubApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.Request

/**
 * GitHub Releases based update check. Users only receive stable releases;
 * prereleases are internal beta builds and are excluded from update prompts.
 */
object UpdateChecker {
    data class Release(val version: String, val notes: String, val url: String)

    @Serializable
    private data class GhRelease(
        val tag_name: String = "",
        val body: String = "",
        val html_url: String = "",
        val draft: Boolean = false,
        val prerelease: Boolean = false,
    )

    private const val RELEASES_URL = "https://api.github.com/repos/luxxcas/TickHub/releases?per_page=30"
    const val PROJECT_URL = "https://github.com/luxxcas/TickHub"
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun latest(): Release? = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(RELEASES_URL)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "TickHub-Android")
            .build()
        GitHubApi.sharedClient().newCall(request).execute().use { response ->
            if (!response.isSuccessful) return@use null
            val raw = response.body?.string() ?: return@use null
            val releases = runCatching { json.decodeFromString<List<GhRelease>>(raw) }.getOrNull() ?: return@use null
            releases.asSequence()
                .filterNot { it.draft || it.prerelease } // Betas are internal testing only.
                .map { Release(it.tag_name.trim(), it.body.trim(), it.html_url.ifBlank { PROJECT_URL }) }
                .filter { it.version.isNotEmpty() }
                .fold<Release, Release?>(null) { best, release ->
                    if (best == null || compare(release.version, best.version) > 0) release else best
                }
        }
    }

    /** Semantic comparison including pre-release suffixes (1.2.0-beta12 > 1.2.0-beta11 > 1.1.1). */
    fun isNewer(remote: String, local: String): Boolean = compare(remote, local) > 0

    private fun compare(a: String, b: String): Int {
        val na = parts(a)
        val nb = parts(b)
        for (i in 0 until 3) {
            if (na[i] != nb[i]) return na[i].compareTo(nb[i])
        }
        return comparePrerelease(suffix(a), suffix(b))
    }

    private fun parts(version: String): List<Int> {
        val numeric = version.trim().trimStart('v', 'V').substringBefore('-').substringBefore('+')
        val split = numeric.split('.')
        return (0 until 3).map { i -> split.getOrNull(i)?.toIntOrNull() ?: 0 }
    }

    private data class Pre(val rank: Int, val number: Int)

    private fun suffix(version: String): Pre {
        val raw = version.trim().trimStart('v', 'V').substringAfter('-', "")
        if (raw.isEmpty()) return Pre(3, 0) // stable release
        val label = raw.substringBefore('.').substringBefore('+').lowercase()
        val rank = when {
            label.startsWith("rc") -> 2
            label.startsWith("beta") || label.startsWith("b") -> 1
            label.startsWith("alpha") || label.startsWith("a") -> 0
            // Unknown suffixes (e.g. -local) are release-equivalent, matching
            // the existing version-comparison semantics.
            else -> 3
        }
        val num = Regex("\\d+").find(raw)?.value?.toIntOrNull() ?: 0
        return Pre(rank, num)
    }

    private fun comparePrerelease(a: Pre, b: Pre): Int =
        if (a.rank != b.rank) a.rank.compareTo(b.rank) else a.number.compareTo(b.number)
}
