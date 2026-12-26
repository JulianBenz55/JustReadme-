package com.aryan.reader.shared

const val VELLUM_POLICY_BASE_URL = "https://julianbenz55.github.io/Vellumpage"

enum class SharedLegalProfile {
    STANDARD,
    OSS
}

data class SharedLegalLinks(
    val privacyPolicyUrl: String,
    val termsUrl: String,
    val licensesUrl: String
)

/** Both editions are covered by the same pages of the project website. */
fun sharedLegalLinksForProfile(@Suppress("UNUSED_PARAMETER") profile: SharedLegalProfile): SharedLegalLinks =
    SharedLegalLinks(
        privacyPolicyUrl = "$VELLUM_POLICY_BASE_URL/privacy.html",
        termsUrl = "$VELLUM_POLICY_BASE_URL/terms.html",
        licensesUrl = "$VELLUM_POLICY_BASE_URL/licenses.html"
    )
