package com.tdpham.sentryhub.util

import android.content.Context
import android.os.Bundle
import com.google.firebase.analytics.FirebaseAnalytics

object AnalyticsHelper {
    private var firebaseAnalytics: FirebaseAnalytics? = null

    fun init(context: Context) {
        firebaseAnalytics = FirebaseAnalytics.getInstance(context)
    }

    fun logScreenView(screenName: String, className: String) {
        val bundle = Bundle()
        bundle.putString(FirebaseAnalytics.Param.SCREEN_NAME, screenName)
        bundle.putString(FirebaseAnalytics.Param.SCREEN_CLASS, className)
        firebaseAnalytics?.logEvent(FirebaseAnalytics.Event.SCREEN_VIEW, bundle)
    }

    fun logFeatureUsage(featureName: String, details: String? = null) {
        val bundle = Bundle()
        bundle.putString("feature_name", featureName)
        details?.let { bundle.putString("details", it) }
        firebaseAnalytics?.logEvent("feature_usage", bundle)
    }

    fun logAppLockAction(packageName: String, isLocked: Boolean) {
        val bundle = Bundle()
        bundle.putString("package_name", packageName)
        bundle.putBoolean("is_locked", isLocked)
        firebaseAnalytics?.logEvent("app_lock_toggle", bundle)
    }

    fun setUserStatus(status: String) {
        // status could be "Free" or "Premium"
        firebaseAnalytics?.setUserProperty("user_status", status)
    }

    fun setAuthStatus(method: String) {
        // method could be "Anonymous" or "Google"
        firebaseAnalytics?.setUserProperty("auth_method", method)
    }
}
