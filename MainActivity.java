package com.galaxycheck.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.BatteryManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.text.InputType;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Locale;

public class MainActivity extends Activity {
    private static final int BG = 0xFFF2F4F7, FG = 0xFF14181F, MUTED = 0xFF5A6473, LINE = 0xFFD9DEE6, ACCENT = 0xFF2447C4;
    private float density;
    private LinearLayout box, finds;
    private LinearLayout verdictCard;
    private TextView verdictT, verdictS, drainT;
    private EditText claim;
    private Button runBtn;
    private SharedPreferences prefs;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean draining = false;

    private int dp(int v) { return Math.round(v * density); }

    private TextView tv(String s, int size, boolean bold, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private LinearLayout card() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable g = new GradientDrawable();
        g.setColor(Color.WHITE);
        g.setCornerRadius(dp(10));
        g.setStroke(dp(1), LINE);
        l.setBackground(g);
        l.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(10);
        l.setLayoutParams(lp);
        return l;
    }

    private Button button(String s, View.OnClickListener l, boolean primary) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextSize(15);
        GradientDrawable g = new GradientDrawable();
        g.setCornerRadius(dp(10));
        g.setColor(primary ? ACCENT : Color.WHITE);
        g.setStroke(dp(1), primary ? ACCENT : LINE);
        b.setBackground(g);
        b.setTextColor(primary ? Color.WHITE : FG);
        b.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(50));
        lp.topMargin = dp(8);
        b.setLayoutParams(lp);
        return b;
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        density = getResources().getDisplayMetrics().density;
        prefs = getSharedPreferences("gc", MODE_PRIVATE);
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(BG);
        box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(24), dp(16), dp(40));
        sv.addView(box);
        setContentView(sv);

        box.addView(tv("Galaxy Check", 28, true, FG));
        TextView lead = tv("Install this on the phone you want to buy. It reads the battery, the boot and Knox state, the hardware and the sensors by itself, then walks you through a few tests.", 15, false, MUTED);
        lead.setPadding(0, dp(6), 0, dp(4));
        box.addView(lead);

        LinearLayout c1 = card();
        c1.addView(tv("What the seller says it is (optional)", 13, false, MUTED));
        claim = new EditText(this);
        claim.setHint("Model code, e.g. SM-S911B");
        claim.setSingleLine(true);
        claim.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
        claim.setText(prefs.getString("claim", ""));
        c1.addView(claim);
        runBtn = button("Run full scan", v -> scan(), true);
        c1.addView(runBtn);
        box.addView(c1);

        verdictCard = card();
        verdictT = tv("", 20, true, FG);
        verdictS = tv("", 14, false, MUTED);
        verdictCard.addView(verdictT);
        verdictCard.addView(verdictS);
        verdictCard.setVisibility(View.GONE);
        box.addView(verdictCard);

        finds = new LinearLayout(this);
        finds.setOrientation(LinearLayout.VERTICAL);
        box.addView(finds);

        TextView th = tv("Tests you do with the phone", 20, true, FG);
        th.setPadding(0, dp(24), 0, 0);
        box.addView(th);
        box.addView(tv("Run the scan first. Each test adds its result to the list above.", 14, false, MUTED));
        box.addView(button("Touch test", v -> startActivity(new Intent(this, TouchTestActivity.class)), false));
        box.addView(button("Screen colour test", v -> startActivity(new Intent(this, ColorTestActivity.class)), false));
        box.addView(button("Sensor test", v -> startActivity(new Intent(this, SensorTestActivity.class)), false));
        box.addView(button("Seal test (barometer)", v -> startActivity(new Intent(this, PressureTestActivity.class)), false));
        box.addView(button("Vibration test", v -> vibrationTest(), false));
        box.addView(button("Speaker test", v -> speakerTest(), false));
        box.addView(button("Flashlight test", v -> flashTest(), false));
        box.addView(button("Charger speed test (plug in a charger)", v -> chargeTest(), false));
        box.addView(button("Battery drain test, 5 minutes (unplugged)", v -> drainTest(), false));
        drainT = tv("", 14, false, MUTED);
        drainT.setPadding(0, dp(8), 0, 0);
        box.addView(drainT);
        box.addView(button("Share report", v -> share(), true));

        TextView foot = tv("What no app can read: the IMEI (use *#06# and check it with PTA), the seller's Samsung and Google accounts, and the part numbers inside the phone. Only a Samsung service centre can confirm an original screen or board. The seal test is a hint, not a water resistance measurement.", 12, false, MUTED);
        foot.setPadding(0, dp(20), 0, 0);
        box.addView(foot);
        render();
    }

    @Override protected void onResume() { super.onResume(); render(); }

    private void scan() {
        runBtn.setEnabled(false);
        runBtn.setText("Scanning…");
        prefs.edit().putString("claim", claim.getText().toString().trim()).apply();
        final String cl = claim.getText().toString().trim();
        final Context app = getApplicationContext();
        new Thread(() -> {
            Checks.run(app, cl);
            runOnUiThread(() -> { render(); runBtn.setEnabled(true); runBtn.setText("Run full scan again"); });
        }).start();
    }

    private int levelColor(int l) {
        switch (l) { case Results.BAD: return 0xFFB3261E; case Results.WARN: return 0xFF8A5A00; case Results.OK: return 0xFF17784A; default: return ACCENT; }
    }

    private int levelBg(int l) {
        switch (l) { case Results.BAD: return 0xFFFBE3E1; case Results.WARN: return 0xFFFDF0CF; case Results.OK: return 0xFFE0F3E8; default: return 0xFFE6ECFB; }
    }

    private String levelName(int l) {
        switch (l) { case Results.BAD: return "PROBLEM"; case Results.WARN: return "CHECK"; case Results.OK: return "OK"; default: return "INFO"; }
    }

    private void render() {
        finds.removeAllViews();
        ArrayList<Results.F> copy;
        synchronized (Results.class) { copy = new ArrayList<>(Results.list); }
        Collections.sort(copy, new Comparator<Results.F>() {
            @Override public int compare(Results.F a, Results.F b) { return Integer.compare(order(a.level), order(b.level)); }
            int order(int l) { return l == Results.BAD ? 0 : l == Results.WARN ? 1 : l == Results.OK ? 2 : 3; }
        });
        for (Results.F f : copy) {
            LinearLayout c = card();
            TextView tag = tv(levelName(f.level), 11, true, levelColor(f.level));
            GradientDrawable g = new GradientDrawable();
            g.setColor(levelBg(f.level));
            g.setCornerRadius(dp(5));
            tag.setBackground(g);
            tag.setPadding(dp(7), dp(2), dp(7), dp(2));
            LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(-2, -2);
            tp.bottomMargin = dp(6);
            c.addView(tag, tp);
            c.addView(tv(f.title, 16, true, FG));
            TextView d = tv(f.detail, 14, false, MUTED);
            d.setPadding(0, dp(3), 0, 0);
            c.addView(d);
            finds.addView(c);
        }
        int bad = Results.count(Results.BAD), warn = Results.count(Results.WARN);
        if (copy.isEmpty()) { verdictCard.setVisibility(View.GONE); return; }
        verdictCard.setVisibility(View.VISIBLE);
        if (bad > 0) {
            verdictT.setText(bad + " problem" + (bad > 1 ? "s" : "") + " found");
            verdictT.setTextColor(levelColor(Results.BAD));
            verdictS.setText("Do not pay until the seller explains these.");
        } else if (warn > 0) {
            verdictT.setText(warn + " thing" + (warn > 1 ? "s" : "") + " to check");
            verdictT.setTextColor(levelColor(Results.WARN));
            verdictS.setText("Not conclusive. Ask the seller about the items marked CHECK.");
        } else {
            verdictT.setText("No problems found so far");
            verdictT.setTextColor(levelColor(Results.OK));
            verdictS.setText("Now run the tests below.");
        }
    }

    private void ask(String msg, String key, String okTitle, String badTitle, String badDetail) {
        new AlertDialog.Builder(this).setMessage(msg).setCancelable(false)
                .setPositiveButton("Yes", (d, w) -> { Results.add(key, Results.OK, okTitle, "Worked when tested."); render(); })
                .setNegativeButton("No", (d, w) -> { Results.add(key, Results.BAD, badTitle, badDetail); render(); })
                .show();
    }

    private void vibrationTest() {
        Vibrator v = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
        if (v == null || !v.hasVibrator()) { Results.add("test.vib", Results.BAD, "No vibration motor found", "The phone reports none."); render(); return; }
        v.vibrate(VibrationEffect.createOneShot(900, VibrationEffect.DEFAULT_AMPLITUDE));
        handler.postDelayed(() -> ask("Did the phone vibrate strongly?", "test.vib", "Vibration works", "Vibration is weak or missing", "The motor may be faulty or was replaced with a weak part."), 1300);
    }

    private void speakerTest() {
        try {
            ToneGenerator tg = new ToneGenerator(AudioManager.STREAM_MUSIC, 100);
            tg.startTone(ToneGenerator.TONE_DTMF_5, 1800);
            handler.postDelayed(() -> { tg.release(); ask("Did you hear a clear tone from the speaker, with no crackle?", "test.spk", "Speaker works", "Speaker is faulty", "No sound, crackle or very low volume. The speaker may be damaged or water affected."); }, 2200);
        } catch (Throwable t) {
            Toast.makeText(this, "Could not play a tone", Toast.LENGTH_SHORT).show();
        }
    }

    private void flashTest() {
        try {
            CameraManager cm = (CameraManager) getSystemService(Context.CAMERA_SERVICE);
            String id = null;
            for (String s : cm.getCameraIdList()) {
                Boolean f = cm.getCameraCharacteristics(s).get(CameraCharacteristics.FLASH_INFO_AVAILABLE);
                if (f != null && f) { id = s; break; }
            }
            if (id == null) { Results.add("test.flash", Results.BAD, "No flashlight found", "The phone reports none."); render(); return; }
            final String cid = id;
            cm.setTorchMode(cid, true);
            handler.postDelayed(() -> {
                try { cm.setTorchMode(cid, false); } catch (Throwable ignored) {}
                ask("Did the flashlight turn on?", "test.flash", "Flashlight works", "Flashlight does not work", "The flash module or its connector may be damaged.");
            }, 1500);
        } catch (Throwable t) {
            Toast.makeText(this, "Could not test the flashlight", Toast.LENGTH_SHORT).show();
        }
    }

    private void chargeTest() {
        final BatteryManager bm = (BatteryManager) getSystemService(Context.BATTERY_SERVICE);
        Intent i = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        int plugged = i == null ? 0 : i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0);
        if (plugged == 0) { Toast.makeText(this, "Plug in a charger first", Toast.LENGTH_LONG).show(); return; }
        final String src = plugged == BatteryManager.BATTERY_PLUGGED_AC ? "wall charger" : plugged == BatteryManager.BATTERY_PLUGGED_USB ? "USB" : plugged == BatteryManager.BATTERY_PLUGGED_WIRELESS ? "wireless" : "charger";
        drainT.setText("Measuring charging for 6 seconds…");
        new Thread(() -> {
            long sum = 0; int n = 0;
            for (int k = 0; k < 8; k++) {
                sum += Math.abs(bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW));
                n++;
                try { Thread.sleep(750); } catch (InterruptedException ignored) {}
            }
            double raw = sum / (double) n;
            double ma = raw > 50000 ? raw / 1000.0 : raw;
            Intent j = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            double v = (j == null ? 0 : j.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0)) / 1000.0;
            final double w = ma * v / 1000.0;
            final double fma = ma;
            runOnUiThread(() -> {
                drainT.setText("");
                String d = String.format(Locale.US, "%.0f mA at %.2f V, about %.1f W into the battery, from a %s.", fma, v, w, src);
                if (fma < 500) Results.add("test.charge", Results.WARN, "Charging is very slow", d + " Try another cable and charger. If it stays slow, the charging port or battery is faulty. Note that it also slows near 100%.");
                else Results.add("test.charge", Results.OK, "Charging speed is fine", d);
                render();
            });
        }).start();
    }

    private void drainTest() {
        if (draining) return;
        final BatteryManager bm = (BatteryManager) getSystemService(Context.BATTERY_SERVICE);
        Intent i = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (i != null && i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0) { Toast.makeText(this, "Unplug the charger first", Toast.LENGTH_LONG).show(); return; }
        final long cc0 = bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER);
        if (cc0 <= 0) { Results.add("test.drain", Results.INFO, "Drain test not supported", "This phone does not report its charge counter."); render(); return; }
        draining = true;
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        WindowManager.LayoutParams lp = getWindow().getAttributes();
        lp.screenBrightness = 0.5f;
        getWindow().setAttributes(lp);
        final long t0 = System.currentTimeMillis();
        final int total = 300;
        final boolean[] valid = {true};
        Runnable tick = new Runnable() {
            @Override public void run() {
                int el = (int) ((System.currentTimeMillis() - t0) / 1000);
                Intent j = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
                if (j != null && j.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0) valid[0] = false;
                if (el < total) {
                    drainT.setText(String.format(Locale.US, "Drain test running: %d:%02d of 5:00. Keep this screen open and do not plug in.", el / 60, el % 60));
                    handler.postDelayed(this, 1000);
                    return;
                }
                draining = false;
                getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                WindowManager.LayoutParams l2 = getWindow().getAttributes();
                l2.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE;
                getWindow().setAttributes(l2);
                drainT.setText("");
                long cc1 = bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER);
                double used = (cc0 - cc1) / 1000.0;
                double avgMa = used * 12.0;
                if (!valid[0]) Results.add("test.drain", Results.INFO, "Drain test void", "The charger was connected during the test. Run it again.");
                else if (used <= 0) Results.add("test.drain", Results.INFO, "Drain test gave no reading", "The charge counter did not drop. Run it again.");
                else {
                    String d = String.format(Locale.US, "Used %.1f mAh in 5 minutes, an average of %.0f mA with the screen at half brightness. Rule of thumb: up to about 500 mA is normal for an idle screen. It is not a Samsung limit, and background apps change it.", used, avgMa);
                    if (avgMa > 800) Results.add("test.drain", Results.BAD, "Battery drains fast", d + " That is high. Close all apps and test again. If it stays high, the battery or the board may be faulty.");
                    else if (avgMa > 500) Results.add("test.drain", Results.WARN, "Battery drain is a little high", d);
                    else Results.add("test.drain", Results.OK, "Battery drain is normal", d);
                }
                render();
            }
        };
        handler.post(tick);
    }

    private void share() {
        StringBuilder sb = new StringBuilder("Galaxy Check report\n");
        sb.append(android.os.Build.MANUFACTURER).append(" ").append(android.os.Build.MODEL).append("\n\n");
        ArrayList<Results.F> copy;
        synchronized (Results.class) { copy = new ArrayList<>(Results.list); }
        for (Results.F f : copy) sb.append("[").append(levelName(f.level)).append("] ").append(f.title).append("\n    ").append(f.detail).append("\n");
        Intent s = new Intent(Intent.ACTION_SEND);
        s.setType("text/plain");
        s.putExtra(Intent.EXTRA_TEXT, sb.toString());
        startActivity(Intent.createChooser(s, "Share report"));
    }
}
