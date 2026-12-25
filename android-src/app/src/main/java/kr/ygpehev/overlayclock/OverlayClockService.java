package kr.ygpehev.overlayclock;

import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/**
 * Always-on touch-through clock overlay for Hyundai/Kia Gen5W (Android 4.4.2 / API 19).
 */
public class OverlayClockService extends Service {
    public static final String PREFS_NAME = "overlay_clock_prefs";
    public static final String KEY_ENABLED = "enabled";
    public static final String KEY_FORMAT_24H = "format_24h";
    public static final String KEY_SHOW_SECONDS = "show_seconds";
    public static final String KEY_FONT_SIZE_SP = "font_size_sp";
    public static final String KEY_BG_ALPHA = "bg_alpha"; // 0..255
    public static final String KEY_GRAVITY_INDEX = "gravity_index"; // 0=TL, 1=TC, 2=TR, 3=BL, 4=BR
    public static final String KEY_OFFSET_X = "offset_x";
    public static final String KEY_OFFSET_Y = "offset_y";
    public static final String KEY_HIDE_BEFORE_2020 = "hide_before_2020";

    public static final String ACTION_RELOAD = "kr.ygpehev.overlayclock.ACTION_RELOAD";

    private WindowManager windowManager;
    private TextView clockView;
    private WindowManager.LayoutParams layoutParams;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean receiverRegistered = false;

    private final Runnable tickRunnable = new Runnable() {
        @Override
        public void run() {
            updateClockText();
            long now = System.currentTimeMillis();
            boolean showSeconds = getPrefs().getBoolean(KEY_SHOW_SECONDS, false);
            long step = showSeconds ? 1000L : 60000L;
            long delay = step - (now % step) + 20L;
            handler.postDelayed(this, delay);
        }
    };

    private final BroadcastReceiver timeReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            handler.removeCallbacks(tickRunnable);
            handler.post(tickRunnable);
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        setupOverlay();

        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_TIME_CHANGED);
        filter.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        filter.addAction(Intent.ACTION_TIME_TICK);
        registerReceiver(timeReceiver, filter);
        receiverRegistered = true;

        handler.post(tickRunnable);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (!getPrefs().getBoolean(KEY_ENABLED, true)) {
            stopSelf();
            return START_NOT_STICKY;
        }
        applyPreferences();
        handler.removeCallbacks(tickRunnable);
        handler.post(tickRunnable);
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        handler.removeCallbacks(tickRunnable);
        if (receiverRegistered) {
            try {
                unregisterReceiver(timeReceiver);
            } catch (IllegalArgumentException ignored) {
            }
            receiverRegistered = false;
        }
        if (clockView != null && windowManager != null) {
            try {
                windowManager.removeView(clockView);
            } catch (IllegalArgumentException ignored) {
            }
            clockView = null;
        }
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private SharedPreferences getPrefs() {
        return getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    private void setupOverlay() {
        clockView = new TextView(this);
        clockView.setTextColor(Color.WHITE);
        clockView.setTypeface(Typeface.DEFAULT_BOLD);
        clockView.setShadowLayer(4f, 1f, 1f, Color.BLACK);
        clockView.setIncludeFontPadding(false);

        int padH = dp(12);
        int padV = dp(4);
        clockView.setPadding(padH, padV, padH, padV);

        // TYPE_SYSTEM_OVERLAY floats above normal apps and lets all touches pass through on Android 4.4.2.
        layoutParams = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_SYSTEM_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT
        );

        applyPreferences();
        windowManager.addView(clockView, layoutParams);
    }

    private void applyPreferences() {
        if (clockView == null || layoutParams == null) {
            return;
        }
        SharedPreferences prefs = getPrefs();

        float fontSize = prefs.getInt(KEY_FONT_SIZE_SP, 20);
        clockView.setTextSize(TypedValue.COMPLEX_UNIT_SP, fontSize);

        int bgAlpha = prefs.getInt(KEY_BG_ALPHA, 140);
        if (bgAlpha < 0) bgAlpha = 0;
        if (bgAlpha > 255) bgAlpha = 255;

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.argb(bgAlpha, 0, 0, 0));
        bg.setCornerRadius(dp(10));
        clockView.setBackground(bg);

        int gravityIdx = prefs.getInt(KEY_GRAVITY_INDEX, 2); // default: Top-Right
        switch (gravityIdx) {
            case 0:
                layoutParams.gravity = Gravity.TOP | Gravity.LEFT;
                break;
            case 1:
                layoutParams.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
                break;
            case 3:
                layoutParams.gravity = Gravity.BOTTOM | Gravity.LEFT;
                break;
            case 4:
                layoutParams.gravity = Gravity.BOTTOM | Gravity.RIGHT;
                break;
            case 2:
            default:
                layoutParams.gravity = Gravity.TOP | Gravity.RIGHT;
                break;
        }

        layoutParams.x = prefs.getInt(KEY_OFFSET_X, 24);
        layoutParams.y = prefs.getInt(KEY_OFFSET_Y, 12);

        if (clockView.getParent() != null) {
            windowManager.updateViewLayout(clockView, layoutParams);
        }
    }

    private void updateClockText() {
        if (clockView == null) {
            return;
        }
        SharedPreferences prefs = getPrefs();
        boolean hideBefore2020 = prefs.getBoolean(KEY_HIDE_BEFORE_2020, true);
        int year = Calendar.getInstance().get(Calendar.YEAR);
        if (hideBefore2020 && year < 2020) {
            // Gen5W boots at year 2015 until GPS/network time sync completes.
            clockView.setText("--:--");
            return;
        }

        boolean is24h = prefs.getBoolean(KEY_FORMAT_24H, true);
        boolean showSeconds = prefs.getBoolean(KEY_SHOW_SECONDS, false);

        String pattern;
        if (is24h) {
            pattern = showSeconds ? "HH:mm:ss" : "HH:mm";
        } else {
            pattern = showSeconds ? "a h:mm:ss" : "a h:mm";
        }
        SimpleDateFormat sdf = new SimpleDateFormat(pattern, Locale.KOREA);
        clockView.setText(sdf.format(new Date()));
    }

    private int dp(int value) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                value,
                getResources().getDisplayMetrics()
        ));
    }
}
