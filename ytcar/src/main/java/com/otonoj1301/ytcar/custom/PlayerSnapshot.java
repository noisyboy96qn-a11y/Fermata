package com.otonoj1301.ytcar.custom;

import android.content.Context;
import android.content.SharedPreferences;

/** Serializable-by-preferences snapshot of the currently active HTML media element. */
public final class PlayerSnapshot {
    public final int tabIndex;
    public final String title;
    public final String url;
    public final long positionMs;
    public final long durationMs;
    public final boolean playing;

    public PlayerSnapshot(int tabIndex, String title, String url,
                          long positionMs, long durationMs, boolean playing) {
        this.tabIndex = tabIndex;
        this.title = title == null ? "" : title;
        this.url = url == null ? "" : url;
        this.positionMs = Math.max(0L, positionMs);
        this.durationMs = Math.max(0L, durationMs);
        this.playing = playing;
    }

    public void save(Context context) {
        context.getSharedPreferences("ytcar_playback", Context.MODE_PRIVATE)
                .edit()
                .putInt("tab", tabIndex)
                .putString("title", title)
                .putString("url", url)
                .putLong("position", positionMs)
                .putLong("duration", durationMs)
                .putBoolean("playing", playing)
                .apply();
    }

    public static PlayerSnapshot restore(Context context) {
        SharedPreferences p = context.getSharedPreferences("ytcar_playback", Context.MODE_PRIVATE);
        String url = p.getString("url", "");
        if (url == null || url.isEmpty()) return null;
        return new PlayerSnapshot(p.getInt("tab", 0), p.getString("title", ""),
                url, p.getLong("position", 0L), p.getLong("duration", 0L),
                p.getBoolean("playing", false));
    }
}
