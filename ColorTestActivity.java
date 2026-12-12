package com.galaxycheck.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.TextView;

/** Five full-screen colours. The user says if the screen shows lines, spots or a tint. */
public class ColorTestActivity extends Activity {
    private final int[] colors = {Color.WHITE, Color.BLACK, Color.RED, Color.GREEN, Color.BLUE};
    private final String[] names = {"white", "black", "red", "green", "blue"};
    private int idx = 0;
    private FrameLayout root;
    private TextView hint;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON | WindowManager.LayoutParams.FLAG_FULLSCREEN);
        WindowManager.LayoutParams lp = getWindow().getAttributes();
        lp.screenBrightness = 1f;
        getWindow().setAttributes(lp);
        root = new FrameLayout(this);
        hint = new TextView(this);
        hint.setTextSize(15);
        hint.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams hp = new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
        hp.bottomMargin = (int) (40 * getResources().getDisplayMetrics().density);
        root.addView(hint, hp);
        root.setOnClickListener((View v) -> next());
        setContentView(root);
        paint();
    }

    private void paint() {
        root.setBackgroundColor(colors[idx]);
        hint.setTextColor(idx == 0 ? Color.BLACK : Color.WHITE);
        hint.setText("Tap for the next colour (" + (idx + 1) + " of 5: " + names[idx] + "). Look for lines, spots or a tint.");
    }

    private void next() {
        idx++;
        if (idx < colors.length) { paint(); return; }
        new AlertDialog.Builder(this)
                .setTitle("Did you see any problem?")
                .setMessage("Lines, dead pixels, dark spots, a colour tint or burn-in marks.")
                .setCancelable(false)
                .setPositiveButton("All clean", (d, w) -> {
                    Results.add("test.color", Results.OK, "Screen colour test: clean", "No lines, spots or tint on white, black, red, green and blue.");
                    finish();
                })
                .setNegativeButton("I saw a problem", (d, w) -> {
                    Results.add("test.color", Results.BAD, "Screen colour test: you saw a defect", "Lines, dead pixels, dark spots or a tint often mean a damaged or non-original screen. Ask for a price cut or walk away.");
                    finish();
                })
                .show();
    }
}
