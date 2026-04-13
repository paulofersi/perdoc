package com.paulofersi.perdoc

import android.content.Context
import android.os.Bundle
import com.google.firebase.analytics.FirebaseAnalytics

object AnalyticsHelper {
    private fun analytics(context: Context): FirebaseAnalytics =
        FirebaseAnalytics.getInstance(context.applicationContext)

    fun logScreenView(context: Context, screenName: String, screenClass: String) {
        val bundle = Bundle().apply {
            putString(FirebaseAnalytics.Param.SCREEN_NAME, screenName)
            putString(FirebaseAnalytics.Param.SCREEN_CLASS, screenClass)
        }
        analytics(context).logEvent(FirebaseAnalytics.Event.SCREEN_VIEW, bundle)
    }

    fun logSelectContent(context: Context, contentType: String, itemId: String) {
        val bundle = Bundle().apply {
            putString(FirebaseAnalytics.Param.CONTENT_TYPE, contentType)
            putString(FirebaseAnalytics.Param.ITEM_ID, itemId)
        }
        analytics(context).logEvent(FirebaseAnalytics.Event.SELECT_CONTENT, bundle)
    }
}
