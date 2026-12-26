package com.aryan.reader

import org.junit.Assert.assertTrue
import org.junit.Test

class AndroidLegalLinksTest {
    @Test
    fun `every android flavor uses the project website`() {
        listOf("oss", "pro").forEach { flavor ->
            val links = legalLinksForAndroidFlavor(flavor)

            assertTrue(links.privacyPolicyUrl.endsWith("/privacy.html"))
            assertTrue(links.termsUrl.endsWith("/terms.html"))
        }
    }
}
