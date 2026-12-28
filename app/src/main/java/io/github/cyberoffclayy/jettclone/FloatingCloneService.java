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
public abstract class FloatingCloneService extends Service
        implements CloneBrowser.Host {

    protected abstract int cloneIndex();

    static final String EXTRA_URL = "url";
    private static final String ACTION_CLOSE =
            "io.github.cyberoffclayy.jettclone.FLOAT_CLOSE";
    static final String ACTION_EXPAND =
            "io.github.cyberoffclayy.jettclone.FLOAT_EXPAND";

    /** Service ngambang yang sedang hidup per clone (proses sama). */
    private static final java.util.Map<Integer, FloatingCloneService> ACTIVE =
            new java.util.HashMap<>();

    static FloatingCloneService activeInstance(int clone) {
        return ACTIVE.get(clone);
    }
    private static final String CHANNEL_ID = "jettclone_floating";

    private WindowManager wm;
    private FrameLayout root;
    private LinearLayout content;
    private FrameLayout bubble;
    private WindowManager.LayoutParams params;
    private CloneBrowser browser;
    private WebView webView;
    private FrameLayout webHolder;
    /** WebView sedang dipindah ke layar penuh: jangan dihancurkan. */
    private boolean transferringOut = false;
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
        ACTIVE.put(cloneIndex(), this);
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
        if (intent != null && ACTION_EXPAND.equals(intent.getAction())) {
            expandFull();
            return START_NOT_STICKY;
        }
        String url = intent != null ? intent.getStringExtra(EXTRA_URL) : null;
        if (!initialLoaded) {
            initialLoaded = true;
            // WebView yang sama dari activity clone sudah terpasang di
            // buildWindow(): halaman TIDAK dimuat ulang. Muat URL
            // terakhir hanya bila belum ada halaman sama sekali
            // (jendela dibuka dari beranda, clone belum pernah dibuka).
            if (browser != null && browser.hasPage()) {
                String cur = webView.getUrl();
                if (cur != null && cur.startsWith("http")
                        && !cur.startsWith("https://jettclone.local")
                        && addressBar != null) {
                    addressBar.setText(cur);
                }
            } else {
                loadInitial(url);
            }
        } else if (bubbleMode) {
            // Dibuka lagi dari beranda saat sudah ngambang: cukup
            // tampilkan jendelanya, jangan reload halaman.
            setBubbleMode(false);
        }
        return START_NOT_STICKY;
    }

    /**
     * Activity clone mengambil alih WebView yang sama ke layar penuh:
     * tutup jendela ini tanpa menghancurkan WebView-nya.
     */
    void closeForTransfer() {
        transferringOut = true;
        persistGeom();
        if (windowAdded && wm != null && root != null) {
            try { wm.removeView(root); } catch (Exception ignored) {}
            windowAdded = false;
        }
        stopSelf();
    }

    @Override
    public void onDestroy() {
        if (ACTIVE.get(cloneIndex()) == this) ACTIVE.remove(cloneIndex());
        persistGeom();
        if (windowAdded && wm != null && root != null) {
            try { wm.removeView(root); } catch (Exception ignored) {}
            windowAdded = false;
        }
        if (browser != null) {
            if (browser.host() == this && !transferringOut
                    && !browser.isTransferring()) {
                // Ditutup ✕ / notifikasi: WebView dihancurkan sungguhan.
                browser.destroy();
            } else if (browser.host() == this) {
                // Dipindah ke layar penuh: lepas saja, tetap hidup.
                browser.detachFrom(this);
            }
            browser = null;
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

        webHolder = new FrameLayout(this);
        content.addView(webHolder, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        // WebView bersama per clone: bila activity clone sedang
        // menampilkan halaman (mis. video YouTube), WebView yang sama
        // dipindah ke sini tanpa reload.
        browser = CloneBrowser.obtain(this, cloneIndex(), settings);
        browser.attachTo(webHolder, this);
        webView = browser.webView;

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
            // Konten tetap VISIBLE dengan ukuran jendela penuh di
            // balik bubble (terpotong jendela kecil): WebView tidak
            // dihancurkan, viewport tidak menyusut, video/audio lanjut.
            content.setLayoutParams(new FrameLayout.LayoutParams(
                    geom.w, geom.h));
            content.setVisibility(View.VISIBLE);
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
            content.setLayoutParams(new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT));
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
        // WebView yang sama dipindah balik ke activity clone tanpa
        // reload. PIN sudah terverifikasi saat jendela ini dibuka,
        // jadi activity tidak meminta PIN lagi.
        if (browser != null) browser.beginTransfer();
        Intent i = new Intent(this,
                MainActivity.CLONE_ACTIVITIES[cloneIndex() - 1]);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        i.putExtra("pinVerified", true);
        try {
            startActivity(i);
        } catch (Exception e) {
            if (browser != null) browser.cancelTransfer();
            Toast.makeText(this, "Clone layar penuh gagal dibuka",
                    Toast.LENGTH_LONG).show();
            return;
        }
        transferringOut = true;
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
        if (browser != null) browser.setQuickAccessHome(true);
        String name = CloneStore.readName(this, cloneIndex())
                .replace("&", "&amp;").replace("<", "&lt;")
                .replace(">", "&gt;");
        // Akses cepat jendela ngambang: tile seragam + logo situs SVG
        // inline yang ditanam lokal (tanpa unduhan internet), sama
        // seperti beranda clone layar penuh.
        String svgOpen = "<svg width='30' height='30' viewBox='0 0 100 100'>";
        String google = svgOpen
                + "<path d='M50 14a36 36 0 1 0 22 64' fill='none' stroke='#34A853' stroke-width='17'/>"
                + "<path d='M14 50a36 36 0 0 1 10-25' fill='none' stroke='#FBBC05' stroke-width='17'/>"
                + "<path d='M24 25A36 36 0 0 1 76 30' fill='none' stroke='#EA4335' stroke-width='17'/>"
                + "<path d='M76 30a36 36 0 0 1-4 48' fill='none' stroke='#4285F4' stroke-width='17'/>"
                + "<rect x='48' y='42' width='42' height='16' fill='#4285F4'/></svg>";
        String youtube = svgOpen
                + "<rect x='6' y='19' width='88' height='62' rx='16' fill='#FF0000'/>"
                + "<path d='M40 35v30l26-15z' fill='#fff'/></svg>";
        String facebook = svgOpen
                + "<circle cx='50' cy='50' r='44' fill='#1877F2'/>"
                + "<text x='56' y='88' font-size='72' font-weight='bold' fill='#fff' text-anchor='middle' font-family='sans-serif'>f</text></svg>";
        String instagram = svgOpen
                + "<defs><linearGradient id='ig' x1='0' y1='1' x2='1' y2='0'>"
                + "<stop offset='0' stop-color='#FEDA75'/><stop offset='.45' stop-color='#FA7E1E'/>"
                + "<stop offset='.75' stop-color='#D62976'/><stop offset='1' stop-color='#962FBF'/>"
                + "</linearGradient></defs>"
                + "<rect x='8' y='8' width='84' height='84' rx='25' fill='url(#ig)'/>"
                + "<rect x='22' y='22' width='56' height='56' rx='17' fill='none' stroke='#fff' stroke-width='6'/>"
                + "<circle cx='50' cy='50' r='14' fill='none' stroke='#fff' stroke-width='6'/>"
                + "<circle cx='70' cy='30' r='4.5' fill='#fff'/></svg>";
        String whatsapp = svgOpen
                + "<circle cx='50' cy='50' r='44' fill='#25D366'/>"
                + "<path d='M26 60L17 84l25-8z' fill='#fff'/>"
                + "<circle cx='50' cy='49' r='30' fill='#fff'/>"
                + "<circle cx='50' cy='49' r='24' fill='#25D366'/>"
                + "<path d='M36 34c-2 14 8 26 24 28l3-8-11-5-5 4c-4-3-7-6-9-10l4-5-5-11z' fill='#fff'/></svg>";
        String x = svgOpen
                + "<path d='M29 25l42 50' stroke='#fff' stroke-width='11'/>"
                + "<path d='M71 25L29 75' stroke='#fff' stroke-width='8'/></svg>";
        String tiktok = svgOpen
                + "<path d='M58 82V17c2 13 10 20 24 22' fill='none' stroke='#25F4EE' stroke-width='10' stroke-linecap='round' transform='translate(-3,-2)'/>"
                + "<path d='M58 82V17c2 13 10 20 24 22' fill='none' stroke='#FE2C55' stroke-width='10' stroke-linecap='round' transform='translate(3,2)'/>"
                + "<path d='M58 82V17c2 13 10 20 24 22' fill='none' stroke='#fff' stroke-width='10' stroke-linecap='round'/>"
                + "<ellipse cx='40' cy='80' rx='17' ry='13' fill='#fff' transform='rotate(-18 40 80)'/></svg>";
        String telegram = svgOpen
                + "<circle cx='50' cy='50' r='44' fill='#26A5E4'/>"
                + "<path d='M82 24L18 48l21 9 5 23 11-15 15 11z' fill='#fff'/>"
                + "<path d='M39 57L82 24 55 65l-11 15z' fill='#BFE3F7'/></svg>";
        String html = "<!doctype html><html><head><meta charset='utf-8'>"
                + "<meta name='viewport' content='width=device-width,initial-scale=1'>"
                + "<style>body{font-family:sans-serif;background:#0a1f1c;"
                + "color:#f2f7f5;margin:0;padding:20px 16px}"
                + "h1{font-size:18px;margin:0 0 4px}p{color:#9db8b2;"
                + "font-size:13px;margin:0 0 16px}"
                + "a{display:flex;align-items:center;gap:14px;"
                + "background:linear-gradient(135deg,#16302c,#0b1f1c);"
                + "border:1px solid #2a4a44;border-radius:18px;color:#f2f7f5;"
                + "text-decoration:none;padding:11px 16px;margin:8px 0;"
                + "font-size:15px;font-weight:bold}"
                + "svg{flex:none}</style></head><body>"
                + "<h1>" + name + "</h1>"
                + "<p>Akses cepat — cookie &amp; sesi clone ini terpisah.</p>"
                + "<a href='https://www.google.com'>" + google + "Google</a>"
                + "<a href='https://www.youtube.com'>" + youtube + "YouTube</a>"
                + "<a href='https://www.facebook.com'>" + facebook + "Facebook</a>"
                + "<a href='https://www.instagram.com'>" + instagram + "Instagram</a>"
                + "<a href='https://web.whatsapp.com'>" + whatsapp + "WhatsApp Web</a>"
                + "<a href='https://x.com'>" + x + "X</a>"
                + "<a href='https://www.tiktok.com'>" + tiktok + "TikTok</a>"
                + "<a href='https://web.telegram.org'>" + telegram + "Telegram</a>"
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

    // ---------------- CloneBrowser.Host ----------------

    @Override
    public void onProgress(int newProgress) {
        if (progress == null) return;
        progress.setProgress(newProgress);
        progress.setVisibility(newProgress >= 100
                ? View.GONE : View.VISIBLE);
    }

    @Override
    public void onTitle(String title) {
        // Header jendela tetap nama clone.
    }

    @Override
    public void onWebNavigation() {
    }

    @Override
    public void onPageFinished(String url) {
        if (progress != null) progress.setVisibility(View.GONE);
        if (url != null && (url.startsWith("http://")
                || url.startsWith("https://"))
                && !url.startsWith("https://jettclone.local")
                && addressBar != null && !addressBar.hasFocus()) {
            addressBar.setText(url);
        }
    }

    @Override
    public boolean showFileChooser(ValueCallback<Uri[]> callback,
                                   WebChromeClient.FileChooserParams params) {
        // Pemilih berkas butuh activity; arahkan ke layar penuh.
        toast("Unggah berkas: buka clone layar penuh (tombol ⛶)");
        return false;
    }

    @Override
    public void openExternal(Intent intent) {
        try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
        } catch (Exception e) {
            toast("Tidak ada aplikasi untuk membuka tautan ini");
        }
    }

    public void showJsDialog(String message, String defaultValue,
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

    public void toast(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
    }
}
