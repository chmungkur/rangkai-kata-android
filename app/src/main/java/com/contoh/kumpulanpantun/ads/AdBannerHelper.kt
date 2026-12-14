package com.contoh.kumpulanpantun.ads

import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.WindowInsets
import android.widget.FrameLayout
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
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
import java.lang.ref.WeakReference
import java.util.concurrent.atomic.AtomicBoolean

class AdBannerHelper(
    private val activity: AppCompatActivity,
    private val container: FrameLayout,
    private val onBannerVisibilityChanged: ((Boolean) -> Unit)? = null
) {

    private var adView: AdView? = null
    @Volatile
    private var isDestroyed = false
    @Volatile
    private var isResumed = false
    private val isMobileAdsInitializeCalled = AtomicBoolean(false)
    private var consentInformation: ConsentInformation? = null

    private val refreshHandler = Handler(Looper.getMainLooper())
    private val refreshRunnable = Runnable {
        performScheduledRefresh()
    }

    // Ubah menjadi true untuk menonaktifkan sementara Banner Ads.
    private val isBannerTemporarilyDisabled = false

    fun initializeAndLoadBanner(
        onPrivacyStatusUpdated: (() -> Unit)? = null,
        onAdsReady: (() -> Unit)? = null
    ) {
        setBannerContainerVisible(false)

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
            setBannerContainerVisible(false)
        }
    }

    fun isPrivacyOptionsRequired(): Boolean {
        return consentInformation?.privacyOptionsRequirementStatus ==
            ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
    }

    fun showPrivacyOptionsForm(onDismissed: () -> Unit = {}) {
        if (isDestroyed || activity.isFinishing || activity.isDestroyed) return
        UserMessagingPlatform.showPrivacyOptionsForm(activity) {
            if (!isDestroyed && !activity.isFinishing && !activity.isDestroyed) {
                onDismissed()
            }
        }
    }

    private fun initializeMobileAdsSdk(onAdsReady: (() -> Unit)?) {
        if (isMobileAdsInitializeCalled.getAndSet(true)) {
            return
        }

        val appContext = activity.applicationContext
        val activityRef = WeakReference(activity)

        Thread {
            try {
                MobileAds.initialize(appContext) {
                    val host = activityRef.get() ?: return@initialize
                    if (!isDestroyed && !host.isFinishing && !host.isDestroyed) {
                        host.runOnUiThread {
                            if (!isDestroyed && !host.isFinishing && !host.isDestroyed) {
                                loadAdaptiveBanner()
                                onAdsReady?.invoke()
                            }
                        }
                    }
                }
            } catch (_: Exception) {
                isMobileAdsInitializeCalled.set(false)
            }
        }.start()
    }

    private fun loadAdaptiveBanner() {
        if (isBannerTemporarilyDisabled) {
            cancelScheduledRefresh()
            container.removeAllViews()
            setBannerContainerVisible(false)
            return
        }

        if (isDestroyed || activity.isFinishing || activity.isDestroyed) return

        container.post {
            if (isDestroyed || activity.isFinishing || activity.isDestroyed) return@post

            try {
                val bannerUnitId = activity.getString(R.string.admob_banner_unit_id)

                val bannerView = AdView(activity).apply {
                    adUnitId = bannerUnitId
                    setAdSize(calculateAdaptiveAdSize())
                    adListener = object : AdListener() {
                        override fun onAdLoaded() {
                            if (!isDestroyed) {
                                setBannerContainerVisible(true)
                                scheduleNextRefreshIfActive()
                            }
                        }

                        override fun onAdFailedToLoad(error: LoadAdError) {
                            if (!isDestroyed) {
                                setBannerContainerVisible(false)
                                scheduleNextRefreshIfActive()
                            }
                        }
                    }
                }

                adView?.destroy()
                container.removeAllViews()
                container.addView(bannerView)
                adView = bannerView

                bannerView.loadAd(AdRequest.Builder().build())
            } catch (_: Exception) {
                setBannerContainerVisible(false)
            }
        }
    }

    private fun scheduleNextRefreshIfActive() {
        cancelScheduledRefresh()
        if (isDestroyed || isBannerTemporarilyDisabled || !isResumed) return
        if (!activity.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return
        refreshHandler.postDelayed(refreshRunnable, BANNER_REFRESH_INTERVAL_MS)
    }

    private fun performScheduledRefresh() {
        if (isDestroyed || isBannerTemporarilyDisabled || !isResumed) return
        if (activity.isFinishing || activity.isDestroyed) return
        if (!activity.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return

        val activeBanner = adView ?: return
        if (!container.isAttachedToWindow) {
            scheduleNextRefreshIfActive()
            return
        }

        try {
            activeBanner.loadAd(AdRequest.Builder().build())
        } catch (_: Exception) {
            scheduleNextRefreshIfActive()
        }
    }

    private fun cancelScheduledRefresh() {
        refreshHandler.removeCallbacks(refreshRunnable)
    }

    private fun setBannerContainerVisible(visible: Boolean) {
        val targetVisibility = if (visible) View.VISIBLE else View.GONE
        if (container.visibility != targetVisibility) {
            container.visibility = targetVisibility
            onBannerVisibilityChanged?.invoke(visible)
        }
    }

    private fun calculateAdaptiveAdSize(): AdSize {
        val density = activity.resources.displayMetrics.density.coerceAtLeast(1f)
        val adWidthPixels = if (container.width > 0) {
            container.width.toFloat()
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val windowMetrics = activity.windowManager.currentWindowMetrics
            val insets = windowMetrics.windowInsets.getInsetsIgnoringVisibility(
                WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()
            )
            (windowMetrics.bounds.width() - insets.left - insets.right).toFloat()
        } else {
            activity.resources.displayMetrics.widthPixels.toFloat()
        }
        val adWidthDp = (adWidthPixels / density).toInt().coerceAtLeast(320)
        return AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(activity, adWidthDp)
    }

    fun pause() {
        isResumed = false
        cancelScheduledRefresh()
        adView?.pause()
    }

    fun resume() {
        isResumed = true
        adView?.resume()
        if (adView != null) {
            scheduleNextRefreshIfActive()
        }
    }

    fun destroy() {
        isDestroyed = true
        isResumed = false
        cancelScheduledRefresh()
        adView?.destroy()
        adView = null
        container.removeAllViews()
    }

    companion object {
        private const val BANNER_REFRESH_INTERVAL_MS = 60_000L
    }
}
