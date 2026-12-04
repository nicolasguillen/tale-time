package com.nicolasguillen.taletime.platform

/** The privacy policy, on the app's website: the subscription sheet links to it, as both stores ask. */
const val PRIVACY_POLICY_URL = "https://tale-time-b537d.web.app/privacy"

/**
 * The terms the subscription is sold under, which the subscription sheet links to: Apple's standard licence agreement
 * on iOS (App Review Guideline 3.1.2 asks for it), none on Android, where Google Play's own terms apply.
 */
expect val termsOfUseUrl: String?
