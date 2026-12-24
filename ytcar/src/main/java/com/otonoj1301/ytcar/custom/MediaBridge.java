package com.otonoj1301.ytcar.custom;

import android.net.Uri;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;

import androidx.annotation.Keep;

import org.json.JSONException;
import org.json.JSONObject;

/** JavaScript bridge. Events are accepted only from the configured first-party site tabs. */
public final class MediaBridge {
    public interface Listener {
        void onMediaEvent(int tabIndex, PlayerSnapshot snapshot);
    }

    private final WebView webView;
    private final int tabIndex;
    private final Listener listener;\n    private volatile String currentUrl;

    public MediaBridge(WebView webView, int tabIndex, Listener listener) {
        this.webView = webView;
        this.tabIndex = tabIndex;
        this.listener = listener;\n        this.currentUrl = webView.getUrl();
    }

    @Keep
    @JavascriptInterface
    public void onPlayerEvent(String payload) {
        if (!isAllowedPage()) return;
        try {
            JSONObject data = new JSONObject(payload);
            String type = data.optString("type", "state");
            if ("state".equals(type) || "play".equals(type) || "pause".equals(type)
                    || "timeupdate".equals(type)) {
                String title = data.optString("title", webView.getTitle());
                String url = data.optString("url", webView.getUrl());
                long position = Math.max(0L, (long) (data.optDouble("currentTime", 0d) * 1000d));
                long duration = Math.max(0L, (long) (data.optDouble("duration", 0d) * 1000d));
                boolean playing = data.optBoolean("playing", "play".equals(type));
                PlayerSnapshot snapshot = new PlayerSnapshot(
                        tabIndex, title, url, position, duration, playing);
                if (listener != null) listener.onMediaEvent(tabIndex, snapshot);
            }
        } catch (JSONException ignored) {
            // Ignore malformed events from a page rather than crashing the app.
        }
    }

    private boolean isAllowedPage() {
        String current = webView.getUrl();
        if (current == null) return false;
        String host = Uri.parse(current).getHost();
        if (host == null) return false;
        host = host.toLowerCase();
        return host.equals("youtube.com") || host.endsWith(".youtube.com")
                || host.equals("youtu.be") || host.equals("vtvgo.vn")
                || host.endsWith(".vtvgo.vn");
    }
}
