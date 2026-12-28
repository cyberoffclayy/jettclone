package io.github.cyberoffclayy.jettclone;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.net.http.SslError;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.DownloadListener;
import android.webkit.JsPromptResult;
import android.webkit.JsResult;
import android.webkit.PermissionRequest;
import android.webkit.SslErrorHandler;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;

import java.io.ByteArrayInputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * Satu WebView hidup per clone, dipakai bergantian oleh activity clone
 * (layar penuh) dan jendela ngambang (FloatingCloneService).
 *
 * Ini perbaikan bug v2.1.1: dulu pindah ke jendela ngambang membuat
 * WebView BARU dan memuat ulang URL terakhir, jadi video YouTube yang
 * sedang diputar me-reset dan loading lama dari awal. Sekarang WebView
 * yang SAMA dipertahankan hidup di registry ini (activity dan service
 * clone berjalan di proses :cloneN yang sama) dan hanya dipindah
 * parent-nya: activity -> overlay -> activity, tanpa reload. Halaman,
 * posisi scroll, formulir, dan video yang sedang diputar utuh.
 *
 * WebView dibuat dengan application context (bukan activity) supaya
 * tidak membocorkan activity saat ngambang dan bisa dipindah bebas.
 * Semua callback UI (progress, judul, dialog JS, pemilih berkas, toast)
 * diteruskan ke Host yang sedang menampungnya.
 */
final class CloneBrowser {

    /** Penampung WebView saat ini: activity clone atau jendela ngambang. */
    interface Host {
        void onProgress(int progress);
        void onTitle(String title);
        /** Navigasi web dimulai: sembunyikan beranda native bila ada. */
        void onWebNavigation();
        void onPageFinished(String url);
        void toast(String msg);
        /** true bila pemilih berkas ditangani host. */
        boolean showFileChooser(ValueCallback<Uri[]> callback,
                                WebChromeClient.FileChooserParams params);
        void showJsDialog(String message, String defaultValue,
                          JsResult positive, JsResult negative);
        void openExternal(Intent intent);
    }

    private static final Map<Integer, CloneBrowser> REGISTRY = new HashMap<>();

    final int clone;
    final WebView webView;
    private final Context appContext;
    private CloneStore.Settings settings;
    private String injectScript;
    private String defaultUserAgent;
    private Host host;
    /** Sedang dipindah antar-penampung: jangan pause/destroy. */
    private boolean transferring = false;
    /** Halaman saat ini adalah akses cepat HTML jendela ngambang. */
    private boolean quickAccessHome = false;
    private boolean destroyed = false;

    static CloneBrowser peek(int clone) {
        return REGISTRY.get(clone);
    }

    static CloneBrowser obtain(Context ctx, int clone,
                               CloneStore.Settings settings) {
        CloneBrowser b = REGISTRY.get(clone);
        if (b == null || b.destroyed) {
            b = new CloneBrowser(ctx, clone, settings);
            REGISTRY.put(clone, b);
        } else {
            b.updateSettings(settings);
        }
        return b;
    }

    private CloneBrowser(Context ctx, int clone, CloneStore.Settings settings) {
        this.clone = clone;
        this.settings = settings;
        this.appContext = ctx.getApplicationContext();
        this.webView = new WebView(appContext);
        webView.setLayoutParams(new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));
        webView.setLayerType(View.LAYER_TYPE_HARDWARE, null);
        setupWebView();
    }

    Host host() {
        return host;
    }

    boolean isTransferring() {
        return transferring;
    }

    boolean isQuickAccessHome() {
        return quickAccessHome;
    }

    void setQuickAccessHome(boolean v) {
        quickAccessHome = v;
    }

    /** Sudah ada halaman termuat (bukan WebView kosong). */
    boolean hasPage() {
        return !destroyed && webView.getUrl() != null;
    }

    void beginTransfer() {
        transferring = true;
    }

    void cancelTransfer() {
        transferring = false;
    }

    /**
     * Pasang WebView ini ke penampung baru. WebView dilepas dari parent
     * lama (activity/overlay) dan dipasang ke parent baru TANPA reload,
     * tanpa onPause/pauseTimers, jadi video yang diputar lanjut terus
     * (paling jeda sesaat saat permukaan gambar berpindah).
     */
    void attachTo(ViewGroup parent, Host newHost) {
        ViewGroup old = (ViewGroup) webView.getParent();
        if (old != null && old != parent) old.removeView(webView);
        host = newHost;
        transferring = false;
        if (webView.getParent() == null) {
            parent.addView(webView, 0);
        }
        webView.setVisibility(View.VISIBLE);
        // Pastikan timer/media jalan lagi bila sebelumnya sempat
        // di-pause oleh activity yang ke background.
        webView.resumeTimers();
        webView.onResume();
    }

    /** Lepas dari penampung ini (untuk dipindah); WebView tetap hidup. */
    void detachFrom(Host oldHost) {
        if (host == oldHost) host = null;
        ViewGroup parent = (ViewGroup) webView.getParent();
        if (parent != null) parent.removeView(webView);
    }

    /** Pengaturan terbaru (fingerprint/blokir iklan) tanpa reload. */
    void updateSettings(CloneStore.Settings s) {
        if (s == null) return;
        settings = s;
        injectScript = Fingerprint.injectionScript(s, clone);
        WebSettings ws = webView.getSettings();
        if (s.uaPreset > 0 && s.uaPreset < Fingerprint.UA_VALUES.length
                && Fingerprint.UA_VALUES[s.uaPreset] != null) {
            ws.setUserAgentString(Fingerprint.UA_VALUES[s.uaPreset]);
        } else if (defaultUserAgent != null) {
            ws.setUserAgentString(defaultUserAgent);
        }
        // UA baru berlaku pada pemuatan halaman berikutnya; halaman
        // yang sedang tampil tidak dimuat ulang hanya demi ini.
    }

    /**
     * Hancurkan WebView sungguhan: jendela ngambang ditutup ✕, atau
     * activity clone selesai normal (kembali ke daftar). Tidak pernah
     * dipanggil saat pemindahan antar-penampung.
     */
    void destroy() {
        if (destroyed) return;
        destroyed = true;
        REGISTRY.remove(clone);
        host = null;
        transferring = false;
        try {
            String cur = webView.getUrl();
            if (cur != null && (cur.startsWith("http://")
                    || cur.startsWith("https://"))
                    && !cur.startsWith("https://jettclone.local")) {
                CloneStore.writeLastUrl(appContext, clone, cur);
            }
        } catch (Exception ignored) {}
        if (settings != null && settings.autoClearCache) {
            try { webView.clearCache(true); } catch (Exception ignored) {}
        }
        ViewGroup parent = (ViewGroup) webView.getParent();
        if (parent != null) parent.removeView(webView);
        webView.stopLoading();
        webView.setWebChromeClient(null);
        webView.setWebViewClient(null);
        webView.setDownloadListener(null);
        webView.destroy();
        CookieManager.getInstance().flush();
    }

    @SuppressLint("SetJavaScriptEnabled")
    private void setupWebView() {
        WebSettings s = webView.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        s.setSupportZoom(true);
        s.setBuiltInZoomControls(true);
        s.setDisplayZoomControls(false);
        s.setMediaPlaybackRequiresUserGesture(true);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        // Pengerasan keamanan v2.1.1 tetap berlaku di kedua penampung:
        // HTTPS wajib (manifest + network_security_config), konten
        // campuran ditolak, Safe Browsing aktif, WebView tidak boleh
        // membaca berkas lokal/content provider, geolokasi mati, dan
        // aplikasi tidak menyimpan password/formulir.
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            s.setSafeBrowsingEnabled(true);
        }
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setAllowFileAccessFromFileURLs(false);
        s.setAllowUniversalAccessFromFileURLs(false);
        s.setGeolocationEnabled(false);
        s.setSavePassword(false);
        s.setSaveFormData(false);
        defaultUserAgent = s.getUserAgentString() + " JettClone/2.1.2";
        if (settings.uaPreset > 0
                && settings.uaPreset < Fingerprint.UA_VALUES.length
                && Fingerprint.UA_VALUES[settings.uaPreset] != null) {
            s.setUserAgentString(Fingerprint.UA_VALUES[settings.uaPreset]);
        } else {
            s.setUserAgentString(defaultUserAgent);
        }
        try { s.setOffscreenPreRaster(true); } catch (Exception ignored) {}
        webView.setOverScrollMode(View.OVER_SCROLL_NEVER);
        webView.setScrollbarFadingEnabled(true);

        CookieManager cookies = CookieManager.getInstance();
        cookies.setAcceptCookie(true);
        cookies.setAcceptThirdPartyCookies(webView, true);

        injectScript = Fingerprint.injectionScript(settings, clone);
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view,
                                                    WebResourceRequest request) {
                Uri uri = request.getUrl();
                String scheme = uri.getScheme();
                if (scheme == null) return false;
                if (scheme.equals("http")) {
                    // HTTPS wajib: tautan http:// di-upgrade.
                    quickAccessHome = false;
                    if (host != null) host.onWebNavigation();
                    view.loadUrl(BaseCloneActivity.upgradeHttps(uri.toString()));
                    return true;
                }
                if (scheme.equals("https")
                        || scheme.equals("about") || scheme.equals("data")
                        || scheme.equals("blob")) {
                    if (!uri.toString().startsWith("https://jettclone.local")) {
                        quickAccessHome = false;
                    }
                    if (host != null) host.onWebNavigation();
                    return false;
                }
                try {
                    Intent intent;
                    if (scheme.equals("intent")) {
                        intent = Intent.parseUri(uri.toString(),
                                Intent.URI_INTENT_SCHEME);
                    } else {
                        intent = new Intent(Intent.ACTION_VIEW, uri);
                    }
                    if (host != null) host.openExternal(intent);
                } catch (Exception e) {
                    if (host != null) {
                        host.toast("Tidak ada aplikasi untuk membuka tautan ini");
                    }
                }
                return true;
            }

            @Override
            public WebResourceResponse shouldInterceptRequest(
                    WebView view, WebResourceRequest request) {
                if (settings.adBlock && request.getUrl() != null
                        && Fingerprint.isAdDomain(request.getUrl().getHost())) {
                    return new WebResourceResponse("text/plain", "utf-8",
                            new ByteArrayInputStream(new byte[0]));
                }
                return super.shouldInterceptRequest(view, request);
            }

            @Override
            public void onPageStarted(WebView view, String url,
                                      android.graphics.Bitmap favicon) {
                super.onPageStarted(view, url, favicon);
                if (url != null && !url.startsWith("https://jettclone.local")) {
                    quickAccessHome = false;
                }
                view.evaluateJavascript(injectScript, null);
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                view.evaluateJavascript(injectScript, null);
                if (url != null && (url.startsWith("http://")
                        || url.startsWith("https://"))
                        && !url.startsWith("https://jettclone.local")) {
                    CloneStore.writeLastUrl(appContext, clone, url);
                }
                if (host != null) host.onPageFinished(url);
                CookieManager.getInstance().flush();
            }

            @Override
            public void onReceivedError(WebView view,
                                        WebResourceRequest request,
                                        WebResourceError error) {
                super.onReceivedError(view, request, error);
                if (request.isForMainFrame() && host != null) {
                    host.onProgress(100);
                    if (error.getDescription() != null
                            && error.getDescription().toString()
                            .contains("CLEARTEXT")) {
                        host.toast("Situs ini hanya menyediakan HTTP tidak "
                                + "terenkripsi. Demi keamanan JettClone "
                                + "hanya membuka HTTPS, jadi situs ini "
                                + "tidak dibuka.");
                    } else if (error.getErrorCode()
                            == WebViewClient.ERROR_FAILED_SSL_HANDSHAKE
                            || error.getErrorCode()
                            == WebViewClient.ERROR_BAD_URL) {
                        host.toast("Koneksi aman (HTTPS) ke situs ini gagal. "
                                + "Situs mungkin hanya mendukung HTTP "
                                + "tidak terenkripsi, yang tidak dibuka "
                                + "JettClone demi keamanan.");
                    } else {
                        host.toast("Gagal memuat halaman. Cek koneksi lalu "
                                + "Muat ulang.");
                    }
                }
            }

            @Override
            public void onReceivedSslError(WebView view,
                                           SslErrorHandler handler,
                                           SslError error) {
                // Sertifikat tidak valid = batalkan selalu.
                handler.cancel();
                if (host != null) {
                    host.toast("Sertifikat keamanan situs ini tidak valid, "
                            + "halaman dibatalkan demi keamanan.");
                }
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                if (host != null) host.onProgress(newProgress);
            }

            @Override
            public void onReceivedTitle(WebView view, String title) {
                if (host != null && title != null) host.onTitle(title);
            }

            @Override
            public boolean onShowFileChooser(WebView view,
                                             ValueCallback<Uri[]> callback,
                                             FileChooserParams params) {
                if (host != null && host.showFileChooser(callback, params)) {
                    return true;
                }
                if (callback != null) callback.onReceiveValue(null);
                return true;
            }

            // Dialog JS diteruskan ke host: activity memakai dialog
            // biasa, jendela ngambang memakai window overlay.
            @Override
            public boolean onJsAlert(WebView view, String url, String message,
                                     JsResult result) {
                if (host != null) host.showJsDialog(message, null, result, null);
                else result.confirm();
                return true;
            }

            @Override
            public boolean onJsConfirm(WebView view, String url, String message,
                                       JsResult result) {
                if (host != null) host.showJsDialog(message, null, result, result);
                else result.cancel();
                return true;
            }

            @Override
            public boolean onJsPrompt(WebView view, String url, String message,
                                      String defaultValue, JsPromptResult result) {
                if (host != null) {
                    host.showJsDialog(message, defaultValue, result, result);
                } else {
                    result.cancel();
                }
                return true;
            }

            @Override
            public boolean onJsBeforeUnload(WebView view, String url,
                                            String message, JsResult result) {
                result.confirm();
                return true;
            }

            @Override
            public void onPermissionRequest(PermissionRequest request) {
                // Kamera/mikrofon/lokasi tidak pernah diberikan.
                request.deny();
            }
        });

        webView.setDownloadListener(new DownloadListener() {
            @Override
            public void onDownloadStart(String url, String userAgent,
                                        String contentDisposition,
                                        String mimeType, long contentLength) {
                if (host != null) {
                    host.openExternal(new Intent(Intent.ACTION_VIEW,
                            Uri.parse(url)));
                }
            }
        });
    }
}
