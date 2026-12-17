package com.juniverse.gap.ads

import android.app.Activity
import android.content.Context
import android.os.SystemClock
import android.util.Log
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import com.juniverse.gap.BuildConfig
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * AdMob with prior consent (UMP/GDPR). Banners are only shown when [adsEnabled] is true;
 * the interstitial is frequency-capped so it is not intrusive.
 *
 * @param context the context used to initialize the ads SDK
 *
 * @author Java Universe
 */
class AdManager(private val context: Context) {
    private val started = AtomicBoolean(false)
    private val consentRequested = AtomicBoolean(false)
    private val _privacyOptionsRequired = MutableStateFlow(false)

    /** True when the user must be able to review or change the consent (shows the "Privacy options" entry). */
    val privacyOptionsRequired: StateFlow<Boolean> = _privacyOptionsRequired.asStateFlow()
    private val _adsEnabled = MutableStateFlow(false)
    val adsEnabled: StateFlow<Boolean> = _adsEnabled.asStateFlow()

    private var interstitial: InterstitialAd? = null
    private var loading = false
    private var completedOperations = 0
    private var lastShownAt = 0L

    /**
     * Asks for consent (if needed) and starts the ads SDK. Call it from the Activity.
     *
     * @param activity the activity that shows the consent form
     */
    fun start(activity: Activity) {
        if (!consentRequested.compareAndSet(false, true)) return
        val info = UserMessagingPlatform.getConsentInformation(activity)
        info.requestConsentInfoUpdate(
            activity,
            ConsentRequestParameters.Builder().build(),
            {
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { error ->
                    if (error != null) Log.w(TAG, "Consent: ${error.message}")
                    refreshPrivacyOptions(info)
                    if (info.canRequestAds()) initializeAds()
                }
            },
            { error ->
                Log.w(TAG, "Consent: ${error.message}")
                if (info.canRequestAds()) initializeAds()
            },
        )
        refreshPrivacyOptions(info)
        if (info.canRequestAds()) initializeAds()
    }

    /**
     * Shows the form where the user reviews or changes the consent.
     *
     * @param activity the activity that shows the form
     */
    fun showPrivacyOptions(activity: Activity) {
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { error ->
            if (error != null) Log.w(TAG, "Privacy options: ${error.message}")
            val info = UserMessagingPlatform.getConsentInformation(activity)
            refreshPrivacyOptions(info)
            if (info.canRequestAds()) initializeAds()
        }
    }

    /**
     * Updates whether the "Privacy options" entry must be shown.
     *
     * @param info the consent information
     */
    private fun refreshPrivacyOptions(info: ConsentInformation) {
        _privacyOptionsRequired.value =
            info.privacyOptionsRequirementStatus == ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
    }

    /** Initializes the ads SDK once and loads the first interstitial. */
    private fun initializeAds() {
        if (!started.compareAndSet(false, true)) return
        MobileAds.initialize(context) {
            _adsEnabled.value = true
            loadInterstitial()
        }
    }

    /** Loads an interstitial if none is loaded or loading. */
    private fun loadInterstitial() {
        if (loading || interstitial != null || !_adsEnabled.value) return
        loading = true
        InterstitialAd.load(
            context,
            BuildConfig.ADMOB_INTERSTITIAL_ID,
            AdRequest.Builder().build(),
            object : InterstitialAdLoadCallback() {
                /**
                 * Keeps the loaded interstitial.
                 *
                 * @param ad the loaded ad
                 */
                override fun onAdLoaded(ad: InterstitialAd) {
                    interstitial = ad
                    loading = false
                }

                /**
                 * Discards the failed load so it can be retried later.
                 *
                 * @param error the load error
                 */
                override fun onAdFailedToLoad(error: LoadAdError) {
                    interstitial = null
                    loading = false
                }
            },
        )
    }

    /**
     * Called after a successful operation: shows an interstitial every 2 operations and at least 90 s apart.
     *
     * @param activity the activity that shows the ad
     */
    fun onOperationCompleted(activity: Activity) {
        completedOperations++
        val now = SystemClock.elapsedRealtime()
        val ad = interstitial
        if (ad == null) {
            loadInterstitial()
            return
        }
        if (completedOperations % OPERATIONS_PER_INTERSTITIAL != 0 || now - lastShownAt < MIN_INTERVAL_MS) return

        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            /** Loads the next interstitial once the current one is closed. */
            override fun onAdDismissedFullScreenContent() {
                interstitial = null
                loadInterstitial()
            }

            /**
             * Loads a new interstitial when showing the current one failed.
             *
             * @param error the show error
             */
            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                interstitial = null
                loadInterstitial()
            }
        }
        lastShownAt = now
        ad.show(activity)
    }

    private companion object {
        const val TAG = "AdManager"
        const val OPERATIONS_PER_INTERSTITIAL = 2
        const val MIN_INTERVAL_MS = 90_000L
    }
}
