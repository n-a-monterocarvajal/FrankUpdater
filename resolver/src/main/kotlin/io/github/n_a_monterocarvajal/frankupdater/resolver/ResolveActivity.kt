/* SPDX-License-Identifier: GPL-3.0-or-later */
package io.github.n_a_monterocarvajal.frankupdater.resolver

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import kotlin.concurrent.thread
import okhttp3.OkHttpClient

/** Invisible: takes a shared or opened APKMirror link, resolves it and hands the direct address to Chrome. */
class ResolveActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val text = if (intent.action == Intent.ACTION_SEND) intent.getStringExtra(Intent.EXTRA_TEXT) else intent.dataString
        val link = supportedLink(text.orEmpty())
        if (link == null) {
            toast(R.string.not_apkmirror)
            finish()
            return
        }
        toast(R.string.resolving)
        val device = Device(Build.VERSION.SDK_INT, Build.SUPPORTED_ABIS.toList(), resources.configuration.densityDpi)
        thread(name = "resolve") {
            val result = runCatching { MirrorResolver(OkHttpClient(), device).resolve(link) }
            runOnUiThread {
                // Back cancels.
                if (isFinishing || isDestroyed) return@runOnUiThread
                result.exceptionOrNull()?.let {
                    // The class only: messages could carry a signed address.
                    Log.w("Resolver", "Failed: ${it.javaClass.simpleName}")
                    toast(if (it is NoCompatibleVariant) R.string.no_variant else R.string.failed)
                }
                openInBrowser(result.getOrDefault(link))
                finish()
            }
        }
    }

    /** Always names a browser: an implicit intent for an APKMirror page could come back to this activity. */
    private fun openInBrowser(url: String) {
        val uri = Uri.parse(url)
        val chrome = Intent(Intent.ACTION_VIEW, uri).addCategory(Intent.CATEGORY_BROWSABLE).setPackage("com.android.chrome")
        val other = Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_BROWSER).setData(uri)
        for (target in listOf(chrome, other)) {
            try {
                startActivity(target.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                return
            } catch (_: ActivityNotFoundException) {
                // Chrome missing or disabled: try the default browser.
            }
        }
        toast(R.string.no_browser)
    }

    private fun toast(message: Int) = Toast.makeText(this, message, Toast.LENGTH_LONG).show()
}
