package com.galaxycheck.app;

import android.app.ActivityManager;
import android.app.KeyguardManager;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.hardware.Sensor;
import android.hardware.SensorManager;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Environment;
import android.os.StatFs;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.util.Size;
import android.view.Display;
import android.view.WindowManager;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.InputStreamReader;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.TreeSet;

import static com.galaxycheck.app.Results.BAD;
import static com.galaxycheck.app.Results.INFO;
import static com.galaxycheck.app.Results.OK;
import static com.galaxycheck.app.Results.WARN;

/** Everything the app can learn about the phone without the user doing anything. */
final class Checks {
    private Checks() {}

    private static void a(String key, int level, String title, String detail) {
        Results.add("auto." + key, level, title, detail);
    }

    static void run(Context c, String claim) {
        Results.removePrefix("auto.");
        try { identity(c, claim); } catch (Throwable t) { a("err.id", INFO, "Identity check could not finish", String.valueOf(t)); }
        try { software(c); } catch (Throwable t) { a("err.sw", INFO, "Software check could not finish", String.valueOf(t)); }
        try { battery(c); } catch (Throwable t) { a("err.bat", INFO, "Battery check could not finish", String.valueOf(t)); }
        try { hardware(c); } catch (Throwable t) { a("err.hw", INFO, "Hardware check could not finish", String.valueOf(t)); }
        try { sensors(c); } catch (Throwable t) { a("err.sen", INFO, "Sensor check could not finish", String.valueOf(t)); }
        try { cameras(c); } catch (Throwable t) { a("err.cam", INFO, "Camera check could not finish", String.valueOf(t)); }
        try { display(c); } catch (Throwable t) { a("err.dis", INFO, "Screen check could not finish", String.valueOf(t)); }
    }

    // ---------- helpers ----------

    static String prop(String key) {
        try {
            Process p = Runtime.getRuntime().exec(new String[]{"getprop", key});
            BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()));
            String s = r.readLine();
            r.close();
            p.destroy();
            return s == null ? "" : s.trim();
        } catch (Throwable t) {
            return "";
        }
    }

    private static String readFile(String path) {
        try {
            File f = new File(path);
            if (!f.exists() || !f.canRead()) return "";
            BufferedReader r = new BufferedReader(new FileReader(f));
            String s = r.readLine();
            r.close();
            return s == null ? "" : s.trim();
        } catch (Throwable t) {
            return "";
        }
    }

    private static String fmtDate(long v) {
        if (v <= 0) return "";
        long ms = v > 100000000000L ? v : v * 1000L;
        return new SimpleDateFormat("d MMM yyyy", Locale.US).format(new Date(ms));
    }

    private static String region(String model) {
        String m = model == null ? "" : model.toUpperCase(Locale.US);
        java.util.regex.Matcher x = java.util.regex.Pattern.compile("^SM-[A-Z]\\d{3,4}([A-Z0-9]{0,2})").matcher(m);
        if (!x.find()) return null;
        String s = x.group(1);
        switch (s) {
            case "B": return "international model (Europe and Asia)";
            case "U": return "US carrier model";
            case "U1": return "US unlocked model";
            case "N": return "Korean model";
            case "W": return "Canadian model";
            case "0": return "Chinese model";
            default: return null;
        }
    }

    // ---------- identity ----------

    private static void identity(Context c, String claim) {
        String man = Build.MANUFACTURER, model = Build.MODEL;
        boolean samsung = "samsung".equalsIgnoreCase(man);
        if (!samsung) {
            a("brand", BAD, "Not made by Samsung", "This phone reports its maker as \"" + man + "\" (" + model + ").");
        } else if (!model.toUpperCase(Locale.US).startsWith("SM-")) {
            a("model", WARN, "Unusual model code: " + model, "Galaxy phones report a code starting with SM-.");
        } else {
            String r = region(model);
            a("model", OK, "Samsung model " + model, r != null ? "This is the " + r + ". Make sure it matches the box and works on your SIM." : "Samsung-style model code.");
            if (r != null && r.startsWith("US"))
                a("usmodel", WARN, "US-market model", "US models can lack local network bands and may be carrier locked. Confirm it is unlocked and works on your SIM.");
        }
        if (samsung && !Build.FINGERPRINT.toLowerCase(Locale.US).startsWith("samsung/"))
            a("fp", BAD, "Build fingerprint is not Samsung's", "Fingerprint: " + Build.FINGERPRINT + ". Software from another source was installed.");
        PackageManager pm = c.getPackageManager();
        if (samsung && !pm.hasSystemFeature("com.samsung.feature.samsung_experience_mobile"))
            a("exp", WARN, "Samsung software marker missing", "Genuine One UI software declares a Samsung experience feature. This phone does not. It may run custom or non-Samsung software.");
        // Different parts of the system should all report the same model.
        String[] keys = {"ro.product.model", "ro.product.system.model", "ro.product.vendor.model", "ro.product.odm.model", "ro.product.product.model"};
        HashSet<String> models = new HashSet<>();
        StringBuilder sb = new StringBuilder();
        for (String k : keys) {
            String v = prop(k);
            if (!v.isEmpty()) { models.add(v); sb.append(k.replace("ro.product.", "")).append("=").append(v).append("  "); }
        }
        if (models.size() > 1)
            a("modelmix", WARN, "System partitions disagree on the model", sb.toString().trim() + ". Mixed values usually mean the software was re-flashed.");
        else if (models.size() == 1)
            a("modelmix", OK, "Model is consistent across the system", sb.toString().trim());
        String csc = prop("ro.csc.sales_code"), cty = prop("ro.csc.country_code");
        if (!csc.isEmpty() || !cty.isEmpty())
            a("csc", INFO, "Region code (CSC): " + csc + (cty.isEmpty() ? "" : ", " + cty), "Compare with the country the phone was sold in. A foreign code is normal for imported phones.");
        if (claim != null && !claim.isEmpty()) {
            String x = claim.toUpperCase(Locale.US).replaceAll("[^A-Z0-9]", "");
            String y = model.toUpperCase(Locale.US).replaceAll("[^A-Z0-9]", "");
            if (x.equals(y)) a("claim", OK, "Model matches what the seller said", "Both are " + model + ".");
            else if (x.length() >= 8 && y.length() >= 8 && x.substring(0, 8).equals(y.substring(0, 8)))
                a("claim", WARN, "Same phone, different region code", "Seller said " + claim + ", the phone reports " + model + ". Ask which regional version it is.");
            else a("claim", BAD, "Model does not match the seller", "Seller said " + claim + ", the phone reports " + model + ".");
        }
    }

    // ---------- software integrity ----------

    private static void software(Context c) {
        String vbs = prop("ro.boot.verifiedbootstate");
        if (vbs.isEmpty()) a("vbs", INFO, "Boot verification state not readable", "This phone does not let apps read it.");
        else if (vbs.equals("green")) a("vbs", OK, "Verified boot: green", "The system software is untouched and signed by Samsung.");
        else a("vbs", BAD, "Verified boot: " + vbs, "Orange means the bootloader is unlocked. Yellow or red means the system was changed. Custom software is installed or was installed.");
        String locked = prop("ro.boot.flash.locked");
        String dev = prop("ro.boot.vbmeta.device_state");
        if (locked.equals("0") || dev.equals("unlocked")) a("bl", BAD, "Bootloader is unlocked", "An unlocked bootloader is how custom software and root are installed.");
        else if (locked.equals("1") || dev.equals("locked")) a("bl", OK, "Bootloader is locked", "Normal for a phone that has not been modified.");
        String wb = prop("ro.boot.warranty_bit");
        if (wb.isEmpty()) wb = prop("ro.warranty_bit");
        if (wb.equals("1")) a("knox", BAD, "Knox warranty bit is tripped", "Samsung's Knox fuse blew, which happens when unofficial software was flashed. It cannot be reset. Samsung Pay and Secure Folder may stop working.");
        else if (wb.equals("0")) a("knox", OK, "Knox warranty bit is intact", "No unofficial software has been flashed.");
        else a("knox", INFO, "Knox warranty bit not readable", "This phone does not let apps read it. Check it in Download mode: it should show Warranty Void 0x0.");
        String em = prop("ro.boot.em.status");
        if (!em.isEmpty() && !em.equals("0x0")) a("em", WARN, "Service status flag is " + em, "Samsung's Settings, About phone, Software information should say Official. A different flag can mean custom software.");
        String tags = Build.TAGS == null ? "" : Build.TAGS;
        if (tags.contains("test-keys")) a("tags", BAD, "Build is signed with test keys", "Official Samsung software uses release keys. This is a custom or modified system.");
        if (prop("ro.debuggable").equals("1")) a("dbg", BAD, "System is in debuggable mode", "Official phones are not debuggable. This is a developer or modified build.");
        // su binaries
        String[] su = {"/system/bin/su", "/system/xbin/su", "/sbin/su", "/system/sbin/su", "/vendor/bin/su", "/su/bin/su", "/data/local/xbin/su", "/data/local/bin/su", "/system/app/Superuser.apk"};
        ArrayList<String> found = new ArrayList<>();
        for (String p : su) if (new File(p).exists()) found.add(p);
        PackageManager pm = c.getPackageManager();
        String[] rootPkgs = {"com.topjohnwu.magisk", "io.github.vvb2060.magisk", "me.weishu.kernelsu", "eu.chainfire.supersu", "com.koushikdutta.superuser", "com.noshufou.android.su", "com.kingroot.kinguser", "com.kingo.root"};
        for (String p : rootPkgs) {
            try { pm.getPackageInfo(p, 0); found.add(p); } catch (Throwable ignored) {}
        }
        if (!found.isEmpty()) a("root", BAD, "Root traces found", found.toString());
        else a("root", OK, "No obvious root traces", "No su binary or known root app found. Tools that hide root can still pass this check.");
        // developer options and adb
        try {
            int adb = Settings.Global.getInt(c.getContentResolver(), Settings.Global.ADB_ENABLED, 0);
            int dv = Settings.Global.getInt(c.getContentResolver(), Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0);
            if (adb == 1) a("adb", WARN, "USB debugging is on", "A seller may use it to install things. Turn it off after a factory reset.");
            else if (dv == 1) a("dev", INFO, "Developer options are on", "Not harmful, but it often means the phone was used by a technician.");
        } catch (Throwable ignored) {}
        // security patch
        String sp = Build.VERSION.SECURITY_PATCH;
        try {
            Date d = new SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(sp);
            long months = (System.currentTimeMillis() - d.getTime()) / (30L * 24 * 3600 * 1000);
            if (months > 18) a("patch", WARN, "Old security patch: " + sp, "About " + months + " months old. The phone no longer gets updates, or its software is not up to date. Try Settings, Software update.");
            else a("patch", OK, "Security patch: " + sp, "Android " + Build.VERSION.RELEASE + ", recent enough.");
        } catch (Throwable t) {
            a("patch", INFO, "Android " + Build.VERSION.RELEASE, "Security patch: " + sp);
        }
        // locks
        KeyguardManager km = (KeyguardManager) c.getSystemService(Context.KEYGUARD_SERVICE);
        if (km != null && km.isDeviceSecure())
            a("lock", WARN, "A screen lock is set", "The seller's PIN, pattern or fingerprint is still on. Make them remove it and factory reset before you pay, or the phone may stay locked to their account.");
        DevicePolicyManager dpm = (DevicePolicyManager) c.getSystemService(Context.DEVICE_POLICY_SERVICE);
        if (dpm != null) {
            List<ComponentName> admins = dpm.getActiveAdmins();
            if (admins != null && !admins.isEmpty()) {
                StringBuilder sb = new StringBuilder();
                for (ComponentName n : admins) sb.append(n.getPackageName()).append(" ");
                a("admin", WARN, "Device administrator apps are active", sb.toString().trim() + ". Company management or an installment lock can restrict or remotely lock the phone.");
            } else a("admin", OK, "No device administrator apps", "Nothing is managing this phone.");
        }
    }

    // ---------- battery ----------

    private static void battery(Context c) {
        BatteryManager bm = (BatteryManager) c.getSystemService(Context.BATTERY_SERVICE);
        Intent i = c.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (i == null || bm == null) { a("bat", INFO, "Battery not readable", ""); return; }
        int health = i.getIntExtra(BatteryManager.EXTRA_HEALTH, 0);
        int tempTenth = i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0);
        int mv = i.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0);
        int level = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
        long cc = bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER);
        String hs;
        switch (health) {
            case BatteryManager.BATTERY_HEALTH_GOOD: hs = "Good"; break;
            case BatteryManager.BATTERY_HEALTH_OVERHEAT: hs = "Overheating"; break;
            case BatteryManager.BATTERY_HEALTH_DEAD: hs = "Dead"; break;
            case BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE: hs = "Over voltage"; break;
            case BatteryManager.BATTERY_HEALTH_COLD: hs = "Too cold"; break;
            case BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE: hs = "Failure"; break;
            default: hs = "Unknown";
        }
        if (health == BatteryManager.BATTERY_HEALTH_GOOD) a("bstate", OK, "Battery status: Good", "Android's own battery status. It only turns bad when the battery is badly worn.");
        else if (health == BatteryManager.BATTERY_HEALTH_COLD || health == BatteryManager.BATTERY_HEALTH_OVERHEAT) a("bstate", WARN, "Battery status: " + hs, "Temperature is " + (tempTenth / 10.0) + " °C. Test again at room temperature.");
        else a("bstate", BAD, "Battery status: " + hs, "Android reports the battery as faulty.");
        if (tempTenth / 10.0 > 45) a("btemp", WARN, "Battery is hot: " + (tempTenth / 10.0) + " °C", "Let it cool and scan again.");
        a("bvolt", INFO, "Battery " + level + "%, " + (mv / 1000.0) + " V", "Charge counter reads " + (cc / 1000) + " mAh.");

        int soh = -1, cycles = -1;
        long mfg = 0, first = 0;
        if (Build.VERSION.SDK_INT >= 34) {
            try {
                soh = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_STATE_OF_HEALTH);
                mfg = bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_MANUFACTURING_DATE);
                first = bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_FIRST_USAGE_DATE);
                cycles = i.getIntExtra(BatteryManager.EXTRA_CYCLE_COUNT, -1);
            } catch (Throwable ignored) {}
        }
        if (cycles < 0) {
            String[] paths = {"/sys/class/power_supply/battery/batt_cycle", "/sys/class/power_supply/battery/battery_cycle", "/sys/class/power_supply/battery/cycle_count", "/sys/class/power_supply/battery/fg_cycle"};
            for (String p : paths) {
                String v = readFile(p);
                try { if (!v.isEmpty()) { cycles = Integer.parseInt(v.trim()); break; } } catch (Throwable ignored) {}
            }
        }
        if (soh >= 1 && soh <= 100) {
            if (soh >= 90) a("bsoh", OK, "Battery health: " + soh + "%", "Very good.");
            else if (soh >= 80) a("bsoh", OK, "Battery health: " + soh + "%", "Fine for daily use.");
            else if (soh >= 70) a("bsoh", WARN, "Battery health: " + soh + "%", "Weak. Budget for a replacement and lower the price.");
            else a("bsoh", BAD, "Battery health: " + soh + "%", "Poor. It needs replacing.");
        }
        if (cycles >= 0) {
            if (cycles > 800) a("bcyc", WARN, "Battery cycles: " + cycles, "Heavy use. Samsung rates its batteries for about 1,200 to 2,000 cycles to 80% health.");
            else a("bcyc", OK, "Battery cycles: " + cycles, "Normal wear.");
        }
        if (first > 0 || mfg > 0) {
            String txt = (mfg > 0 ? "Made " + fmtDate(mfg) : "") + (mfg > 0 && first > 0 ? ", " : "") + (first > 0 ? "first used " + fmtDate(first) : "");
            a("bdate", INFO, "Battery dates: " + txt, "If the battery's first use is much newer than the phone itself, the battery was replaced. Samsung's repair tool also resets the cycle count after a replacement, so very few cycles on an old phone is a warning sign.");
            if (first > 0 && cycles >= 0) {
                long ms = first > 100000000000L ? first : first * 1000L;
                long days = (System.currentTimeMillis() - ms) / 86400000L;
                if (days > 365 && cycles < days * 0.25)
                    a("blow", WARN, "Few cycles for the battery's age", cycles + " cycles in about " + (days / 30) + " months. The phone was barely used, or the counter was reset by a battery replacement.");
            }
        }
        if (soh < 1 && cycles < 0 && Build.VERSION.SDK_INT < 34)
            a("bnote", INFO, "Battery health is not offered by this Android version", "Phones below Android 14 do not give apps the battery health or cycle count. Use Settings, Battery, Battery information or Samsung Members, Phone diagnostics. An estimate follows.");
        // estimate from charge counter against design capacity
        double design = designCapacityMah(c);
        if (design > 0 && level >= 20 && level <= 90 && cc > 0) {
            double full = (cc / 1000.0) / (level / 100.0);
            double pct = full / design * 100.0;
            if (pct > 30 && pct < 130) {
                String d = "Estimated full capacity " + Math.round(full) + " mAh of " + Math.round(design) + " mAh. Rough. It is more accurate between 30% and 80% charge.";
                if (pct >= 80) a("best", OK, "Estimated capacity: about " + Math.min(100, Math.round(pct)) + "%", d);
                else if (pct >= 70) a("best", WARN, "Estimated capacity: about " + Math.round(pct) + "%", d);
                else a("best", BAD, "Estimated capacity: about " + Math.round(pct) + "%", d);
            }
        } else if (design > 0 && soh < 1) {
            a("best", INFO, "Capacity estimate needs 20% to 90% charge", "Design capacity is " + Math.round(design) + " mAh. Scan again when the battery is in that range.");
        }
    }

    static double designCapacityMah(Context c) {
        try {
            Class<?> k = Class.forName("com.android.internal.os.PowerProfile");
            Object o = k.getConstructor(Context.class).newInstance(c);
            return (Double) k.getMethod("getBatteryCapacity").invoke(o);
        } catch (Throwable t) {
            return -1;
        }
    }

    // ---------- hardware ----------

    private static void hardware(Context c) {
        ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
        ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
        am.getMemoryInfo(mi);
        double gb = mi.totalMem / 1e9;
        int[] marks = {2, 3, 4, 6, 8, 12, 16, 24};
        int ram = marks[marks.length - 1];
        for (int m : marks) if (gb <= m + 0.2) { ram = m; break; }
        StatFs fs = new StatFs(Environment.getDataDirectory().getPath());
        double total = fs.getTotalBytes() / 1e9;
        int[] sm = {16, 32, 64, 128, 256, 512, 1024};
        int stor = sm[sm.length - 1];
        for (int m : sm) if (total <= m) { stor = m; break; }
        a("mem", INFO, "About " + ram + " GB RAM and " + stor + " GB storage", "Measured " + String.format(Locale.US, "%.1f", gb) + " GB RAM and " + String.format(Locale.US, "%.0f", total) + " GB usable storage. Compare with the listing and the model's spec sheet. Fake phones often claim more than they have.");
        String soc = Build.VERSION.SDK_INT >= 31 ? (Build.SOC_MANUFACTURER + " " + Build.SOC_MODEL) : "";
        String abi = Build.SUPPORTED_ABIS.length > 0 ? Build.SUPPORTED_ABIS[0] : "";
        String maxf = readFile("/sys/devices/system/cpu/cpu0/cpufreq/cpuinfo_max_freq");
        a("cpu", INFO, "Chip: " + (soc.trim().isEmpty() ? Build.HARDWARE : soc.trim()), Runtime.getRuntime().availableProcessors() + " cores, " + abi + ", board " + Build.BOARD + (maxf.isEmpty() ? "" : ", core 0 max " + maxf + " kHz") + ". Look up your model's chip and confirm it matches.");
        if (!abi.contains("64")) a("abi", WARN, "Phone is not 64-bit", "All modern Galaxy phones are 64-bit. This is very old or a clone.");
        if (Runtime.getRuntime().availableProcessors() < 8 && Build.MODEL.toUpperCase(Locale.US).matches("^SM-[SNGZF]\\d.*"))
            a("cores", WARN, "Fewer CPU cores than expected", Runtime.getRuntime().availableProcessors() + " cores on a flagship model that normally has 8.");
        PackageManager pm = c.getPackageManager();
        a("fpfeat", pm.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT) ? INFO : WARN,
                pm.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT) ? "Fingerprint hardware present" : "No fingerprint hardware reported",
                pm.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT) ? "Register a finger and unlock several times. Replaced screens often break the in-display sensor." : "Most Galaxy phones after 2017 have one. A replaced screen or board may have lost it.");
    }

    // ---------- sensors ----------

    private static void sensors(Context c) {
        SensorManager sm = (SensorManager) c.getSystemService(Context.SENSOR_SERVICE);
        List<Sensor> all = sm.getSensorList(Sensor.TYPE_ALL);
        int[] types = {Sensor.TYPE_ACCELEROMETER, Sensor.TYPE_GYROSCOPE, Sensor.TYPE_MAGNETIC_FIELD, Sensor.TYPE_PROXIMITY, Sensor.TYPE_LIGHT};
        String[] names = {"accelerometer", "gyroscope", "compass", "proximity", "light"};
        ArrayList<String> missing = new ArrayList<>();
        for (int k = 0; k < types.length; k++) if (sm.getDefaultSensor(types[k]) == null) missing.add(names[k]);
        if (!missing.isEmpty()) a("senmiss", WARN, "Missing sensors: " + missing, "Real Galaxy phones have all of these. A missing sensor points to a clone, a damaged board or a bad screen replacement (the proximity and light sensors sit behind the screen).");
        else a("senmiss", OK, "Core sensors are present", "Accelerometer, gyroscope, compass, proximity and light sensors all exist. " + all.size() + " sensors in total.");
        boolean baro = sm.getDefaultSensor(Sensor.TYPE_PRESSURE) != null;
        if (!baro && Build.MODEL.toUpperCase(Locale.US).matches("^SM-[SNGF]9\\d.*"))
            a("baro", WARN, "No barometer", "Galaxy S and Note flagships have one. It is also used by the seal test below.");
        int aosp = 0;
        for (Sensor s : all) if (s.getVendor() != null && s.getVendor().toLowerCase(Locale.US).contains("aosp")) aosp++;
        if (aosp >= 3) a("aosp", WARN, "Sensors look simulated", aosp + " sensors come from the Android open source vendor. That is typical of emulators and clones.");
    }

    // ---------- cameras ----------

    private static void cameras(Context c) throws Exception {
        CameraManager cm = (CameraManager) c.getSystemService(Context.CAMERA_SERVICE);
        ArrayList<String> rear = new ArrayList<>(), front = new ArrayList<>();
        HashSet<String> seen = new HashSet<>();
        for (String id : cm.getCameraIdList()) {
            CameraCharacteristics ch = cm.getCameraCharacteristics(id);
            Integer face = ch.get(CameraCharacteristics.LENS_FACING);
            Size s = ch.get(CameraCharacteristics.SENSOR_INFO_PIXEL_ARRAY_SIZE);
            String mp = s == null ? "?" : Math.round(s.getWidth() * (double) s.getHeight() / 1e6) + " MP";
            if (face != null && face == CameraCharacteristics.LENS_FACING_FRONT) front.add(mp); else rear.add(mp);
        }
        if (rear.isEmpty()) a("cam", BAD, "No rear camera found", "The phone reports none. The camera module may be missing or damaged.");
        else a("cam", INFO, "Cameras: rear " + rear + ", front " + front, "Compare with the model's spec. Fewer lenses or lower megapixels than advertised means a different part. Open the camera app and test each lens, flash and zoom.");
    }

    // ---------- screen ----------

    private static void display(Context c) {
        WindowManager wm = (WindowManager) c.getSystemService(Context.WINDOW_SERVICE);
        Display d = wm.getDefaultDisplay();
        DisplayMetrics m = new DisplayMetrics();
        d.getRealMetrics(m);
        int w = Math.min(m.widthPixels, m.heightPixels), h = Math.max(m.widthPixels, m.heightPixels);
        TreeSet<Integer> hz = new TreeSet<>();
        for (Display.Mode mode : d.getSupportedModes()) hz.add(Math.round(mode.getRefreshRate()));
        boolean wide = c.getResources().getConfiguration().isScreenWideColorGamut();
        a("screen", INFO, "Screen " + w + " × " + h + ", refresh rates " + hz + " Hz", (wide ? "Wide colour gamut. " : "Standard colours. ") + "Density " + m.densityDpi + " dpi. S-series, Note and Z phones from 2020 offer 120 Hz. A lower maximum than the model's spec means a different screen was fitted.");
        if (w < 1000 && Build.MODEL.toUpperCase(Locale.US).matches("^SM-[SN]9\\d.*"))
            a("res", WARN, "Low resolution for an S-series phone", "An S or Note phone should be at least 1080 pixels wide. This can be a clone or a lower-grade screen.");
        int tp = c.getPackageManager().hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN_MULTITOUCH_JAZZHAND) ? 5 : 0;
        if (tp == 0) a("mt", WARN, "Touch controller does not report 5-finger touch", "Galaxy phones do. A weak replacement screen may not.");
    }
}
