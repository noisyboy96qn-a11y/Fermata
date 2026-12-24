package me.aap.fermata.webengine;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewGroup.LayoutParams;
import android.webkit.CookieManager;
import android.webkit.SslErrorHandler;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;

import android.net.http.SslError;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * A small, app-independent extraction of the WebView runtime configuration used by
 * Fermata's web module. Fermata activity, addon, preference-store and toolbar dependencies
 * intentionally stay outside this library.
 *
 * This class is the browser engine only. Product navigation, media-session control and
 * automotive UI belong to the host application.
 */
public class FermataWebView extends WebView {\n    public interface PageFinishedListener { void onPageFinished(String url); }\n\n    private PageFinishedListener pageFinishedListener;
    private FrameLayout fullScreenContainer;
    private View customView;
    private WebChromeClient.CustomViewCallback customViewCallback;

    public FermataWebView(@NonNull Context context) {
        super(context);
        initialize();
    }

    public FermataWebView(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        initialize();
    }

    public FermataWebView(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        initialize();
    }

    @SuppressLint("SetJavaScriptEnabled")
    private void initialize() {
        WebSettings settings = getSettings();

        // These are the core browser capabilities enabled by FermataWebView.
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setLoadWithOverviewMode(true);
        settings.setUseWideViewPort(false);
        settings.setSupportZoom(true);
        settings.setBuiltInZoomControls(true);
        settings.setDisplayZoomControls(false);
        settings.setMediaPlaybackRequiresUserGesture(false);
        settings.setJavaScriptCanOpenWindowsAutomatically(true);
        settings.setSupportMultipleWindows(false);

        // Do not expose local files to remote pages. YouTube and streaming sites are HTTPS.
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(true);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            settings.setSafeBrowsingEnabled(true);
        }

        setScrollBarStyle(View.SCROLLBARS_INSIDE_OVERLAY);
        setWebViewClient(new BrowserClient());
        setWebChromeClient(new BrowserChromeClient());

        // Fermata accepts third-party cookies for sites whose login flow requires them.
        CookieManager.getInstance().setAcceptCookie(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true);
    }

    /**
     * The host activity supplies a full-screen overlay container. HTML5 video full-screen
     * callbacks are routed here without depending on Fermata's ActivityDelegate.
     */
    public void setOnPageFinishedListener(@Nullable PageFinishedListener listener) {\n        pageFinishedListener = listener;\n    }\n\n    public void setFullScreenContainer(@Nullable FrameLayout container) {
        fullScreenContainer = container;
    }

    /** Navigate only to web URLs. Custom URI schemes are handled by the WebViewClient. */
    public boolean navigate(@Nullable String url) {
        if (url == null || url.trim().isEmpty()) return false;
        Uri uri = Uri.parse(url.trim());
        String scheme = uri.getScheme();
        if (!"https".equalsIgnoreCase(scheme) && !"http".equalsIgnoreCase(scheme)) {
            return false;
        }
        loadUrl(uri.toString());
        return true;
    }

    public boolean exitFullScreen() {
        if (customView == null) return false;
        hideCustomView();
        return true;
    }

    private void showCustomView(View view, WebChromeClient.CustomViewCallback callback) {
        if (fullScreenContainer == null) {
            callback.onCustomViewHidden();
            return;
        }
        if (customView != null) hideCustomView();

        ViewParentUtils.detachFromParent(view);
        customView = view;
        customViewCallback = callback;
        fullScreenContainer.addView(view,
                new FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        fullScreenContainer.setVisibility(View.VISIBLE);
        setVisibility(View.GONE);
    }

    private void hideCustomView() {
        View view = customView;
        WebChromeClient.CustomViewCallback callback = customViewCallback;
        customView = null;
        customViewCallback = null;

        if (view != null && view.getParent() instanceof ViewGroup) {
            ((ViewGroup) view.getParent()).removeView(view);
        }
        if (fullScreenContainer != null) {
            fullScreenContainer.removeAllViews();
            fullScreenContainer.setVisibility(View.GONE);
        }
        setVisibility(View.VISIBLE);
        if (callback != null) callback.onCustomViewHidden();
    }

    private final class BrowserClient extends WebViewClient {
        @Override
        public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
            return routeUri(request.getUrl());
        }

        @SuppressWarnings("deprecation")
        @Override
        public boolean shouldOverrideUrlLoading(WebView view, String url) {
            return routeUri(Uri.parse(url));
        }

        private boolean routeUri(Uri uri) {
            String scheme = uri.getScheme();
            if ("https".equalsIgnoreCase(scheme) || "http".equalsIgnoreCase(scheme)) {
                return false;
            }

            // Do not let unknown or privileged schemes execute inside the WebView.
            if ("mailto".equalsIgnoreCase(scheme)
                    || "tel".equalsIgnoreCase(scheme)
                    || "geo".equalsIgnoreCase(scheme)) {
                try {
                    Intent intent = new Intent(Intent.ACTION_VIEW, uri);
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    getContext().startActivity(intent);
                } catch (Exception ignored) {
                    // No installed handler; keep the browser stable.
                }
            }
            return true;
        }

        @Override
        public void onPageFinished(WebView view, String url) {
            CookieManager.getInstance().flush();
            super.onPageFinished(view, url);
        }

        @Override
        public void onReceivedSslError(WebView view, SslErrorHandler handler, SslError error) {
            // Never bypass certificate errors.
            handler.cancel();
        }
    }

    private final class BrowserChromeClient extends WebChromeClient {
        @Override
        public void onShowCustomView(View view, CustomViewCallback callback) {
            showCustomView(view, callback);
        }

        @Override
        public void onHideCustomView() {
            hideCustomView();
        }
    }

    private static final class ViewParentUtils {
        static void detachFromParent(View view) {
            if (view.getParent() instanceof ViewGroup) {
                ((ViewGroup) view.getParent()).removeView(view);
            }
        }
    }
}
