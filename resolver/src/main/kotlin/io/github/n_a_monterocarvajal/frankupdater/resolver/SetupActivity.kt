/* SPDX-License-Identifier: GPL-3.0-or-later */
package io.github.n_a_monterocarvajal.frankupdater.resolver

import android.app.Activity
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.TextView
import android.widget.Toast

/** Shows whether the links open in this app and leads to the Android screen that changes it. */
class SetupActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.setup)
        findViewById<View>(R.id.settings).setOnClickListener {
            if (!AppLinks.openSettings(this)) Toast.makeText(this, R.string.no_settings, Toast.LENGTH_LONG).show()
        }
    }

    /** Also runs on the way back from settings. */
    override fun onResume() {
        super.onResume()
        val status = AppLinks.status(this)
        val ready = status?.isFullyConfigured == true
        findViewById<TextView>(R.id.status).setText(when {
            status == null -> R.string.links_unknown
            ready -> R.string.links_ready
            else -> R.string.links_pending
        })
        findViewById<TextView>(R.id.domains).apply {
            visibility = if (status == null) View.GONE else View.VISIBLE
            text = status?.run { domains.joinToString("\n") { (if (it in unhandledDomains) "✗  " else "✓  ") + it } }
        }
        findViewById<TextView>(R.id.help).setText(when {
            status == null -> R.string.help_legacy
            ready -> R.string.help_ready
            else -> R.string.help_settings
        })
        findViewById<Button>(R.id.settings).setText(if (status == null || ready) R.string.open_settings else R.string.fix_links)
    }
}
