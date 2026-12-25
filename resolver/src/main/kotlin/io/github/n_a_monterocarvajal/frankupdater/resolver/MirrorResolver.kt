/* SPDX-License-Identifier: GPL-3.0-or-later */
package io.github.n_a_monterocarvajal.frankupdater.resolver

import io.github.n_a_monterocarvajal.frankupdater.compatibility.VersionCatalog
import io.github.n_a_monterocarvajal.frankupdater.model.GenericDeviceProfile
import io.github.n_a_monterocarvajal.frankupdater.model.PackageType
import io.github.n_a_monterocarvajal.frankupdater.model.Source
import io.github.n_a_monterocarvajal.frankupdater.sources.MirrorParser
import io.github.n_a_monterocarvajal.frankupdater.sources.MirrorVariant
import io.github.n_a_monterocarvajal.frankupdater.sources.WebSourceClient
import io.github.n_a_monterocarvajal.frankupdater.sources.androidSdkFromLabel
import io.github.n_a_monterocarvajal.frankupdater.sources.catalogEntry
import io.github.n_a_monterocarvajal.frankupdater.sources.sourceUrl
import java.io.IOException
import java.util.concurrent.TimeUnit
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request

/** [abis] in the device's order of preference. */
internal data class Device(val sdk: Int, val abis: List<String>, val densityDpi: Int)

internal class NoCompatibleVariant : Exception()

private const val MORPHE_HOST = "api.morphe.software"

/** First APKMirror or Morphe address in shared text; browsers may put the page title before it. */
internal fun supportedLink(text: String): String? = Regex("https://[^\\s<>\"]+").findAll(text)
    .firstNotNullOfOrNull { match -> match.value.toHttpUrlOrNull()?.takeIf { isMorphe(it) || isMirror(it) }?.toString() }

private fun isMorphe(url: HttpUrl) = url.isHttps && url.host == MORPHE_HOST && url.encodedPath.startsWith("/v2/web-search")
private fun isMirror(url: HttpUrl) = runCatching { sourceUrl(url.toString(), Source.ApkMirror) }.isSuccess

/** Release, variant or download page -> direct file address, always of the version the link names. */
internal class MirrorResolver(private val http: OkHttpClient, private val device: Device) {
    private val client = WebSourceClient(http)

    /** The address for the browser: the file, or the page itself when the link names no version. */
    fun resolve(link: String): String {
        val url = link.toHttpUrl()
        if (!isMorphe(url)) return fromMirror(link)
        val target = morpheTarget(url)
        return if (isMirror(target)) fromMirror(target.toString()) else target.toString()
    }

    /** Where Morphe redirects; the destination itself is not requested. */
    private fun morpheTarget(url: HttpUrl): HttpUrl {
        val noRedirects = http.newBuilder().followRedirects(false).followSslRedirects(false)
            .callTimeout(30, TimeUnit.SECONDS).build()
        var current = url
        repeat(4) {
            if (current.host != MORPHE_HOST) return current
            current = noRedirects.newCall(Request.Builder().url(current).build()).execute().use { response ->
                response.header("Location")?.let(current::resolve)?.takeIf { it.isHttps }
                    ?: throw IOException("Morphe no redirige a ninguna página.")
            }
        }
        if (current.host != MORPHE_HOST) return current
        throw IOException("Demasiadas redirecciones.")
    }

    private fun fromMirror(link: String): String {
        val url = sourceUrl(link, Source.ApkMirror).newBuilder().fragment(null).build()
        if (url.encodedPath.endsWith("/download.php")) return direct(url.toString())
        // /apk/<developer>/<app>/<release>/<variant>/download/
        val path = url.pathSegments.filter(String::isNotEmpty)
        require(path.firstOrNull() == "apk")
        return when (path.size) {
            // An app page names no version, and patches depend on it: the user picks one in the browser.
            3 -> url.toString()
            4 -> fromRelease(url.toString())
            5 -> fromVariant(url.toString())
            6 -> fromDownloadPage(url.toString())
            else -> throw IllegalArgumentException("Página de APKMirror no reconocida.")
        }
    }

    private fun page(url: String) = client.text(url, Source.ApkMirror)

    private fun fromRelease(url: String): String = fromVariant(
        (bestVariant(MirrorParser.variants(page(url), url), device) ?: throw NoCompatibleVariant()).url)

    private fun fromVariant(url: String): String = fromDownloadPage(MirrorParser.downloadPage(page(url), url))

    private fun fromDownloadPage(url: String): String = direct(MirrorParser.downloadUrl(page(url), url))

    /** The signed CDN address needs no cookies. If the CDN changes, the browser can still follow the redirect itself. */
    private fun direct(url: String): String = runCatching { client.resolve(url, Source.ApkMirror) }.getOrDefault(url)
}

/**
 * FrankUpdater's catalog decides which variants are compatible. Among those: the device's preferred ABI, a matching
 * density, the highest minimum Android, a plain APK over a bundle and the highest version code.
 */
internal fun bestVariant(variants: List<MirrorVariant>, device: Device): MirrorVariant? =
    variants.filter { isCompatible(it, device) }
        .minWithOrNull(compareBy<MirrorVariant> { abiRank(it, device) }
            .thenBy { !matchesDensity(it.density, device.densityDpi) }
            .thenByDescending { androidSdkFromLabel(it.minimumAndroid) ?: 0 }
            .thenBy { it.type != PackageType.MonolithicApk }
            .thenByDescending { it.versionCode ?: 0 })

private fun isCompatible(variant: MirrorVariant, device: Device): Boolean {
    // The catalog needs a package and a version code; neither affects compatibility.
    val entry = variant.copy(versionCode = variant.versionCode ?: 1).catalogEntry("unknown.app") ?: return false
    val profile = GenericDeviceProfile(device.sdk, null, device.abis, device.densityDpi, emptyList(), emptySet())
    return VersionCatalog().select("unknown.app", listOf(entry), profile).assessments.single().incompatibilities.isEmpty()
}

/** Position in the device's ABI list; universal packages come after all of them. */
private fun abiRank(variant: MirrorVariant, device: Device): Int {
    val abis = variant.architecture.split('+', ',').map(String::trim)
    return device.abis.indexOfFirst { it in abis }.takeIf { it >= 0 } ?: device.abis.size
}

private fun matchesDensity(label: String, dpi: Int): Boolean {
    val values = Regex("\\d+").findAll(label).mapNotNull { it.value.toIntOrNull() }.toList()
    return when {
        values.isEmpty() -> true // nodpi
        '-' in label && values.size == 2 -> dpi in values[0]..values[1]
        else -> dpi in values
    }
}
