package com.abel.hyperosglass.os4;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.provider.Settings;
import android.util.Log;

/* JADX INFO: loaded from: classes.dex */
public final class CfgChannel {
    public static final String KEY_CFG = "hsg_cfg";
    public static final String KEY_GEOM = "hsg_geom";

    private CfgChannel() {
    }

    public static String encode(Bundle bundle) {
        if (bundle == null) {
            return null;
        }
        StringBuilder sb = new StringBuilder(512);
        sb.append("v=1;");
        for (int i = 0; i < Constants.ALL_PREF_KEYS.length; i++) {
            String str = Constants.ALL_PREF_KEYS[i];
            sb.append(str);
            sb.append('=');
            sb.append(bundle.getBoolean(str, Constants.ALL_PREF_DEFAULTS[i]) ? 1 : 0);
            sb.append(';');
        }
        sb.append("notif_width_ratio=");
        sb.append(bundle.getInt("notif_width_ratio", 77));
        sb.append(";notif_width_ratio_land=");
        sb.append(bundle.getInt("notif_width_ratio_land", 71));
        sb.append(";status_icon_max=");
        sb.append(bundle.getInt("status_icon_max", 5));
        sb.append(";status_icon_dot_mode=");
        sb.append(bundle.getInt("status_icon_dot_mode", 1));
        sb.append(";island_width_scale=");
        sb.append(bundle.getInt(Constants.PREFS_ISLAND_WIDTH_SCALE, Constants.DEFAULT_ISLAND_WIDTH_SCALE));
        sb.append(";global_blur_percent=");
        sb.append(bundle.getInt(Constants.PREFS_GLOBAL_BLUR_PERCENT, Constants.DEFAULT_GLOBAL_BLUR_PERCENT));
        sb.append(';');
        return sb.toString();
    }

    public static Bundle decode(String str) {
        if (str == null || str.isEmpty() || !str.startsWith("v=1;")) {
            return null;
        }
        Bundle bundle = new Bundle();
        try {
            for (String str2 : str.split(";")) {
                int iIndexOf = str2.indexOf(61);
                if (iIndexOf > 0) {
                    String strSubstring = str2.substring(0, iIndexOf);
                    String strSubstring2 = str2.substring(iIndexOf + 1);
                    if ("notif_width_ratio".equals(strSubstring) || "notif_width_ratio_land".equals(strSubstring) || "status_icon_max".equals(strSubstring) || "status_icon_dot_mode".equals(strSubstring) || Constants.PREFS_ISLAND_WIDTH_SCALE.equals(strSubstring) || Constants.PREFS_GLOBAL_BLUR_PERCENT.equals(strSubstring)) {
                        bundle.putInt(strSubstring, Integer.parseInt(strSubstring2));
                    } else {
                        bundle.putBoolean(strSubstring, "1".equals(strSubstring2));
                    }
                }
            }
            for (int i = 0; i < Constants.ALL_PREF_KEYS.length; i++) {
                if (!bundle.containsKey(Constants.ALL_PREF_KEYS[i])) {
                    bundle.putBoolean(Constants.ALL_PREF_KEYS[i], Constants.ALL_PREF_DEFAULTS[i]);
                }
            }
            if (!bundle.containsKey("notif_width_ratio")) {
                bundle.putInt("notif_width_ratio", 77);
            }
            if (!bundle.containsKey("notif_width_ratio_land")) {
                bundle.putInt("notif_width_ratio_land", 71);
            }
            if (!bundle.containsKey("status_icon_max")) {
                bundle.putInt("status_icon_max", 5);
            }
            if (!bundle.containsKey("status_icon_dot_mode")) {
                bundle.putInt("status_icon_dot_mode", 1);
            }
            if (!bundle.containsKey(Constants.PREFS_ISLAND_WIDTH_SCALE)) {
                bundle.putInt(Constants.PREFS_ISLAND_WIDTH_SCALE, Constants.DEFAULT_ISLAND_WIDTH_SCALE);
            }
            if (!bundle.containsKey(Constants.PREFS_GLOBAL_BLUR_PERCENT)) {
                bundle.putInt(Constants.PREFS_GLOBAL_BLUR_PERCENT, Constants.DEFAULT_GLOBAL_BLUR_PERCENT);
            }
            bundle.putBoolean("ok", true);
            return bundle;
        } catch (Throwable unused) {
            return null;
        }
    }

    public static String fromPrefs(SharedPreferences sharedPreferences) {
        Bundle bundle = new Bundle();
        for (int i = 0; i < Constants.ALL_PREF_KEYS.length; i++) {
            bundle.putBoolean(Constants.ALL_PREF_KEYS[i], sharedPreferences.getBoolean(Constants.ALL_PREF_KEYS[i], Constants.ALL_PREF_DEFAULTS[i]));
        }
        bundle.putInt("notif_width_ratio", sharedPreferences.getInt("notif_width_ratio", 77));
        bundle.putInt("notif_width_ratio_land", sharedPreferences.getInt("notif_width_ratio_land", 71));
        bundle.putInt("status_icon_max", sharedPreferences.getInt("status_icon_max", 5));
        bundle.putInt("status_icon_dot_mode", sharedPreferences.getInt("status_icon_dot_mode", 1));
        bundle.putInt(Constants.PREFS_ISLAND_WIDTH_SCALE, sharedPreferences.getInt(Constants.PREFS_ISLAND_WIDTH_SCALE, Constants.DEFAULT_ISLAND_WIDTH_SCALE));
        bundle.putInt(Constants.PREFS_GLOBAL_BLUR_PERCENT, sharedPreferences.getInt(Constants.PREFS_GLOBAL_BLUR_PERCENT, Constants.DEFAULT_GLOBAL_BLUR_PERCENT));
        return encode(bundle);
    }

    public static String readCfg(Context context) {
        try {
            return Settings.System.getString(context.getContentResolver(), "hsg_cfg");
        } catch (Throwable th) {
            Log.w("OS4CFG", "read cfg fail " + String.valueOf(th));
            return null;
        }
    }

    public static boolean writeCfg(Context context, String str) {
        return putSystem(context, "hsg_cfg", str, "cfg");
    }

    private static boolean putSystem(Context context, String str, String str2, String str3) {
        try {
            if (Settings.System.canWrite(context)) {
                return Settings.System.putString(context.getContentResolver(), str, str2);
            }
        } catch (Throwable th) {
            Log.w("OS4CFG", "write " + str3 + " direct fail " + String.valueOf(th));
        }
        Process processExec = null;
        try {
            String strReplace = str2.replace("'", "'\\''");
            processExec = Runtime.getRuntime().exec(new String[]{"su", "-c", "settings put system " + str + " '" + strReplace + "'"});
            int iWaitFor = processExec.waitFor();
            if (iWaitFor != 0) {
                Log.w("OS4CFG", "write " + str3 + " via su rc=" + iWaitFor);
            }
            boolean z = iWaitFor == 0;
            if (processExec != null) {
                processExec.destroy();
            }
            return z;
        } catch (Throwable th2) {
            try {
                Log.w("OS4CFG", "write " + str3 + " via su fail " + String.valueOf(th2));
                return false;
            } finally {
                if (processExec != null) {
                    processExec.destroy();
                }
            }
        }
    }

    public static String readGeom(Context context) {
        try {
            return Settings.System.getString(context.getContentResolver(), "hsg_geom");
        } catch (Throwable unused) {
            return null;
        }
    }

    public static boolean writeGeom(Context context, String str) {
        return putSystem(context, "hsg_geom", str, "geom");
    }
}
