package com.galaxycheck.app;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.os.Bundle;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Drag a finger over every square. Reports dead zones and the most fingers tracked at once. */
public class TouchTestActivity extends Activity {
    static final int COLS = 8, ROWS = 14;
    private Grid grid;
    private TextView status;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.WHITE);
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        int p = (int) (10 * getResources().getDisplayMetrics().density);
        bar.setPadding(p, p, p, p);
        status = new TextView(this);
        status.setTextSize(15);
        status.setTextColor(Color.BLACK);
        bar.addView(status, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        Button done = new Button(this);
        done.setText("Done");
        done.setOnClickListener(v -> finishTest());
        bar.addView(done);
        root.addView(bar);
        grid = new Grid(this);
        root.addView(grid, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        setContentView(root);
        update();
    }

    private void update() {
        status.setText("Drag over every square: " + grid.count + " / " + (COLS * ROWS) + ". Use 5 fingers once.");
    }

    private void finishTest() {
        int total = COLS * ROWS;
        int left = 0, right = 0, top = 0, bottom = 0, centre = 0;
        for (int i = 0; i < total; i++) {
            if (grid.hit[i]) continue;
            int c = i % COLS, r = i / COLS;
            if (c == 0) left++; else if (c == COLS - 1) right++; else if (r == 0) top++; else if (r == ROWS - 1) bottom++; else centre++;
        }
        int miss = total - grid.count;
        if (grid.count == 0) { finish(); return; }
        if (miss == 0) {
            Results.add("test.touch", Results.OK, "Touch test: every square responded", "All " + total + " squares registered touch.");
        } else {
            String where = "left " + left + ", right " + right + ", top " + top + ", bottom " + bottom + ", middle " + centre;
            int lvl = (centre > 0 || miss > 6) ? Results.BAD : Results.WARN;
            Results.add("test.touch", lvl, "Touch test: " + miss + " squares never responded",
                    "Missed: " + where + ". Edge squares can be blocked by Android swipe gestures, so repeat sliding along the edges. Misses in the middle are a real dead zone, which usually means a damaged or poor replacement screen.");
        }
        if (grid.maxP >= 5) Results.add("test.multi", Results.OK, "Multi-touch: " + grid.maxP + " fingers tracked", "Normal for a Galaxy.");
        else Results.add("test.multi", Results.WARN, "Multi-touch: only " + grid.maxP + " fingers tracked", "Put five fingers on the screen together and run the test again. Fewer suggests a weak replacement touch panel.");
        finish();
    }

    private class Grid extends View {
        final boolean[] hit = new boolean[COLS * ROWS];
        int count = 0, maxP = 0;
        final Paint fill = new Paint(), line = new Paint();

        Grid(Context c) {
            super(c);
            fill.setColor(0xFF9AD9B0);
            line.setColor(0xFFB5BDC9);
            line.setStyle(Paint.Style.STROKE);
        }

        @Override protected void onDraw(Canvas cv) {
            float cw = getWidth() / (float) COLS, ch = getHeight() / (float) ROWS;
            for (int i = 0; i < hit.length; i++) {
                float x = (i % COLS) * cw, y = (i / COLS) * ch;
                if (hit[i]) cv.drawRect(x, y, x + cw, y + ch, fill);
                cv.drawRect(x, y, x + cw, y + ch, line);
            }
        }

        private void mark(float x, float y) {
            int c = (int) (x / (getWidth() / (float) COLS)), r = (int) (y / (getHeight() / (float) ROWS));
            if (c < 0 || r < 0 || c >= COLS || r >= ROWS) return;
            int i = r * COLS + c;
            if (!hit[i]) { hit[i] = true; count++; update(); invalidate(); }
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            maxP = Math.max(maxP, e.getPointerCount());
            for (int h = 0; h < e.getHistorySize(); h++)
                for (int p = 0; p < e.getPointerCount(); p++) mark(e.getHistoricalX(p, h), e.getHistoricalY(p, h));
            for (int p = 0; p < e.getPointerCount(); p++) mark(e.getX(p), e.getY(p));
            return true;
        }
    }
}
