package com.prayd.app

import android.app.Activity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.google.android.gms.ads.MobileAds
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform

/** Google UMP consent. The ad SDK is started, and ads requested, only when UMP allows it. */
object Consent {
    var adsReady by mutableStateOf(false)
        private set
    var privacyOptionsRequired by mutableStateOf(false)
        private set
    private var initialized = false

    fun gather(activity: Activity) {
        val info = UserMessagingPlatform.getConsentInformation(activity)
        info.requestConsentInfoUpdate(
            activity, ConsentRequestParameters.Builder().build(),
            {
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { update(activity, info) }
            },
            { update(activity, info) },   // offline etc: fall back to the last saved choice
        )
        update(activity, info)            // consent saved from an earlier launch
    }

    fun showPrivacyOptions(activity: Activity) {
        UserMessagingPlatform.showPrivacyOptionsForm(activity) {
            update(activity, UserMessagingPlatform.getConsentInformation(activity))
        }
    }

    private fun update(activity: Activity, info: ConsentInformation) {
        privacyOptionsRequired = info.privacyOptionsRequirementStatus ==
            ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
        val allowed = info.canRequestAds()
        if (allowed && !initialized) {
            initialized = true
            MobileAds.initialize(activity.applicationContext)
        }
        adsReady = allowed
    }
}
