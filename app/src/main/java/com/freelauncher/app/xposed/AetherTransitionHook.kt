package com.freelauncher.app.xposed

import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XC_LoadPackage
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import java.io.File

/**
 * Built-in LSPosed hook module for Aether Launcher (inspired by iLauncher spring curves).
 * Targets ONLY OneUI Home QuickStep transitions & SystemUI unlock animation;
 * never touches BatteryMeterView or status bar layouts.
 */
class AetherTransitionHook : IXposedHookLoadPackage {

    companion object {
        const val TOGGLE_FILE_PATH = "/data/local/tmp/aether_xposed_transitions.txt"
    }

    private fun isHookEnabled(): Boolean {
        return try {
            val f = File(TOGGLE_FILE_PATH)
            if (!f.exists()) true else f.readText().trim() != "0"
        } catch (_: Throwable) {
            true
        }
    }

    override fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam) {
        if (!isHookEnabled()) return
        when (lpparam.packageName) {
            "com.sec.android.app.launcher" -> hookOneUiQuickStep(lpparam.classLoader)
            "com.android.systemui" -> hookSystemUiUnlock(lpparam.classLoader)
        }
    }

    private fun hookOneUiQuickStep(cl: ClassLoader) {
        runCatching {
            val springClass = XposedHelpers.findClassIfExists(
                "androidx.dynamicanimation.animation.SpringForce",
                cl
            )
            if (springClass != null) {
                XposedBridge.hookAllMethods(springClass, "setDampingRatio", object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        val arg = param.args.firstOrNull() as? Float ?: return
                        // Smooth iOS-like critically damped spring (no harsh bounce)
                        if (arg in 0.4f..0.88f) {
                            param.args[0] = 0.90f
                        }
                    }
                })
                XposedBridge.hookAllMethods(springClass, "setStiffness", object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        val arg = param.args.firstOrNull() as? Float ?: return
                        if (arg in 150f..650f) {
                            param.args[0] = (arg * 1.12f).coerceAtMost(680f)
                        }
                    }
                })
            }
        }
    }

    private fun hookSystemUiUnlock(cl: ClassLoader) {
        runCatching {
            val unlockCls = XposedHelpers.findClassIfExists(
                "com.android.systemui.keyguard.KeyguardSecLegacyUnlockAnimationControllerImpl",
                cl
            )
            if (unlockCls != null) {
                XposedBridge.hookAllMethods(unlockCls, "getUnlockAnimationDuration", object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        val res = param.getResult() as? Long ?: return
                        if (res > 240L) {
                            param.setResult(240L)
                        }
                    }
                })
            }
        }
    }
}
