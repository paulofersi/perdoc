package com.paulofersi.perdoc

import android.util.TypedValue
import android.view.ViewGroup
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import kotlin.math.max

object EdgeToEdgeHelper {
    fun apply(activity: AppCompatActivity) {
        WindowCompat.setDecorFitsSystemWindows(activity.window, false)
        val isLightSurface = isLightBackground(activity)
        WindowCompat.getInsetsController(activity.window, activity.window.decorView)?.apply {
            isAppearanceLightStatusBars = isLightSurface
            isAppearanceLightNavigationBars = isLightSurface
        }

        val content = activity.findViewById<ViewGroup>(android.R.id.content)
        val root = content.getChildAt(0) ?: return

        val initialLeft = root.paddingLeft
        val initialTop = root.paddingTop
        val initialRight = root.paddingRight
        val initialBottom = root.paddingBottom

        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            val bottomInset = max(systemBars.bottom, ime.bottom)

            view.updatePadding(
                left = initialLeft + systemBars.left,
                top = initialTop + systemBars.top,
                right = initialRight + systemBars.right,
                bottom = initialBottom + bottomInset
            )

            insets
        }

        ViewCompat.requestApplyInsets(root)
    }

    private fun isLightBackground(activity: AppCompatActivity): Boolean {
        val typedValue = TypedValue()
        val resolved = activity.theme.resolveAttribute(android.R.attr.colorBackground, typedValue, true)
        if (!resolved) return true

        val backgroundColor = if (typedValue.resourceId != 0) {
            ContextCompat.getColor(activity, typedValue.resourceId)
        } else {
            typedValue.data
        }
        return ColorUtils.calculateLuminance(backgroundColor) > 0.5
    }
}
