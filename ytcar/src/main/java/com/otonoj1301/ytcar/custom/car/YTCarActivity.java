package com.otonoj1301.ytcar.custom.car;

import android.os.Bundle;
import android.widget.TextView;
import android.widget.FrameLayout;

import com.google.android.apps.auto.sdk.CarActivity;
import com.otonoj1301.ytcar.custom.R;

import me.aap.fermata.webengine.FermataWebView;

/**
 * Android Auto OEM projection host. This uses the same three web destinations
 * as the phone shell and the Fermata-derived WebView engine.
 */
public final class YTCarActivity extends CarActivity {
    private static final String[] URLS = {
            "https://m.youtube.com/",
            "https://vtvgo.vn/",
            "https://www.google.com/"
    };

    private FermataWebView webView;
    private int activeTab;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        // CarActivity requires the SDK's CarAppTheme. The normal phone theme is
        // an AppCompat theme and is not a valid theme for the projected host.
        setTheme(R.style.AppTheme_Car);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_car_projection);

        webView = (FermataWebView) findViewById(R.id.car_web_view);
        webView.setFullScreenContainer((FrameLayout) findViewById(R.id.car_fullscreen_container));

        findViewById(R.id.car_tab_youtube).setOnClickListener(v -> navigateTab(0));
        findViewById(R.id.car_tab_vtvgo).setOnClickListener(v -> navigateTab(1));
        findViewById(R.id.car_tab_google).setOnClickListener(v -> navigateTab(2));

        if (savedInstanceState != null) {
            activeTab = Math.max(0, Math.min(2, savedInstanceState.getInt("carTab", 0)));
            String url = savedInstanceState.getString("carUrl");
            if (url == null || !webView.navigate(url)) navigateTab(activeTab);
        } else {
            navigateTab(0);
        }
        updateTabs();
    }

    private void navigateTab(int tab) {
        if (webView == null || tab < 0 || tab >= URLS.length) return;
        activeTab = tab;
        webView.navigate(URLS[tab]);
        updateTabs();
    }

    private void updateTabs() {
        int[] ids = {R.id.car_tab_youtube, R.id.car_tab_vtvgo, R.id.car_tab_google};
        for (int i = 0; i < ids.length; i++) {
            TextView tab = (TextView) findViewById(ids[i]);
            tab.setSelected(i == activeTab);
            tab.setAlpha(i == activeTab ? 1.0f : 0.62f);
        }
    }

    @Override
    public void onBackPressed() {
        if (webView != null) {
            if (webView.exitFullScreen()) return;
            if (webView.canGoBack()) {
                webView.goBack();
                return;
            }
            if (activeTab != 0) {
                navigateTab(0);
                return;
            }
        }
        super.onBackPressed();
    }

    @Override
    public void onSaveInstanceState(Bundle outState) {
        outState.putInt("carTab", activeTab);
        if (webView != null) outState.putString("carUrl", webView.getUrl());
        super.onSaveInstanceState(outState);
    }

    @Override
    public void onPause() {
        // Stop HTML media when the projected surface loses foreground focus.
        if (webView != null) {
            webView.evaluateJavascript(
                    "document.querySelectorAll('video,audio').forEach(m=>m.pause());", null);
        }
        super.onPause();
    }

    @Override
    public void onDestroy() {
        if (webView != null) {
            webView.exitFullScreen();
            webView.setFullScreenContainer(null);
            webView.stopLoading();
            webView.loadUrl("about:blank");
            webView.removeAllViews();
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }
}
