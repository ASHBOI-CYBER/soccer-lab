package com.skillerai.soccerlab.core

import android.app.Application
import com.posthog.PostHog
import com.posthog.android.PostHogAndroid
import com.posthog.android.PostHogAndroidConfig
import com.skillerai.soccerlab.BuildConfig

/**
 * Product analytics (PostHog), as `PostHogSDK.shared` in the iOS app. Off (every call is a no-op) when
 * POSTHOG_PROJECT_TOKEN is blank. Use the SAME event names as iOS so the dashboards cover both apps:
 *
 *   account_deleted, cancel_flow_opened, cancel_reason, cancel_saved, cancel_to_apple, cancel_wish,
 *   content_reported, creator_code_used {code, from_link}, found_us, launch_offer_viewed, stay_offer_viewed,
 *   lifetime_code_redeemed {code}, match_film_completed, off40_code_redeemed, offer40_expired,
 *   offer40_launch_opened, offer40_started, onboarding_completed, onboarding_photo, onboarding_step,
 *   paywall_viewed, player_blocked, purchase_restored {entitlement_count},
 *   session_completed, session_started, share_cancelled, share_completed, share_opened,
 *   subscription_purchased {product_id, plan, price, revenue, currency, has_introductory_offer},
 *   survey shown, survey sent, survey dismissed, team_chat_sent, team_content_shared, team_created, team_joined,
 *   trial_started {plan, price}.
 * (Purchases.buy / Account already send subscription_purchased, trial_started, purchase_restored, account_deleted,
 *  creator_code_used, lifetime_code_redeemed, off40_code_redeemed.)
 */
object Analytics {
    private var on = false

    fun start(app: Application) {
        val token = BuildConfig.POSTHOG_PROJECT_TOKEN
        if (token.isBlank()) return
        val config = PostHogAndroidConfig(apiKey = token, host = BuildConfig.POSTHOG_HOST.ifBlank { "https://us.i.posthog.com" })
        runCatching { PostHogAndroid.setup(app, config); on = true }
    }

    private fun clean(props: Map<String, Any?>): Map<String, Any>? {
        val m = HashMap<String, Any>()
        for ((k, v) in props) if (v != null) m[k] = v
        return if (m.isEmpty()) null else m
    }

    fun capture(event: String, props: Map<String, Any?> = emptyMap()) {
        if (!on) return
        runCatching { PostHog.capture(event, properties = clean(props)) }
    }

    fun identify(id: String, props: Map<String, Any?> = emptyMap()) {
        if (!on) return
        runCatching { PostHog.identify(id, userProperties = clean(props)) }
    }

    fun screen(name: String, props: Map<String, Any?> = emptyMap()) {
        if (!on) return
        runCatching { PostHog.screen(name, properties = clean(props)) }
    }

    /** The id PostHog uses now ("" when off). */
    fun distinctId(): String = if (on) runCatching { PostHog.distinctId() }.getOrDefault("") else ""

    /** Signed out: a fresh anonymous identity. */
    fun reset() {
        if (on) runCatching { PostHog.reset() }
    }
}
