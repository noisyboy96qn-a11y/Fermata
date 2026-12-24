package com.otonoj1301.ytcar.custom;

import android.net.Uri;
import android.webkit.JavascriptInterface;

import androidx.annotation.Keep;

import org.json.JSONException;
import org.json.JSONObject;

/** JavaScript bridge with a page-host allowlist. */
public final class MediaBridge {
    public interface Listener {
        void onMediaEvent(int tabIndex, PlayerSnapshot snapshot);
    }

    private final int tabIndex;
    private final Listener listener;
    private volatile String currentUrl;

    public MediaBridge(android.webkit.WebView webView, int tabIndex, Listener listener) {
        this.tabIndex = tabIndex;
        this.listener = listener;
        this.currentUrl = webView.getUrl();
    }

    public void setCurrentUrl(String url) {
        currentUrl = url;
    }

    @Keep
    @JavascriptInterface
    public void onPlayerEvent(String payload) {
        if (!isAllowedPage()) return;
        try {
            JSONObject data = new JSONObject(payload);
            String type = data.optString("type", "state");
            if (!("state".equals(type) || "play".equals(type) || "pause".equals(type)
                    || "timeupdate".equals(type))) return;

            String title = data.optString("title", "Media");
            String url = data.optString("url", currentUrl);
            long position = Math.max(0L, (long) (data.optDouble("currentTime", 0d) * 1000d));
            long duration = Math.max(0L, (long) (data.optDouble("duration", 0d) * 1000d));
            boolean playing = data.optBoolean("playing", "play".equals(type));
            PlayerSnapshot snapshot = new PlayerSnapshot(
                    tabIndex, title, url, position, duration, playing);
            if (listener != null) listener.onMediaEvent(tabIndex, snapshot);
        } catch (JSONException ignored) {
            // Malformed page messages are ignored.
        }
    }

    private boolean isAllowedPage() {
        String current = currentUrl;
        if (current == null) return false;
        String host = Uri.parse(current).getHost();
        if (host == null) return false;
        host = host.toLowerCase(java.util.Locale.ROOT);
        return host.equals("youtube.com") || host.endsWith(".youtube.com")
                || host.equals("youtu.be") || host.equals("vtvgo.vn")
                || host.endsWith(".vtvgo.vn");
    }
}
