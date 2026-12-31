package com.kyotaah.dinozaki.update

import java.net.URI

internal object UpdateDownloadPolicy {
    const val MAX_APK_BYTES = 100L * 1024 * 1024

    private const val REPOSITORY = "kyotaah/priv-dinozaki"
    private val assetHosts = setOf(
        "release-assets.githubusercontent.com",
        "objects.githubusercontent.com",
        "github-releases.githubusercontent.com",
    )

    /** The authenticated API endpoint for one asset in this exact private repository. */
    fun isReleaseAssetUrl(value: String): Boolean = secureUri(value)?.let { uri ->
        val pieces = uri.path.orEmpty().trim('/').split('/')
        uri.host.equals("api.github.com", ignoreCase = true) &&
            uri.fragment == null && uri.query == null &&
            pieces.size == 6 &&
            pieces[0] == "repos" &&
            "${pieces[1]}/${pieces[2]}".lowercase() == REPOSITORY &&
            pieces[3] == "releases" && pieces[4] == "assets" &&
            pieces[5].toLongOrNull()?.let { it > 0L } == true
    } == true

    fun isDownloadHop(value: String): Boolean = isReleaseAssetUrl(value) || secureUri(value)?.let {
        it.host.lowercase() in assetHosts && it.fragment == null
    } == true

    private fun secureUri(value: String): URI? = runCatching { URI(value) }.getOrNull()?.takeIf {
        it.scheme.equals("https", ignoreCase = true) &&
            !it.host.isNullOrBlank() &&
            it.rawUserInfo == null &&
            it.port in setOf(-1, 443)
    }
}
