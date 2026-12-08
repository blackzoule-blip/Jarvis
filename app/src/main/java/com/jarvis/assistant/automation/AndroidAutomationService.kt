package com.jarvis.assistant.automation

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import android.provider.Settings

/** Official intents only. Calls and SMS are never placed silently: the user finishes them in the system apps. */
class AndroidAutomationService(private val ctx: Context) {

    private fun start(i: Intent): Boolean = try {
        ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true
    } catch (e: Exception) { false }

    fun launchPackage(pkg: String) =
        ctx.packageManager.getLaunchIntentForPackage(pkg)?.let { start(it) } ?: false

    fun openYouTube() = launchPackage("com.google.android.youtube")
        || start(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com")))

    fun openPlayStore() = launchPackage("com.android.vending")
        || start(Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store")))

    /** Dialer with no number. */
    fun openDialer() = start(Intent(Intent.ACTION_DIAL))

    /** Dialer pre-filled with [number]; the user presses call. Needs no CALL_PHONE permission. */
    fun dial(number: String) = start(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(number))))

    /** Messaging app with an editable draft; the user presses send. Needs no SEND_SMS permission. */
    fun composeSms(number: String, body: String) =
        start(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + Uri.encode(number))).putExtra("sms_body", body))

    fun openMessages() = start(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MESSAGING))

    fun openSettings() = start(Intent(Settings.ACTION_SETTINGS))

    /** Opens a settings screen. It never changes a setting itself. */
    fun openSettingsPage(page: String) = start(
        Intent(
            when (page.lowercase()) {
                "wifi", "wi-fi" -> Settings.ACTION_WIFI_SETTINGS
                "bluetooth" -> Settings.ACTION_BLUETOOTH_SETTINGS
                "display" -> Settings.ACTION_DISPLAY_SETTINGS
                "sound" -> Settings.ACTION_SOUND_SETTINGS
                else -> Settings.ACTION_SETTINGS
            }
        )
    )

    fun openCamera() = start(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))
}
