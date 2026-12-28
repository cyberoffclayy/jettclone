package io.github.cyberoffclayy.jettclone;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.net.http.SslError;
import android.webkit.CookieManager;
import android.webkit.DownloadListener;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.SslErrorHandler;
import android.webkit.WebSettings;
import android.webkit.WebStorage;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * Layar browser satu clone (v2). Tiap subclass berjalan di prosesnya
 * sendiri dengan direktori data WebView sendiri (lihat JettCloneApp).
 *
 * Perbaikan keluhan v1:
 * - Tombol kembali ke daftar clone SELALU terlihat (panah header +
 *   tombol Daftar di toolbar bawah).
 * - Ripple/efek tekan di semua tombol.
 * - WebView hardware layer + offscreenPreRaster, tanpa preload clone lain.
 * - Beranda clone native dengan logo situs yang ditanam lokal.
 */
public abstract class BaseCloneActivity extends Activity {

    protected abstract int cloneIndex();

    private static final int REQ_FILE_CHOOSER = 1001;
    private static final int REQ_EXPORT = 1002;
    private static final int REQ_IMPORT = 1003;

    private WebView webView;
    private EditText addressBar;
    private TextView titleView;
    private ProgressBar progress;
    private FrameLayout container;
    private View homeView;
    private ValueCallback<Uri[]> fileCallback;
    private CloneStore.Settings settings;
    private String pendingMode;
    private boolean showingHome = true;
    private boolean unlocked = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        settings = CloneStore.readSettings(this, cloneIndex());
        pendingMode = getIntent() != null ? getIntent().getStringExtra("mode") : null;
        buildUi();
        if (settings.pinHash != null && !settings.pinHash.isEmpty()) {
            askPin();
        } else {
            unlocked = true;
            startBrowser();
        }
    }

    private void buildUi() {
        LinearLayout root = Ui.col(this);
        root.setGravity(Gravity.TOP | Gravity.START);
        root.setBackground(Ui.bgGradient());

        // Header: panah kembali (selalu terlihat) + logo + nama + menu
        LinearLayout header = Ui.row(this);
        header.setPadding(Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 4));
        Button back = new Button(this);
        back.setText("‹");
        back.setTextSize(30);
        back.setTextColor(Ui.TEXT);
        back.setBackgroundColor(Color.TRANSPARENT);
        back.setPadding(Ui.dp(this, 12), 0, Ui.dp(this, 8), 0);
        Ui.ripple(back, this, 999);
        back.setContentDescription("Kembali ke daftar clone");
        back.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { goToCloneList(); }
        });
        back.setMinWidth(0);
        back.setMinimumWidth(0);
        back.setMinHeight(0);
        header.addView(back, Ui.wrapWrap());
        LogoView mark = new LogoView(this, LogoView.JETT);
        header.addView(mark, Ui.lp(Ui.dp(this, 34), Ui.dp(this, 34)));
        LinearLayout titles = Ui.col(this);
        titles.setPadding(Ui.dp(this, 8), 0, 0, 0);
        titleView = Ui.text(this, CloneStore.readName(this, cloneIndex()), 17, Ui.TEXT, true);
        titleView.setSingleLine(true);
        titles.addView(titleView, Ui.matchWrap());
        titles.addView(Ui.text(this, "sesi terpisah • IP: Direct", 11, Ui.MUTED, false),
                Ui.matchWrap());
        header.addView(titles, Ui.weight(1f));
        Button menu = Ui.pill(this, "Menu", false);
        menu.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showMenu(); }
        });
        header.addView(menu, Ui.wrapWrap());
        root.addView(header, Ui.matchWrap());

        // Address bar pil
        LinearLayout addressRow = Ui.row(this);
        addressRow.setPadding(Ui.dp(this, 14), Ui.dp(this, 8), Ui.dp(this, 14), Ui.dp(this, 10));
        addressBar = new EditText(this);
        addressBar.setHint("Cari atau ketik alamat");
        addressBar.setHintTextColor(Ui.MUTED);
        addressBar.setTextColor(Ui.TEXT);
        addressBar.setTextSize(14);
        addressBar.setSingleLine(true);
        addressBar.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_VARIATION_URI);
        addressBar.setImeOptions(EditorInfo.IME_ACTION_GO);
        addressBar.setBackground(Ui.strokePill(this));
        addressBar.setPadding(Ui.dp(this, 18), Ui.dp(this, 12), Ui.dp(this, 18), Ui.dp(this, 12));
        addressBar.setSelectAllOnFocus(true);
        addressBar.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
                if (actionId == EditorInfo.IME_ACTION_GO
                        || actionId == EditorInfo.IME_ACTION_DONE) {
                    goFromAddressBar();
                    return true;
                }
                return false;
            }
        });
        addressRow.addView(addressBar, Ui.weight(1f));
        Button go = Ui.pill(this, "Buka", true);
        LinearLayout.LayoutParams goLp = Ui.lp(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        goLp.leftMargin = Ui.dp(this, 8);
        go.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { goFromAddressBar(); }
        });
        addressRow.addView(go, goLp);
        root.addView(addressRow, Ui.matchWrap());

        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);
        progress.setVisibility(View.GONE);
        root.addView(progress, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 3)));

        container = new FrameLayout(this);
        root.addView(container, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        // Toolbar bawah: Daftar selalu terlihat
        LinearLayout toolbar = Ui.row(this);
        toolbar.setBackground(Ui.rounded(0xF20E201D, 22, this));
        toolbar.setPadding(Ui.dp(this, 8), Ui.dp(this, 6), Ui.dp(this, 8), Ui.dp(this, 8));
        LinearLayout.LayoutParams tbLp = Ui.lp(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tbLp.setMargins(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 12));
        toolbar.addView(toolButton("‹\nKembali", false, new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (webView != null && webView.canGoBack()) webView.goBack();
                else goToCloneList();
            }
        }), Ui.weight(1f));
        toolbar.addView(toolButton("›\nMaju", false, new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (webView != null && webView.canGoForward()) webView.goForward();
            }
        }), Ui.weight(1f));
        toolbar.addView(toolButton("↻\nMuat ulang", false, new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (webView != null && !showingHome) webView.reload();
            }
        }), Ui.weight(1f));
        toolbar.addView(toolButton("⌂\nBeranda", false, new View.OnClickListener() {
            @Override public void onClick(View v) { showHome(); }
        }), Ui.weight(1f));
        toolbar.addView(toolButton("▦\nDaftar", true, new View.OnClickListener() {
            @Override public void onClick(View v) { goToCloneList(); }
        }), Ui.weight(1f));
        root.addView(toolbar, tbLp);
        // Saat keyboard tampil toolbar disembunyikan agar tidak naik
        // ke atas keyboard dan menutupi tombol halaman web
        // (mis. "Berikutnya" di login Google). Header + address bar
        // tetap terlihat; toolbar muncul lagi saat keyboard turun.
        Ui.hideBarWhenKeyboard(root, toolbar);

        setContentView(root, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));
    }

    private Button toolButton(String label, boolean primary, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextSize(11);
        b.setAllCaps(false);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextColor(primary ? 0xFF03211C : Ui.MUTED);
        b.setBackground(primary ? Ui.rounded(Ui.ACCENT, 16, this)
                : Ui.rounded(Color.TRANSPARENT, 16, this));
        b.setPadding(Ui.dp(this, 4), Ui.dp(this, 6), Ui.dp(this, 4), Ui.dp(this, 6));
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        Ui.ripple(b, this, 16);
        b.setOnClickListener(l);
        return b;
    }

    private void goToCloneList() {
        Intent i = new Intent(this, MainActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        startActivity(i);
        overridePendingTransition(R.anim.jett_enter_back, R.anim.jett_exit_back);
        finish();
    }

    // ---------------- PIN ----------------

    private void askPin() {
        final EditText input = new EditText(this);
        input.setHint("PIN Clone " + cloneIndex());
        input.setInputType(InputType.TYPE_CLASS_NUMBER
                | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        input.setTextColor(Ui.TEXT);
        input.setHintTextColor(Ui.MUTED);
        input.setGravity(Gravity.CENTER);
        input.setTextSize(20);
        new AlertDialog.Builder(this)
                .setTitle("Clone Terkunci")
                .setMessage("Masukkan PIN untuk membuka "
                        + CloneStore.readName(this, cloneIndex()))
                .setView(input)
                .setCancelable(false)
                .setPositiveButton("Buka", (d, w) -> {
                    String pin = input.getText().toString().trim();
                    if (CloneStore.hashPin(cloneIndex(), pin).equals(settings.pinHash)) {
                        unlocked = true;
                        startBrowser();
                    } else {
                        Toast.makeText(this, "PIN salah", Toast.LENGTH_SHORT).show();
                        askPin();
                    }
                })
                .setNegativeButton("Kembali", (d, w) -> goToCloneList())
                .show();
    }

    // ---------------- Browser ----------------

    private void startBrowser() {
        // Beranda native dulu; WebView dibuat malas (lazy) saat pertama
        // dibutuhkan agar transisi membuka clone tidak tersendat
        // inisialisasi WebView di UI thread.
        homeView = buildHomeView();
        container.addView(homeView);

        String last = CloneStore.readLastUrl(this, cloneIndex());
        if (pendingMode == null && last != null
                && (last.startsWith("http://") || last.startsWith("https://"))) {
            showingHome = false;
            homeView.setVisibility(View.GONE);
            ensureWebView().loadUrl(upgradeHttps(last));
        } else {
            showHome();
        }
        handlePendingMode();
    }

    @SuppressLint("SetJavaScriptEnabled")
    private WebView ensureWebView() {
        if (webView == null) {
            webView = new WebView(this);
            webView.setLayoutParams(new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT));
            webView.setLayerType(View.LAYER_TYPE_HARDWARE, null);
            setupWebView();
            container.addView(webView, 0);
        }
        return webView;
    }

    private void handlePendingMode() {
        if (pendingMode == null) return;
        String mode = pendingMode;
        pendingMode = null;
        if ("export".equals(mode)) exportCookies();
        else if ("import".equals(mode)) importCookies();
        else if ("reset".equals(mode)) confirmClearData();
        else if ("viewcookie".equals(mode)) viewCookies();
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
        // Pengerasan keamanan v2.1.1: HTTPS wajib (lihat manifest +
        // network_security_config), konten campuran ditolak, Safe
        // Browsing aktif, WebView tidak boleh membaca berkas lokal
        // atau content provider, geolokasi mati, dan aplikasi tidak
        // menyimpan password/formulir (sesi cukup lewat cookie clone).
        // Unggah berkas tetap jalan: pemilih berkas memakai intent
        // eksternal, bukan akses berkas dari WebView.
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
        if (settings.uaPreset > 0
                && settings.uaPreset < Fingerprint.UA_VALUES.length
                && Fingerprint.UA_VALUES[settings.uaPreset] != null) {
            s.setUserAgentString(Fingerprint.UA_VALUES[settings.uaPreset]);
        } else {
            s.setUserAgentString(s.getUserAgentString() + " JettClone/2.1.1");
        }
        try { s.setOffscreenPreRaster(true); } catch (Exception ignored) {}
        webView.setOverScrollMode(View.OVER_SCROLL_NEVER);
        webView.setScrollbarFadingEnabled(true);

        CookieManager cookies = CookieManager.getInstance();
        cookies.setAcceptCookie(true);
        cookies.setAcceptThirdPartyCookies(webView, true);

        final String inject = Fingerprint.injectionScript(settings, cloneIndex());
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                String scheme = uri.getScheme();
                if (scheme == null) return false;
                if (scheme.equals("http")) {
                    // HTTPS wajib: tautan http:// di-upgrade, bukan
                    // dibuka polos. Situs HTTP-only akan gagal dengan
                    // pesan jelas di onReceivedError.
                    showingHome = false;
                    if (homeView != null) homeView.setVisibility(View.GONE);
                    view.loadUrl(upgradeHttps(uri.toString()));
                    return true;
                }
                if (scheme.equals("https")
                        || scheme.equals("about") || scheme.equals("data")
                        || scheme.equals("blob")) {
                    showingHome = false;
                    if (homeView != null) homeView.setVisibility(View.GONE);
                    return false;
                }
                try {
                    Intent intent;
                    if (scheme.equals("intent")) {
                        intent = Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME);
                    } else {
                        intent = new Intent(Intent.ACTION_VIEW, uri);
                    }
                    startActivity(intent);
                } catch (Exception e) {
                    toast("Tidak ada aplikasi untuk membuka tautan ini");
                }
                return true;
            }

            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view,
                                                              WebResourceRequest request) {
                if (settings.adBlock && request.getUrl() != null
                        && Fingerprint.isAdDomain(request.getUrl().getHost())) {
                    return new WebResourceResponse("text/plain", "utf-8",
                            new ByteArrayInputStream(new byte[0]));
                }
                return super.shouldInterceptRequest(view, request);
            }

            @Override
            public void onPageStarted(WebView view, String url, android.graphics.Bitmap favicon) {
                super.onPageStarted(view, url, favicon);
                view.evaluateJavascript(inject, null);
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                view.evaluateJavascript(inject, null);
                progress.setVisibility(View.GONE);
                if (!showingHome && url != null
                        && (url.startsWith("http://") || url.startsWith("https://"))) {
                    addressBar.setText(url);
                    CloneStore.writeLastUrl(BaseCloneActivity.this, cloneIndex(), url);
                }
                CookieManager.getInstance().flush();
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request,
                                        WebResourceError error) {
                super.onReceivedError(view, request, error);
                if (request.isForMainFrame()) {
                    progress.setVisibility(View.GONE);
                    if (error.getDescription() != null
                            && error.getDescription().toString()
                            .contains("CLEARTEXT")) {
                        toast("Situs ini hanya menyediakan HTTP tidak "
                                + "terenkripsi. Demi keamanan JettClone "
                                + "hanya membuka HTTPS, jadi situs ini "
                                + "tidak dibuka.");
                    } else if (error.getErrorCode()
                            == WebViewClient.ERROR_FAILED_SSL_HANDSHAKE
                            || error.getErrorCode()
                            == WebViewClient.ERROR_BAD_URL) {
                        toast("Koneksi aman (HTTPS) ke situs ini gagal. "
                                + "Situs mungkin hanya mendukung HTTP "
                                + "tidak terenkripsi, yang tidak dibuka "
                                + "JettClone demi keamanan.");
                    } else {
                        toast("Gagal memuat halaman. Cek koneksi lalu "
                                + "Muat ulang.");
                    }
                }
            }
            @Override
            public void onReceivedSslError(WebView view,
                                           SslErrorHandler handler,
                                           SslError error) {
                // Sertifikat tidak valid = batalkan selalu, tidak
                // pernah proceed. Ini yang melindungi login dari
                // penyadapan di jaringan.
                handler.cancel();
                toast("Sertifikat keamanan situs ini tidak valid, "
                        + "halaman dibatalkan demi keamanan.");
            }

        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                progress.setProgress(newProgress);
                progress.setVisibility(newProgress >= 100 ? View.GONE : View.VISIBLE);
            }

            @Override
            public void onReceivedTitle(WebView view, String title) {
                if (title != null && !title.trim().isEmpty() && !showingHome) {
                    titleView.setText(CloneStore.readName(
                            BaseCloneActivity.this, cloneIndex()) + "  ·  " + title);
                }
            }

            @Override
            public boolean onShowFileChooser(WebView view,
                                             ValueCallback<Uri[]> callback,
                                             FileChooserParams params) {
                if (fileCallback != null) fileCallback.onReceiveValue(null);
                fileCallback = callback;
                try {
                    startActivityForResult(params.createIntent(), REQ_FILE_CHOOSER);
                } catch (ActivityNotFoundException e) {
                    fileCallback = null;
                    toast("Tidak ada aplikasi pemilih berkas");
                    return false;
                }
                return true;
            }
        });

        webView.setDownloadListener(new DownloadListener() {
            @Override
            public void onDownloadStart(String url, String userAgent,
                                        String contentDisposition, String mimeType,
                                        long contentLength) {
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
                } catch (Exception e) {
                    toast("Unduhan tidak bisa dibuka");
                }
            }
        });
    }

    // ---------------- Beranda clone (native, logo lokal) ----------------

    private View buildHomeView() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackground(Ui.bgGradient());
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        scroll.setScrollbarFadingEnabled(true);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setNestedScrollingEnabled(false);
        LinearLayout page = Ui.col(this);
        page.setPadding(Ui.dp(this, 20), Ui.dp(this, 18), Ui.dp(this, 20), Ui.dp(this, 20));
        scroll.addView(page, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT));
        scroll.setLayoutParams(new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));

        LinearLayout head = Ui.row(this);
        LogoView mark = new LogoView(this, LogoView.JETT);
        head.addView(mark, Ui.lp(Ui.dp(this, 44), Ui.dp(this, 44)));
        LinearLayout texts = Ui.col(this);
        texts.setPadding(Ui.dp(this, 12), 0, 0, 0);
        texts.addView(Ui.text(this, CloneStore.readName(this, cloneIndex()),
                22, Ui.TEXT, true), Ui.matchWrap());
        texts.addView(Ui.text(this, "Cookie & sesi clone ini terpisah penuh",
                12, Ui.MUTED, false), Ui.matchWrap());
        head.addView(texts, Ui.weight(1f));
        page.addView(head, Ui.matchWrap());

        TextView label = Ui.text(this, "AKSES CEPAT", 11, Ui.MUTED, true);
        label.setPadding(0, Ui.dp(this, 24), 0, Ui.dp(this, 12));
        page.addView(label, Ui.matchWrap());

        String[] names = {"Google", "YouTube", "Facebook", "Instagram",
                "WhatsApp", "X", "TikTok", "Telegram"};
        String[] urls = {"https://www.google.com", "https://www.youtube.com",
                "https://www.facebook.com", "https://www.instagram.com",
                "https://web.whatsapp.com", "https://x.com",
                "https://www.tiktok.com", "https://web.telegram.org"};
        int[] kinds = {LogoView.GOOGLE, LogoView.YOUTUBE, LogoView.FACEBOOK,
                LogoView.INSTAGRAM, LogoView.WHATSAPP, LogoView.X,
                LogoView.TIKTOK, LogoView.TELEGRAM};

        GridLayout grid = new GridLayout(this);
        grid.setColumnCount(4);
        for (int i = 0; i < names.length; i++) {
            final String url = urls[i];
            LinearLayout item = Ui.col(this);
            item.setGravity(Gravity.CENTER_HORIZONTAL);
            item.setPadding(Ui.dp(this, 4), Ui.dp(this, 10), Ui.dp(this, 4), Ui.dp(this, 10));
            Ui.ripple(item, this, 18);
            FrameLayout tile = new FrameLayout(this);
            tile.setBackground(Ui.rounded(
                    (kinds[i] == LogoView.X || kinds[i] == LogoView.TIKTOK)
                            ? 0xFF16181D : Color.WHITE, 999, this));
            LogoView logo = new LogoView(this, kinds[i]);
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                    Ui.dp(this, 47), Ui.dp(this, 47), Gravity.CENTER);
            tile.addView(logo, lp);
            item.addView(tile, Ui.lp(Ui.dp(this, 58), Ui.dp(this, 58)));
            TextView name = Ui.text(this, names[i], 11, Ui.TEXT, false);
            name.setGravity(Gravity.CENTER);
            name.setPadding(0, Ui.dp(this, 6), 0, 0);
            item.addView(name, Ui.wrapWrap());
            item.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { loadUrl(url); }
            });
            GridLayout.LayoutParams gp = new GridLayout.LayoutParams();
            gp.width = 0;
            gp.height = GridLayout.LayoutParams.WRAP_CONTENT;
            gp.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
            grid.addView(item, gp);
        }
        page.addView(grid, Ui.matchWrap());

        LinearLayout bubble = Ui.col(this);
        bubble.setBackground(Ui.rounded(0xFF005C4B, 16, this));
        bubble.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 14));
        LinearLayout.LayoutParams bp = Ui.lp(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        bp.topMargin = Ui.dp(this, 22);
        bp.leftMargin = Ui.dp(this, 36);
        TextView msg = Ui.text(this,
                "Login di clone ini aman. Cookie dan sesinya tidak terlihat "
                        + "oleh clone lain.", 13, 0xFFE7FFDB, false);
        msg.setLineSpacing(0, 1.3f);
        bubble.addView(msg, Ui.matchWrap());
        TextView tick = Ui.text(this, "✓✓", 11, 0xFF8FD8C3, false);
        tick.setGravity(Gravity.END);
        bubble.addView(tick, Ui.matchWrap());
        page.addView(bubble, bp);

        TextView hint = Ui.text(this,
                "Ketik alamat lain di kolom atas, atau buka Menu > Tes cookie "
                        + "untuk membuktikan data tiap clone terpisah.",
                12, Ui.MUTED, false);
        hint.setPadding(0, Ui.dp(this, 18), 0, 0);
        hint.setLineSpacing(0, 1.3f);
        page.addView(hint, Ui.matchWrap());
        return scroll;
    }

    private void showHome() {
        showingHome = true;
        titleView.setText(CloneStore.readName(this, cloneIndex()));
        addressBar.setText("");
        if (homeView != null) {
            homeView.setVisibility(View.VISIBLE);
            homeView.setAlpha(0f);
            homeView.setTranslationY(Ui.dp(this, 10));
            homeView.animate().alpha(1f).translationY(0f)
                    .setDuration(200).setInterpolator(Ui.EASE_OUT)
                    .withLayer().start();
        }
        if (webView != null) webView.stopLoading();
        progress.setVisibility(View.GONE);
    }

    private void loadUrl(String url) {
        showingHome = false;
        if (homeView != null) homeView.setVisibility(View.GONE);
        ensureWebView().loadUrl(url);
    }

    private void goFromAddressBar() {
        String input = addressBar.getText().toString().trim();
        if (input.isEmpty()) return;
        hideKeyboard();
        loadUrl(normalizeUrl(input));
    }

    /** http:// -> https:// (HTTPS wajib sejak v2.1.1). */
    static String upgradeHttps(String url) {
        if (url != null && url.regionMatches(true, 0, "http://", 0, 7)) {
            return "https://" + url.substring(7);
        }
        return url;
    }

    static String normalizeUrl(String input) {
        String s = input.trim();
        if (s.regionMatches(true, 0, "http://", 0, 7)
                || s.regionMatches(true, 0, "https://", 0, 8)) {
            return upgradeHttps(s);
        }
        boolean looksLikeDomain = !s.contains(" ") && s.contains(".")
                && !s.startsWith(".") && !s.endsWith(".");
        if (looksLikeDomain) return "https://" + s;
        try {
            return "https://www.google.com/search?q=" + URLEncoder.encode(s, "UTF-8");
        } catch (UnsupportedEncodingException e) {
            return "https://www.google.com/search?q=" + s;
        }
    }

    private void hideKeyboard() {
        try {
            InputMethodManager imm = (InputMethodManager)
                    getSystemService(INPUT_METHOD_SERVICE);
            if (imm != null) imm.hideSoftInputFromWindow(addressBar.getWindowToken(), 0);
        } catch (Exception ignored) {}
        addressBar.clearFocus();
    }

    // ---------------- Menu ----------------

    private void showMenu() {
        String[] items = {"Jendela ngambang", "Tes cookie", "Ekspor Cookie",
                "Impor Cookie (JSON)", "Reset Sesi", "Tentang isolasi clone"};
        new AlertDialog.Builder(this)
                .setTitle(CloneStore.readName(this, cloneIndex()))
                .setItems(items, (dialog, which) -> {
                    if (which == 0) openFloating();
                    else if (which == 1) loadCookieTest();
                    else if (which == 2) exportCookies();
                    else if (which == 3) importCookies();
                    else if (which == 4) confirmClearData();
                    else showAbout();
                })
                .show();
    }

    /**
     * Pindah ke jendela ngambang di atas aplikasi lain. PIN sudah
     * terverifikasi untuk membuka clone ini. Activity ditutup setelah
     * service jalan agar tidak ada dua WebView clone yang sama aktif
     * bersamaan; sesi/cookie tetap sama karena prosesnya sama.
     */
    private void openFloating() {
        String url = null;
        if (webView != null && !showingHome) {
            url = webView.getUrl();
        }
        if (url == null) url = CloneStore.readLastUrl(this, cloneIndex());
        Floating.launch(this, cloneIndex(), url, new Runnable() {
            @Override public void run() { finish(); }
        });
    }

    private void loadCookieTest() {
        showingHome = false;
        if (homeView != null) homeView.setVisibility(View.GONE);
        titleView.setText(CloneStore.readName(this, cloneIndex()) + "  ·  Tes cookie");
        addressBar.setText("");
        String name = escapeHtml(CloneStore.readName(this, cloneIndex()));
        String html = "<!doctype html><html><head><meta charset='utf-8'>"
                + "<meta name='viewport' content='width=device-width,initial-scale=1'>"
                + "<style>body{font-family:sans-serif;background:#06110f;color:#f2f7f5;"
                + "margin:0;padding:28px 22px;line-height:1.6}h1{font-size:22px}"
                + ".box{background:#122422;border:1px solid #1f4a42;border-radius:16px;"
                + "padding:16px;margin:12px 0;word-break:break-all}b{color:#2ee6c8}"
                + "p{color:#9db8b2}</style></head><body>"
                + "<h1>Tes cookie: " + name + "</h1>"
                + "<div class='box' id='out'>Menghitung...</div>"
                + "<p>Buka tes ini di clone lain: hitungannya mulai dari 1 lagi. "
                + "Tutup lalu buka lagi clone ini: hitungannya lanjut.</p>"
                + "<script>"
                + "var n=parseInt(localStorage.getItem('jettclone_visits')||'0',10)+1;"
                + "localStorage.setItem('jettclone_visits',String(n));"
                + "document.cookie='jettclone_clone=" + cloneIndex()
                + "; max-age=31536000; path=/';"
                + "document.cookie='jettclone_visits='+n+'; max-age=31536000; path=/';"
                + "document.getElementById('out').innerHTML="
                + "'Kunjungan clone ini: <b>'+n+'</b><br><br>Cookie tersimpan:<br><b>'"
                + "+document.cookie+'</b><br><br>localStorage:<br><b>jettclone_visits='"
                + "+localStorage.getItem('jettclone_visits')+'</b>';"
                + "</script></body></html>";
        ensureWebView().loadDataWithBaseURL("https://jettclone.local/", html,
                "text/html", "utf-8", null);
    }

    private static String escapeHtml(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;")
                .replace(">", "&gt;").replace("\"", "&quot;");
    }

    private void confirmClearData() {
        new AlertDialog.Builder(this)
                .setTitle("Reset sesi clone ini?")
                .setMessage("Cookie, sesi login, cache, dan riwayat "
                        + CloneStore.readName(this, cloneIndex())
                        + " akan dihapus. Data clone lain TIDAK ikut terhapus.")
                .setPositiveButton("Reset", (d, w) -> clearThisCloneData())
                .setNegativeButton("Batal", null)
                .show();
    }

    private void clearThisCloneData() {
        CookieManager cookies = CookieManager.getInstance();
        cookies.removeAllCookies(null);
        cookies.removeSessionCookies(null);
        cookies.flush();
        WebStorage.getInstance().deleteAllData();
        if (webView != null) {
            webView.clearCache(true);
            webView.clearHistory();
            webView.clearFormData();
            webView.clearSslPreferences();
        }
        CloneStore.clearLastUrl(this, cloneIndex());
        toast("Sesi clone ini direset");
        showHome();
    }

    private void showAbout() {
        new AlertDialog.Builder(this)
                .setTitle("Tentang isolasi clone")
                .setMessage("Setiap clone JettClone berjalan sebagai proses "
                        + "terpisah dengan folder data WebView sendiri. Cookie, "
                        + "localStorage, cache, dan sesi login tiap clone "
                        + "benar-benar terpisah.\n\n"
                        + "Proxy per clone menyusul di versi berikutnya.")
                .setPositiveButton("Mengerti", null)
                .show();
    }

    // ---------------- Cookie ekspor / impor / lihat ----------------

    private String cookieDomainUrl() {
        String last = CloneStore.readLastUrl(this, cloneIndex());
        if (last != null && (last.startsWith("http://") || last.startsWith("https://"))) {
            return last;
        }
        if (webView != null && webView.getUrl() != null
                && webView.getUrl().startsWith("http")) {
            return webView.getUrl();
        }
        return null;
    }

    private JSONArray collectCookies() throws Exception {
        JSONArray arr = new JSONArray();
        String url = cookieDomainUrl();
        if (url == null) return arr;
        String host = Uri.parse(url).getHost();
        String raw = CookieManager.getInstance().getCookie(url);
        if (raw == null || raw.trim().isEmpty()) return arr;
        for (String pair : raw.split(";")) {
            String p = pair.trim();
            int eq = p.indexOf('=');
            if (eq <= 0) continue;
            JSONObject o = new JSONObject();
            o.put("name", p.substring(0, eq).trim());
            o.put("value", p.substring(eq + 1).trim());
            o.put("domain", host);
            o.put("path", "/");
            arr.put(o);
        }
        return arr;
    }

    private void viewCookies() {
        try {
            JSONArray arr = collectCookies();
            String url = cookieDomainUrl();
            StringBuilder sb = new StringBuilder();
            if (url == null) {
                sb.append("Belum ada situs terakhir di clone ini.");
            } else if (arr.length() == 0) {
                sb.append("Tidak ada cookie terbaca untuk ")
                  .append(Uri.parse(url).getHost()).append(".");
            } else {
                sb.append("Domain: ").append(Uri.parse(url).getHost())
                  .append("\n").append(arr.length()).append(" cookie:\n\n");
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.getJSONObject(i);
                    String v = o.optString("value");
                    if (v.length() > 24) v = v.substring(0, 24) + "…";
                    sb.append("• ").append(o.optString("name"))
                      .append(" = ").append(v).append("\n");
                }
            }
            new AlertDialog.Builder(this)
                    .setTitle("Cookie " + CloneStore.readName(this, cloneIndex()))
                    .setMessage(sb.toString())
                    .setPositiveButton("Tutup", null)
                    .show();
        } catch (Exception e) {
            toast("Gagal membaca cookie");
        }
    }

    private void exportCookies() {
        try {
            JSONArray arr = collectCookies();
            if (arr.length() == 0) {
                toast("Belum ada cookie untuk diekspor. Buka situs dulu di clone ini.");
                return;
            }
            Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("application/json");
            i.putExtra(Intent.EXTRA_TITLE,
                    "jettclone-clone" + cloneIndex() + "-cookies.json");
            startActivityForResult(i, REQ_EXPORT);
        } catch (Exception e) {
            toast("Ekspor tidak bisa dibuka");
        }
    }

    private void importCookies() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        try {
            startActivityForResult(i, REQ_IMPORT);
        } catch (Exception e) {
            toast("Pemilih berkas tidak tersedia");
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_FILE_CHOOSER && fileCallback != null) {
            Uri[] result = null;
            if (resultCode == RESULT_OK && data != null && data.getData() != null) {
                result = new Uri[]{data.getData()};
            }
            fileCallback.onReceiveValue(result);
            fileCallback = null;
            return;
        }
        if (resultCode != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        if (requestCode == REQ_EXPORT) {
            try {
                JSONArray arr = collectCookies();
                try (OutputStream out = getContentResolver().openOutputStream(uri)) {
                    out.write(arr.toString(2).getBytes(StandardCharsets.UTF_8));
                }
                toast(arr.length() + " cookie diekspor. Simpan baik-baik, ini data sesi.");
            } catch (Exception e) {
                toast("Gagal mengekspor cookie");
            }
        } else if (requestCode == REQ_IMPORT) {
            try {
                StringBuilder sb = new StringBuilder();
                try (InputStream in = getContentResolver().openInputStream(uri)) {
                    byte[] buf = new byte[8192];
                    int n;
                    while ((n = in.read(buf)) > 0) {
                        sb.append(new String(buf, 0, n, StandardCharsets.UTF_8));
                        if (sb.length() > 2_000_000) break;
                    }
                }
                JSONArray arr = new JSONArray(sb.toString().trim());
                CookieManager cm = CookieManager.getInstance();
                int count = 0;
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.getJSONObject(i);
                    String name = o.optString("name");
                    String value = o.optString("value");
                    String domain = o.optString("domain");
                    String path = o.optString("path", "/");
                    if (name.isEmpty() || domain.isEmpty()) continue;
                    String host = domain.startsWith(".") ? domain.substring(1) : domain;
                    cm.setCookie("https://" + host,
                            name + "=" + value + "; Domain=" + domain
                                    + "; Path=" + path + "; Max-Age=31536000");
                    count++;
                }
                cm.flush();
                toast(count + " cookie diimpor ke clone ini");
                if (webView != null && !showingHome) webView.reload();
            } catch (Exception e) {
                toast("Berkas JSON cookie tidak valid");
            }
        }
    }

    private void toast(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
    }

    @Override
    public void onBackPressed() {
        if (webView != null && !showingHome && webView.canGoBack()) {
            webView.goBack();
        } else if (!showingHome) {
            showHome();
        } else {
            goToCloneList();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (webView != null) {
            webView.onPause();
            webView.pauseTimers();
        }
        CookieManager.getInstance().flush();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (webView != null) {
            webView.resumeTimers();
            webView.onResume();
        }
    }

    @Override
    protected void onDestroy() {
        if (fileCallback != null) {
            fileCallback.onReceiveValue(null);
            fileCallback = null;
        }
        if (webView != null) {
            if (settings != null && settings.autoClearCache) {
                try { webView.clearCache(true); } catch (Exception ignored) {}
            }
            ViewGroup parent = (ViewGroup) webView.getParent();
            if (parent != null) parent.removeView(webView);
            webView.stopLoading();
            webView.setWebChromeClient(null);
            webView.setWebViewClient(null);
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }
}
