package io.github.cyberoffclayy.jettclone;

import android.annotation.SuppressLint;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.PixelFormat;
import android.net.Uri;
import android.os.Build;
import android.view.Choreographer;
import android.os.IBinder;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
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
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import java.io.ByteArrayInputStream;

/**
 * Jendela ngambang satu clone, berjalan di proses clone-nya sendiri
 * (:cloneN, lihat AndroidManifest) sehingga cookie/sesi WebView-nya
 * persis clone biasa dan tetap terpisah dari clone lain. Karena tiap
 * clone service-nya sendiri, beberapa jendela clone berbeda bisa
 * ngambang BERSAMAAN di atas aplikasi lain.
 *
 * Isi jendela: header (geser untuk memindah, tombol bubble / layar
 * penuh / tutup), address bar mini, WebView, pegangan pojok untuk
 * mengubah ukuran. Mode bubble mengecilkan jendela jadi lingkaran
 * logo J + nomor clone; tap untuk membuka lagi.
 *
 * Foreground service dengan notifikasi kecil agar Android tidak
 * mudah membunuh jendela saat aplikasi lain dibuka.
 */
public abstract class FloatingCloneService extends Service {

    protected abstract int cloneIndex();

    static final String EXTRA_URL = "url";
    private static final String ACTION_CLOSE =
            "io.github.cyberoffclayy.jettclone.FLOAT_CLOSE";
    private static final String CHANNEL_ID = "jettclone_floating";

    private WindowManager wm;
    private FrameLayout root;
    private LinearLayout content;
    private FrameLayout bubble;
    private WindowManager.LayoutParams params;
    private WebView webView;
    private EditText addressBar;
    private ProgressBar progress;
    private CloneStore.Settings settings;
    private CloneStore.FloatGeom geom;
    private boolean bubbleMode = false;
    private boolean windowAdded = false;
    // Koalesi update jendela: MotionEvent bisa datang lebih rapat
    // dari refresh layar; updateViewLayout maksimal sekali per
    // frame vsync agar geser/resize mulus 60fps tanpa layout thrash.
    private boolean frameUpdatePending = false;
    private final Choreographer.FrameCallback frameCallback =
            new Choreographer.FrameCallback() {
                @Override
                public void doFrame(long frameTimeNanos) {
                    frameUpdatePending = false;
                    applyWindowLayout();
                }
            };

    private void applyWindowLayout() {
        if (windowAdded && root != null && params != null) {
            try { wm.updateViewLayout(root, params); }
            catch (Exception ignored) {}
        }
    }

    private void scheduleWindowLayout() {
        if (!frameUpdatePending) {
            frameUpdatePending = true;
            Choreographer.getInstance().postFrameCallback(frameCallback);
        }
    }

    /** Terapkan posisi terakhir sekarang juga (akhir geser/resize). */
    private void flushWindowLayout() {
        if (frameUpdatePending) {
            frameUpdatePending = false;
            Choreographer.getInstance()
                    .removeFrameCallback(frameCallback);
        }
        applyWindowLayout();
    }
    private boolean initialLoaded = false;

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        settings = CloneStore.readSettings(this, cloneIndex());
        geom = CloneStore.readFloatGeom(this, cloneIndex());
        startForegroundWithNotification();
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Izin tampil di atas aplikasi lain "
                    + "belum diberikan", Toast.LENGTH_LONG).show();
            stopSelf();
            return;
        }
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        buildWindow();
        try {
            wm.addView(root, params);
            windowAdded = true;
        } catch (Exception e) {
            Toast.makeText(this, "Jendela ngambang gagal ditampilkan: "
                    + e.getMessage(), Toast.LENGTH_LONG).show();
            stopSelf();
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_CLOSE.equals(intent.getAction())) {
            stopSelf();
            return START_NOT_STICKY;
        }
        String url = intent != null ? intent.getStringExtra(EXTRA_URL) : null;
        if (!initialLoaded) {
            initialLoaded = true;
            loadInitial(url);
        } else if (url != null && webView != null
                && !url.equals(webView.getUrl())) {
            webView.loadUrl(BaseCloneActivity.upgradeHttps(url));
            if (bubbleMode) setBubbleMode(false);
        }
        return START_NOT_STICKY;
    }

    @Override
    public void onDestroy() {
        persistGeom();
        if (windowAdded && wm != null && root != null) {
            try { wm.removeView(root); } catch (Exception ignored) {}
            windowAdded = false;
        }
        if (webView != null) {
            String cur = webView.getUrl();
            if (cur != null && (cur.startsWith("http://")
                    || cur.startsWith("https://"))) {
                CloneStore.writeLastUrl(this, cloneIndex(), cur);
            }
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
        CookieManager.getInstance().flush();
        super.onDestroy();
    }

    @Override
    public void onConfigurationChanged(android.content.res.Configuration cfg) {
        super.onConfigurationChanged(cfg);
        if (windowAdded && params != null) {
            clampParams();
            try { wm.updateViewLayout(root, params); } catch (Exception ignored) {}
        }
    }

    // ---------------- Foreground + notifikasi ----------------

    private void startForegroundWithNotification() {
        NotificationManager nm = (NotificationManager)
                getSystemService(NOTIFICATION_SERVICE);
        if (nm != null && nm.getNotificationChannel(CHANNEL_ID) == null) {
            NotificationChannel ch = new NotificationChannel(CHANNEL_ID,
                    "Jendela ngambang JettClone",
                    NotificationManager.IMPORTANCE_LOW);
            ch.setDescription("Menjaga jendela clone ngambang tetap hidup");
            nm.createNotificationChannel(ch);
        }
        String name = CloneStore.readName(this, cloneIndex());
        Intent openApp = new Intent(this, MainActivity.class);
        openApp.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent contentPi = PendingIntent.getActivity(this, cloneIndex(),
                openApp, PendingIntent.FLAG_UPDATE_CURRENT
                        | PendingIntent.FLAG_IMMUTABLE);
        Intent close = new Intent(this, getClass());
        close.setAction(ACTION_CLOSE);
        PendingIntent closePi = PendingIntent.getService(this, cloneIndex(),
                close, PendingIntent.FLAG_UPDATE_CURRENT
                        | PendingIntent.FLAG_IMMUTABLE);
        Notification n = new Notification.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_jett)
                .setContentTitle(name + " ngambang")
                .setContentText("Jendela clone tampil di atas aplikasi lain")
                .setContentIntent(contentPi)
                .setOngoing(true)
                .addAction(new Notification.Action.Builder(
                        android.graphics.drawable.Icon.createWithResource(
                                this, R.drawable.ic_stat_jett),
                        "Tutup", closePi).build())
                .build();
        int id = 1000 + cloneIndex();
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(id, n,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(id, n);
        }
    }

    // ---------------- Jendela ----------------

    private int screenW() {
        return getResources().getDisplayMetrics().widthPixels;
    }

    private int screenH() {
        return getResources().getDisplayMetrics().heightPixels;
    }

    private void buildWindow() {
        root = new FrameLayout(this);
        root.setBackground(Ui.cardBg(this));
        root.setClipToOutline(true);
        root.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(),
                        Ui.dp(FloatingCloneService.this, 18));
            }
        });

        content = Ui.col(this);
        root.addView(content, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));
        buildHeader();
        buildAddressRow();

        progress = new ProgressBar(this, null,
                android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);
        progress.setVisibility(View.GONE);
        content.addView(progress, Ui.lp(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 3)));

        FrameLayout webHolder = new FrameLayout(this);
        content.addView(webHolder, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        webView = new WebView(this);
        webView.setLayoutParams(new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));
        webView.setLayerType(View.LAYER_TYPE_HARDWARE, null);
        webHolder.addView(webView);
        setupWebView();

        // Pegangan ubah ukuran di pojok kanan bawah.
        TextView handle = Ui.text(this, "⤡", 18, Ui.ACCENT, true);
        handle.setGravity(Gravity.CENTER);
        handle.setPadding(Ui.dp(this, 6), Ui.dp(this, 2),
                Ui.dp(this, 8), Ui.dp(this, 4));
        handle.setContentDescription("Ubah ukuran jendela");
        FrameLayout.LayoutParams hp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.END);
        root.addView(handle, hp);
        handle.setOnTouchListener(new ResizeTouch());

        buildBubble();

        int defW = Math.min(screenW() - Ui.dp(this, 32), Ui.dp(this, 360));
        int defH = Math.min(screenH() * 3 / 5, Ui.dp(this, 540));
        int w = geom.w > 0 ? geom.w : defW;
        int h = geom.h > 0 ? geom.h : defH;
        // Posisi awal bergeser per clone agar dua jendela tidak
        // bertumpuk persis di tempat yang sama.
        int stagger = (cloneIndex() - 1) * Ui.dp(this, 28);
        int x = geom.x >= 0 ? geom.x : Ui.dp(this, 16) + stagger;
        int y = geom.y >= 0 ? geom.y : Ui.dp(this, 72) + stagger;

        params = new WindowManager.LayoutParams(
                w, h,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.TOP | Gravity.START;
        params.x = x;
        params.y = y;
        // Keyboard: jendela tetap bisa fokus (form web + address bar
        // bisa diketik) dan menyusut saat keyboard tampil.
        params.softInputMode =
                WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE;
        clampParams();
    }

    private void buildHeader() {
        LinearLayout header = Ui.row(this);
        header.setPadding(Ui.dp(this, 12), Ui.dp(this, 8),
                Ui.dp(this, 6), Ui.dp(this, 4));
        LogoView mark = new LogoView(this, LogoView.JETT);
        header.addView(mark, Ui.lp(Ui.dp(this, 26), Ui.dp(this, 26)));
        TextView title = Ui.text(this,
                CloneStore.readName(this, cloneIndex()), 15, Ui.TEXT, true);
        title.setSingleLine(true);
        title.setPadding(Ui.dp(this, 8), 0, Ui.dp(this, 4), 0);
        header.addView(title, Ui.weight(1f));
        header.addView(headerButton("—", "Kecilkan jadi bubble",
                new View.OnClickListener() {
                    @Override public void onClick(View v) { setBubbleMode(true); }
                }), Ui.wrapWrap());
        header.addView(headerButton("⛶", "Buka layar penuh",
                new View.OnClickListener() {
                    @Override public void onClick(View v) { expandFull(); }
                }), Ui.wrapWrap());
        header.addView(headerButton("✕", "Tutup jendela ngambang",
                new View.OnClickListener() {
                    @Override public void onClick(View v) { stopSelf(); }
                }), Ui.wrapWrap());
        content.addView(header, Ui.matchWrap());
        // Geser jendela lewat header (tombol-tombolnya tetap bisa diklik).
        header.setOnTouchListener(new DragTouch(false));
    }

    private Button headerButton(String label, String desc,
                                View.OnClickListener listener) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextSize(16);
        b.setTextColor(Ui.ACCENT);
        b.setBackgroundColor(Color.TRANSPARENT);
        b.setPadding(Ui.dp(this, 10), Ui.dp(this, 4),
                Ui.dp(this, 10), Ui.dp(this, 4));
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setContentDescription(desc);
        Ui.ripple(b, this, 999);
        b.setOnClickListener(listener);
        return b;
    }

    private void buildAddressRow() {
        LinearLayout row = Ui.row(this);
        row.setPadding(Ui.dp(this, 10), Ui.dp(this, 2),
                Ui.dp(this, 10), Ui.dp(this, 8));
        Button back = headerButton("‹", "Kembali",
                new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        if (webView != null && webView.canGoBack()) {
                            webView.goBack();
                        }
                    }
                });
        back.setTextSize(22);
        row.addView(back, Ui.wrapWrap());

        addressBar = new EditText(this);
        addressBar.setHint("Cari atau ketik alamat");
        addressBar.setHintTextColor(Ui.MUTED);
        addressBar.setTextColor(Ui.TEXT);
        addressBar.setTextSize(13);
        addressBar.setSingleLine(true);
        addressBar.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_VARIATION_URI);
        addressBar.setImeOptions(EditorInfo.IME_ACTION_GO);
        addressBar.setBackground(Ui.strokePill(this));
        addressBar.setPadding(Ui.dp(this, 14), Ui.dp(this, 8),
                Ui.dp(this, 14), Ui.dp(this, 8));
        addressBar.setSelectAllOnFocus(true);
        addressBar.setOnEditorActionListener(
                new TextView.OnEditorActionListener() {
                    @Override
                    public boolean onEditorAction(TextView v, int actionId,
                                                  KeyEvent event) {
                        if (actionId == EditorInfo.IME_ACTION_GO
                                || actionId == EditorInfo.IME_ACTION_DONE) {
                            goFromAddressBar();
                            return true;
                        }
                        return false;
                    }
                });
        row.addView(addressBar, Ui.weight(1f));

        Button go = Ui.pill(this, "➤", true);
        go.setTextSize(14);
        go.setMinWidth(Ui.dp(this, 48));
        go.setPadding(Ui.dp(this, 10), Ui.dp(this, 6),
                Ui.dp(this, 10), Ui.dp(this, 6));
        LinearLayout.LayoutParams goLp = Ui.wrapWrap();
        goLp.leftMargin = Ui.dp(this, 8);
        go.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { goFromAddressBar(); }
        });
        row.addView(go, goLp);
        content.addView(row, Ui.matchWrap());
    }

    private void buildBubble() {
        bubble = new FrameLayout(this);
        android.graphics.drawable.GradientDrawable bg =
                Ui.rounded(0xF20E201D, 999, this);
        bg.setStroke(Math.max(1, Ui.dp(this, 1)), Ui.STROKE);
        bubble.setBackground(bg);
        bubble.setVisibility(View.GONE);
        bubble.setContentDescription("Bubble Clone " + cloneIndex()
                + ", ketuk untuk membuka jendela");
        LogoView mark = new LogoView(this, LogoView.JETT);
        FrameLayout.LayoutParams mp = new FrameLayout.LayoutParams(
                Ui.dp(this, 34), Ui.dp(this, 34), Gravity.CENTER);
        bubble.addView(mark, mp);
        TextView badge = Ui.text(this, String.valueOf(cloneIndex()),
                11, 0xFF03211C, true);
        badge.setGravity(Gravity.CENTER);
        badge.setBackground(Ui.rounded(Ui.ACCENT, 999, this));
        badge.setPadding(Ui.dp(this, 5), 0, Ui.dp(this, 5), 0);
        FrameLayout.LayoutParams bp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.END);
        bubble.addView(badge, bp);
        root.addView(bubble, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));
        bubble.setOnTouchListener(new DragTouch(true));
    }

    // ---------------- Mode bubble / jendela ----------------

    private void setBubbleMode(boolean toBubble) {
        if (bubbleMode == toBubble || params == null) return;
        if (toBubble) {
            geom.x = params.x;
            geom.y = params.y;
            geom.w = params.width;
            geom.h = params.height;
            bubbleMode = true;
            content.setVisibility(View.GONE);
            bubble.setVisibility(View.VISIBLE);
            int size = Ui.dp(this, 60);
            params.width = size;
            params.height = size;
            if (geom.bubbleX >= 0 && geom.bubbleY >= 0) {
                params.x = geom.bubbleX;
                params.y = geom.bubbleY;
            }
            // Bubble tidak merebut fokus keyboard dari aplikasi lain.
            params.flags |= WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE;
        } else {
            geom.bubbleX = params.x;
            geom.bubbleY = params.y;
            bubbleMode = false;
            bubble.setVisibility(View.GONE);
            content.setVisibility(View.VISIBLE);
            params.width = geom.w > 0 ? geom.w : Ui.dp(this, 340);
            params.height = geom.h > 0 ? geom.h : Ui.dp(this, 500);
            // Jendela membuka di posisi bubble berada.
            params.x = geom.bubbleX;
            params.y = geom.bubbleY;
            params.flags &= ~WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE;
        }
        clampParams();
        if (windowAdded) {
            try { wm.updateViewLayout(root, params); } catch (Exception ignored) {}
        }
        persistGeom();
    }

    private void expandFull() {
        String cur = webView != null ? webView.getUrl() : null;
        if (cur != null && (cur.startsWith("http://")
                || cur.startsWith("https://"))) {
            CloneStore.writeLastUrl(this, cloneIndex(), cur);
        }
        Intent i = new Intent(this,
                MainActivity.CLONE_ACTIVITIES[cloneIndex() - 1]);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            startActivity(i);
        } catch (Exception e) {
            Toast.makeText(this, "Clone layar penuh gagal dibuka",
                    Toast.LENGTH_LONG).show();
            return;
        }
        // Tutup jendela ngambang agar tidak ada dua WebView clone
        // yang sama aktif bersamaan.
        stopSelf();
    }

    private void clampParams() {
        if (params == null) return;
        int minW = Ui.dp(this, bubbleMode ? 56 : 240);
        int minH = Ui.dp(this, bubbleMode ? 56 : 300);
        params.width = Math.max(minW, Math.min(params.width, screenW()));
        params.height = Math.max(minH, Math.min(params.height, screenH()));
        int keep = Ui.dp(this, 72); // sebagian jendela selalu terlihat
        params.x = Math.max(-(params.width - keep),
                Math.min(params.x, screenW() - keep));
        params.y = Math.max(0, Math.min(params.y, screenH() - Ui.dp(this, 56)));
    }

    private void persistGeom() {
        if (params == null || geom == null) return;
        if (bubbleMode) {
            geom.bubbleX = params.x;
            geom.bubbleY = params.y;
        } else {
            geom.x = params.x;
            geom.y = params.y;
            geom.w = params.width;
            geom.h = params.height;
        }
        CloneStore.writeFloatGeom(this, cloneIndex(), geom);
    }

    /** Geser jendela/bubble; untuk bubble, tap tanpa geser = buka. */
    private class DragTouch implements View.OnTouchListener {
        private final boolean isBubble;
        private final int slopPx = Ui.dp(FloatingCloneService.this, 6);
        private float startRawX, startRawY;
        private int startX, startY;
        private boolean moved;

        DragTouch(boolean isBubble) {
            this.isBubble = isBubble;
        }

        @Override
        public boolean onTouch(View v, MotionEvent e) {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    startRawX = e.getRawX();
                    startRawY = e.getRawY();
                    startX = params.x;
                    startY = params.y;
                    moved = false;
                    return true;
                case MotionEvent.ACTION_MOVE: {
                    float dx = e.getRawX() - startRawX;
                    float dy = e.getRawY() - startRawY;
                    if (Math.abs(dx) > slopPx || Math.abs(dy) > slopPx) {
                        moved = true;
                    }
                    params.x = startX + Math.round(dx);
                    params.y = startY + Math.round(dy);
                    clampParams();
                    scheduleWindowLayout();
                    return true;
                }
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    flushWindowLayout();
                    persistGeom();
                    if (isBubble && !moved
                            && e.getActionMasked() == MotionEvent.ACTION_UP) {
                        setBubbleMode(false);
                    }
                    return true;
                default:
                    return false;
            }
        }
    }

    /** Ubah ukuran jendela lewat pegangan pojok kanan bawah. */
    private class ResizeTouch implements View.OnTouchListener {
        private float startRawX, startRawY;
        private int startW, startH;

        @Override
        public boolean onTouch(View v, MotionEvent e) {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    startRawX = e.getRawX();
                    startRawY = e.getRawY();
                    startW = params.width;
                    startH = params.height;
                    return true;
                case MotionEvent.ACTION_MOVE:
                    params.width = startW
                            + Math.round(e.getRawX() - startRawX);
                    params.height = startH
                            + Math.round(e.getRawY() - startRawY);
                    clampParams();
                    scheduleWindowLayout();
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    flushWindowLayout();
                    persistGeom();
                    return true;
                default:
                    return false;
            }
        }
    }

    // ---------------- WebView ----------------

    private void loadInitial(String url) {
        if (webView == null) return;
        if (url != null && (url.startsWith("http://")
                || url.startsWith("https://"))) {
            webView.loadUrl(BaseCloneActivity.upgradeHttps(url));
            return;
        }
        String last = CloneStore.readLastUrl(this, cloneIndex());
        if (last != null && (last.startsWith("http://")
                || last.startsWith("https://"))) {
            webView.loadUrl(BaseCloneActivity.upgradeHttps(last));
        } else {
            loadQuickAccessHome();
        }
    }

    private void loadQuickAccessHome() {
        String name = CloneStore.readName(this, cloneIndex())
                .replace("&", "&amp;").replace("<", "&lt;")
                .replace(">", "&gt;");
        String html = "<!doctype html><html><head><meta charset='utf-8'>"
                + "<meta name='viewport' content='width=device-width,initial-scale=1'>"
                + "<style>body{font-family:sans-serif;background:#0a1f1c;"
                + "color:#f2f7f5;margin:0;padding:20px 16px}"
                + "h1{font-size:18px;margin:0 0 4px}p{color:#9db8b2;"
                + "font-size:13px;margin:0 0 16px}"
                + "a{display:block;background:#122422;border:1px solid #1f4a42;"
                + "border-radius:14px;color:#f2f7f5;text-decoration:none;"
                + "padding:13px 16px;margin:8px 0;font-size:15px}"
                + "b{color:#2ee6c8}</style></head><body>"
                + "<h1>" + name + "</h1>"
                + "<p>Akses cepat — cookie &amp; sesi clone ini terpisah.</p>"
                + "<a href='https://www.google.com'><b>Google</b></a>"
                + "<a href='https://www.youtube.com'><b>YouTube</b></a>"
                + "<a href='https://www.facebook.com'><b>Facebook</b></a>"
                + "<a href='https://www.instagram.com'><b>Instagram</b></a>"
                + "<a href='https://web.whatsapp.com'><b>WhatsApp Web</b></a>"
                + "<a href='https://x.com'><b>X</b></a>"
                + "<a href='https://www.tiktok.com'><b>TikTok</b></a>"
                + "<a href='https://web.telegram.org'><b>Telegram</b></a>"
                + "</body></html>";
        webView.loadDataWithBaseURL("https://jettclone.local/", html,
                "text/html", "utf-8", null);
    }

    private void goFromAddressBar() {
        String input = addressBar.getText().toString().trim();
        if (input.isEmpty() || webView == null) return;
        addressBar.clearFocus();
        webView.requestFocus();
        webView.loadUrl(BaseCloneActivity.normalizeUrl(input));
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
        // Pengaturan per clone ikut diterapkan di jendela ngambang.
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
            public boolean shouldOverrideUrlLoading(WebView view,
                                                    WebResourceRequest request) {
                Uri uri = request.getUrl();
                String scheme = uri.getScheme();
                if (scheme == null) return false;
                if (scheme.equals("http")) {
                    view.loadUrl(BaseCloneActivity.upgradeHttps(
                            uri.toString()));
                    return true;
                }
                if (scheme.equals("https")
                        || scheme.equals("about") || scheme.equals("data")
                        || scheme.equals("blob")) {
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
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(intent);
                } catch (Exception e) {
                    toast("Tidak ada aplikasi untuk membuka tautan ini");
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
                view.evaluateJavascript(inject, null);
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                view.evaluateJavascript(inject, null);
                if (progress != null) progress.setVisibility(View.GONE);
                if (url != null && (url.startsWith("http://")
                        || url.startsWith("https://"))) {
                    if (addressBar != null && !addressBar.hasFocus()) {
                        addressBar.setText(url);
                    }
                    CloneStore.writeLastUrl(FloatingCloneService.this,
                            cloneIndex(), url);
                }
                CookieManager.getInstance().flush();
            }

            @Override
            public void onReceivedError(WebView view,
                                        WebResourceRequest request,
                                        WebResourceError error) {
                super.onReceivedError(view, request, error);
                if (request.isForMainFrame()) {
                    if (progress != null) progress.setVisibility(View.GONE);
                    if (error.getDescription() != null
                            && error.getDescription().toString()
                            .contains("CLEARTEXT")) {
                        toast("Situs ini hanya menyediakan HTTP tidak "
                                + "terenkripsi. Demi keamanan JettClone "
                                + "hanya membuka HTTPS, jadi situs ini "
                                + "tidak dibuka.");
                    } else if (error.getErrorCode()
                            == WebViewClient.ERROR_FAILED_SSL_HANDSHAKE) {
                        toast("Koneksi aman (HTTPS) ke situs ini gagal. "
                                + "Situs mungkin hanya mendukung HTTP "
                                + "tidak terenkripsi, yang tidak dibuka "
                                + "JettClone demi keamanan.");
                    } else {
                        toast("Gagal memuat halaman. Cek koneksi lalu "
                                + "coba lagi.");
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
                if (progress == null) return;
                progress.setProgress(newProgress);
                progress.setVisibility(newProgress >= 100
                        ? View.GONE : View.VISIBLE);
            }

            // Dialog JS harus memakai window overlay; dialog bawaan
            // dengan konteks service bisa crash (BadTokenException).
            @Override
            public boolean onJsAlert(WebView view, String url, String message,
                                     final android.webkit.JsResult result) {
                showJsDialog(message, null, result, null);
                return true;
            }

            @Override
            public boolean onJsConfirm(WebView view, String url, String message,
                                       final android.webkit.JsResult result) {
                showJsDialog(message, null, result, result);
                return true;
            }

            @Override
            public boolean onJsPrompt(WebView view, String url, String message,
                                      String defaultValue,
                                      final android.webkit.JsPromptResult result) {
                showJsDialog(message, defaultValue, result, result);
                return true;
            }

            @Override
            public boolean onShowFileChooser(WebView view,
                                             ValueCallback<Uri[]> callback,
                                             FileChooserParams params) {
                // Pemilih berkas butuh activity; arahkan ke layar penuh.
                if (callback != null) callback.onReceiveValue(null);
                toast("Unggah berkas: buka clone layar penuh (tombol ⛶)");
                return true;
            }
        });

        webView.setDownloadListener(new DownloadListener() {
            @Override
            public void onDownloadStart(String url, String userAgent,
                                        String contentDisposition,
                                        String mimeType, long contentLength) {
                try {
                    Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(i);
                } catch (Exception e) {
                    toast("Unduhan tidak bisa dibuka");
                }
            }
        });
    }

    private void showJsDialog(String message, String defaultValue,
                              final android.webkit.JsResult positive,
                              final android.webkit.JsResult negative) {
        try {
            android.app.AlertDialog.Builder b =
                    new android.app.AlertDialog.Builder(this)
                            .setTitle(CloneStore.readName(this, cloneIndex()))
                            .setMessage(message);
            final EditText input;
            if (defaultValue != null) {
                input = new EditText(this);
                input.setText(defaultValue);
                input.setTextColor(Ui.TEXT);
                b.setView(input);
            } else {
                input = null;
            }
            b.setPositiveButton("OK", (d, w) -> {
                if (positive instanceof android.webkit.JsPromptResult
                        && input != null) {
                    ((android.webkit.JsPromptResult) positive)
                            .confirm(input.getText().toString());
                } else {
                    positive.confirm();
                }
            });
            if (negative != null) {
                b.setNegativeButton("Batal", (d, w) -> negative.cancel());
            }
            b.setOnCancelListener(d -> {
                if (negative != null) negative.cancel();
                else positive.confirm();
            });
            android.app.AlertDialog dialog = b.create();
            if (dialog.getWindow() != null) {
                dialog.getWindow().setType(
                        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY);
            }
            dialog.show();
        } catch (Exception e) {
            try { positive.cancel(); } catch (Exception ignored) {}
        }
    }

    private void toast(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
    }
}
