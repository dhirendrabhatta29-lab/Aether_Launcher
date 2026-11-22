package com.freelauncher.app.xposed;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Build;
import android.os.SystemClock;
import android.util.Log;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.View;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/**
 * Vector / LSPosed hook for com.android.systemui.
 * Captures OneUI's live StatusBarWindowView / PhoneStatusBarView (and NotificationShadeWindowView)
 * and dispatches 1:1 finger-tracked MotionEvents streamed from Aether Launcher's Home Screen.
 */
public class AetherShadeHook implements IXposedHookLoadPackage {

    private static final String TAG = "AetherShadeHook";
    public static final String ACTION_SHADE_TOUCH = "com.aether.launcher.ACTION_SHADE_TOUCH";
    public static final String ACTION_SHADE_PING = "com.aether.launcher.ACTION_SHADE_PING";
    public static final String ACTION_SHADE_PONG = "com.aether.launcher.ACTION_SHADE_PONG";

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
                    final View target = (sStatusBarView != null) ? sStatusBarView : sShadeView;
                    if (target == null) return;

                    final int evAction = intent.getIntExtra("ev_action", MotionEvent.ACTION_CANCEL);
                    final float x = intent.getFloatExtra("ev_x", 0f);
                    final float rawY = intent.getFloatExtra("ev_y", 2f);
                    // Start inside the 98px OneUI StatusBar so StatusBarWindowView accepts ACTION_DOWN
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
