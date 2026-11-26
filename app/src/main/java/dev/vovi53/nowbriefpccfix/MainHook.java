package dev.vovi53.nowbriefpccfix;

import android.app.ActivityOptions;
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
        XposedBridge.log(TAG + "Hooking system_server for PCC Sandbox bypass");

        String[] pccClasses = new String[] {
            "com.android.server.pcc.PccSandboxManagerServiceImpl",
            "com.android.server.pcc.PccSandboxManagerService",
            "com.android.server.pcc.PccSandboxManagerInternal",
            "com.samsung.android.server.pcc.PccSandboxManagerServiceImpl"
        };

        for (String clsName : pccClasses) {
            Class<?> cls = XposedHelpers.findClassIfExists(clsName, cl);
            if (cls == null) continue;

            try {
                XposedBridge.hookAllMethods(cls, "validateAssociationAllowed", new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        for (Object arg : param.args) {
                            if (TARGET_PKG.equals(arg)) {
                                param.setResult(true);
                                return;
                            }
                        }
                    }
                });
                XposedBridge.log(TAG + "Hooked validateAssociationAllowed in " + clsName);
            } catch (Throwable t) {
                XposedBridge.log(TAG + "Failed hooking validateAssociationAllowed in " + clsName + ": " + t);
            }

            try {
                XposedBridge.hookAllMethods(cls, "isAllowedPackage", new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        for (Object arg : param.args) {
                            if (TARGET_PKG.equals(arg)) {
                                param.setResult(true);
                                return;
                            }
                        }
                    }
                });
            } catch (Throwable ignored) {}
        }

        // Fallback: ActivityManagerService.validateAssociationAllowed
        Class<?> ams = XposedHelpers.findClassIfExists("com.android.server.am.ActivityManagerService", cl);
        if (ams != null) {
            try {
                XposedBridge.hookAllMethods(ams, "validateAssociationAllowedLocked", new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        for (Object arg : param.args) {
                            if (TARGET_PKG.equals(arg)) {
                                param.setResult(true);
                                return;
                            }
                        }
                    }
                });
                XposedBridge.log(TAG + "Hooked AMS.validateAssociationAllowedLocked");
            } catch (Throwable ignored) {}
        }
    }

    private void hookSmartSuggestions(ClassLoader cl) {
        XposedBridge.log(TAG + "Hooking " + TARGET_PKG);

        // 1. Prevent SecurityException / IllegalAccessException on overrideTaskTransition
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

        // 2. Keep custom cards agreement & visibility flags locked to true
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
