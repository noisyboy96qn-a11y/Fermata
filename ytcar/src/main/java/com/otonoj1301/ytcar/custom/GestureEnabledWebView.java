package com.otonoj1301.ytcar.custom;

import android.content.Context;
import android.util.AttributeSet;
import android.view.MotionEvent;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import me.aap.fermata.webengine.FermataWebView;

/** WebView that observes gesture input and then forwards every event to the page. */
public final class GestureEnabledWebView extends FermataWebView {
    private GestureController gestureController;

    public GestureEnabledWebView(@NonNull Context context) {
        super(context);
    }

    public GestureEnabledWebView(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
    }

    public GestureEnabledWebView(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
    }

    public void setGestureController(@Nullable GestureController controller) {
        gestureController = controller;
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent event) {
        if (gestureController != null) gestureController.onTouch(this, event);
        return super.dispatchTouchEvent(event);
    }
}
