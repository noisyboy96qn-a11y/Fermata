package com.otonoj1301.ytcar.custom;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;

import java.util.Locale;

/**
 * Passive gesture recognizer. It observes the touch stream and never consumes it,
 * so normal WebView taps, links, scrolling and player controls continue to work.
 */
public final class GestureController implements View.OnTouchListener {
    public interface Listener {
        void onGestureAction(String action, String gestureKey);
    }

    public static final String PREFS = "ytcar_gestures";
    public static final String[] GESTURES = {
            "tap_single", "tap_double",
            "swipe_1_up", "swipe_1_down", "swipe_1_left", "swipe_1_right",
            "swipe_2_up", "swipe_2_down", "swipe_2_left", "swipe_2_right",
            "swipe_3_up", "swipe_3_down", "swipe_3_left", "swipe_3_right"
    };
    public static final String[] ACTIONS = {
            "none", "play_pause", "back", "reload", "scrub", "scroll_top",
            "full_view_enter", "full_view_exit", "full_view_toggle",
            "voice_search", "show_sites", "video_next", "video_previous",
            "bookmark_next", "bookmark_previous", "forward_or_next"
    };

    private static final long DOUBLE_TAP_TIMEOUT_MS = 280L;
    private static final float DISTANCE_DP = 48f;

    private final SharedPreferences preferences;
    private final Listener listener;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final int touchSlop;
    private final Runnable pendingSingleTap = () -> dispatch("tap_single");

    private float downX;
    private float downY;
    private float density;
    private long downTime;
    private int maxPointers;
    private boolean moved;
    private boolean singleTapPending;

    public GestureController(Context context, Listener listener) {
        this.preferences = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        this.listener = listener;
        this.density = context.getResources().getDisplayMetrics().density;
        this.touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
    }

    @Override
    public boolean onTouch(View view, MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN -> {
                downX = event.getX();
                downY = event.getY();
                downTime = event.getEventTime();
                maxPointers = 1;
                moved = false;
            }
            case MotionEvent.ACTION_POINTER_DOWN -> {
                maxPointers = Math.max(maxPointers, event.getPointerCount());
            }
            case MotionEvent.ACTION_MOVE -> {
                if (event.getPointerCount() > 0) {
                    float dx = event.getX(0) - downX;
                    float dy = event.getY(0) - downY;
                    if (Math.hypot(dx, dy) > touchSlop) moved = true;
                }
            }
            case MotionEvent.ACTION_UP -> finishGesture(event);
            case MotionEvent.ACTION_CANCEL -> {
                moved = false;
                maxPointers = 0;
            }
        }
        return false;
    }

    private void finishGesture(MotionEvent event) {
        float dx = event.getX() - downX;
        float dy = event.getY() - downY;
        float threshold = Math.max(touchSlop * 2f, DISTANCE_DP * density);
        long elapsed = event.getEventTime() - downTime;

        if (maxPointers >= 1 && maxPointers <= 3
                && (Math.abs(dx) >= threshold || Math.abs(dy) >= threshold)) {
            String direction;
            if (Math.abs(dx) > Math.abs(dy)) {
                direction = dx < 0 ? "left" : "right";
            } else {
                direction = dy < 0 ? "up" : "down";
            }
            dispatch("swipe_" + maxPointers + "_" + direction);
        } else if (!moved && elapsed < 260L && maxPointers == 1) {
            handleTap(event.getEventTime());
        }

        moved = false;
        maxPointers = 0;
    }

    private void handleTap(long eventTime) {
        if (singleTapPending) {
            handler.removeCallbacks(pendingSingleTap);
            singleTapPending = false;
            dispatch("tap_double");
            return;
        }
        singleTapPending = true;
        handler.postDelayed(() -> {
            singleTapPending = false;
            dispatch("tap_single");
        }, DOUBLE_TAP_TIMEOUT_MS);
    }

    private void dispatch(String gestureKey) {
        String action = preferences.getString(gestureKey, "none");
        if (action == null || "none".equals(action)) return;
        if (listener != null) listener.onGestureAction(action, gestureKey);
    }

    public static String displayName(String key) {
        return key.replace('_', ' ').toUpperCase(Locale.ROOT);
    }

    public static String actionDisplayName(String action) {
        return action.replace('_', ' ');
    }

    public static String getAction(SharedPreferences preferences, String gestureKey) {
        return preferences.getString(gestureKey, "none");
    }
}
