/* SPDX-License-Identifier: GPL-3.0-only
 * Copyright 2026 Morphe. Adapted from AppLinksStatusTest at ad23db98208b8bd650a051ed70295890b5d660eb.
 */
package io.github.n_a_monterocarvajal.frankupdater.resolver

import org.junit.Assert.*
import org.junit.Test

class AppLinksStatusTest {
    private val domains = listOf("api.morphe.software", "apkmirror.com", "www.apkmirror.com")

    @Test fun `only a full selection is configured`() {
        assertTrue(AppLinksStatus(domains, emptyList()).isFullyConfigured)
        assertFalse(AppLinksStatus(domains, domains.take(1)).isFullyConfigured)
        assertFalse(AppLinksStatus(domains, domains).isFullyConfigured)
        assertFalse(AppLinksStatus(emptyList(), emptyList()).isFullyConfigured)
    }
}
