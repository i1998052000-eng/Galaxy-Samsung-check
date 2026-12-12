package com.galaxycheck.app;

import android.app.Activity;
import android.graphics.Color;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.view.WindowManager;
import android.widget.TextView;

import java.util.Locale;

/**
 * Seal test. A sealed phone body is a closed air chamber, so pressing on the screen squeezes the air
 * and the barometer reading rises briefly. A phone that was opened or has failed adhesive often shows
 * little or no rise. There is no official threshold, so the result is a hint to compare, not proof.
 */
public class PressureTestActivity extends Activity implements SensorEventListener {
    private SensorManager sm;
    private TextView out;
    private double baseSum = 0;
    private int baseN = 0;
    private double peak = -1e9, last = 0;
    private long start;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        sm = (SensorManager) getSystemService(SENSOR_SERVICE);
        int p = (int) (16 * getResources().getDisplayMetrics().density);
        out = new TextView(this);
        out.setTextSize(18);
        out.setTextColor(Color.BLACK);
        out.setBackgroundColor(Color.WHITE);
        out.setPadding(p, p * 3, p, p);
        setContentView(out);
        Sensor s = sm.getDefaultSensor(Sensor.TYPE_PRESSURE);
        if (s == null) {
            Results.add("test.seal", Results.INFO, "Seal test skipped: no barometer", "This phone has no pressure sensor, so the seal cannot be tested this way.");
            finish();
            return;
        }
        start = System.currentTimeMillis();
        sm.registerListener(this, s, SensorManager.SENSOR_DELAY_FASTEST);
        out.setText("Lay the phone flat on a table. Do not touch it for 5 seconds.");
        new CountDownTimer(18000, 250) {
            @Override public void onTick(long left) {
                long el = System.currentTimeMillis() - start;
                if (el < 5000) out.setText("Lay the phone flat. Do not touch it. " + (5 - el / 1000) + " s");
                else out.setText("Now press firmly in the middle of the screen with your thumb for 3 seconds, then let go.\n\nPressure change so far: " + String.format(Locale.US, "%.2f", peak - baseline()) + " hPa");
            }
            @Override public void onFinish() { evaluate(); }
        }.start();
    }

    private double baseline() { return baseN == 0 ? last : baseSum / baseN; }

    @Override public void onSensorChanged(SensorEvent e) {
        double v = e.values[0];
        last = v;
        long el = System.currentTimeMillis() - start;
        if (el < 5000) { baseSum += v; baseN++; }
        else if (v > peak) peak = v;
    }

    @Override public void onAccuracyChanged(Sensor s, int a) {}

    @Override protected void onDestroy() { super.onDestroy(); sm.unregisterListener(this); }

    private void evaluate() {
        sm.unregisterListener(this);
        double delta = peak - baseline();
        String d = String.format(Locale.US, "%.2f", delta);
        if (baseN < 5) Results.add("test.seal", Results.INFO, "Seal test gave no data", "The barometer sent too few readings. Try again.");
        else if (delta < 0.05) Results.add("test.seal", Results.WARN, "Seal test: almost no pressure response (" + d + " hPa)", "A sealed phone usually shows a clear rise when the screen is pressed. This one barely moved. Either you did not press firmly, or the body is not sealed because it was opened or the adhesive failed. Repeat it, and compare with another phone of the same model. This is a hint, not proof.");
        else Results.add("test.seal", Results.OK, "Seal test: pressure rose " + d + " hPa", "The air inside reacted to the press, as in a sealed body. This is a hint, not proof, and it does not measure the water resistance rating.");
        finish();
    }
}
