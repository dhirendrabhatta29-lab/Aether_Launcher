package com.freelauncher.app.xposed;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Build;
import android.os.PowerManager;
import android.os.SystemClock;
import android.util.Log;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/**
 * Vector / LSPosed hook for com.android.systemui:
 * 1. Live 1:1 finger-tracked Notification & Control Centre shade pull-down.
 * 2. Hide duplicate OneUI status bar clock (QSClockIndicatorView / id/clock) on Aether Home only.
 * 3. Instant biometric-safe PowerManager.goToSleep() for Home double-tap to sleep.
 */
public class AetherShadeHook implements IXposedHookLoadPackage {

    private static final String TAG = "AetherShadeHook";
    public static final String ACTION_SHADE_TOUCH = "com.aether.launcher.ACTION_SHADE_TOUCH";
    public static final String ACTION_SHADE_PING = "com.aether.launcher.ACTION_SHADE_PING";
    public static final String ACTION_SHADE_PONG = "com.aether.launcher.ACTION_SHADE_PONG";
    public static final String ACTION_HOME_STATUSBAR_CLOCK = "com.aether.launcher.ACTION_HOME_STATUSBAR_CLOCK";
    public static final String ACTION_SLEEP_SCREEN = "com.aether.launcher.ACTION_SLEEP_SCREEN";

    private static volatile View sStatusBarView = null;
    private static volatile View sShadeView = null;
    private static volatile boolean sReceiverRegistered = false;
    private static long sLocalDownTime = 0L;

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpparam) {
        if (!"com.android.systemui".equals(lpparam.packageName)) return;

        Log.i(TAG, "Loaded inside com.android.systemui");
        XposedBridge.log(TAG + ": Loaded inside com.android.systemui");

        String[] statusBarCandidates = new String[] {
            "com.android.systemui.statusbar.window.StatusBarWindowView",
            "com.android.systemui.statusbar.phone.PhoneStatusBarView"
        };
        for (String clsName : statusBarCandidates) {
            hookAttachedView(lpparam.classLoader, clsName, true);
        }

        String[] shadeCandidates = new String[] {
            "com.android.systemui.shade.NotificationShadeWindowView",
            "com.android.systemui.statusbar.phone.NotificationShadeWindowView"
        };
        for (String clsName : shadeCandidates) {
            hookAttachedView(lpparam.classLoader, clsName, false);
        }
    }

    private static void hookAttachedView(ClassLoader cl, String clsName, boolean isStatusBar) {
        Class<?> clazz = XposedHelpers.findClassIfExists(clsName, cl);
        if (clazz == null) return;
        Log.i(TAG, "Hooking " + clsName);
        XposedBridge.log(TAG + ": Hooking " + clsName);
        try {
            XposedHelpers.findAndHookMethod(clazz, "onAttachedToWindow", new XC_MethodHook() {
                @Override
                protected void afterHookedMethod(MethodHookParam param) {
                    View view = (View) param.thisObject;
                    if (isStatusBar) {
                        sStatusBarView = view;
                        Log.i(TAG, "Captured StatusBar view: " + clsName);
                    } else {
                        sShadeView = view;
                        Log.i(TAG, "Captured Shade view: " + clsName);
                    }
                    registerBridgeReceiverIfNeeded(view.getContext());
                }
            });
        } catch (Throwable t) {
            XposedBridge.log(t);
        }
    }

    private static void collectClockViews(View root, int clockId, List<View> out) {
        if (root == null) return;
        String simple = root.getClass().getSimpleName();
        if ((clockId != 0 && root.getId() == clockId) || simple.contains("Clock")) {
            out.add(root);
        }
        if (root instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) root;
            for (int i = 0; i < vg.getChildCount(); i++) {
                collectClockViews(vg.getChildAt(i), clockId, out);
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

                if (ACTION_SLEEP_SCREEN.equals(action)) {
                    try {
                        PowerManager pm = (PowerManager) ctx.getSystemService(Context.POWER_SERVICE);
                        if (pm != null) {
                            Method goToSleep = PowerManager.class.getMethod("goToSleep", long.class);
                            goToSleep.invoke(pm, SystemClock.uptimeMillis());
                            XposedBridge.log(TAG + ": Triggered PowerManager.goToSleep()");
                        }
                    } catch (Throwable t) {
                        XposedBridge.log(t);
                    }
                    return;
                }

                if (ACTION_HOME_STATUSBAR_CLOCK.equals(action)) {
                    final boolean hide = intent.getBooleanExtra("hide_clock", false);
                    final View sb = sStatusBarView;
                    if (sb != null) {
                        sb.post(() -> {
                            try {
                                int clockId = sb.getResources().getIdentifier("clock", "id", "com.android.systemui");
                                List<View> clocks = new ArrayList<>();
                                collectClockViews(sb, clockId, clocks);
                                for (View clock : clocks) {
                                    clock.animate()
                                        .alpha(hide ? 0f : 1f)
                                        .setDuration(180)
                                        .start();
                                }
                            } catch (Throwable t) {
                                XposedBridge.log(t);
                            }
                        });
                    }
                    return;
                }

                if (ACTION_SHADE_TOUCH.equals(action)) {
                    final View target = (sStatusBarView != null) ? sStatusBarView : sShadeView;
                    if (target == null) return;

                    final int evAction = intent.getIntExtra("ev_action", MotionEvent.ACTION_CANCEL);
                    final float x = intent.getFloatExtra("ev_x", 0f);
                    final float rawY = intent.getFloatExtra("ev_y", 2f);
                    final float mappedY = rawY + 22f;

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
                                mappedY,
                                0
                            );
                            ev.setSource(InputDevice.SOURCE_TOUCHSCREEN);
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
        filter.addAction(ACTION_HOME_STATUSBAR_CLOCK);
        filter.addAction(ACTION_SLEEP_SCREEN);

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.getApplicationContext().registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED);
            } else {
                context.getApplicationContext().registerReceiver(receiver, filter);
            }
            Log.i(TAG, "Bridge receiver registered in com.android.systemui");
            XposedBridge.log(TAG + ": Bridge receiver registered in com.android.systemui");
        } catch (Throwable t) {
            sReceiverRegistered = false;
            XposedBridge.log(t);
        }
    }
}
