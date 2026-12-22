package com.daybreak.alarm.ads

import android.app.Activity
import android.content.Context
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import java.util.concurrent.atomic.AtomicBoolean

/**
 * AdMob + Google's consent tool (UMP). The ids below are Google's public TEST ids.
 * Replace them with your own ad units before you publish.
 */
object Ads {
    const val BANNER_ID = "ca-app-pub-3940256099942544/9214589741"
    private const val REWARDED_ID = "ca-app-pub-3940256099942544/5224354917"

    private val started = AtomicBoolean(false)

    fun canRequestAds(ctx: Context): Boolean =
        com.daybreak.alarm.Graph.isUnlocked(ctx) &&
            runCatching { UserMessagingPlatform.getConsentInformation(ctx).canRequestAds() }.getOrDefault(false)

    /** Call once from the main activity: asks for consent where the law requires it, then starts ads. */
    fun gatherConsentAndInit(activity: Activity) {
        val info = UserMessagingPlatform.getConsentInformation(activity)
        val params = ConsentRequestParameters.Builder().build()
        info.requestConsentInfoUpdate(
            activity,
            params,
            {
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { _ ->
                    if (info.canRequestAds()) initSdk(activity)
                }
            },
            { _ -> if (info.canRequestAds()) initSdk(activity) },
        )
        if (info.canRequestAds()) initSdk(activity)
    }

    private fun initSdk(ctx: Context) {
        if (started.compareAndSet(false, true)) {
            Thread { MobileAds.initialize(ctx.applicationContext) {} }.start()
        }
    }

    fun privacyOptionsRequired(ctx: Context): Boolean =
        UserMessagingPlatform.getConsentInformation(ctx).privacyOptionsRequirementStatus ==
            ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED

    fun showPrivacyOptions(activity: Activity) {
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { _ -> }
    }

    fun loadRewarded(ctx: Context, onResult: (RewardedAd?) -> Unit) {
        if (!canRequestAds(ctx)) { onResult(null); return }
        RewardedAd.load(
            ctx,
            REWARDED_ID,
            AdRequest.Builder().build(),
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) = onResult(ad)
                override fun onAdFailedToLoad(error: LoadAdError) = onResult(null)
            },
        )
    }

    fun showRewarded(activity: Activity, ad: RewardedAd, onReward: () -> Unit) {
        ad.show(activity) { _ -> onReward() }
    }
}

/** Adaptive anchored banner. Renders nothing until consent allows ads. */
@Composable
fun AdBanner(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    if (!Ads.canRequestAds(context)) return
    val width = LocalConfiguration.current.screenWidthDp
    val adView = remember {
        AdView(context).apply {
            setAdSize(AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(context, width))
            adUnitId = Ads.BANNER_ID
            loadAd(AdRequest.Builder().build())
        }
    }
    DisposableEffect(adView) { onDispose { adView.destroy() } }
    AndroidView(factory = { adView }, modifier = modifier.fillMaxWidth())
}
