package com.bdcoder.sathi

import android.app.AppOpsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings

/**
 * Phone makers with their own extra permissions. On Xiaomi / Redmi / POCO (MIUI, HyperOS)
 * an app may not show a page over the lock screen or open a page from the background unless
 * the user allows "Show on Lock screen" and "Display pop-up windows while running in the
 * background". Without them the alarm page waits behind the lock screen.
 */
object PhoneMaker {
    private val brand get() = (Build.MANUFACTURER + " " + Build.BRAND).lowercase()

    val isXiaomi: Boolean get() = listOf("xiaomi", "redmi", "poco").any { it in brand }
    val isOppoGroup: Boolean get() = listOf("oppo", "realme", "oneplus").any { it in brand }
    val isVivo: Boolean get() = listOf("vivo", "iqoo").any { it in brand }

    /** MIUI's own permission codes (not in the Android SDK). */
    private const val MIUI_SHOW_WHEN_LOCKED = 10020
    private const val MIUI_BACKGROUND_START = 10021

    private fun miuiAllowed(context: Context, op: Int): Boolean? = runCatching {
        val ops = context.getSystemService(AppOpsManager::class.java)
        val m = AppOpsManager::class.java.getMethod("checkOpNoThrow", Int::class.javaPrimitiveType,
            Int::class.javaPrimitiveType, String::class.java)
        (m.invoke(ops, op, Process.myUid(), context.packageName) as Int) == AppOpsManager.MODE_ALLOWED
    }.getOrNull()

    /**
     * True/false when the phone can tell; null when it cannot be checked (then the user is
     * only shown the button). Only phones that have such an extra permission are asked.
     */
    fun lockScreenAllowed(context: Context): Boolean? = when {
        isXiaomi -> {
            val locked = miuiAllowed(context, MIUI_SHOW_WHEN_LOCKED)
            val popup = miuiAllowed(context, MIUI_BACKGROUND_START)
            if (locked == null || popup == null) null else locked && popup
        }
        isOppoGroup || isVivo -> null
        else -> true
    }

    /** Opens the page with "Show on Lock screen" / pop-up permissions for this app. */
    fun openLockScreenSettings(context: Context) {
        val pkg = context.packageName
        val tries = mutableListOf<Intent>()
        if (isXiaomi) {
            tries += Intent("miui.intent.action.APP_PERM_EDITOR")
                .setClassName("com.miui.securitycenter", "com.miui.permcenter.permissions.PermissionsEditorActivity")
                .putExtra("extra_pkgname", pkg)
            tries += Intent("miui.intent.action.APP_PERM_EDITOR")
                .setClassName("com.miui.securitycenter", "com.miui.permcenter.permissions.AppPermissionsEditorActivity")
                .putExtra("extra_pkgname", pkg)
            tries += Intent("miui.intent.action.APP_PERM_EDITOR").putExtra("extra_pkgname", pkg)
        }
        if (isOppoGroup) {
            tries += Intent().setComponent(ComponentName("com.coloros.safecenter",
                "com.coloros.safecenter.permission.floatwindow.FloatWindowListActivity"))
        }
        if (isVivo) {
            tries += Intent().setComponent(ComponentName("com.vivo.permissionmanager",
                "com.vivo.permissionmanager.activity.SoftPermissionDetailActivity")).putExtra("packagename", pkg)
        }
        tries += Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg"))
        for (i in tries) {
            if (runCatching { context.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true }.getOrDefault(false)) return
        }
    }
}
