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

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import me.aap.fermata.webengine.FermataWebView;

public final class MainActivity extends AppCompatActivity {
    private static final String PREFS = "ytcar_personal";
    private static final String BOOKMARK_PREFIX = "bookmark:";
    private static final String YOUTUBE_HOME = "https://m.youtube.com/";

    private FermataWebView webView;
    private boolean desktopMode;
    private String mobileUserAgent;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        webView = findViewById(R.id.web_view);
        webView.setFullScreenContainer(findViewById(R.id.fullscreen_container));
        mobileUserAgent = webView.getSettings().getUserAgentString();
        // Car/head-unit screens usually have enough width for YouTube's wide layout.
        if (getResources().getConfiguration().screenWidthDp >= 720) {
            desktopMode = true;
            applyDesktopMode();
        }

        bindNavigation(R.id.nav_youtube, () -> navigate(YOUTUBE_HOME));
        bindNavigation(R.id.nav_tv360, () -> navigate("https://tv360.vn/"));
        bindNavigation(R.id.nav_vtvgo, () -> navigate("https://www.vtvgo.vn/channel/1"));
        bindNavigation(R.id.nav_bookmarks, this::showBookmarks);
        bindNavigation(R.id.nav_voice, () ->
                Toast.makeText(this, "Voice command integration is planned for the next phase.",
                        Toast.LENGTH_SHORT).show());
        bindNavigation(R.id.nav_settings, this::showSettings);

        View bookmarkButton = findViewById(R.id.nav_bookmarks);
        bookmarkButton.setOnLongClickListener(v -> {
            saveCurrentBookmark();
            return true;
        });

        View openWaze = findViewById(R.id.open_waze);
        if (openWaze != null) openWaze.setOnClickListener(v -> openWaze());

        if (savedInstanceState != null && webView.restoreState(savedInstanceState) != null) {
            // Keep the current tab when Android recreates the activity.
        } else {
            String requestedUrl = getIntent() == null || getIntent().getData() == null
                    ? null : getIntent().getData().toString();
            if (!webView.navigate(requestedUrl)) webView.navigate(YOUTUBE_HOME);
        }

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (webView.exitFullScreen()) return;
                if (webView.canGoBack()) {
                    webView.goBack();
                    return;
                }
                setEnabled(false);
                getOnBackPressedDispatcher().onBackPressed();
            }
        });
    }

    private void bindNavigation(int id, Runnable action) {
        TextView item = findViewById(id);
        if (item != null) item.setOnClickListener(v -> action.run());
    }

    private void navigate(String url) {
        if (!webView.navigate(url)) {
            Toast.makeText(this, "Unsupported address", Toast.LENGTH_SHORT).show();
        }
    }

    private SharedPreferences preferences() {
        return getSharedPreferences(PREFS, MODE_PRIVATE);
    }

    private void saveCurrentBookmark() {
        String url = webView.getUrl();
        if (url == null || !(url.startsWith("https://") || url.startsWith("http://"))) {
            Toast.makeText(this, "No page to bookmark", Toast.LENGTH_SHORT).show();
            return;
        }
        String title = webView.getTitle();
        if (title == null || title.trim().isEmpty()) title = url;
        preferences().edit().putString(BOOKMARK_PREFIX + url, title).apply();
        Toast.makeText(this, "Bookmark saved", Toast.LENGTH_SHORT).show();
    }

    private void showBookmarks() {
        List<String> urls = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        for (Map.Entry<String, ?> entry : preferences().getAll().entrySet()) {
            if (!entry.getKey().startsWith(BOOKMARK_PREFIX)) continue;
            String url = entry.getKey().substring(BOOKMARK_PREFIX.length());
            urls.add(url);
            labels.add(String.valueOf(entry.getValue()));
        }
        if (urls.isEmpty()) {
            new AlertDialog.Builder(this)
                    .setMessage("No bookmarks yet. Long-press the bookmark icon to save the current page.")
                    .setPositiveButton(android.R.string.ok, null)
                    .show();
            return;
        }
        String[] items = labels.toArray(new String[0]);
        new AlertDialog.Builder(this)
                .setTitle("Bookmarks")
                .setItems(items, (dialog, which) -> navigate(urls.get(which)))
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void showSettings() {
        PopupMenu menu = new PopupMenu(this, findViewById(R.id.nav_settings));
        menu.getMenu().add("Reload page").setOnMenuItemClickListener(item -> {
            webView.reload();
            return true;
        });
        menu.getMenu().add(desktopMode ? "Use mobile site" : "Request desktop site")
                .setOnMenuItemClickListener(item -> {
                    desktopMode = !desktopMode;
                    applyDesktopMode();
                    webView.reload();
                    return true;
                });
        menu.show();
    }

    private void applyDesktopMode() {
        if (mobileUserAgent == null) {
            mobileUserAgent = webView.getSettings().getUserAgentString();
        }
        String ua = mobileUserAgent;
        if (desktopMode) {
            ua = ua.replaceAll("\\(Linux; Android [^)]*\\)", "(X11; Linux x86_64)")
                    .replace(" Mobile ", " ");
        }
        webView.getSettings().setUserAgentString(ua);
        webView.getSettings().setUseWideViewPort(desktopMode);
        webView.getSettings().setLoadWithOverviewMode(true);
    }

    private void openWaze() {
        Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse("https://waze.com/ul"));
        try {
            startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(this, "Waze is not available on this device.", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (intent != null && intent.getData() != null) {
            webView.navigate(intent.getData().toString());
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        if (webView != null) webView.saveState(outState);
        super.onSaveInstanceState(outState);
    }

    @Override
    protected void onDestroy() {
        if (webView != null) {
            webView.stopLoading();
            webView.setFullScreenContainer(null);
            webView.loadUrl("about:blank");
            webView.removeAllViews();
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }

}
