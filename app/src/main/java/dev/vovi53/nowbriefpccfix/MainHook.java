package dev.vovi53.nowbriefpccfix;

import android.app.ActivityOptions;
import android.content.Intent;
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
            "com.android.server.privatecompute.PccSandboxManagerInternal",
            "com.android.server.pcc.PccSandboxManagerServiceImpl",
            "com.android.server.pcc.PccSandboxManagerService",
            "com.android.server.pcc.PccSandboxManagerInternal",
            "com.samsung.android.server.pcc.PccSandboxManagerServiceImpl"
        };

        String[] allowMethods = new String[] {
            "validateAssociationAllowed",
            "isAllowedPackage",
            "isPackageAllowed",
            "checkAllowedPackage",
            "canStartSandboxProcess",
            "isPccAllowed"
        };

        for (String clsName : pccClasses) {
            Class<?> cls = XposedHelpers.findClassIfExists(clsName, cl);
            if (cls == null) continue;
            XposedBridge.log(TAG + "Found PCC class: " + clsName);

            for (String mName : allowMethods) {
                try {
                    XposedBridge.hookAllMethods(cls, mName, new XC_MethodHook() {
                        @Override
                        protected void beforeHookedMethod(MethodHookParam param) {
                            for (Object arg : param.args) {
                                if (TARGET_PKG.equals(arg) || Integer.valueOf(30133).equals(arg)) {
                                    param.setResult(true);
                                    return;
                                }
                            }
                        }
                    });
                } catch (Throwable ignored) {}
            }
        }

        // Hook AMS / ProcessList / ActivityManagerService checks denying PCC UID start
        String[] amClasses = new String[] {
            "com.android.server.am.ActivityManagerService",
            "com.android.server.am.ProcessList"
        };

        for (String amClsName : amClasses) {
            Class<?> amCls = XposedHelpers.findClassIfExists(amClsName, cl);
            if (amCls == null) continue;

            try {
                XposedBridge.hookAllMethods(amCls, "startProcessLocked", new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        for (Object arg : param.args) {
                            if (arg instanceof String && ((String) arg).contains(TARGET_PKG)) {
                                XposedBridge.log(TAG + "startProcessLocked for " + arg);
                            }
                        }
                    }
                });
            } catch (Throwable ignored) {}

            try {
                XposedBridge.hookAllMethods(amCls, "validateAssociationAllowedLocked", new XC_MethodHook() {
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
