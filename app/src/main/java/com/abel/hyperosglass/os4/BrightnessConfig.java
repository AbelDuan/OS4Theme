package com.abel.hyperosglass.os4;

import java.io.File;
import java.io.FileInputStream;
import java.util.Properties;

/**
 * Live-tunable AOD brightness policy for the system_server side.
 *
 * File: /data/adb/aodfullfix/brightness.conf (key=value, re-read on mtime change)
 *
 *   enabled=1|0     master switch, default 0 when the file is missing
 *   gain=1.8        linear gain applied to the incoming doze/aod brightness
 *   floor=0.0       lower clamp (before gain)
 *   ceiling=0.14    upper clamp (after gain)
 *   log=1           throttle log the applied mapping
 *
 * Everything here only scales the brightness *value*; no display state machine
 * field is touched.
 */
public final class BrightnessConfig {

    /**
     * system_server (u:r:system_server) cannot read /data/adb, so the policy file
     * lives under /data/system. The legacy /data/adb path is kept as a fallback for
     * manual tests started from a root shell.
     */
    static final String[] PATHS = {
            "/data/system/aodfullfix/brightness.conf",
            "/data/local/tmp/aodfullfix_brightness.conf",
    };

    boolean enabled = false;
    float gain = 1.8f;
    float floor = 0.0f;
    float ceiling = 0.14f;
    boolean log = true;

    private static volatile BrightnessConfig sCache;
    private static volatile long sStamp = Long.MIN_VALUE;

    private static File confFile() {
        for (String p : PATHS) {
            try {
                File f = new File(p);
                if (f.exists()) {
                    return f;
                }
            } catch (Throwable ignored) {
            }
        }
        return new File(PATHS[0]);
    }

    static BrightnessConfig current() {
        long stamp = -1L;
        try {
            File f = confFile();
            stamp = f.exists() ? f.lastModified() : -1L;
        } catch (Throwable ignored) {
        }
        BrightnessConfig c = sCache;
        if (c != null && stamp == sStamp) {
            return c;
        }
        synchronized (BrightnessConfig.class) {
            if (sCache != null && stamp == sStamp) {
                return sCache;
            }
            BrightnessConfig fresh = load();
            sStamp = stamp;
            sCache = fresh;
            return fresh;
        }
    }

    private static BrightnessConfig load() {
        BrightnessConfig c = new BrightnessConfig();
        Properties p = new Properties();
        FileInputStream in = null;
        try {
            File f = confFile();
            if (!f.exists()) {
                return c;                     // enabled == false on purpose
            }
            in = new FileInputStream(f);
            p.load(in);
        } catch (Throwable ignored) {
            return c;
        } finally {
            if (in != null) {
                try {
                    in.close();
                } catch (Throwable ignored) {
                }
            }
        }
        c.enabled = bool(p, "enabled", false);
        c.gain = num(p, "gain", 1.8f);
        c.floor = num(p, "floor", 0.0f);
        c.ceiling = num(p, "ceiling", 0.14f);
        c.log = bool(p, "log", true);
        if (c.gain <= 0f) {
            c.gain = 1.0f;
        }
        if (c.ceiling <= 0f) {
            c.ceiling = 1.0f;
        }
        if (c.floor > c.ceiling) {
            c.floor = c.ceiling;
        }
        return c;
    }

    private static boolean bool(Properties p, String k, boolean def) {
        String v = p.getProperty(k);
        if (v == null) {
            return def;
        }
        v = v.trim();
        return "1".equals(v) || "true".equalsIgnoreCase(v) || "on".equalsIgnoreCase(v)
                || "yes".equalsIgnoreCase(v);
    }

    private static float num(Properties p, String k, float def) {
        String v = p.getProperty(k);
        if (v == null) {
            return def;
        }
        try {
            return Float.parseFloat(v.trim());
        } catch (Throwable t) {
            return def;
        }
    }

    /** incoming doze brightness (0..1) -> remapped value, clamped. */
    float map(float in) {
        if (!enabled) {
            return in;
        }
        float v = in;
        if (v < floor) {
            v = floor;
        }
        v = v * gain;
        if (v > ceiling) {
            v = ceiling;
        }
        if (v < 0f) {
            v = 0f;
        }
        if (v > 1f) {
            v = 1f;
        }
        return v;
    }
}
