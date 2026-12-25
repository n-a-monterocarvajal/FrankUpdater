/* SPDX-License-Identifier: GPL-3.0-only
 * Copyright 2026 Morphe. https://github.com/MorpheApp/morphe-manager
 * Adapted from AppLinksManager and SystemSettings at ad23db98208b8bd650a051ed70295890b5d660eb: read-only
 * and for this app's own links; Android's settings make the change. See docs/upstreams/resolver-app-links.md.
 */
package io.github.n_a_monterocarvajal.frankupdater.resolver

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.verify.domain.DomainVerificationManager
import android.content.pm.verify.domain.DomainVerificationUserState
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings

/** The links this app declares; [unhandledDomains] open in the browser. */
internal data class AppLinksStatus(val domains: List<String>, val unhandledDomains: List<String>) {
    val isFullyConfigured: Boolean get() = domains.isNotEmpty() && unhandledDomains.isEmpty()
}

internal object AppLinks {
    /** Null before Android 12, which asks the user on the first link instead of keeping a selection. */
    fun status(context: Context): AppLinksStatus? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
        val state = runCatching {
            context.getSystemService(DomainVerificationManager::class.java)?.getDomainVerificationUserState(context.packageName)
        }.getOrNull() ?: return null
        val hosts = state.hostToStateMap
        val domains = hosts.keys.sorted()
        return AppLinksStatus(domains, if (state.isLinkHandlingAllowed) {
            domains.filter { hosts[it] == DomainVerificationUserState.DOMAIN_STATE_NONE }
        } else domains)
    }

    /** Android's "Open by default" screen of this app, or its app info where that screen is missing. */
    fun openSettings(context: Context): Boolean {
        val uri = Uri.fromParts("package", context.packageName, null)
        // One UI 4 reads the fragment arguments without a null check and crashes when there are none.
        val arguments = Bundle().apply { putString("package", context.packageName) }
        return (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && context.tryStart(
            Intent(Settings.ACTION_APP_OPEN_BY_DEFAULT_SETTINGS, uri).putExtra(":settings:show_fragment_args", arguments))) ||
            context.tryStart(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, uri))
    }

    private fun Context.tryStart(intent: Intent): Boolean = try {
        startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    }
}
