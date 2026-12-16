package com.example.service

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.util.Log
import androidx.browser.customtabs.CustomTabColorSchemeParams
import androidx.browser.customtabs.CustomTabsIntent
import com.example.data.DEFAULT_ANTIGRAVITY_URL

private const val LAUNCHER_TAG = "AntigravityLauncher"

object AntigravityLauncher {

    fun copyToClipboard(context: Context, label: String, text: String) {
        val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            ?: return
        manager.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    fun resolveSafeUrl(rawUrl: String?): String {
        val candidate = rawUrl?.trim().orEmpty()
        return if (candidate.startsWith("https://")) candidate else DEFAULT_ANTIGRAVITY_URL
    }

    fun launchPortal(context: Context, rawUrl: String? = null) {
        val target = resolveSafeUrl(rawUrl)
        val parsedUri = Uri.parse(target)
        try {
            val darkPalette = CustomTabColorSchemeParams.Builder()
                .setToolbarColor(Color.rgb(11, 14, 20))
                .setNavigationBarColor(Color.rgb(11, 14, 20))
                .setSecondaryToolbarColor(Color.rgb(19, 24, 34))
                .build()

            val tabsIntent = CustomTabsIntent.Builder()
                .setColorScheme(CustomTabsIntent.COLOR_SCHEME_DARK)
                .setDefaultColorSchemeParams(darkPalette)
                .setShowTitle(true)
                .setShareState(CustomTabsIntent.SHARE_STATE_ON)
                .setUrlBarHidingEnabled(true)
                .build()

            tabsIntent.launchUrl(context, parsedUri)
        } catch (err: Exception) {
            Log.w(LAUNCHER_TAG, "Custom Tabs unavailable, opening system browser", err)
            val browserIntent = Intent(Intent.ACTION_VIEW, parsedUri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                context.startActivity(browserIntent)
            } catch (secondaryErr: Exception) {
                Log.e(LAUNCHER_TAG, "Unable to launch $target", secondaryErr)
            }
        }
    }

    fun copyPromptAndLaunch(
        context: Context,
        promptText: String,
        targetUrl: String? = null
    ) {
        if (promptText.isNotBlank()) {
            copyToClipboard(context, "GravityDesk Prompt", promptText.trim())
        }
        launchPortal(context, targetUrl)
    }
}
