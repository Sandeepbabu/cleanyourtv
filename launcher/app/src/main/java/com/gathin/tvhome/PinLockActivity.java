package com.gathin.tvhome;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.widget.Button;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * The PIN screen over a pin_locked_apps app (HomeKeyService opens it when one comes to the front). Digits come from
 * the remote's number keys or the on-screen keypad. The right PIN closes this screen and lets the app through
 * (HomeKeyService.unlocked); Back, Home or leaving the screen goes Home. Three wrong PINs in a row wait 30 seconds.
 */
public class PinLockActivity extends Activity {

    static final String EXTRA_PACKAGE = "package";
    static final int MAX_TRIES = 3;
    static final long WAIT_MS = 30_000L;

    /** Kept across openings, so closing and opening the app again doesn't reset the wait. */
    private static int wrongTries;
    private static long waitUntil;

    private String pin = "";
    private String lockedPackage = "";
    private final StringBuilder entered = new StringBuilder();
    private TextView title;
    private TextView dots;
    private TextView message;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        pin = getString(R.string.app_lock_pin).trim();
        setContentView(buildLayout());
        readIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        readIntent(intent);
    }

    private void readIntent(Intent intent) {
        String pkg = intent.getStringExtra(EXTRA_PACKAGE);
        lockedPackage = pkg == null ? "" : pkg;
        entered.setLength(0);
        message.setText("");
        title.setText(getString(R.string.pin_lock_title, appLabel(lockedPackage)));
        showDots();
        showWait();
    }

    private CharSequence appLabel(String pkg) {
        try {
            PackageManager pm = getPackageManager();
            return pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0));
        } catch (PackageManager.NameNotFoundException e) {
            return pkg;
        }
    }

    private View buildLayout() {
        float dp = getResources().getDisplayMetrics().density;
        Typeface font = getResources().getFont(R.font.outfit_regular);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setBackgroundColor(Color.rgb(12, 12, 16));

        title = text(font, 26);
        root.addView(title);
        dots = text(font, 40);
        dots.setLetterSpacing(0.3f);
        dots.setPadding(0, (int) (16 * dp), 0, (int) (8 * dp));
        root.addView(dots);
        message = text(font, 18);
        message.setTextColor(Color.rgb(255, 120, 110));
        message.setPadding(0, 0, 0, (int) (16 * dp));
        root.addView(message);

        GridLayout pad = new GridLayout(this);
        pad.setColumnCount(3);
        String[] keys = {"1", "2", "3", "4", "5", "6", "7", "8", "9", "⌫", "0", ""};
        Button first = null;
        for (String key : keys) {
            Button b = new Button(this);
            b.setText(key);
            b.setTypeface(font);
            b.setTextSize(24);
            b.setAllCaps(false);
            b.setBackground(keyBackground(8 * dp));
            b.setTextColor(new ColorStateList(new int[][]{{android.R.attr.state_focused}, {}},
                    new int[]{Color.BLACK, Color.WHITE}));
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
            lp.width = (int) (88 * dp);
            lp.height = (int) (64 * dp);
            lp.setMargins((int) (4 * dp), (int) (4 * dp), (int) (4 * dp), (int) (4 * dp));
            b.setLayoutParams(lp);
            if (key.isEmpty()) {
                b.setVisibility(View.INVISIBLE);
                b.setFocusable(false);
            } else if (key.equals("⌫")) {
                b.setContentDescription(getString(R.string.pin_lock_delete));
                b.setOnClickListener(v -> deleteDigit());
            } else {
                char digit = key.charAt(0);
                b.setOnClickListener(v -> addDigit(digit));
                if (first == null) first = b;
            }
            pad.addView(b);
        }
        root.addView(pad, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        if (first != null) first.requestFocus();
        return root;
    }

    /** A dim key, white while focused so the remote's position is easy to see from the sofa. */
    private static StateListDrawable keyBackground(float radius) {
        StateListDrawable states = new StateListDrawable();
        states.addState(new int[]{android.R.attr.state_focused}, rounded(Color.WHITE, radius));
        states.addState(new int[]{}, rounded(Color.rgb(48, 48, 56), radius));
        return states;
    }

    private static GradientDrawable rounded(int color, float radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(radius);
        return d;
    }

    private TextView text(Typeface font, int sp) {
        TextView t = new TextView(this);
        t.setTypeface(font);
        t.setTextSize(sp);
        t.setTextColor(Color.WHITE);
        t.setGravity(Gravity.CENTER);
        return t;
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        int digit = digitOf(event.getKeyCode());
        if (digit >= 0) {
            if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) addDigit((char) ('0' + digit));
            return true;
        }
        if (event.getKeyCode() == KeyEvent.KEYCODE_DEL) {
            if (event.getAction() == KeyEvent.ACTION_DOWN) deleteDigit();
            return true;
        }
        return super.dispatchKeyEvent(event);
    }

    static int digitOf(int keyCode) {
        if (keyCode >= KeyEvent.KEYCODE_0 && keyCode <= KeyEvent.KEYCODE_9) return keyCode - KeyEvent.KEYCODE_0;
        if (keyCode >= KeyEvent.KEYCODE_NUMPAD_0 && keyCode <= KeyEvent.KEYCODE_NUMPAD_9) {
            return keyCode - KeyEvent.KEYCODE_NUMPAD_0;
        }
        return -1;
    }

    private void addDigit(char digit) {
        if (showWait() || entered.length() >= pin.length()) return;
        entered.append(digit);
        message.setText("");
        showDots();
        if (entered.length() == pin.length()) check();
    }

    private void deleteDigit() {
        if (entered.length() > 0) entered.setLength(entered.length() - 1);
        showDots();
    }

    private void showDots() {
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < pin.length(); i++) s.append(i < entered.length() ? '●' : '○');
        dots.setText(s);
    }

    /** True while three wrong PINs still make the screen wait; shows how long. */
    private boolean showWait() {
        long left = waitUntil - SystemClock.elapsedRealtime();
        if (left <= 0) return false;
        message.setText(getString(R.string.pin_lock_wait, (int) ((left + 999) / 1000)));
        message.removeCallbacks(tick);
        message.postDelayed(tick, 1000);
        return true;
    }

    private final Runnable tick = () -> {
        if (!showWait()) message.setText("");
    };

    private void check() {
        if (pin.contentEquals(entered)) {
            wrongTries = 0;
            HomeKeyService.unlocked(lockedPackage);
            finish();
            return;
        }
        entered.setLength(0);
        showDots();
        if (++wrongTries >= MAX_TRIES) {
            wrongTries = 0;
            waitUntil = SystemClock.elapsedRealtime() + WAIT_MS;
            showWait();
        } else {
            message.setText(R.string.pin_lock_wrong);
        }
    }

    @SuppressWarnings("deprecation")
    @Override
    public void onBackPressed() {
        goHome();
    }

    /** Home, an input or anything else that covers this screen: close it, and the locked app stays locked. */
    @Override
    protected void onStop() {
        super.onStop();
        if (!isFinishing()) finish();
    }

    private void goHome() {
        if (isFinishing()) return;
        // The locked app goes behind Home, not just this screen away, so it can't be reached with Back.
        startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        finish();
    }
}
