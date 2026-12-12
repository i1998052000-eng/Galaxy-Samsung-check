package com.galaxycheck.app;

import android.app.Activity;
import android.graphics.Color;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Bundle;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Each sensor passes on its own when it reacts to what the user does. */
public class SensorTestActivity extends Activity implements SensorEventListener {
    private SensorManager sm;
    private TextView out;
    private boolean hasProx, hasLight, hasAcc, hasGyro;
    private boolean passProx, passLight, passAcc, passGyro;
    private float proxMin = 1e9f, proxMax = -1e9f, luxMin = 1e9f, luxMax = -1e9f;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        sm = (SensorManager) getSystemService(SENSOR_SERVICE);
        int p = (int) (16 * getResources().getDisplayMetrics().density);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(p, p * 2, p, p);
        root.setBackgroundColor(Color.WHITE);
        TextView head = new TextView(this);
        head.setTextSize(20);
        head.setTextColor(Color.BLACK);
        head.setText("Sensor test");
        root.addView(head);
        out = new TextView(this);
        out.setTextSize(16);
        out.setTextColor(Color.BLACK);
        out.setPadding(0, p, 0, p);
        root.addView(out);
        Button done = new Button(this);
        done.setText("Done");
        done.setOnClickListener(v -> finishTest());
        root.addView(done);
        setContentView(root);
        reg(Sensor.TYPE_PROXIMITY); reg(Sensor.TYPE_LIGHT); reg(Sensor.TYPE_ACCELEROMETER); reg(Sensor.TYPE_GYROSCOPE);
        hasProx = sm.getDefaultSensor(Sensor.TYPE_PROXIMITY) != null;
        hasLight = sm.getDefaultSensor(Sensor.TYPE_LIGHT) != null;
        hasAcc = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) != null;
        hasGyro = sm.getDefaultSensor(Sensor.TYPE_GYROSCOPE) != null;
        show();
    }

    private void reg(int type) {
        Sensor s = sm.getDefaultSensor(type);
        if (s != null) sm.registerListener(this, s, SensorManager.SENSOR_DELAY_GAME);
    }

    @Override protected void onDestroy() { super.onDestroy(); sm.unregisterListener(this); }

    @Override public void onSensorChanged(SensorEvent e) {
        switch (e.sensor.getType()) {
            case Sensor.TYPE_PROXIMITY:
                proxMin = Math.min(proxMin, e.values[0]); proxMax = Math.max(proxMax, e.values[0]);
                passProx = proxMax > proxMin; break;
            case Sensor.TYPE_LIGHT:
                luxMin = Math.min(luxMin, e.values[0]); luxMax = Math.max(luxMax, e.values[0]);
                passLight = luxMax - luxMin > 5 && luxMax > luxMin * 3; break;
            case Sensor.TYPE_ACCELEROMETER:
                double g = Math.sqrt(e.values[0] * e.values[0] + e.values[1] * e.values[1] + e.values[2] * e.values[2]);
                if (Math.abs(g - 9.81) > 4) passAcc = true; break;
            case Sensor.TYPE_GYROSCOPE:
                double w = Math.sqrt(e.values[0] * e.values[0] + e.values[1] * e.values[1] + e.values[2] * e.values[2]);
                if (w > 1.5) passGyro = true; break;
            default:
        }
        show();
    }

    @Override public void onAccuracyChanged(Sensor s, int a) {}

    private String line(boolean has, boolean pass, String name, String todo) {
        if (!has) return "✗ " + name + ": not present\n\n";
        return (pass ? "✓ " : "… ") + name + (pass ? ": works\n\n" : ": " + todo + "\n\n");
    }

    private void show() {
        out.setText(line(hasProx, passProx, "Proximity", "cover the top of the screen with your hand, then uncover it")
                + line(hasLight, passLight, "Light", "cover the top edge with a finger, then uncover it")
                + line(hasAcc, passAcc, "Accelerometer", "shake the phone")
                + line(hasGyro, passGyro, "Gyroscope", "turn the phone quickly"));
    }

    private void finishTest() {
        String[] names = {"Proximity sensor", "Light sensor", "Accelerometer", "Gyroscope"};
        boolean[] has = {hasProx, hasLight, hasAcc, hasGyro}, pass = {passProx, passLight, passAcc, passGyro};
        for (int i = 0; i < 4; i++) {
            String key = "test.sensor." + i;
            if (!has[i]) Results.add(key, Results.BAD, names[i] + ": missing", "The phone does not have it. A replaced board or screen may have dropped it.");
            else if (pass[i]) Results.add(key, Results.OK, names[i] + ": works", "It reacted when tested.");
            else Results.add(key, Results.WARN, names[i] + ": did not react", "No change was seen. Try the test again. If it still fails, the sensor or its connector is faulty, which often follows a screen replacement.");
        }
        finish();
    }
}
