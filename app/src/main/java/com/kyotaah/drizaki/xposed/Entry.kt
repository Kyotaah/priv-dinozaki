package com.kyotaah.drizaki.xposed

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.view.View
import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage

/**
 * Optional LSPosed module (scope: System UI). It fades the REAL status bar icons and clock instead of covering them,
 * driven by a broadcast that the island service sends when the card opens or closes.
 */
class Entry : IXposedHookLoadPackage {
    override fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam) {
        if (lpparam.packageName != "com.android.systemui") return
        val cls = runCatching { XposedHelpers.findClass("com.android.systemui.statusbar.phone.PhoneStatusBarView", lpparam.classLoader) }.getOrNull()
        if (cls == null) { XposedBridge.log("Dynamic Rizaki: PhoneStatusBarView not found"); return }
        XposedBridge.hookAllConstructors(cls, object : XC_MethodHook() {
            override fun afterHookedMethod(param: MethodHookParam) {
                val view = param.thisObject as? View ?: return
                runCatching { attach(view) }.onFailure { XposedBridge.log(it) }
            }
        })
    }

    @android.annotation.SuppressLint("UnspecifiedRegisterReceiverFlag")
    private fun attach(view: View) {
        var receiver: BroadcastReceiver? = null
        view.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) {
                if (receiver != null) return
                val r = object : BroadcastReceiver() {
                    override fun onReceive(context: Context, intent: Intent) {
                        val alpha = intent.getFloatExtra(EXTRA_ALPHA, 1f).coerceIn(0f, 1f)
                        val duration = intent.getLongExtra(EXTRA_DURATION, 220L)
                        v.post { fade(v, alpha, duration) }
                    }
                }
                receiver = r
                val filter = IntentFilter(ACTION)
                runCatching {
                    if (Build.VERSION.SDK_INT >= 33) v.context.registerReceiver(r, filter, Context.RECEIVER_EXPORTED)
                    else v.context.registerReceiver(r, filter)
                }.onFailure { XposedBridge.log(it) }
            }

            override fun onViewDetachedFromWindow(v: View) {
                receiver?.let { runCatching { v.context.unregisterReceiver(it) } }
                receiver = null
            }
        })
    }

    private fun fade(bar: View, alpha: Float, duration: Long) {
        val id = bar.resources.getIdentifier("status_bar_contents", "id", "com.android.systemui")
        val target = (if (id != 0) bar.findViewById<View>(id) else null) ?: bar
        target.animate().cancel()
        target.animate().alpha(alpha).setDuration(duration).start()
    }

    private companion object {
        const val ACTION = "com.kyotaah.drizaki.STATUS_FADE"
        const val EXTRA_ALPHA = "alpha"
        const val EXTRA_DURATION = "duration"
    }
}
