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
import android.net.http.SslError;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * App-independent extraction of the browser runtime used by Fermata.
 * Fermata Activity, Addon, preference and toolbar dependencies are intentionally excluded.
 */
public class FermataWebView extends WebView {
    public interface PageFinishedListener {
        void onPageFinished(String url);
    }

    private PageFinishedListener pageFinishedListener;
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

        // Remote content must not read arbitrary local files.
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(true);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            settings.setSafeBrowsingEnabled(true);
        }

        setScrollBarStyle(View.SCROLLBARS_INSIDE_OVERLAY);
        setWebViewClient(new BrowserClient());
        setWebChromeClient(new BrowserChromeClient());
        CookieManager.getInstance().setAcceptCookie(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true);
    }

    public void setOnPageFinishedListener(@Nullable PageFinishedListener listener) {
        pageFinishedListener = listener;
    }

    public void setFullScreenContainer(@Nullable FrameLayout container) {
        fullScreenContainer = container;
    }

    public boolean navigate(@Nullable String url) {
        if (url == null || url.trim().isEmpty()) return false;
        Uri uri = Uri.parse(url.trim());
        String scheme = uri.getScheme();
        if (!"https".equalsIgnoreCase(scheme) && !"http".equalsIgnoreCase(scheme)) return false;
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
        fullScreenContainer.addView(view, new FrameLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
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
            if ("https".equalsIgnoreCase(scheme) || "http".equalsIgnoreCase(scheme)) return false;
            if ("mailto".equalsIgnoreCase(scheme) || "tel".equalsIgnoreCase(scheme)
                    || "geo".equalsIgnoreCase(scheme)) {
                try {
                    Intent intent = new Intent(Intent.ACTION_VIEW, uri);
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    getContext().startActivity(intent);
                } catch (Exception ignored) {
                    // The current page stays open when no external handler is installed.
                }
            }
            return true;
        }

        @Override
        public void onPageFinished(WebView view, String url) {
            CookieManager.getInstance().flush();
            PageFinishedListener listener = pageFinishedListener;
            if (listener != null) listener.onPageFinished(url);
            super.onPageFinished(view, url);
        }

        @Override
        public void onReceivedSslError(WebView view, SslErrorHandler handler, SslError error) {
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
