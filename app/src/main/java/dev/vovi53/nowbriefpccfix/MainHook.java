package dev.vovi53.nowbriefpccfix;

import android.app.ActivityOptions;
import java.lang.reflect.Method;
import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XC_MethodReplacement;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

public class MainHook implements IXposedHookLoadPackage {

    private static final String TAG = "[NowBriefPccFix] ";
    private static final String TARGET_PKG = "com.samsung.android.smartsuggestions";

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpparam) {
        if ("android".equals(lpparam.packageName)) {
            hookSystemServer(lpparam.classLoader);
        } else if (TARGET_PKG.equals(lpparam.packageName)) {
            hookSmartSuggestions(lpparam.classLoader);
        }
    }

    private void hookSystemServer(ClassLoader cl) {
        XposedBridge.log(TAG + "Hooking system_server (privatecompute + AMS)");

        String[] pccClasses = new String[] {
            "com.android.server.privatecompute.PccSandboxManagerServiceImpl",
            "com.android.server.privatecompute.PccSandboxManagerService",
            "com.android.server.privatecompute.PccSandboxManagerInternal"
        };

        for (String clsName : pccClasses) {
            Class<?> cls = XposedHelpers.findClassIfExists(clsName, cl);
            if (cls == null) continue;
            XposedBridge.log(TAG + "Found class: " + clsName);

            for (Method m : cls.getDeclaredMethods()) {
                final String mName = m.getName();
                final Class<?> retType = m.getReturnType();
                try {
                    XposedBridge.hookMethod(m, new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            boolean hitTarget = false;
                            for (Object arg : param.args) {
                                if (TARGET_PKG.equals(arg)) {
                                    hitTarget = true;
                                } else if (arg instanceof Integer) {
                                    int v = (Integer) arg;
                                    if (v == 30133 || v == 15030133 || v % 100000 == 30133) {
                                        hitTarget = true;
                                    }
                                }
                            }
                            if (hitTarget) {
                                XposedBridge.log(TAG + "PCC call: " + mName + " (ret=" + retType.getSimpleName() + ")");
                                if (retType == boolean.class || retType == Boolean.class) {
                                    param.setResult(true);
                                }
                            }
                        }
                    });
                } catch (Throwable ignored) {}
            }
        }

        Class<?> ams = XposedHelpers.findClassIfExists("com.android.server.am.ActivityManagerService", cl);
        if (ams != null) {
            for (Method m : ams.getDeclaredMethods()) {
                final String mName = m.getName();
                String low = mName.toLowerCase();
                if (low.contains("pcc") || low.contains("sandbox") || low.contains("allowed")) {
                    final Class<?> retType = m.getReturnType();
                    try {
                        XposedBridge.hookMethod(m, new XC_MethodHook() {
                            @Override
                            protected void beforeHookedMethod(MethodHookParam param) {
                                for (Object arg : param.args) {
                                    if (TARGET_PKG.equals(arg)) {
                                        XposedBridge.log(TAG + "AMS match: " + mName);
                                        if (retType == boolean.class || retType == Boolean.class) {
                                            param.setResult(true);
                                        }
                                        return;
                                    }
                                }
                            }
                        });
                    } catch (Throwable ignored) {}
                }
            }
        }
    }

    private void hookSmartSuggestions(ClassLoader cl) {
        XposedBridge.log(TAG + "Hooking " + TARGET_PKG);

        try {
            XposedBridge.hookAllMethods(ActivityOptions.class, "setOverrideTaskTransition", new XC_MethodReplacement() {
                @Override
                protected Object replaceHookedMethod(MethodHookParam param) {
                    return param.thisObject;
                }
            });
            XposedBridge.log(TAG + "Hooked ActivityOptions.setOverrideTaskTransition");
        } catch (Throwable t) {
            XposedBridge.log(TAG + "setOverrideTaskTransition hook note: " + t);
        }

        Class<?> spImpl = XposedHelpers.findClassIfExists("android.app.SharedPreferencesImpl", cl);
        if (spImpl != null) {
            try {
                XposedHelpers.findAndHookMethod(spImpl, "getBoolean", String.class, boolean.class, new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        String key = (String) param.args[0];
                        if (key != null && (
                                key.startsWith("custom_cards_agreement_") ||
                                key.equals("contents_custom_card") ||
                                key.equals("custom_card_enabled") ||
                                key.equals("brief_custom_card_enabled"))) {
                            param.setResult(true);
                        }
                    }
                });
                XposedBridge.log(TAG + "Hooked SharedPreferencesImpl.getBoolean for custom cards");
            } catch (Throwable t) {
                XposedBridge.log(TAG + "Failed hooking SharedPreferencesImpl: " + t);
            }
        }
    }
}
