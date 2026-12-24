package com.otonoj1301.ytcar.custom;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.speech.RecognizerIntent;
import android.view.View;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Build;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.PopupMenu;
import androidx.core.content.ContextCompat;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

import me.aap.fermata.webengine.FermataWebView;

/** Main three-tab browser, gesture host and HTML media coordinator. */
public final class MainActivity extends AppCompatActivity implements MediaBridge.Listener {
    private static final String PREFS = "ytcar_personal";
    private static final String BOOKMARK_PREFIX = "bookmark:";
    private static final String[] TAB_URLS = {
            "https://m.youtube.com/",
            "https://vtvgo.vn/",
            "https://www.google.com/"
    };
    private static final String[] TAB_LABELS = {"YouTube", "VTVgo", "Google"};
    private static final int TAB_YOUTUBE = 0;
    private static final int TAB_VTVGO = 1;
    private static final int TAB_GOOGLE = 2;

    private final int[] webIds = {R.id.web_youtube, R.id.web_vtvgo, R.id.web_google};
    private final int[] tabIds = {R.id.tab_youtube, R.id.tab_vtvgo, R.id.tab_google};
    private final GestureEnabledWebView[] browsers = new GestureEnabledWebView[3];
    private final WebMediaController[] mediaControllers = new WebMediaController[3];
    private final boolean[] loaded = new boolean[3];

    private int activeTab = TAB_YOUTUBE;
    private String mobileUserAgent;
    private boolean desktopMode;
    private boolean seekTracking;
    private PlayerSnapshot activeSnapshot;
    private PlayerSnapshot restoredSnapshot;
    private SeekBar playerSeek;
    private TextView playerTitle;
    private TextView playerTime;
    private TextView playerToggle;
    private BroadcastReceiver playbackReceiver;
    private boolean receiverRegistered;

    private final ActivityResultLauncher<String> notificationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> { });

    private final ActivityResultLauncher<Intent> voiceSearchLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() != RESULT_OK || result.getData() == null) return;
                ArrayList<String> matches = result.getData()
                        .getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
                if (matches == null || matches.isEmpty()) return;
                switchTab(TAB_YOUTUBE);
                String query = Uri.encode(matches.get(0));
                browsers[TAB_YOUTUBE].loadUrl(
                        "https://m.youtube.com/results?search_query=" + query);
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        playerSeek = findViewById(R.id.player_seek);
        playerTitle = findViewById(R.id.player_title);
        playerTime = findViewById(R.id.player_time);
        playerToggle = findViewById(R.id.player_toggle);

        for (int i = 0; i < browsers.length; i++) {
            final int tab = i;
            browsers[i] = findViewById(webIds[i]);
            browsers[i].setFullScreenContainer(findViewById(R.id.fullscreen_container));
            browsers[i].setGestureController(new GestureController(this,
                    (action, gestureKey) -> handleGestureAction(tab, action, gestureKey)));
            mediaControllers[i] = new WebMediaController(browsers[i], i, this);
            browsers[i].setOnPageFinishedListener(url -> onPageFinished(tab, url));
            browsers[i].setVisibility(i == TAB_YOUTUBE ? View.VISIBLE : View.GONE);
        }

        bindTab(TAB_YOUTUBE);
        bindTab(TAB_VTVGO);
        bindTab(TAB_GOOGLE);

        findViewById(R.id.action_back).setOnClickListener(v -> goBackInCurrentTab());
        findViewById(R.id.action_forward).setOnClickListener(v -> {
            if (currentBrowser().canGoForward()) currentBrowser().goForward();
        });
        findViewById(R.id.action_bookmark).setOnClickListener(v -> saveCurrentBookmark());
        findViewById(R.id.action_settings).setOnClickListener(this::showSettings);
        playerToggle.setOnClickListener(v -> toggleCurrentMedia());

        playerSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser && activeSnapshot != null && activeSnapshot.durationMs > 0) {
                    playerTime.setText(formatTime(activeSnapshot.durationMs * progress / 1000L));
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {
                seekTracking = true;
            }
            @Override public void onStopTrackingTouch(SeekBar seekBar) {
                seekTracking = false;
                if (activeSnapshot == null || activeSnapshot.durationMs <= 0) return;
                long position = activeSnapshot.durationMs * seekBar.getProgress() / 1000L;
                int tab = activeSnapshot.tabIndex;
                if (tab >= 0 && tab < mediaControllers.length) {
                    mediaControllers[tab].seekTo(position);
                }
            }
        });

        registerPlaybackReceiver();

        if (getResources().getConfiguration().screenWidthDp >= 720) {
            desktopMode = true;
            for (GestureEnabledWebView browser : browsers) applyDesktopMode(browser);
        }

        if (savedInstanceState != null) {
            activeTab = Math.max(0, Math.min(2, savedInstanceState.getInt("activeTab", TAB_YOUTUBE)));
            for (int i = 0; i < browsers.length; i++) {
                Bundle state = savedInstanceState.getBundle("tabState" + i);
                loaded[i] = savedInstanceState.getBoolean("tabLoaded" + i, false);
                if (loaded[i] && state != null) browsers[i].restoreState(state);
            }
        }

        restoredSnapshot = PlayerSnapshot.restore(this);
        if (restoredSnapshot != null) activeSnapshot = restoredSnapshot;
        switchTab(activeTab);
        if (!loaded[TAB_YOUTUBE]) {
            browsers[TAB_YOUTUBE].navigate(TAB_URLS[TAB_YOUTUBE]);
            loaded[TAB_YOUTUBE] = true;
        }
        updateTabAppearance();
        renderPlayerSnapshot(activeSnapshot);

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
                if (activeSnapshot != null && activeSnapshot.playing) {
                    moveTaskToBack(true);
                    return;
                }
                setEnabled(false);
                getOnBackPressedDispatcher().onBackPressed();
            }
        });
    }

    private void registerPlaybackReceiver() {
        playbackReceiver = new BroadcastReceiver() {
            @Override public void onReceive(Context context, Intent intent) {
                String command = intent.getStringExtra(PlaybackService.EXTRA_COMMAND);
                if (command == null) return;
                int targetTab = activeSnapshot == null ? activeTab : activeSnapshot.tabIndex;
                targetTab = Math.max(0, Math.min(2, targetTab));
                WebMediaController controller = mediaControllers[targetTab];
                switch (command) {
                    case PlaybackService.ACTION_PLAY -> controller.play();
                    case PlaybackService.ACTION_PAUSE -> controller.pause();
                    case PlaybackService.ACTION_TOGGLE -> controller.toggle();
                    case PlaybackService.ACTION_NEXT -> controller.next();
                    case PlaybackService.ACTION_PREVIOUS -> controller.previous();
                    case PlaybackService.ACTION_SEEK ->
                            controller.seekTo(intent.getLongExtra("position", 0L));
                    case PlaybackService.ACTION_STOP -> {
                        controller.pause();
                        PlaybackService.stop(MainActivity.this);
                    }
                    default -> { }
                }
            }
        };
        IntentFilter filter = new IntentFilter(PlaybackService.BROADCAST_COMMAND);
        ContextCompat.registerReceiver(this, playbackReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED);
        receiverRegistered = true;
    }

    private void bindTab(int tab) {
        TextView view = findViewById(tabIds[tab]);
        view.setOnClickListener(v -> switchTab(tab));
    }

    private void switchTab(int tab) {
        if (tab < 0 || tab >= browsers.length) return;
        if (activeTab != tab) browsers[activeTab].exitFullScreen();
        activeTab = tab;

        for (int i = 0; i < browsers.length; i++) {
            browsers[i].setVisibility(i == activeTab ? View.VISIBLE : View.GONE);
        }
        browsers[activeTab].bringToFront();

        if (!loaded[activeTab]) {
            browsers[activeTab].navigate(TAB_URLS[activeTab]);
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

    private void onPageFinished(int tab, String url) {
        mediaControllers[tab].onPageFinished(url);
        if (restoredSnapshot != null && restoredSnapshot.tabIndex == tab
                && restoredSnapshot.positionMs > 0 && url.equals(restoredSnapshot.url)) {
            long position = restoredSnapshot.positionMs;
            browsers[tab].postDelayed(() -> mediaControllers[tab].seekTo(position), 1400L);
            restoredSnapshot = null;
        }
    }

    @Override
    public void onMediaEvent(int tabIndex, PlayerSnapshot snapshot) {
        runOnUiThread(() -> {
            activeSnapshot = snapshot;
            snapshot.save(this);
            renderPlayerSnapshot(snapshot);
            if (snapshot.playing) requestNotificationPermission();
            PlaybackService.update(this, snapshot);
        });
    }

    private void renderPlayerSnapshot(PlayerSnapshot snapshot) {
        if (snapshot == null) {
            playerTitle.setText("Chưa phát media");
            playerTime.setText("--:--");
            playerSeek.setProgress(0);
            playerToggle.setText("▶");
            return;
        }
        playerTitle.setText(snapshot.title.isEmpty() ? TAB_LABELS[snapshot.tabIndex] : snapshot.title);
        playerToggle.setText(snapshot.playing ? "Ⅱ" : "▶");
        if (!seekTracking) {
            if (snapshot.durationMs > 0) {
                int progress = (int) Math.min(1000L,
                        snapshot.positionMs * 1000L / snapshot.durationMs);
                playerSeek.setProgress(progress);
                playerSeek.setEnabled(true);
                playerTime.setText(formatTime(snapshot.positionMs) + " / "
                        + formatTime(snapshot.durationMs));
            } else {
                playerSeek.setProgress(0);
                playerSeek.setEnabled(false);
                playerTime.setText(formatTime(snapshot.positionMs));
            }
        }
    }

    private static String formatTime(long milliseconds) {
        long seconds = Math.max(0L, milliseconds / 1000L);
        long hours = seconds / 3600L;
        long minutes = (seconds % 3600L) / 60L;
        long remainder = seconds % 60L;
        if (hours > 0) return String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, remainder);
        return String.format(Locale.ROOT, "%d:%02d", minutes, remainder);
    }

    private void toggleCurrentMedia() {
        if (activeSnapshot != null && activeSnapshot.tabIndex >= 0
                && activeSnapshot.tabIndex < mediaControllers.length) {
            mediaControllers[activeSnapshot.tabIndex].toggle();
        } else {
            mediaControllers[activeTab].toggle();
        }
    }

    private void handleGestureAction(int sourceTab, String action, String gestureKey) {
        GestureEnabledWebView web = browsers[sourceTab];
        WebMediaController media = mediaControllers[sourceTab];
        switch (action) {
            case "play_pause" -> media.toggle();
            case "back" -> {
                if (web.canGoBack()) web.goBack();
                else if (sourceTab != TAB_YOUTUBE) switchTab(TAB_YOUTUBE);
            }
            case "reload" -> web.reload();
            case "scrub" -> {
                if (gestureKey.endsWith("_left")) media.seekBy(-10L);
                else if (gestureKey.endsWith("_right")) media.seekBy(10L);
                else if (gestureKey.endsWith("_up")) media.seekBy(30L);
                else if (gestureKey.endsWith("_down")) media.seekBy(-30L);
            }
            case "scroll_top" -> web.evaluateJavascript("window.scrollTo({top:0,behavior:'smooth'});", null);
            case "full_view_enter" -> web.evaluateJavascript(
                    "(()=>{const v=document.querySelector('video');if(v&&v.requestFullscreen)v.requestFullscreen();})()", null);
            case "full_view_exit" -> {
                web.exitFullScreen();
                web.evaluateJavascript("if(document.fullscreenElement)document.exitFullscreen();", null);
            }
            case "full_view_toggle" -> {
                if (!web.exitFullScreen()) {
                    web.evaluateJavascript(
                            "(()=>{const v=document.querySelector('video');if(v&&v.requestFullscreen)v.requestFullscreen();})()", null);
                }
            }
            case "voice_search" -> startVoiceSearch();
            case "show_sites" -> showSites();
            case "video_next", "forward_or_next" -> {
                if (web.canGoForward()) web.goForward();
                else media.next();
            }
            case "video_previous" -> media.previous();
            case "bookmark_next" -> navigateBookmark(1);
            case "bookmark_previous" -> navigateBookmark(-1);
            default -> { }
        }
    }

    private void goBackInCurrentTab() {
        if (currentBrowser().canGoBack()) currentBrowser().goBack();
        else if (activeTab != TAB_YOUTUBE) switchTab(TAB_YOUTUBE);
    }

    private void startVoiceSearch() {
        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault());
        intent.putExtra(RecognizerIntent.EXTRA_PROMPT, "Tìm kiếm");
        try {
            voiceSearchLauncher.launch(intent);
        } catch (Exception ex) {
            Toast.makeText(this, "Thiết bị chưa có dịch vụ nhận dạng giọng nói.", Toast.LENGTH_SHORT).show();
        }
    }

    private void showSites() {
        new AlertDialog.Builder(this)
                .setTitle("Sites")
                .setItems(TAB_LABELS, (dialog, which) -> switchTab(which))
                .setNegativeButton(android.R.string.cancel, null)
                .show();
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

    private TreeMap<String, String> getBookmarks() {
        TreeMap<String, String> bookmarks = new TreeMap<>();
        for (Map.Entry<String, ?> entry : preferences().getAll().entrySet()) {
            if (!entry.getKey().startsWith(BOOKMARK_PREFIX)) continue;
            String url = entry.getKey().substring(BOOKMARK_PREFIX.length());
            bookmarks.put(url, String.valueOf(entry.getValue()));
        }
        return bookmarks;
    }

    private void showBookmarks() {
        TreeMap<String, String> bookmarks = getBookmarks();
        if (bookmarks.isEmpty()) {
            new AlertDialog.Builder(this).setMessage(R.string.bookmark_empty)
                    .setPositiveButton(android.R.string.ok, null).show();
            return;
        }
        List<String> urls = new ArrayList<>(bookmarks.keySet());
        List<String> titles = new ArrayList<>(bookmarks.values());
        new AlertDialog.Builder(this).setTitle("Bookmarks")
                .setItems(titles.toArray(new String[0]),
                        (dialog, which) -> currentBrowser().navigate(urls.get(which)))
                .setNegativeButton(android.R.string.cancel, null).show();
    }

    private void navigateBookmark(int offset) {
        TreeMap<String, String> bookmarks = getBookmarks();
        if (bookmarks.isEmpty()) {
            Toast.makeText(this, R.string.bookmark_empty, Toast.LENGTH_SHORT).show();
            return;
        }
        List<String> urls = new ArrayList<>(bookmarks.keySet());
        String current = currentBrowser().getUrl();
        int index = urls.indexOf(current);
        if (index < 0) index = offset > 0 ? -1 : 0;
        int next = Math.floorMod(index + offset, urls.size());
        currentBrowser().navigate(urls.get(next));
    }

    private void showSettings(View anchor) {
        PopupMenu menu = new PopupMenu(this, anchor);
        menu.getMenu().add("Gesture settings").setOnMenuItemClickListener(item -> {
            startActivity(new Intent(this, GestureSettingsActivity.class));
            return true;
        });
        menu.getMenu().add("Media button settings").setOnMenuItemClickListener(item -> {
            startActivity(new Intent(this, MediaButtonSettingsActivity.class));
            return true;
        });
        menu.getMenu().add("Bookmarks").setOnMenuItemClickListener(item -> {
            showBookmarks();
            return true;
        });
        menu.getMenu().add("Playback speed").setOnMenuItemClickListener(item -> {
            showPlaybackSpeedDialog();
            return true;
        });
        menu.getMenu().add("Video quality").setOnMenuItemClickListener(item -> {
            showVideoQualityDialog();
            return true;
        });
        menu.getMenu().add("Reload current tab").setOnMenuItemClickListener(item -> {
            currentBrowser().reload();
            return true;
        });
        menu.getMenu().add(desktopMode ? "Use mobile site" : "Request desktop site")
                .setOnMenuItemClickListener(item -> {
                    desktopMode = !desktopMode;
                    for (GestureEnabledWebView browser : browsers) applyDesktopMode(browser);
                    currentBrowser().reload();
                    return true;
                });
        menu.show();
    }

    private void showPlaybackSpeedDialog() {
        String[] labels = {"0.5×", "0.75×", "1.0×", "1.25×", "1.5×", "1.75×", "2.0×"};
        float[] rates = {0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f};
        new AlertDialog.Builder(this).setTitle("Playback speed")
                .setItems(labels, (dialog, which) -> mediaControllers[activeTab].setPlaybackRate(rates[which]))
                .setNegativeButton(android.R.string.cancel, null).show();
    }

    private void showVideoQualityDialog() {
        String[] labels = {"Auto", "2160p", "1440p", "1080p", "720p", "480p", "360p"};
        String[] quality = {"auto", "hd2160", "hd1440", "hd1080", "hd720", "large", "medium"};
        new AlertDialog.Builder(this).setTitle("Video quality")
                .setItems(labels, (dialog, which) -> mediaControllers[activeTab].setQuality(quality[which]))
                .setNegativeButton(android.R.string.cancel, null).show();
    }

    private void requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
        }
    }

    private void applyDesktopMode(FermataWebView web) {
        String base = web.getSettings().getUserAgentString();
        if (mobileUserAgent == null) mobileUserAgent = base;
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
            outState.putBoolean("tabLoaded" + i, loaded[i]);
        }
        super.onSaveInstanceState(outState);
    }

    @Override
    protected void onDestroy() {
        if (isFinishing() && (activeSnapshot == null || !activeSnapshot.playing)) {
            PlaybackService.stop(this);
        }
        if (receiverRegistered && playbackReceiver != null) {
            unregisterReceiver(playbackReceiver);
            receiverRegistered = false;
        }
        for (int i = 0; i < browsers.length; i++) {
            GestureEnabledWebView web = browsers[i];
            if (web == null) continue;
            web.exitFullScreen();
            web.setOnPageFinishedListener(null);
            web.setGestureController(null);
            web.stopLoading();
            web.setFullScreenContainer(null);
            web.loadUrl("about:blank");
            web.removeAllViews();
            web.destroy();
            browsers[i] = null;
            mediaControllers[i] = null;
        }
        super.onDestroy();
    }
}
