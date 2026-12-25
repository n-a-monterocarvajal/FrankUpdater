package io.github.n_a_monterocarvajal.frankupdater.resolver

import io.github.n_a_monterocarvajal.frankupdater.model.PackageType
import io.github.n_a_monterocarvajal.frankupdater.sources.MirrorVariant
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test

class MirrorResolverTest {
    private val device = Device(34, listOf("arm64-v8a", "armeabi-v7a", "armeabi"), 420)
    private val site = "https://www.apkmirror.com"
    private val morphe = "api.morphe.software"
    private val app = "$site/apk/dev/app/"
    private val cdn = "https://eb5e7388c3df147b74dd2379b7cf8323.r2.cloudflarestorage.com/app.apk?X-Amz-Signature=a%2Fb"

    private fun variant(name: String, abi: String = "arm64-v8a", android: String = "Android 8.0+", dpi: String = "nodpi",
        type: PackageType = PackageType.MonolithicApk) = MirrorVariant(name, abi, android, dpi, app, type, 1)

    private fun best(vararg variants: MirrorVariant) = bestVariant(variants.toList(), device)?.name

    @Test fun `link is found in shared text and other hosts are refused`() {
        assertEquals("${app}app-2-release/", supportedLink("App 2 - APKMirror\n${app}app-2-release/"))
        assertNull(supportedLink("https://apkmirror.com.evil.invalid/apk/dev/app/"))
        assertNull(supportedLink("sin enlace"))
    }

    @Test fun `variant choice follows type, ABI, density and Android`() {
        assertEquals("apk", best(variant("bundle", type = PackageType.Apkm), variant("apk", "universal")))
        assertEquals("arm64", best(variant("universal", "universal"), variant("arm", "armeabi-v7a"), variant("arm64")))
        assertEquals("range", best(variant("other", dpi = "240dpi"), variant("range", dpi = "120-640dpi")))
        assertEquals("newer", best(variant("older"), variant("newer", android = "Android 12+"), variant("future", android = "Android 16+")))
        assertNull(best(variant("x86", "x86_64"), variant("future", android = "Android 16+")))
    }

    @Test fun `every kind of page ends in the signed address`() {
        for (link in listOf(app, "${app}app-2-release/", "${app}app-2-release/#downloads", "${app}app-2-release/v-download/",
            "${app}app-2-release/v-download/download/?key=k", "$site/wp-content/download.php?id=1&key=k")) {
            assertEquals(link, cdn, resolver(cdn).resolve(link))
        }
    }

    @Test fun `an unknown CDN leaves the redirect to the browser`() {
        assertEquals("$site/wp-content/download.php?id=1&key=k", resolver("https://new-cdn.invalid/a.apk").resolve("${app}app-2-release/"))
    }

    @Test fun `a Morphe link ends in the file or in its web search`() {
        assertNotNull(supportedLink("https://$morphe/v2/web-search/app:1:arm64-v8a"))
        assertEquals(cdn, resolver(cdn).resolve("https://$morphe/v2/web-search/app:1:arm64-v8a"))
        assertEquals("https://google.com/search?q=app", resolver(cdn).resolve("https://$morphe/v2/web-search/other:1:arm64-v8a"))
    }

    @Test fun `pages that are not an app are refused`() {
        assertThrows(IllegalArgumentException::class.java) { resolver(cdn).resolve("$site/faq/") }
    }

    private fun resolver(location: String) = MirrorResolver(OkHttpClient.Builder().addInterceptor { chain ->
        val request = chain.request()
        val path = request.url.encodedPath
        val target = when {
            path.endsWith("download.php") -> location
            path.endsWith("/web-search/app:1:arm64-v8a") -> "/v2/web-search-fallback/app:1:arm64-v8a"
            path.endsWith("/web-search-fallback/app:1:arm64-v8a") -> "${app}app-2-release/v-download/"
            request.url.host == morphe -> "https://google.com/search?q=app"
            else -> null
        }
        val body = when {
            path.endsWith("/download/") -> """<div class="card-with-tabs"><a href="/wp-content/download.php?id=1&amp;key=k">here</a></div>"""
            path.endsWith("/v-download/") -> """<a class="downloadButton" href="/apk/dev/app/app-2-release/v-download/download/?key=k">Download</a>"""
            path.endsWith("/app-2-release/") -> """<div class="variants-table"><div>
                <div class="table-cell"><a href="/apk/dev/app/app-2-release/v-download/">2.0</a><span>APK</span></div>
                <div class="table-cell">universal</div><div class="table-cell">Android 8.0+</div><div class="table-cell">nodpi</div></div></div>"""
            path == "/apk/dev/app/" -> """<div class="listWidget"><a name="all_versions"></a>
                <div class="table-cell"><a href="/apk/dev/app/app-3-beta-release/">App 3 beta</a></div>
                <div class="table-cell"><a href="/apk/dev/app/app-2-release/">App 2</a></div></div>"""
            else -> ""
        }
        Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(if (target != null) 302 else 200).message("fixture")
            .apply { if (target != null) header("Location", target) }.body(body.toResponseBody()).build()
    }.build(), device)

    /** Explicit opt-in only; ordinary builds never contact APKMirror. */
    @Test fun `live release page ends in the signed address`() {
        assumeTrue(System.getenv("FRANK_LIVE_WEB") == "1")
        for (link in listOf("$site/apk/fossify/fossify-calculator/", "$site/apk/mozilla/firefox/",
            "https://$morphe/v2/web-search/com.google.android.youtube:any:arm64-v8a")) {
            val url = MirrorResolver(OkHttpClient(), device).resolve(link)
            println("Live: ${url.substringBefore('?')}")
            assertTrue(url.substringBefore('?').endsWith(".apk") || url.substringBefore('?').endsWith(".apkm"))
        }
    }
}
