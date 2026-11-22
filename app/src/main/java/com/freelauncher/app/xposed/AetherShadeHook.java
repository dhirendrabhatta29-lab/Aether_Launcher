package com.freelauncher.app.xposed;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Build;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/**
 * Vector / LSPosed hook for com.android.systemui.
 * Captures the live NotificationShadeWindowView and dispatches synthesized 1:1 MotionEvents
 * streamed from Aether Launcher's Home Screen so pulling down anywhere in Aether's upper zone
 * drives OneUI's native finger-tracked Notification & Control Centre shade smoothly.
 */
public class AetherShadeHook implements IXposedHookLoadPackage {

    public static final String ACTION_SHADE_TOUCH = "com.aether.launcher.ACTION_SHADE_TOUCH";
    public static final String ACTION_SHADE_PING = "com.aether.launcher.ACTION_SHADE_PING";
    public static final String ACTION_SHADE_PONG = "com.aether.launcher.ACTION_SHADE_PONG";

    private static volatile View sShadeView = null;
    private static volatile boolean sReceiverRegistered = false;
    private static long sLocalDownTime = 0L;

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpparam) {
        if (!"com.android.systemui".equals(lpparam.packageName)) return;

        String[] candidates = new String[] {
            "com.android.systemui.shade.NotificationShadeWindowView",
            "com.android.systemui.statusbar.phone.NotificationShadeWindowView"
        };

        for (String clsName : candidates) {
            Class<?> clazz = XposedHelpers.findClassIfExists(clsName, lpparam.classLoader);
            if (clazz != null) {
                XposedBridge.log("AetherShadeHook: Found " + clsName);
                try {
                    XposedHelpers.findAndHookMethod(clazz, "onAttachedToWindow", new XC_MethodHook() {
                        @Override
                        protected void afterHookedMethod(MethodHookParam param) {
                            View view = (View) param.thisObject;
                            sShadeView = view;
                            registerBridgeReceiverIfNeeded(view.getContext());
                        }
                    });
                } catch (Throwable t) {
                    XposedBridge.log(t);
                }
            }
        }
    }

    private static void registerBridgeReceiverIfNeeded(Context context) {
        if (sReceiverRegistered || context == null) return;
        sReceiverRegistered = true;

        BroadcastReceiver receiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context ctx, Intent intent) {
                if (intent == null) return;
                String action = intent.getAction();
                if (ACTION_SHADE_PING.equals(action)) {
                    Intent pong = new Intent(ACTION_SHADE_PONG);
                    pong.setPackage("com.aether.launcher");
                    try {
                        ctx.sendBroadcast(pong);
                    } catch (Throwable ignored) {}
                    return;
                }

                if (ACTION_SHADE_TOUCH.equals(action)) {
                    final View target = sShadeView;
                    if (target == null) return;

                    final int evAction = intent.getIntExtra("ev_action", MotionEvent.ACTION_CANCEL);
                    final float x = intent.getFloatExtra("ev_x", 0f);
                    final float y = intent.getFloatExtra("ev_y", 2f);

                    target.post(() -> {
                        try {
                            long now = SystemClock.uptimeMillis();
                            if (evAction == MotionEvent.ACTION_DOWN) {
                                sLocalDownTime = now;
                            }
                            if (sLocalDownTime == 0L) {
                                sLocalDownTime = now;
                            }
                            MotionEvent ev = MotionEvent.obtain(
                                sLocalDownTime,
                                now,
                                evAction,
                                x,
                                y,
                                0
                            );
                            ev.setSource(android.view.InputDevice.SOURCE_TOUCHSCREEN);
                            target.dispatchTouchEvent(ev);
                            ev.recycle();
                            if (evAction == MotionEvent.ACTION_UP || evAction == MotionEvent.ACTION_CANCEL) {
                                sLocalDownTime = 0L;
                            }
                        } catch (Throwable t) {
                            XposedBridge.log(t);
                        }
                    });
                }
            }
        };

        IntentFilter filter = new IntentFilter();
        filter.addAction(ACTION_SHADE_TOUCH);
        filter.addAction(ACTION_SHADE_PING);

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.getApplicationContext().registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED);
            } else {
                context.getApplicationContext().registerReceiver(receiver, filter);
            }
            XposedBridge.log("AetherShadeHook: Bridge receiver registered in SystemUI");
        } catch (Throwable t) {
            sReceiverRegistered = false;
            XposedBridge.log(t);
        }
    }
}
