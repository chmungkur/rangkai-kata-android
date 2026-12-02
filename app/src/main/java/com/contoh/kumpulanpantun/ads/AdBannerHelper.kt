package com.contoh.kumpulanpantun.ads

import android.view.View
import android.widget.FrameLayout
import androidx.appcompat.app.AppCompatActivity
import com.contoh.kumpulanpantun.R
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import java.util.concurrent.atomic.AtomicBoolean

class AdBannerHelper(
    private val activity: AppCompatActivity,
    private val container: FrameLayout
) {

    private var adView: AdView? = null
    private var isDestroyed = false
    private val isMobileAdsInitializeCalled = AtomicBoolean(false)
    private var consentInformation: ConsentInformation? = null

    // Ubah menjadi true untuk mengaktifkan kembali Banner Ads.
    private val isBannerTemporarilyDisabled = false

    fun initializeAndLoadBanner(
        onPrivacyStatusUpdated: (() -> Unit)? = null,
        onAdsReady: (() -> Unit)? = null
    ) {
        container.visibility = View.GONE

        try {
            val consentInfo = UserMessagingPlatform.getConsentInformation(activity)
            consentInformation = consentInfo

            val params = ConsentRequestParameters.Builder().build()

            consentInfo.requestConsentInfoUpdate(
                activity,
                params,
                {
                    if (isDestroyed || activity.isFinishing || activity.isDestroyed) return@requestConsentInfoUpdate
                    UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) {
                        if (isDestroyed || activity.isFinishing || activity.isDestroyed) return@loadAndShowConsentFormIfRequired
                        onPrivacyStatusUpdated?.invoke()
                        if (consentInfo.canRequestAds()) {
                            initializeMobileAdsSdk(onAdsReady)
                        }
                    }
                },
                {
                    if (!isDestroyed && !activity.isFinishing && !activity.isDestroyed) {
                        onPrivacyStatusUpdated?.invoke()
                        if (consentInfo.canRequestAds()) {
                            initializeMobileAdsSdk(onAdsReady)
                        }
                    }
                }
            )

            if (consentInfo.canRequestAds()) {
                initializeMobileAdsSdk(onAdsReady)
            }
        } catch (_: Exception) {
            container.visibility = View.GONE
        }
    }

    fun isPrivacyOptionsRequired(): Boolean {
        return consentInformation?.privacyOptionsRequirementStatus ==
            ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
    }

    fun showPrivacyOptionsForm(onDismissed: () -> Unit = {}) {
        UserMessagingPlatform.showPrivacyOptionsForm(activity) {
            onDismissed()
        }
    }

    private fun initializeMobileAdsSdk(onAdsReady: (() -> Unit)?) {
        if (isMobileAdsInitializeCalled.getAndSet(true)) {
            return
        }

        Thread {
            try {
                MobileAds.initialize(activity.applicationContext) {
                    if (!isDestroyed && !activity.isFinishing && !activity.isDestroyed) {
                        activity.runOnUiThread {
                            loadAdaptiveBanner()
                            onAdsReady?.invoke()
                        }
                    }
                }
            } catch (_: Exception) {
            }
        }.start()
    }

    private fun loadAdaptiveBanner() {
        if (isBannerTemporarilyDisabled) {
            container.removeAllViews()
            container.visibility = View.GONE
            return
        }

        if (isDestroyed || activity.isFinishing || activity.isDestroyed) return

        container.post {
            if (isDestroyed || activity.isFinishing || activity.isDestroyed) return@post

            try {
                // TEMPAT PENGGANTIAN BANNER AD UNIT ID (diambil dari res/values/strings.xml)
                val bannerUnitId = activity.getString(R.string.admob_banner_unit_id)

                val bannerView = AdView(activity).apply {
                    adUnitId = bannerUnitId
                    setAdSize(calculateAdaptiveAdSize())
                    adListener = object : AdListener() {
                        override fun onAdLoaded() {
                            if (!isDestroyed) {
                                container.visibility = View.VISIBLE
                            }
                        }

                        override fun onAdFailedToLoad(error: LoadAdError) {
                            container.visibility = View.GONE
                        }
                    }
                }

                container.removeAllViews()
                container.addView(bannerView)
                adView = bannerView

                val adRequest = AdRequest.Builder().build()
                bannerView.loadAd(adRequest)
            } catch (_: Exception) {
                container.visibility = View.GONE
            }
        }
    }

    private fun calculateAdaptiveAdSize(): AdSize {
        val displayMetrics = activity.resources.displayMetrics
        val adWidthPixels = if (container.width > 0) {
            container.width.toFloat()
        } else {
            displayMetrics.widthPixels.toFloat()
        }
        val density = displayMetrics.density
        val adWidthDp = (adWidthPixels / density).toInt().coerceAtLeast(320)
        return AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(activity, adWidthDp)
    }

    fun pause() {
        adView?.pause()
    }

    fun resume() {
        adView?.resume()
    }

    fun destroy() {
        isDestroyed = true
        adView?.destroy()
        adView = null
    }
}
