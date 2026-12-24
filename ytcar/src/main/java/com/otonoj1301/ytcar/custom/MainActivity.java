package com.otonoj1301.ytcar.custom;

import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.PopupMenu;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import me.aap.fermata.webengine.FermataWebView;

/**
 * The browser shell for YT Car Personal.
 *
 * YouTube is the default home tab. VTVgo and Google are kept as independent WebViews
 * so that each tab can retain its own navigation history and page state.
 */
public final class MainActivity extends AppCompatActivity {
    private static final String PREFS = "ytcar_personal";
    private static final String BOOKMARK_PREFIX = "bookmark:";
    private static final String[] TAB_URLS = {
            "https://m.youtube.com/",
            "https://vtvgo.vn/",
            "https://www.google.com/"
    };
    private static final int TAB_YOUTUBE = 0;
    private static final int TAB_VTVGO = 1;
    private static final int TAB_GOOGLE = 2;

    private final int[] webIds = {
            R.id.web_youtube, R.id.web_vtvgo, R.id.web_google
    };
    private final int[] tabIds = {
            R.id.tab_youtube, R.id.tab_vtvgo, R.id.tab_google
    };

    private final FermataWebView[] browsers = new FermataWebView[3];
    private final boolean[] loaded = new boolean[3];
    private int activeTab = TAB_YOUTUBE;
    private String mobileUserAgent;
    private boolean desktopMode;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        for (int i = 0; i < browsers.length; i++) {
            browsers[i] = findViewById(webIds[i]);
            browsers[i].setFullScreenContainer(findViewById(R.id.fullscreen_container));
            browsers[i].setVisibility(i == TAB_YOUTUBE ? View.VISIBLE : View.GONE);
        }

        bindTab(TAB_YOUTUBE);
        bindTab(TAB_VTVGO);
        bindTab(TAB_GOOGLE);

        findViewById(R.id.action_back).setOnClickListener(v -> {
            FermataWebView web = currentBrowser();
            if (web.canGoBack()) web.goBack();
        });
        findViewById(R.id.action_forward).setOnClickListener(v -> {
            FermataWebView web = currentBrowser();
            if (web.canGoForward()) web.goForward();
        });
        findViewById(R.id.action_bookmark).setOnClickListener(v -> saveCurrentBookmark());
        findViewById(R.id.action_settings).setOnClickListener(this::showSettings);

        if (savedInstanceState != null) {
            activeTab = Math.max(0, Math.min(2, savedInstanceState.getInt("activeTab", TAB_YOUTUBE)));
            for (int i = 0; i < browsers.length; i++) {
                Bundle state = savedInstanceState.getBundle("tabState" + i);
                if (state != null && browsers[i].restoreState(state) != null) {
                    loaded[i] = true;
                }
            }
        }

        switchTab(activeTab);
        if (!loaded[TAB_YOUTUBE]) {
            browsers[TAB_YOUTUBE].navigate(TAB_URLS[TAB_YOUTUBE]);
            loaded[TAB_YOUTUBE] = true;
        }
        updateTabAppearance();

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                FermataWebView web = currentBrowser();
                if (web.exitFullScreen()) return;
                if (web.canGoBack()) {
                    web.goBack();
                    return;
                }
                if (activeTab != TAB_YOUTUBE) {
                    switchTab(TAB_YOUTUBE);
                    return;
                }
                setEnabled(false);
                getOnBackPressedDispatcher().onBackPressed();
            }
        });
    }

    private void bindTab(int tab) {
        TextView view = findViewById(tabIds[tab]);
        view.setOnClickListener(v -> switchTab(tab));
    }

    private void switchTab(int tab) {
        if (tab < 0 || tab >= browsers.length) return;
        if (activeTab != tab && browsers[activeTab] != null) {
            browsers[activeTab].exitFullScreen();
        }

        activeTab = tab;
        for (int i = 0; i < browsers.length; i++) {
            browsers[i].setVisibility(i == activeTab ? View.VISIBLE : View.GONE);
        }
        FermataWebView selected = browsers[activeTab];
        selected.bringToFront();

        if (!loaded[activeTab]) {
            selected.navigate(TAB_URLS[activeTab]);
            loaded[activeTab] = true;
        }
        updateTabAppearance();
    }

    private void updateTabAppearance() {
        for (int i = 0; i < tabIds.length; i++) {
            TextView tab = findViewById(tabIds[i]);
            tab.setAlpha(i == activeTab ? 1.0f : 0.58f);
            tab.setSelected(i == activeTab);
        }
    }

    private FermataWebView currentBrowser() {
        return browsers[activeTab];
    }

    private SharedPreferences preferences() {
        return getSharedPreferences(PREFS, MODE_PRIVATE);
    }

    private void saveCurrentBookmark() {
        FermataWebView web = currentBrowser();
        String url = web.getUrl();
        if (url == null || !(url.startsWith("https://") || url.startsWith("http://"))) {
            Toast.makeText(this, "Không có trang hợp lệ để lưu.", Toast.LENGTH_SHORT).show();
            return;
        }
        String title = web.getTitle();
        if (title == null || title.trim().isEmpty()) title = url;
        preferences().edit().putString(BOOKMARK_PREFIX + url, title).apply();
        Toast.makeText(this, R.string.bookmark_saved, Toast.LENGTH_SHORT).show();
    }

    private void showBookmarks() {
        List<String> urls = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        for (Map.Entry<String, ?> entry : preferences().getAll().entrySet()) {
            if (!entry.getKey().startsWith(BOOKMARK_PREFIX)) continue;
            urls.add(entry.getKey().substring(BOOKMARK_PREFIX.length()));
            labels.add(String.valueOf(entry.getValue()));
        }

        if (urls.isEmpty()) {
            new AlertDialog.Builder(this)
                    .setMessage(R.string.bookmark_empty)
                    .setPositiveButton(android.R.string.ok, null)
                    .show();
            return;
        }

        new AlertDialog.Builder(this)
                .setTitle("Bookmarks")
                .setItems(labels.toArray(new String[0]), (dialog, which) -> {
                    String url = urls.get(which);
                    currentBrowser().navigate(url);
                })
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void showSettings(View anchor) {
        PopupMenu menu = new PopupMenu(this, anchor);
        menu.getMenu().add("Reload current tab").setOnMenuItemClickListener(item -> {
            currentBrowser().reload();
            return true;
        });
        menu.getMenu().add("Bookmarks").setOnMenuItemClickListener(item -> {
            showBookmarks();
            return true;
        });
        menu.getMenu().add(desktopMode ? "Use mobile site" : "Request desktop site")
                .setOnMenuItemClickListener(item -> {
                    desktopMode = !desktopMode;
                    applyDesktopMode(currentBrowser());
                    currentBrowser().reload();
                    return true;
                });
        menu.show();
    }

    private void applyDesktopMode(FermataWebView web) {
        if (mobileUserAgent == null) {
            mobileUserAgent = web.getSettings().getUserAgentString();
        }
        String ua = mobileUserAgent;
        if (desktopMode) {
            ua = ua.replaceAll("\\(Linux; Android [^)]*\\)", "(X11; Linux x86_64)")
                    .replace(" Mobile ", " ");
        }
        web.getSettings().setUserAgentString(ua);
        web.getSettings().setUseWideViewPort(desktopMode);
        web.getSettings().setLoadWithOverviewMode(true);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        Uri data = intent == null ? null : intent.getData();
        if (data != null) currentBrowser().navigate(data.toString());
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        outState.putInt("activeTab", activeTab);
        for (int i = 0; i < browsers.length; i++) {
            Bundle state = new Bundle();
            browsers[i].saveState(state);
            outState.putBundle("tabState" + i, state);
        }
        super.onSaveInstanceState(outState);
    }

    @Override
    protected void onDestroy() {
        for (int i = 0; i < browsers.length; i++) {
            FermataWebView web = browsers[i];
            if (web == null) continue;
            web.stopLoading();
            web.setFullScreenContainer(null);
            web.loadUrl("about:blank");
            web.removeAllViews();
            web.destroy();
            browsers[i] = null;
        }
        super.onDestroy();
    }
}
