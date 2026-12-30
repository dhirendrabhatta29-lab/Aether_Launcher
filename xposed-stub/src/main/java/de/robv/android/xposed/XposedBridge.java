package de.robv.android.xposed;

import java.lang.reflect.Method;

public final class XposedBridge {
    public static void log(String text) {}
    public static void log(Throwable t) {}
    public static Object hookAllMethods(Class<?> hookClass, String methodName, XC_MethodHook callback) {
        return null;
    }
}
