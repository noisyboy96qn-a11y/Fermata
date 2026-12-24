package com.otonoj1301.ytcar.custom;

import android.webkit.WebView;

/** Injects an HTMLMediaElement observer and controls video/audio with YouTube API fallbacks. */
public final class WebMediaController {
    private final WebView webView;
    private final MediaBridge bridge;

    public WebMediaController(WebView webView, int tabIndex, MediaBridge.Listener listener) {
        this.webView = webView;
        this.bridge = new MediaBridge(webView, tabIndex, listener);
        webView.addJavascriptInterface(bridge, "YTCarNative");
    }

    public void onPageFinished(String url) {
        bridge.setCurrentUrl(url);
        webView.evaluateJavascript(INSTALL_SCRIPT, null);
    }

    public void play() { execute("play"); }
    public void pause() { execute("pause"); }
    public void toggle() { execute("toggle"); }
    public void seekBy(long deltaSeconds) { execute("seek:" + deltaSeconds); }
    public void seekTo(long positionMs) { execute("seekto:" + Math.max(0L, positionMs)); }
    public void next() { execute("next"); }
    public void previous() { execute("previous"); }

    public void setPlaybackRate(float rate) {
        if (rate < 0.25f || rate > 3.0f) return;
        webView.evaluateJavascript("(()=>{const p=document.querySelector('#movie_player');const v=document.querySelector('video,audio');if(p&&p.setPlaybackRate)p.setPlaybackRate(" + rate + ");else if(v)v.playbackRate=" + rate + ";})()", null);
    }

    public void setQuality(String quality) {
        if (quality == null || !quality.matches("(auto|highres|hd2160|hd1440|hd1080|hd720|large|medium|small)")) return;
        webView.evaluateJavascript("(()=>{const q='" + quality + "';const p=document.querySelector('#movie_player');if(p&&p.setPlaybackQualityRange)p.setPlaybackQualityRange(q,q);else if(p&&p.setPlaybackQuality)p.setPlaybackQuality(q);})()", null);
    }

    public void execute(String command) {
        if (command == null) return;
        String js;
        if ("play".equals(command)) {
            js = "(()=>{const p=document.querySelector('#movie_player');const v=document.querySelector('video,audio');if(p&&p.playVideo)p.playVideo();else if(v)v.play();})()";
        } else if ("pause".equals(command)) {
            js = "(()=>{const p=document.querySelector('#movie_player');const v=document.querySelector('video,audio');if(p&&p.pauseVideo)p.pauseVideo();else if(v)v.pause();})()";
        } else if ("toggle".equals(command)) {
            js = "(()=>{const p=document.querySelector('#movie_player');const v=document.querySelector('video,audio');if(p&&p.getPlayerState&&p.playVideo){if(p.getPlayerState()===1)p.pauseVideo();else p.playVideo();}else if(v){if(v.paused)v.play();else v.pause();}})()";
        } else if (command.startsWith("seek:")) {
            long seconds = parseLong(command.substring(5), 0L);
            js = "(()=>{const d=" + seconds + ";const p=document.querySelector('#movie_player');const v=document.querySelector('video,audio');if(p&&p.getCurrentTime&&p.seekTo)p.seekTo(Math.max(0,p.getCurrentTime()+d),true);else if(v)v.currentTime=Math.max(0,v.currentTime+d);})()";
        } else if (command.startsWith("seekto:")) {
            long ms = parseLong(command.substring(7), 0L);
            js = "(()=>{const s=" + (ms / 1000d) + ";const p=document.querySelector('#movie_player');const v=document.querySelector('video,audio');if(p&&p.seekTo)p.seekTo(s,true);else if(v)v.currentTime=s;})()";
        } else if ("next".equals(command)) {
            js = "(()=>{const p=document.querySelector('#movie_player');if(p&&p.nextVideo)p.nextVideo();else{const b=document.querySelector('.ytp-next-button');if(b)b.click();}})()";
        } else if ("previous".equals(command)) {
            js = "(()=>{const p=document.querySelector('#movie_player');if(p&&p.previousVideo)p.previousVideo();else{const b=document.querySelector('.ytp-prev-button');if(b)b.click();}})()";
        } else {
            return;
        }
        webView.evaluateJavascript(js, null);
    }

    private static long parseLong(String value, long fallback) {
        try { return Long.parseLong(value); }
        catch (NumberFormatException ex) { return fallback; }
    }

    private static final String INSTALL_SCRIPT = """
            (function() {
              if (window.__ytCarMediaObserverInstalled) return;
              window.__ytCarMediaObserverInstalled = true;
              let active = null;
              let lastSent = 0;
              function send(type) {
                if (!active || !window.YTCarNative || !window.YTCarNative.onPlayerEvent) return;
                const now = Date.now();
                if (type === 'timeupdate' && now - lastSent < 900) return;
                lastSent = now;
                const player = document.querySelector('#movie_player');
                let title = document.title || '';
                try {
                  const data = player && player.getVideoData && player.getVideoData();
                  if (data && data.title) title = data.title;
                } catch (_) {}
                const payload = {
                  type: type || 'state',
                  title: title,
                  url: location.href,
                  currentTime: Number(active.currentTime || 0),
                  duration: Number(active.duration || 0),
                  playing: !active.paused && !active.ended
                };
                window.YTCarNative.onPlayerEvent(JSON.stringify(payload));
              }
              function bind() {
                const media = document.querySelector('video, audio');
                if (!media || media === active) return;
                active = media;
                ['loadedmetadata','durationchange','play','pause','timeupdate','ended','seeking','seeked'].forEach(name => {
                  media.addEventListener(name, () => send(name === 'play' ? 'play' : name === 'pause' ? 'pause' : 'timeupdate'), { passive: true });
                });
                send('state');
              }
              bind();
              window.addEventListener('yt-navigate-finish', () => { active = null; bind(); });
              const observer = new MutationObserver(() => bind());
              observer.observe(document.documentElement || document, {childList:true,subtree:true});
              setInterval(bind, 1500);
            })();
            """;
}
