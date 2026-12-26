package com.aryan.reader.shared

import kotlin.test.Test
import kotlin.test.assertEquals

class SharedLegalLinksTest {
    @Test
    fun `legal pages live on the project website`() {
        SharedLegalProfile.entries.forEach { profile ->
            val links = sharedLegalLinksForProfile(profile)

            assertEquals("$VELLUM_POLICY_BASE_URL/privacy.html", links.privacyPolicyUrl)
            assertEquals("$VELLUM_POLICY_BASE_URL/terms.html", links.termsUrl)
            assertEquals("$VELLUM_POLICY_BASE_URL/licenses.html", links.licensesUrl)
        }
    }
}
