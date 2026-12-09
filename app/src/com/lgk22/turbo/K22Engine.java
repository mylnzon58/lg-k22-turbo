package com.lgk22.turbo;

import android.app.ActivityManager;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Environment;
import android.os.StatFs;
import android.provider.Settings;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class K22Engine {

    public static final String ADB_GRANT_CMD =
            "adb shell pm grant com.lgk22.turbo android.permission.WRITE_SECURE_SETTINGS";

    private static final String DOZE_EXTREME =
            "light_after_inactive_to=30000,light_pre_idle_to=30000,inactive_to=120000,sensing_to=0,locating_to=0,motion_inactive_to=30000";
    private static final String AM_2GB_EXTREME =
            "max_cached_processes=6,background_settle_time=3000,bg_start_timeout=8000,cur_max_cached_processes=6,cur_max_empty_processes=3";

    private static final Set<String> KEEP_ALIVE_PKGS = new HashSet<>(Arrays.asList(
            "com.lgk22.turbo",
            "android",
            "com.android.systemui",
            "com.android.launcher3",
            "com.google.android.inputmethod.latin",
            "com.android.phone",
            "com.android.settings",
            "com.google.android.gms",
            "com.google.android.gsf",
            "com.google.android.apps.authenticator2",
            "com.whatsapp",
            "org.telegram.messenger"
    ));

    private K22Engine() {}

    public static boolean hasSecureSettingsPerm(Context ctx) {
        return ctx.checkSelfPermission("android.permission.WRITE_SECURE_SETTINGS")
                == PackageManager.PERMISSION_GRANTED;
    }

    /** Returns [memAvailKb, memTotalKb, swapUsedKb, swapTotalKb] */
    public static long[] readMemAndZramKb() {
        long total = 0, avail = 0, swapTotal = 0, swapFree = 0;
        try (BufferedReader br = new BufferedReader(new FileReader("/proc/meminfo"))) {
            String line;
            while ((line = br.readLine()) != null) {
                if (line.startsWith("MemTotal:")) total = parseKb(line);
                else if (line.startsWith("MemAvailable:")) avail = parseKb(line);
                else if (line.startsWith("SwapTotal:")) swapTotal = parseKb(line);
                else if (line.startsWith("SwapFree:")) swapFree = parseKb(line);
            }
        } catch (Exception ignored) {}
        long swapUsed = Math.max(0, swapTotal - swapFree);
        return new long[]{avail, total, swapUsed, swapTotal};
    }

    private static long parseKb(String line) {
        String[] parts = line.trim().split("\\s+");
        if (parts.length >= 2) {
            try { return Long.parseLong(parts[1]); } catch (NumberFormatException ignored) {}
        }
        return 0;
    }

    public static long[] readStorageBytes() {
        StatFs sf = new StatFs(Environment.getDataDirectory().getPath());
        return new long[]{sf.getAvailableBytes(), sf.getTotalBytes()};
    }

    public static String readCpuMhz() {
        try (BufferedReader br = new BufferedReader(
                new FileReader("/sys/devices/system/cpu/cpu0/cpufreq/scaling_cur_freq"))) {
            String s = br.readLine();
            if (s != null) return (Long.parseLong(s.trim()) / 1000) + " MHz";
        } catch (Exception ignored) {}
        return null;
    }

    public static int killBackgroundApps(Context ctx, String excludePkg) {
        ActivityManager am = (ActivityManager) ctx.getSystemService(Context.ACTIVITY_SERVICE);
        if (am == null) return 0;
        PackageManager pm = ctx.getPackageManager();
        List<ApplicationInfo> apps = pm.getInstalledApplications(0);
        int count = 0;
        for (ApplicationInfo ai : apps) {
            String pkg = ai.packageName;
            if (KEEP_ALIVE_PKGS.contains(pkg)) continue;
            if (excludePkg != null && excludePkg.equals(pkg)) continue;
            if ((ai.flags & ApplicationInfo.FLAG_SYSTEM) != 0 &&
                    (pkg.startsWith("com.android.providers.") || pkg.startsWith("com.qualcomm.qti.ims"))) {
                continue;
            }
            try {
                am.killBackgroundProcesses(pkg);
                count++;
            } catch (Exception ignored) {}
        }
        System.gc();
        return count;
    }

    public static long[] cleanCachesAndJunk(Context ctx) {
        long bytesFreed = 0, filesDeleted = 0;

        File androidData = new File(Environment.getExternalStorageDirectory(), "Android/data");
        if (androidData.exists() && androidData.isDirectory()) {
            File[] pkgDirs = androidData.listFiles();
            if (pkgDirs != null) {
                for (File pkgDir : pkgDirs) {
                    if (!pkgDir.isDirectory()) continue;
                    long[] r1 = deleteDirContents(new File(pkgDir, "cache"));
                    bytesFreed += r1[0]; filesDeleted += r1[1];
                    long[] r2 = deleteDirContents(new File(pkgDir, "code_cache"));
                    bytesFreed += r2[0]; filesDeleted += r2[1];
                }
            }
        }

        File thumbs = new File(Environment.getExternalStorageDirectory(), "DCIM/.thumbnails");
        if (thumbs.exists() && thumbs.isDirectory()) {
            long[] r3 = deleteDirContents(thumbs);
            bytesFreed += r3[0]; filesDeleted += r3[1];
        }

        long[] r4 = deleteDirContents(ctx.getCacheDir());
        bytesFreed += r4[0]; filesDeleted += r4[1];
        return new long[]{bytesFreed, filesDeleted};
    }

    private static long[] deleteDirContents(File dir) {
        long bytes = 0, files = 0;
        if (dir == null || !dir.exists() || !dir.isDirectory()) return new long[]{0, 0};
        File[] children = dir.listFiles();
        if (children == null) return new long[]{0, 0};
        for (File f : children) {
            if (f.isDirectory()) {
                long[] sub = deleteDirContents(f);
                bytes += sub[0]; files += sub[1];
                f.delete();
            } else {
                long len = f.length();
                if (f.delete()) { bytes += len; files++; }
            }
        }
        return new long[]{bytes, files};
    }

    public static int applyNative2GbProfile(Context ctx, boolean extreme) {
        if (!hasSecureSettingsPerm(ctx)) return -1;
        int applied = 0;
        try {
            Settings.Global.putInt(ctx.getContentResolver(), "tcp_default_init_rwnd", 60); applied++;
            Settings.Global.putInt(ctx.getContentResolver(), "wifi_verbose_logging_enabled", 0); applied++;
            Settings.Global.putInt(ctx.getContentResolver(), "wifi_scan_always_enabled", 0); applied++;
            Settings.Global.putInt(ctx.getContentResolver(), "ble_scan_always_enabled", 0); applied++;
            Settings.Global.putInt(ctx.getContentResolver(), "wifi_wakeup_enabled", 0); applied++;
            Settings.Global.putInt(ctx.getContentResolver(), "wifi_networks_available_notification_on", 0); applied++;
            Settings.Global.putInt(ctx.getContentResolver(), "wifi_sleep_policy", 2); applied++;
            Settings.Global.putInt(ctx.getContentResolver(), "mobile_data_always_on", 0); applied++;
            Settings.Global.putInt(ctx.getContentResolver(), "network_recommendations_enabled", 0); applied++;
            Settings.Global.putInt(ctx.getContentResolver(), "send_action_app_error", 0); applied++;
            Settings.Secure.putInt(ctx.getContentResolver(), "send_action_app_error", 0); applied++;
            Settings.Global.putInt(ctx.getContentResolver(), "activity_starts_logging_enabled", 0); applied++;
            Settings.Global.putInt(ctx.getContentResolver(), "app_standby_enabled", 1); applied++;
            Settings.Global.putInt(ctx.getContentResolver(), "adaptive_battery_management_enabled", 1); applied++;
            Settings.Secure.putInt(ctx.getContentResolver(), "long_press_timeout", 250); applied++;
            Settings.Secure.putInt(ctx.getContentResolver(), "multi_press_timeout", 250); applied++;

            if (extreme) {
                Settings.Global.putString(ctx.getContentResolver(), "activity_manager_constants", AM_2GB_EXTREME); applied++;
                Settings.Global.putString(ctx.getContentResolver(), "device_idle_constants", DOZE_EXTREME); applied++;
            } else {
                Settings.Global.putString(ctx.getContentResolver(), "activity_manager_constants", null);
                Settings.Global.putString(ctx.getContentResolver(), "device_idle_constants", null);
            }
        } catch (Exception ignored) {}
        return applied;
    }

    public static boolean isExtreme2GbActive(Context ctx) {
        try {
            String am = Settings.Global.getString(ctx.getContentResolver(), "activity_manager_constants");
            return am != null && (am.contains("max_cached_processes=6") || am.contains("max_cached_processes=8"));
        } catch (Exception e) {
            return false;
        }
    }

    public static boolean setPrivateDns(Context ctx, String hostname) {
        if (!hasSecureSettingsPerm(ctx)) return false;
        try {
            if (hostname == null || hostname.isEmpty()) {
                Settings.Global.putString(ctx.getContentResolver(), "private_dns_mode", "opportunistic");
                Settings.Global.putString(ctx.getContentResolver(), "private_dns_specifier", "");
            } else {
                Settings.Global.putString(ctx.getContentResolver(), "private_dns_mode", "hostname");
                Settings.Global.putString(ctx.getContentResolver(), "private_dns_specifier", hostname);
            }
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public static String getPrivateDnsLabel(Context ctx) {
        try {
            String mode = Settings.Global.getString(ctx.getContentResolver(), "private_dns_mode");
            String host = Settings.Global.getString(ctx.getContentResolver(), "private_dns_specifier");
            if ("hostname".equals(mode) && host != null && !host.isEmpty()) return host;
        } catch (Exception ignored) {}
        return "Auto";
    }

    public static String pingHost(String host) {
        try {
            Process p = Runtime.getRuntime().exec(new String[]{"/system/bin/ping", "-c", "3", "-W", "2", host});
            BufferedReader br = new BufferedReader(new InputStreamReader(p.getInputStream()));
            String line, rtt = null;
            while ((line = br.readLine()) != null) {
                if (line.contains("rtt") || line.contains("avg")) {
                    int eq = line.indexOf('=');
                    if (eq > 0) {
                        String[] parts = line.substring(eq + 1).trim().split("/");
                        if (parts.length >= 2) rtt = parts[1] + " ms";
                    }
                }
            }
            p.waitFor();
            return rtt != null ? rtt : "sin respuesta";
        } catch (Exception e) {
            return "error";
        }
    }

    public static String runQuickDownloadTestMbps() {
        HttpURLConnection conn = null;
        try {
            URL url = new URL("https://speed.cloudflare.com/__down?bytes=2000000");
            conn = (HttpURLConnection) url.openConnection();
            conn.setConnectTimeout(5000);
            conn.setReadTimeout(8000);
            conn.setRequestProperty("Cache-Control", "no-cache");
            long start = System.nanoTime();
            long total = 0;
            byte[] buf = new byte[16384];
            try (InputStream is = conn.getInputStream()) {
                int n;
                while ((n = is.read(buf)) != -1) total += n;
            }
            double secs = (System.nanoTime() - start) / 1e9;
            if (secs <= 0 || total == 0) return "N/D";
            return String.format(Locale.US, "%.1f Mbps", (total * 8.0) / (secs * 1_000_000.0));
        } catch (Exception e) {
            return "sin conexión";
        } finally {
            if (conn != null) conn.disconnect();
        }
    }
}

