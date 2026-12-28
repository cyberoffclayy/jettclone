package io.github.cyberoffclayy.jettclone;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.webkit.CookieManager;
import android.webkit.DownloadListener;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebStorage;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;

/**
 * Layar browser untuk satu clone. Tiap subclass berjalan di prosesnya
 * sendiri dengan direktori data WebView sendiri (lihat JettCloneApp),
 * jadi cookie/sesi clone ini tidak bercampur dengan clone lain.
 *
 * Ringan: satu WebView saja, dibuat saat clone dibuka, dihancurkan
 * bersih di onDestroy. Tidak ada preload clone lain.
 */
public abstract class BaseCloneActivity extends Activity {

    protected abstract int cloneIndex();

    private static final String HOME_BASE = "https://jettclone.local/";
    private static final int REQ_FILE_CHOOSER = 1001;

    private WebView webView;
    private EditText addressBar;
    private TextView titleView;
    private ProgressBar progress;
    private ValueCallback<Uri[]> fileCallback;
    private boolean showingLocalPage;

    private int dp(float v) {
        return (int) TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        final int clone = cloneIndex();

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(MainActivity.BG);

        // --- Baris judul + menu ---
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(14), dp(10), dp(8), dp(2));

        titleView = new TextView(this);
        titleView.setText(CloneStore.readName(this, clone));
        titleView.setTextColor(MainActivity.TEXT);
        titleView.setTextSize(17);
        titleView.setTypeface(Typeface.DEFAULT_BOLD);
        titleView.setSingleLine(true);
        header.addView(titleView, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        Button menuBtn = smallButton("Menu");
        menuBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showMenu();
            }
        });
        header.addView(menuBtn);
        root.addView(header);

        // --- Address bar ---
        LinearLayout addressRow = new LinearLayout(this);
        addressRow.setOrientation(LinearLayout.HORIZONTAL);
        addressRow.setGravity(Gravity.CENTER_VERTICAL);
        addressRow.setPadding(dp(12), dp(4), dp(12), dp(8));

        addressBar = new EditText(this);
        addressBar.setHint("Ketik alamat atau pencarian");
        addressBar.setHintTextColor(MainActivity.MUTED);
        addressBar.setTextColor(MainActivity.TEXT);
        addressBar.setSingleLine(true);
        addressBar.setTextSize(15);
        addressBar.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_VARIATION_URI);
        addressBar.setImeOptions(EditorInfo.IME_ACTION_GO);
        GradientDrawable addrBg = new GradientDrawable();
        addrBg.setColor(MainActivity.CARD);
        addrBg.setCornerRadius(dp(12));
        addressBar.setBackground(addrBg);
        addressBar.setPadding(dp(14), dp(10), dp(14), dp(10));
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
        addressRow.addView(addressBar, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        Button goBtn = smallButton("Buka");
        goBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                goFromAddressBar();
            }
        });
        LinearLayout.LayoutParams goLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        goLp.leftMargin = dp(8);
        addressRow.addView(goBtn, goLp);
        root.addView(addressRow);

        // --- Progress ---
        progress = new ProgressBar(this, null,
                android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);
        progress.setVisibility(View.GONE);
        root.addView(progress, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(3)));

        // --- WebView (satu-satunya, dibuat sekarang saat clone dibuka) ---
        webView = new WebView(this);
        webView.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        setupWebView();
        root.addView(webView);

        // --- Toolbar bawah ---
        LinearLayout toolbar = new LinearLayout(this);
        toolbar.setOrientation(LinearLayout.HORIZONTAL);
        toolbar.setBackgroundColor(0xFF161D25);
        toolbar.setPadding(dp(6), dp(6), dp(6), dp(6));
        toolbar.addView(toolButton("Kembali", new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (webView.canGoBack()) webView.goBack();
            }
        }));
        toolbar.addView(toolButton("Maju", new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (webView.canGoForward()) webView.goForward();
            }
        }));
        toolbar.addView(toolButton("Muat ulang", new View.OnClickListener() {
            @Override public void onClick(View v) {
                webView.reload();
            }
        }));
        toolbar.addView(toolButton("Beranda", new View.OnClickListener() {
            @Override public void onClick(View v) {
                loadHome();
            }
        }));
        root.addView(toolbar);

        setContentView(root);

        // Buka URL terakhir clone ini, atau beranda kalau belum ada.
        String last = CloneStore.readLastUrl(this, clone);
        if (last != null && (last.startsWith("http://") || last.startsWith("https://"))) {
            showingLocalPage = false;
            webView.loadUrl(last);
        } else {
            loadHome();
        }
    }

    private Button smallButton(String text) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextColor(MainActivity.ACCENT);
        b.setTextSize(14);
        b.setBackgroundColor(0x00000000);
        b.setPadding(dp(10), dp(6), dp(10), dp(6));
        return b;
    }

    private Button toolButton(String text, View.OnClickListener listener) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextColor(MainActivity.TEXT);
        b.setTextSize(13);
        b.setBackgroundColor(0x00000000);
        b.setOnClickListener(listener);
        b.setLayoutParams(new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        return b;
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
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);
        s.setUserAgentString(s.getUserAgentString() + " JettClone/1.0");

        CookieManager cookies = CookieManager.getInstance();
        cookies.setAcceptCookie(true);
        cookies.setAcceptThirdPartyCookies(webView, true);

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                String scheme = uri.getScheme();
                if (scheme == null) return false;
                if (scheme.equals("http") || scheme.equals("https")
                        || scheme.equals("about") || scheme.equals("data")
                        || scheme.equals("blob")) {
                    showingLocalPage = false;
                    return false;
                }
                // Skema lain (tel:, mailto:, intent:, whatsapp:, dll):
                // serahkan ke aplikasi yang menangani, jangan crash.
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
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                progress.setVisibility(View.GONE);
                if (!showingLocalPage && url != null
                        && (url.startsWith("http://") || url.startsWith("https://"))
                        && !url.startsWith(HOME_BASE)) {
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
                    toast("Gagal memuat halaman. Cek koneksi lalu Muat ulang.");
                }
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
                if (title != null && !title.trim().isEmpty() && !showingLocalPage) {
                    titleView.setText(CloneStore.readName(BaseCloneActivity.this, cloneIndex())
                            + "  ·  " + title);
                }
            }

            @Override
            public boolean onShowFileChooser(WebView view,
                                             ValueCallback<Uri[]> callback,
                                             FileChooserParams params) {
                if (fileCallback != null) {
                    fileCallback.onReceiveValue(null);
                }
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
        }
    }

    private void goFromAddressBar() {
        String input = addressBar.getText().toString().trim();
        if (input.isEmpty()) return;
        hideKeyboard();
        showingLocalPage = false;
        webView.loadUrl(normalizeUrl(input));
    }

    static String normalizeUrl(String input) {
        String s = input.trim();
        if (s.startsWith("http://") || s.startsWith("https://")) {
            return s;
        }
        boolean looksLikeDomain = !s.contains(" ")
                && s.contains(".")
                && !s.startsWith(".")
                && !s.endsWith(".");
        if (looksLikeDomain) {
            return "https://" + s;
        }
        try {
            return "https://www.google.com/search?q="
                    + URLEncoder.encode(s, "UTF-8");
        } catch (UnsupportedEncodingException e) {
            return "https://www.google.com/search?q=" + s;
        }
    }

    private void hideKeyboard() {
        try {
            InputMethodManager imm = (InputMethodManager)
                    getSystemService(INPUT_METHOD_SERVICE);
            if (imm != null) {
                imm.hideSoftInputFromWindow(addressBar.getWindowToken(), 0);
            }
        } catch (Exception ignored) {
        }
        addressBar.clearFocus();
    }

    private void loadHome() {
        showingLocalPage = true;
        titleView.setText(CloneStore.readName(this, cloneIndex()));
        addressBar.setText("");
        String name = escapeHtml(CloneStore.readName(this, cloneIndex()));
        String html = "<!doctype html><html><head><meta charset='utf-8'>"
                + "<meta name='viewport' content='width=device-width,initial-scale=1'>"
                + "<style>body{font-family:sans-serif;background:#101418;color:#f2f5f8;"
                + "margin:0;padding:28px 22px}h1{font-size:24px;margin:0 0 6px}"
                + "p{color:#9fb0be;line-height:1.55}a{display:block;background:#1b222b;"
                + "color:#f2f5f8;text-decoration:none;padding:15px 16px;border-radius:14px;"
                + "margin:10px 0;border:1px solid #2a3542}b{color:#2ec4b6}</style></head><body>"
                + "<h1>" + name + "</h1>"
                + "<p>Clone ini punya <b>cookie dan sesi login sendiri</b>. "
                + "Login akun di sini tidak akan mengganggu clone lain.</p>"
                + "<a href='https://www.google.com'>Google</a>"
                + "<a href='https://www.youtube.com'>YouTube</a>"
                + "<a href='https://www.facebook.com'>Facebook</a>"
                + "<a href='https://www.instagram.com'>Instagram</a>"
                + "<a href='https://web.whatsapp.com'>WhatsApp Web</a>"
                + "<p>Ketik alamat lain di kolom atas, atau buka Menu &gt; Tes cookie "
                + "untuk membuktikan data tiap clone terpisah.</p>"
                + "</body></html>";
        webView.loadDataWithBaseURL(HOME_BASE, html, "text/html", "utf-8", null);
    }

    /** Halaman tes: menyetel cookie + localStorage khas clone ini. */
    private void loadCookieTest() {
        showingLocalPage = true;
        titleView.setText(CloneStore.readName(this, cloneIndex()) + "  ·  Tes cookie");
        addressBar.setText("");
        String name = escapeHtml(CloneStore.readName(this, cloneIndex()));
        String html = "<!doctype html><html><head><meta charset='utf-8'>"
                + "<meta name='viewport' content='width=device-width,initial-scale=1'>"
                + "<style>body{font-family:sans-serif;background:#101418;color:#f2f5f8;"
                + "margin:0;padding:28px 22px;line-height:1.6}h1{font-size:22px}"
                + ".box{background:#1b222b;border:1px solid #2a3542;border-radius:14px;"
                + "padding:16px;margin:12px 0;word-break:break-all}b{color:#2ec4b6}"
                + "p{color:#9fb0be}</style></head><body>"
                + "<h1>Tes cookie: " + name + "</h1>"
                + "<div class='box' id='out'>Menghitung...</div>"
                + "<p>Buka tes ini di clone lain: hitungannya mulai dari 1 lagi, "
                + "karena cookie dan localStorage tiap clone terpisah. "
                + "Tutup lalu buka lagi clone ini: hitungannya lanjut, "
                + "karena datanya tersimpan.</p>"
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
        webView.loadDataWithBaseURL(HOME_BASE, html, "text/html", "utf-8", null);
    }

    private static String escapeHtml(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;")
                .replace(">", "&gt;").replace("\"", "&quot;");
    }

    private void showMenu() {
        final String[] items = {
                "Tes cookie",
                "Ganti nama clone",
                "Hapus data clone ini",
                "Tentang isolasi clone"
        };
        new AlertDialog.Builder(this)
                .setTitle(CloneStore.readName(this, cloneIndex()))
                .setItems(items, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        if (which == 0) loadCookieTest();
                        else if (which == 1) showRenameDialog();
                        else if (which == 2) confirmClearData();
                        else showAbout();
                    }
                })
                .show();
    }

    private void showRenameDialog() {
        final EditText input = new EditText(this);
        input.setText(CloneStore.readName(this, cloneIndex()));
        input.setSelectAllOnFocus(true);
        input.setSingleLine(true);
        new AlertDialog.Builder(this)
                .setTitle("Ganti nama clone")
                .setView(input)
                .setPositiveButton("Simpan", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        String name = input.getText().toString().trim();
                        if (name.isEmpty()) name = CloneStore.defaultName(cloneIndex());
                        if (name.length() > 40) name = name.substring(0, 40);
                        CloneStore.writeName(BaseCloneActivity.this, cloneIndex(), name);
                        titleView.setText(name);
                        toast("Nama clone disimpan");
                    }
                })
                .setNegativeButton("Batal", null)
                .show();
    }

    private void confirmClearData() {
        new AlertDialog.Builder(this)
                .setTitle("Hapus data clone ini?")
                .setMessage("Cookie, sesi login, cache, dan riwayat "
                        + CloneStore.readName(this, cloneIndex())
                        + " akan dihapus. Data clone lain TIDAK ikut terhapus.")
                .setPositiveButton("Hapus", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        clearThisCloneData();
                    }
                })
                .setNegativeButton("Batal", null)
                .show();
    }

    private void clearThisCloneData() {
        // Semua panggilan ini hanya menyentuh direktori data proses clone ini.
        CookieManager cookies = CookieManager.getInstance();
        cookies.removeAllCookies(null);
        cookies.removeSessionCookies(null);
        cookies.flush();
        WebStorage.getInstance().deleteAllData();
        webView.clearCache(true);
        webView.clearHistory();
        webView.clearFormData();
        webView.clearSslPreferences();
        CloneStore.clearLastUrl(this, cloneIndex());
        toast("Data clone ini dihapus");
        loadHome();
    }

    private void showAbout() {
        new AlertDialog.Builder(this)
                .setTitle("Tentang isolasi clone")
                .setMessage("Setiap clone JettClone berjalan sebagai proses "
                        + "terpisah dengan folder data WebView sendiri. Karena itu "
                        + "cookie, localStorage, cache, dan sesi login tiap clone "
                        + "benar-benar terpisah: kamu bisa login akun berbeda di "
                        + "situs yang sama pada clone yang berbeda.\n\n"
                        + "Menghapus data satu clone tidak menyentuh clone lain.")
                .setPositiveButton("Mengerti", null)
                .show();
    }

    private void toast(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (webView != null) {
            webView.onPause();
            // pauseTimers bersifat global per proses; proses ini hanya
            // berisi clone ini, jadi clone lain tidak terpengaruh.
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
