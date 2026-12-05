package com.skillerai.soccerlab.core

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.revenuecat.purchases.CustomerInfo
import com.revenuecat.purchases.LogLevel
import com.revenuecat.purchases.Offering
import com.revenuecat.purchases.Package
import com.revenuecat.purchases.PackageType
import com.revenuecat.purchases.PeriodType
import com.revenuecat.purchases.PurchaseParams
import com.revenuecat.purchases.Purchases as RC
import com.revenuecat.purchases.PurchasesConfiguration
import com.revenuecat.purchases.PurchasesErrorCode
import com.revenuecat.purchases.PurchasesException
import com.revenuecat.purchases.awaitCustomerInfo
import com.revenuecat.purchases.awaitLogIn
import com.revenuecat.purchases.awaitLogOut
import com.revenuecat.purchases.awaitOfferings
import com.revenuecat.purchases.awaitPurchase
import com.revenuecat.purchases.awaitRestore
import com.revenuecat.purchases.interfaces.UpdatedCustomerInfoListener
import com.revenuecat.purchases.models.Period
import com.revenuecat.purchases.models.StoreProduct
import com.skillerai.soccerlab.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale

// In-app purchases through RevenueCat (SoccerMax/Data/Purchases.swift). Access = the RevenueCat entitlement
// `soccer_lab_pro`; every plan is attached to it in the RevenueCat dashboard (offering "default": packages
// $rc_weekly, $rc_annual, $rc_lifetime (and $rc_monthly if sold)). On Android the products are Google Play
// subscriptions / one-time products; they are matched by PACKAGE TYPE, so the Play product ids may differ from iOS.
// Our object is also called `Purchases`, so the SDK is always written `RC` (= com.revenuecat.purchases.Purchases).

object PayID {
    const val monthly = "com.skillerai.ios.monthly"
    /** Soccer Lab sells WEEKLY + yearly; monthly stays only for anyone who already has it. */
    const val weekly = "com.skillerai.ios.weekly"
    const val yearly = "com.skillerai.ios.annual"
    const val lifetime = "com.skillerai.ios.lifetime"
    const val yearlyNoTrial = "com.skillerai.ios.yearly.notrial"
    const val stay = "com.skillerai.ios.yearly.stay"
    const val monthlyOff = "com.skillerai.ios.monthly.off40"
    const val yearlyOff = "com.skillerai.ios.yearly.off40"
    const val lifetimeOff = "com.skillerai.ios.lifetime.off40"
    val all = listOf(yearly, weekly, monthly, lifetime, yearlyNoTrial, stay, monthlyOff, yearlyOff, lifetimeOff)
    /** The RevenueCat entitlement every product above unlocks. */
    const val entitlement = "soccer_lab_pro"

    /** Any store product id -> our id. */
    fun normalize(id: String): String {
        if (id in all) return id
        return mapOf("weekly" to weekly, "monthly" to monthly, "yearly" to yearly, "annual" to yearly, "lifetime" to lifetime)[id] ?: id
    }

    /** Short plan name for analytics. */
    fun plan(id: String): String = mapOf(
        weekly to "weekly", monthly to "monthly", yearly to "yearly", yearlyNoTrial to "yearly", lifetime to "lifetime",
        stay to "yearly_stay", monthlyOff to "monthly_40off", yearlyOff to "yearly_40off", lifetimeOff to "lifetime_40off",
    )[id] ?: id
}

/** Links the paywall and Settings need. Terms on Android = Google Play's terms. */
object Legal {
    const val supportEmail = "aliazam6068@gmail.com"
    const val terms = "https://play.google.com/about/play-terms/"
    const val privacy = "https://glittery-banoffee-bbbd05.netlify.app/privacy"
    const val manageSubscription = "https://play.google.com/store/account/subscriptions?package=com.skillerai.soccerlab"

    fun open(context: Context, url: String) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
    fun openPrivacy(context: Context) = open(context, privacy)
    fun openTerms(context: Context) = open(context, terms)
    /** Google Play's subscription page for this app ("Manage subscription" in Settings). */
    fun openManageSubscription(context: Context) = open(context, manageSubscription)
    fun emailSupport(context: Context) = open(context, "mailto:$supportEmail")
}

object Purchases {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    /** Store products by our id (PayID), from the RevenueCat offering. */
    val products = mutableStateMapOf<String, StoreProduct>()
    private val packages = mutableMapOf<String, Package>()
    /** The current RevenueCat offering (a dashboard paywall for it can be shown with purchases-ui). */
    var offering by mutableStateOf<Offering?>(null)
        private set
    var info by mutableStateOf<CustomerInfo?>(null)
        private set
    /** Our ids of what the person owns right now (active subscriptions + lifetime). */
    var owned by mutableStateOf<Set<String>>(emptySet())
        private set
    var busy by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)

    private const val PAID_KEY = "sm.paid"
    private const val USED_KEY = "sm.trial.used"

    /** Paid (entitlement active), as last known; cached so the paywall never flashes before RevenueCat answers. */
    private var paid by mutableStateOf(Prefs.bool(PAID_KEY))
    /** Set by Account from profiles.trial_until / free_for_life (a team, gift or lifetime code). */
    var trialAccess by mutableStateOf(false)

    /** The whole app free for now? (Swift: freeForNow = false, the paywall is on.) */
    const val freeForNow = false

    val isConfigured get() = RC.isConfigured

    /** Paid, or on a trial code. Compose state: read it in composition. */
    val hasAccess: Boolean get() = freeForNow || paid || trialAccess

    val entitlement get() = info?.entitlements?.get(PayID.entitlement)
    val isLifetime get() = PayID.lifetime in owned || PayID.lifetimeOff in owned

    /** When the Play free trial turns into the first payment (millis), for the reminder; null when not on a trial. */
    var trialEndsAtMillis by mutableStateOf<Long?>(null)
        private set

    /** Runs once from Startup. Skipped when REVENUECAT_API_KEY is blank: nothing can be bought then. */
    fun start(app: Application) {
        val key = BuildConfig.REVENUECAT_API_KEY
        if (key.isBlank()) return
        if (!RC.isConfigured) {
            RC.logLevel = if (BuildConfig.DEBUG) LogLevel.DEBUG else LogLevel.WARN
            RC.configure(PurchasesConfiguration.Builder(app, key).build())
        }
        // every change (purchase, renewal, refund, expiry, restore on another device) lands here
        RC.sharedInstance.updatedCustomerInfoListener = UpdatedCustomerInfoListener { apply(it) }
        language(Lang.code, reload = false)
        scope.launch { load() }
    }

    /**
     * The language picked on the first onboarding page (Lang.use): RevenueCat's paywall shows its copy in it (when
     * that language is added to the paywall in the dashboard). Called by reflection so a purchases-android version
     * without `overridePreferredUILocale` still builds (then the paywall follows the phone's language).
     */
    fun language(code: String, reload: Boolean = true) {
        if (!RC.isConfigured) return
        runCatching {
            RC.sharedInstance.javaClass.getMethod("overridePreferredUILocale", String::class.java).invoke(RC.sharedInstance, code)
        }
        if (reload) scope.launch { load() }
    }

    private fun apply(i: CustomerInfo) {
        info = i
        val ids = mutableSetOf<String>()
        ids += i.activeSubscriptions
        ids += i.nonSubscriptionTransactions.map { it.productIdentifier }
        val e = i.entitlements[PayID.entitlement]
        if (e != null && e.isActive) ids += e.productIdentifier
        // Play subscription ids can look like "sub:base-plan": the part before the colon is the product
        owned = ids.map { PayID.normalize(it.substringBefore(':')) }.toSet()
        val active = e?.isActive == true
        paid = active
        Prefs.set(PAID_KEY, active)
        trialEndsAtMillis = if (e != null && e.isActive && e.periodType == PeriodType.TRIAL && e.willRenew) e.expirationDate?.time else null
    }

    /** Offering + who the person is. Safe to call again (the SDK caches). */
    suspend fun load() {
        if (!RC.isConfigured) return
        try {
            val current = RC.sharedInstance.awaitOfferings().current
            offering = current
            for (p in current?.availablePackages.orEmpty()) {
                val id = when (p.packageType) {
                    PackageType.WEEKLY -> PayID.weekly
                    PackageType.MONTHLY -> PayID.monthly
                    PackageType.ANNUAL -> PayID.yearly
                    PackageType.LIFETIME -> PayID.lifetime
                    else -> PayID.normalize(p.product.id.substringBefore(':'))
                }
                packages[id] = p
                products[id] = p.product
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // offerings failed (offline): the fallback prices show
        }
        checkTrial()
        refresh()
    }

    /** Re-reads what the person owns (cached by the SDK, works offline). */
    suspend fun refresh() {
        if (!RC.isConfigured) return
        try { apply(RC.sharedInstance.awaitCustomerInfo()) } catch (e: CancellationException) { throw e } catch (e: Exception) { }
    }

    /** Returns true when the purchase went through (false = cancelled / pending / failed, see `error`). */
    suspend fun buy(activity: Activity, pick: String): Boolean {
        if (!RC.isConfigured) { error = tr("Purchases aren't set up yet."); return false }
        if (packages[pick] == null) load()
        busy = true
        try {
            val pkg = packages[pick]
            if (pkg == null) { error = tr("Can't reach Google Play. Try again in a moment."); return false }
            val result = RC.sharedInstance.awaitPurchase(PurchaseParams.Builder(activity, pkg).build())
            apply(result.customerInfo)
            val e = result.customerInfo.entitlements[PayID.entitlement]
            if (e == null || !e.isActive) {
                // paid, but the product isn't attached to soccer_lab_pro in the RevenueCat dashboard
                error = trf("Your purchase went through but didn't unlock yet. Tap Restore, or email %s.", Legal.supportEmail)
                return false
            }
            val trial = e.periodType == PeriodType.TRIAL
            if (trial) markFreeWeekUsed()
            // Money stats: plan + price paid now (0 during the free week; Google bills it after).
            val price = amount(pick) ?: 0.0
            Analytics.capture("subscription_purchased", mapOf(
                "product_id" to pick, "plan" to PayID.plan(pick), "price" to price, "revenue" to (if (trial) 0.0 else price),
                "currency" to code(pick), "has_introductory_offer" to trial,
            ))
            if (trial) Analytics.capture("trial_started", mapOf("plan" to PayID.plan(pick), "price" to price))
            return true
        } catch (e: CancellationException) {
            throw e
        } catch (e: PurchasesException) {
            when (e.code) {
                PurchasesErrorCode.PurchaseCancelledError -> {}
                PurchasesErrorCode.PaymentPendingError -> error = tr("Waiting for approval.")
                PurchasesErrorCode.NetworkError, PurchasesErrorCode.OfflineConnectionError -> error = tr("No connection. Try again in a moment.")
                PurchasesErrorCode.ProductAlreadyPurchasedError -> refresh()
                else -> error = e.message
            }
            return false
        } catch (e: Exception) {
            error = e.message
            return false
        } finally {
            busy = false
        }
    }

    suspend fun restore() {
        if (!RC.isConfigured) return
        busy = true
        try {
            apply(RC.sharedInstance.awaitRestore())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message
            return
        } finally {
            busy = false
        }
        if (entitlement?.isActive != true) {
            error = tr("No purchases found for this Google account.")
        } else {
            Analytics.capture("purchase_restored", mapOf("entitlement_count" to owned.size))
        }
    }

    // ---- who is buying (Account calls these on sign-in / account delete) ----

    /** Ties purchases to the Supabase account, so a reinstall + sign-in brings the plan back on any device. */
    fun identify(userId: String) {
        if (!RC.isConfigured || RC.sharedInstance.appUserID == userId) return
        scope.launch {
            try { apply(RC.sharedInstance.awaitLogIn(userId).customerInfo) } catch (e: CancellationException) { throw e } catch (e: Exception) { }
        }
    }

    /** Signed out / account deleted: back to an anonymous id, then re-read what this Google account has bought. */
    fun signOut() {
        if (!RC.isConfigured || RC.sharedInstance.isAnonymous) return
        scope.launch {
            try { apply(RC.sharedInstance.awaitLogOut()) } catch (e: CancellationException) { throw e } catch (e: Exception) { }
            refresh()
        }
    }

    /** A creator's code on the RevenueCat customer (works before sign-in): the webhook gives that creator their share. */
    fun tagCreator(code: String) {
        if (!RC.isConfigured || code.length != 6 || !code.all { it.isDigit() }) return
        runCatching { RC.sharedInstance.setAttributes(mapOf("creator_code" to code)) }
    }

    // ---- prices ----

    private fun money(v: Double, code: String): String = runCatching {
        NumberFormat.getCurrencyInstance(Lang.locale).apply {
            currency = Currency.getInstance(code); minimumFractionDigits = 2; maximumFractionDigits = 2
        }.format(v)
    }.getOrDefault("$" + String.format(Locale.US, "%.2f", v))

    private fun amount(id: String): Double? = products[id]?.price?.amountMicros?.let { it / 1_000_000.0 }
    private fun code(id: String): String = products[id]?.price?.currencyCode ?: "USD"
    private fun value(id: String): Double =
        amount(id) ?: price(id).filter { it.isDigit() || it == '.' }.toDoubleOrNull() ?: 0.0

    /** "$29.99" from the store, falling back to the set price before products load. */
    fun price(id: String): String {
        products[id]?.price?.formatted?.let { return it }
        return mapOf(PayID.weekly to "$7.99", PayID.monthly to "$9.99", PayID.yearly to "$39.99", PayID.lifetime to "$39.99",
            PayID.stay to "$14.99", PayID.monthlyOff to "$5.99", PayID.yearlyOff to "$17.99", PayID.lifetimeOff to "$23.99")[id] ?: ""
    }

    /** Yearly price per month ("$2.50"), for the "$2.50/mo" line. */
    val yearlyPerMonth: String get() = money(value(PayID.yearly) / 12, code(PayID.yearly))
    val yearlyOffPerMonth: String get() = money(value(PayID.yearlyOff) / 12, code(PayID.yearlyOff))
    /** Yearly per month, for the small print. */
    val yearlyMonthly: String get() = yearlyPerMonth
    /** The weekly plan for a whole year ("$415.48"), for the yearly box's "vs" line. */
    val weeklyForAYear: String get() = money(value(PayID.weekly) * 52, code(PayID.weekly))

    /** What yearly saves against paying weekly for a year (e.g. 89), or null when either price is unknown. */
    val yearlySavesPercent: Int? get() {
        val y = value(PayID.yearly)
        val w = value(PayID.weekly)
        if (y <= 0 || w <= 0) return null
        val pct = (1 - y / (w * 52)) * 100
        return if (pct >= 5) Math.floor(pct).toInt() else null
    }

    /** Price per week of a plan ("$0.67/week"). */
    fun perWeek(id: String): String {
        val weeks = if (id == PayID.weekly) 1.0 else if (id == PayID.monthly) 30.0 / 7 else 52.0
        return money(value(id) / weeks, code(id)) + "/week"
    }
    /** What a plan costs per day ("$0.10/day"). */
    fun perDay(id: String): String {
        val days = if (id == PayID.weekly) 7.0 else if (id == PayID.monthly) 30.0 else 365.0
        return money(value(id) / days, code(id)) + "/day"
    }
    /** Just the money part of the per-day price ("$0.12"). */
    fun perDayValue(id: String): String = perDay(id).replace("/day", "")

    // ---- the free week ----

    /** ONE free week per account: a gift / team code or Google's card trial, whichever comes first uses it up. */
    val freeWeekUsed: Boolean get() = Prefs.bool(USED_KEY) || Account.trialUsed
    fun markFreeWeekUsed() {
        Prefs.set(USED_KEY, true)
        scope.launch { Account.markTrialUsed() }
    }

    /** Switched on and off in the Play Console only (an offer with a free phase on the Yearly base plan). */
    const val freeTrial = true
    /** False until Google Play says the free trial exists: never promise a trial that isn't set up. */
    var trialOffered by mutableStateOf(false)
        private set
    /** How long the free trial on Yearly is, in days. */
    var trialDays by mutableStateOf(7)
        private set

    /** The yearly product's free phase (Google only returns the offers this account can still get). */
    fun checkTrial() {
        val phase = runCatching { products[PayID.yearly]?.defaultOption?.freePhase }.getOrNull()
        if (!freeTrial || !RC.isConfigured || phase == null) { trialOffered = false; return }
        val n = phase.billingPeriod.value
        trialDays = when (phase.billingPeriod.unit) {
            Period.Unit.DAY -> n
            Period.Unit.WEEK -> n * 7
            Period.Unit.MONTH -> n * 30
            Period.Unit.YEAR -> n * 365
            else -> 7
        }
        trialOffered = true
    }
}
