package io.github.cyberoffclayy.jettclone;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.util.Random;

/**
 * Layar utama JettClone v2 (desain gelap teal premium):
 * Beranda grid clone, Proxy & IP (menyusul), Cookie Manager, Pengaturan.
 * Proses ini TIDAK membuat WebView, jadi aplikasi terbuka ringan.
 */
public class MainActivity extends Activity {

    static final Class<?>[] CLONE_ACTIVITIES = {
            Clone1Activity.class, Clone2Activity.class,
            Clone3Activity.class, Clone4Activity.class,
            Clone5Activity.class, Clone6Activity.class,
            Clone7Activity.class, Clone8Activity.class
    };

    private FrameLayout content;
    private LinearLayout navBar;
    private int tab = 0;       // 0 Beranda, 1 Proxy, 2 Cookie, 3 Pengaturan
    private int filter = 0;    // 0 Semua, 1 Aktif, 2 Proxy

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        LinearLayout root = Ui.col(this);
        root.setGravity(Gravity.TOP | Gravity.START);
        root.setBackground(Ui.bgGradient());

        // Header dua baris agar muat layar sempit (~360dp):
        // baris 1 judul + logo + gear, baris 2 chip proxy + Hapus Cache.
        LinearLayout header = Ui.col(this);
        header.setPadding(Ui.dp(this, 18), Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 4));
        LinearLayout headerTop = Ui.row(this);
        TextView title = Ui.text(this, "JettClone", 26, Ui.TEXT, true);
        headerTop.addView(title, Ui.wrapWrap());
        LogoView mark = new LogoView(this, LogoView.JETT);
        LinearLayout.LayoutParams mp = Ui.lp(Ui.dp(this, 30), Ui.dp(this, 30));
        mp.leftMargin = Ui.dp(this, 4);
        headerTop.addView(mark, mp);
        headerTop.addView(Ui.spacer(this));
        Button gear = Ui.pill(this, "\u2699", false);
        gear.setPadding(Ui.dp(this, 14), Ui.dp(this, 8), Ui.dp(this, 14), Ui.dp(this, 8));
        gear.setContentDescription("Pengaturan");
        gear.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showTab(3); }
        });
        headerTop.addView(gear, Ui.wrapWrap());
        header.addView(headerTop, Ui.matchWrap());

        LinearLayout headerBottom = Ui.row(this);
        LinearLayout.LayoutParams hbLp = Ui.matchWrap();
        hbLp.topMargin = Ui.dp(this, 10);
        TextView proxyChip = Ui.text(this, "\u25c9 Proxy: Menyusul", 11, Ui.MUTED, true);
        proxyChip.setBackground(Ui.strokePill(this));
        proxyChip.setPadding(Ui.dp(this, 10), Ui.dp(this, 6), Ui.dp(this, 10), Ui.dp(this, 6));
        headerBottom.addView(proxyChip, Ui.wrapWrap());
        headerBottom.addView(Ui.spacer(this));
        Button clearCache = Ui.pill(this, "Hapus Cache", false);
        clearCache.setTextSize(12);
        clearCache.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { clearAllCaches(); }
        });
        headerBottom.addView(clearCache, Ui.wrapWrap());
        header.addView(headerBottom, hbLp);
        root.addView(header, Ui.matchWrap());

        TextView subtitle = Ui.text(this,
                "Satu aplikasi, 8 browser clone. Setiap clone punya cookie dan sesi "
                        + "login sendiri, jadi bisa login akun berbeda di situs yang "
                        + "sama secara bersamaan.", 13, Ui.MUTED, false);
        subtitle.setPadding(Ui.dp(this, 18), Ui.dp(this, 6), Ui.dp(this, 18), Ui.dp(this, 12));
        subtitle.setLineSpacing(0, 1.25f);
        root.addView(subtitle, Ui.matchWrap());

        content = new FrameLayout(this);
        root.addView(content, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        navBar = Ui.row(this);
        navBar.setBackground(Ui.rounded(0xF20E201D, 22, this));
        navBar.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 10));
        LinearLayout.LayoutParams navLp = Ui.lp(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        navLp.setMargins(Ui.dp(this, 14), Ui.dp(this, 8), Ui.dp(this, 14), Ui.dp(this, 14));
        root.addView(navBar, navLp);
        // Bottom nav disembunyikan saat keyboard tampil (mis. kolom
        // label/PIN) agar tidak menutupi konten & tombol simpan.
        Ui.hideBarWhenKeyboard(root, navBar);

        setContentView(root, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));
        showTab(0);
    }

    @Override
    protected void onResume() {
        super.onResume();
        showTab(tab);
    }

    private void showTab(int t) {
        tab = t;
        content.removeAllViews();
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        scroll.setScrollbarFadingEnabled(true);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setNestedScrollingEnabled(false);
        LinearLayout page = Ui.col(this);
        page.setGravity(Gravity.TOP | Gravity.START);
        page.setPadding(Ui.dp(this, 16), Ui.dp(this, 6), Ui.dp(this, 16), Ui.dp(this, 16));
        scroll.addView(page, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT));
        content.addView(scroll, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));
        if (t == 0) buildHome(page);
        else if (t == 1) buildProxy(page);
        else if (t == 2) buildCookieManager(page);
        else buildGlobalSettings(page);
        buildNav();
        // Fade masuk ringan tiap ganti tab / kembali ke beranda.
        page.setAlpha(0f);
        page.setTranslationY(Ui.dp(this, 10));
        page.animate().alpha(1f).translationY(0f)
                .setDuration(200).setInterpolator(Ui.EASE_OUT)
                .withLayer().start();
    }

    private void buildNav() {
        navBar.removeAllViews();
        String[] labels = {"⌂\nBeranda", "◎\nProxy & IP", "◐\nCookie Manager", "⚙\nPengaturan"};
        for (int i = 0; i < 4; i++) {
            final int idx = i;
            Button b = new Button(this);
            b.setText(labels[i]);
            b.setTextSize(11);
            b.setAllCaps(false);
            b.setTypeface(Typeface.DEFAULT_BOLD);
            b.setTextColor(tab == i ? Ui.ACCENT : Ui.MUTED);
            b.setBackgroundColor(Color.TRANSPARENT);
            b.setMinWidth(0);
            b.setMinimumWidth(0);
            b.setPadding(Ui.dp(this, 2), Ui.dp(this, 6), Ui.dp(this, 2), Ui.dp(this, 6));
            Ui.ripple(b, this, 16);
            b.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { showTab(idx); }
            });
            navBar.addView(b, Ui.weight(1f));
        }
    }

    // ---------------- Beranda ----------------

    private void buildHome(LinearLayout page) {
        int active = 0;
        for (int i = 1; i <= CloneStore.CLONE_COUNT; i++) {
            if (CloneStore.hasSession(this, i)) active++;
        }
        LinearLayout statusBar = Ui.row(this);
        statusBar.setBackground(Ui.cardBg(this));
        statusBar.setPadding(Ui.dp(this, 14), Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8));
        TextView dot = Ui.text(this, "● ", 12, Ui.ACCENT, true);
        statusBar.addView(dot, Ui.wrapWrap());
        statusBar.addView(Ui.text(this, active + " Aktif • 8 Slot", 13, Ui.TEXT, true),
                Ui.wrapWrap());
        statusBar.addView(Ui.spacer(this));
        String[] filters = {"Semua", "Aktif", "Proxy"};
        for (int i = 0; i < 3; i++) {
            final int f = i;
            Button chip = Ui.chip(this, filters[i], filter == i);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { filter = f; showTab(0); }
            });
            statusBar.addView(chip, Ui.wrapWrap());
        }
        page.addView(statusBar, Ui.matchWrap());

        if (filter == 2) {
            page.addView(emptyCard("Proxy per clone menyusul",
                    "Fitur proxy & IP per clone belum aktif di versi ini. "
                            + "Semua clone saat ini berjalan Direct (IP perangkat)."));
            return;
        }

        LinearLayout row = null;
        int shown = 0;
        for (int i = 1; i <= CloneStore.CLONE_COUNT; i++) {
            if (filter == 1 && !CloneStore.hasSession(this, i)) continue;
            if (shown % 2 == 0) {
                row = Ui.row(this);
                LinearLayout.LayoutParams rp = Ui.lp(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT);
                rp.topMargin = Ui.dp(this, 12);
                page.addView(row, rp);
            }
            View card = cloneCard(i);
            LinearLayout.LayoutParams cp = Ui.weight(1f);
            cp.height = LinearLayout.LayoutParams.WRAP_CONTENT;
            if (shown % 2 == 0) cp.rightMargin = Ui.dp(this, 6);
            else cp.leftMargin = Ui.dp(this, 6);
            row.addView(card, cp);
            shown++;
        }
        if (shown == 0) {
            page.addView(emptyCard("Belum ada clone aktif",
                    "Buka salah satu clone dan kunjungi situs untuk memulai sesi."));
        } else if (shown % 2 == 1 && row != null) {
            View filler = new View(this);
            LinearLayout.LayoutParams fp = new LinearLayout.LayoutParams(
                    0, Ui.dp(this, 1), 1f);
            fp.leftMargin = Ui.dp(this, 6);
            row.addView(filler, fp);
        }

        LinearLayout tip = Ui.row(this);
        tip.setBackground(Ui.cardBg(this));
        tip.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
        LinearLayout.LayoutParams tipLp = Ui.lp(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tipLp.topMargin = Ui.dp(this, 14);
        tip.addView(Ui.text(this, "ⓘ  Tip ringan: tutup clone yang tidak dipakai dari "
                + "layar aplikasi terakhir (recent apps). Sesi login tetap tersimpan.",
                12, Ui.MUTED, false));
        page.addView(tip, tipLp);
    }

    private View cloneCard(final int clone) {
        LinearLayout card = Ui.col(this);
        card.setBackground(Ui.cardBg(this));
        card.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14));
        Ui.ripple(card, this, 18);
        card.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openClone(clone, null); }
        });

        LinearLayout top = Ui.row(this);
        top.addView(Ui.text(this, String.valueOf(clone), 30, Ui.ACCENT, true), Ui.wrapWrap());
        top.addView(Ui.spacer(this));
        Button menu = new Button(this);
        menu.setText("⋮");
        menu.setTextSize(18);
        menu.setTextColor(Ui.MUTED);
        menu.setBackgroundColor(Color.TRANSPARENT);
        menu.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 4), 0);
        menu.setMinWidth(0);
        menu.setMinimumWidth(0);
        menu.setMinHeight(0);
        Ui.ripple(menu, this, 999);
        menu.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { cloneMenu(clone); }
        });
        top.addView(menu, Ui.wrapWrap());
        card.addView(top, Ui.matchWrap());

        String name = CloneStore.readName(this, clone);
        TextView nameView = Ui.text(this, name, 16, Ui.TEXT, true);
        nameView.setSingleLine(true);
        card.addView(nameView, Ui.matchWrap());
        String last = CloneStore.readLastUrl(this, clone);
        String host = null;
        if (last != null) {
            try { host = android.net.Uri.parse(last).getHost(); }
            catch (Exception ignored) {}
        }
        TextView desc = Ui.text(this, host != null
                ? "Terakhir: " + host : "Cookie & sesi terpisah", 12, Ui.MUTED, false);
        desc.setSingleLine(true);
        card.addView(desc, Ui.matchWrap());

        LinearLayout bottom = Ui.row(this);
        LinearLayout.LayoutParams bp = Ui.lp(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        bp.topMargin = Ui.dp(this, 14);
        TextView ip = Ui.text(this, "IP: Direct", 11, Ui.MUTED, true);
        ip.setBackground(Ui.strokePill(this));
        ip.setPadding(Ui.dp(this, 9), Ui.dp(this, 4), Ui.dp(this, 9), Ui.dp(this, 4));
        bottom.addView(ip, Ui.wrapWrap());
        bottom.addView(Ui.spacer(this));
        boolean has = CloneStore.hasSession(this, clone);
        bottom.addView(Ui.text(this, "● ", 11, has ? Ui.ACCENT : 0xFF54655F, true));
        Button open = Ui.pill(this, "Buka", has);
        open.setTextSize(12);
        open.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openClone(clone, null); }
        });
        bottom.addView(open, Ui.wrapWrap());
        card.addView(bottom, bp);
        return card;
    }

    private View emptyCard(String title, String body) {
        LinearLayout card = Ui.col(this);
        card.setBackground(Ui.cardBg(this));
        card.setPadding(Ui.dp(this, 18), Ui.dp(this, 18), Ui.dp(this, 18), Ui.dp(this, 18));
        LinearLayout.LayoutParams lp = Ui.lp(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, 14);
        card.setLayoutParams(lp);
        card.addView(Ui.text(this, title, 16, Ui.TEXT, true), Ui.matchWrap());
        TextView b = Ui.text(this, body, 13, Ui.MUTED, false);
        b.setPadding(0, Ui.dp(this, 6), 0, 0);
        b.setLineSpacing(0, 1.3f);
        card.addView(b, Ui.matchWrap());
        return card;
    }

    private void cloneMenu(final int clone) {
        String[] items = {"Jendela ngambang", "Pengaturan clone",
                "Ganti nama", "Reset sesi"};
        new AlertDialog.Builder(this)
                .setTitle(CloneStore.readName(this, clone))
                .setItems(items, (dialog, which) -> {
                    if (which == 0) openFloating(clone);
                    else if (which == 1) showCloneSettings(clone);
                    else if (which == 2) renameClone(clone);
                    else openClone(clone, "reset");
                })
                .show();
    }

    /** Buka jendela ngambang; PIN clone tetap dihormati. */
    private void openFloating(final int clone) {
        final CloneStore.Settings s = CloneStore.readSettings(this, clone);
        if (s.pinHash == null || s.pinHash.isEmpty()) {
            Floating.launch(this, clone, null, null);
            return;
        }
        final EditText input = new EditText(this);
        input.setHint("PIN Clone " + clone);
        input.setInputType(InputType.TYPE_CLASS_NUMBER
                | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        input.setTextColor(Ui.TEXT);
        input.setHintTextColor(Ui.MUTED);
        input.setGravity(Gravity.CENTER);
        input.setTextSize(20);
        new AlertDialog.Builder(this)
                .setTitle("Clone Terkunci")
                .setMessage("Masukkan PIN untuk membuka jendela ngambang "
                        + CloneStore.readName(this, clone))
                .setView(input)
                .setPositiveButton("Buka", (d, w) -> {
                    String pin = input.getText().toString().trim();
                    if (CloneStore.hashPin(clone, pin).equals(s.pinHash)) {
                        Floating.launch(this, clone, null, null);
                    } else {
                        Toast.makeText(this, "PIN salah",
                                Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Batal", null)
                .show();
    }

    private void renameClone(final int clone) {
        final EditText input = styledInput(CloneStore.readName(this, clone));
        new AlertDialog.Builder(this)
                .setTitle("Ganti nama clone")
                .setView(input)
                .setPositiveButton("Simpan", (d, w) -> {
                    String name = input.getText().toString().trim();
                    if (name.isEmpty()) name = CloneStore.defaultName(clone);
                    if (name.length() > 40) name = name.substring(0, 40);
                    CloneStore.writeName(this, clone, name);
                    showTab(tab);
                })
                .setNegativeButton("Batal", null)
                .show();
    }

    private EditText styledInput(String value) {
        EditText e = new EditText(this);
        e.setText(value);
        e.setTextColor(Ui.TEXT);
        e.setHintTextColor(Ui.MUTED);
        e.setSingleLine(true);
        e.setBackground(Ui.strokePill(this));
        e.setPadding(Ui.dp(this, 16), Ui.dp(this, 12), Ui.dp(this, 16), Ui.dp(this, 12));
        return e;
    }

    void openClone(int clone, String mode) {
        if (mode == null && Floating.isRunning(this, clone)) {
            // Clone sedang ngambang: perbesar jendela yang ada.
            // WebView yang sama pindah ke layar penuh tanpa reload,
            // tidak ada WebView kedua untuk clone yang sama.
            Floating.expand(this, clone);
            return;
        }
        Intent i = new Intent(this, CLONE_ACTIVITIES[clone - 1]);
        if (mode != null) i.putExtra("mode", mode);
        startActivity(i);
        overridePendingTransition(R.anim.jett_enter, R.anim.jett_exit);
    }

    // ---------------- Proxy & IP (menyusul) ----------------

    private void buildProxy(LinearLayout page) {
        page.addView(Ui.text(this, "Proxy & IP\nManager", 30, Ui.TEXT, true), Ui.matchWrap());
        TextView sub = Ui.text(this,
                "Kelola server proxy & alokasi IP untuk setiap slot browser clone.",
                13, Ui.MUTED, false);
        sub.setPadding(0, Ui.dp(this, 8), 0, 0);
        page.addView(sub, Ui.matchWrap());
        page.addView(emptyCard("Proxy per clone menyusul",
                "Fitur ini belum aktif di JettClone v2.1.2. Semua clone saat ini "
                        + "berjalan Direct memakai IP perangkat.\n\n"
                        + "Nanti di sini kamu bisa menambahkan proxy SOCKS5/HTTP "
                        + "milikmu sendiri dan memasangnya per clone."));
        Button add = Ui.pill(this, "+ Tambah Proxy (menyusul)", false);
        add.setEnabled(false);
        add.setAlpha(0.45f);
        LinearLayout.LayoutParams lp = Ui.lp(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, 14);
        page.addView(add, lp);
    }

    // ---------------- Cookie Manager ----------------

    private void buildCookieManager(LinearLayout page) {
        page.addView(Ui.text(this, "Cookie Manager", 26, Ui.TEXT, true), Ui.matchWrap());
        TextView sub = Ui.text(this,
                "Lihat, ekspor, impor, atau reset cookie tiap clone. "
                        + "Ekspor cookie berisi data sesi sensitif — simpan baik-baik.",
                13, Ui.MUTED, false);
        sub.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 6));
        sub.setLineSpacing(0, 1.3f);
        page.addView(sub, Ui.matchWrap());
        for (int i = 1; i <= CloneStore.CLONE_COUNT; i++) {
            final int clone = i;
            LinearLayout card = Ui.col(this);
            card.setBackground(Ui.cardBg(this));
            card.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 14));
            LinearLayout.LayoutParams lp = Ui.lp(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.topMargin = Ui.dp(this, 10);
            LinearLayout head = Ui.row(this);
            head.addView(Ui.text(this, String.valueOf(clone) + "  ", 20, Ui.ACCENT, true),
                    Ui.wrapWrap());
            LinearLayout texts = Ui.col(this);
            texts.addView(Ui.text(this, CloneStore.readName(this, clone), 15, Ui.TEXT, true),
                    Ui.matchWrap());
            String last = CloneStore.readLastUrl(this, clone);
            String host = null;
            if (last != null) {
                try { host = android.net.Uri.parse(last).getHost(); }
                catch (Exception ignored) {}
            }
            texts.addView(Ui.text(this, host != null ? host : "Belum ada sesi",
                    12, Ui.MUTED, false), Ui.matchWrap());
            head.addView(texts, Ui.weight(1f));
            card.addView(head, Ui.matchWrap());
            LinearLayout actions = Ui.row(this);
            LinearLayout.LayoutParams ap = Ui.lp(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            ap.topMargin = Ui.dp(this, 12);
            actions.addView(smallAction("Lihat", clone, "viewcookie"), Ui.weight(1f));
            actions.addView(smallAction("Ekspor", clone, "export"), Ui.weight(1f));
            actions.addView(smallAction("Impor", clone, "import"), Ui.weight(1f));
            actions.addView(smallAction("Reset", clone, "reset"), Ui.weight(1f));
            card.addView(actions, ap);
            page.addView(card, lp);
        }
    }

    private Button smallAction(String label, final int clone, final String mode) {
        Button b = Ui.pill(this, label, false);
        b.setTextSize(12);
        b.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openClone(clone, mode); }
        });
        return b;
    }

    // ---------------- Pengaturan global ----------------

    private void buildGlobalSettings(LinearLayout page) {
        page.addView(Ui.text(this, "Pengaturan", 26, Ui.TEXT, true), Ui.matchWrap());
        final CloneStore.Settings g = CloneStore.readGlobal(this);

        LinearLayout card = Ui.col(this);
        card.setBackground(Ui.cardBg(this));
        card.setPadding(Ui.dp(this, 16), Ui.dp(this, 8), Ui.dp(this, 16), Ui.dp(this, 8));
        LinearLayout.LayoutParams lp = Ui.lp(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, 14);

        final Switch adBlock = Ui.toggle(this, g.adBlock);
        card.addView(toggleRow("Blokir Pelacak & Iklan (default)",
                "Berlaku untuk clone yang belum diatur sendiri", adBlock));
        final Switch autoClear = Ui.toggle(this, g.autoClearCache);
        card.addView(toggleRow("Auto-Hapus Cache Saat Tutup (default)",
                "Cache clone dibersihkan saat clone ditutup", autoClear));
        page.addView(card, lp);

        Button save = Ui.pill(this, "Simpan Pengaturan", true);
        LinearLayout.LayoutParams sp = Ui.lp(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        sp.topMargin = Ui.dp(this, 14);
        save.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                g.adBlock = adBlock.isChecked();
                g.autoClearCache = autoClear.isChecked();
                CloneStore.writeGlobal(MainActivity.this, g);
                Toast.makeText(MainActivity.this, "Pengaturan disimpan",
                        Toast.LENGTH_SHORT).show();
            }
        });
        page.addView(save, sp);

        Button clear = Ui.pill(this, "Hapus Cache Semua Clone", false);
        LinearLayout.LayoutParams cp = Ui.lp(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        cp.topMargin = Ui.dp(this, 10);
        clear.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { clearAllCaches(); }
        });
        page.addView(clear, cp);

        page.addView(emptyCard("Tentang JettClone v2.1.2",
                "8 browser clone dengan cookie & sesi terpisah per clone.\n"
                        + "Baru: jendela ngambang per clone di atas aplikasi "
                        + "lain (menu ⋮ > Jendela ngambang) — dua clone atau "
                        + "lebih bisa tampil bersamaan.\n"
                        + "Proxy per clone menyusul di versi berikutnya.\n"
                        + "Package: io.github.cyberoffclayy.jettclone"));
    }

    private View toggleRow(String title, String desc, Switch toggle) {
        LinearLayout row = Ui.row(this);
        row.setLayoutParams(Ui.matchWrap());
        row.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 10));
        LinearLayout texts = Ui.col(this);
        texts.addView(Ui.text(this, title, 14, Ui.TEXT, false), Ui.matchWrap());
        if (desc != null) texts.addView(Ui.text(this, desc, 12, Ui.MUTED, false),
                Ui.matchWrap());
        row.addView(texts, Ui.weight(1f));
        row.addView(toggle, Ui.wrapWrap());
        return row;
    }

    // ---------------- Sheet Pengaturan Clone ----------------

    private Spinner styledSpinner(String[] items, int selected) {
        Spinner sp = new Spinner(this);
        ArrayAdapter<String> adapter = new ArrayAdapter<String>(this,
                android.R.layout.simple_spinner_item, items) {
            @Override
            public View getView(int pos, View convert, android.view.ViewGroup parent) {
                TextView t = (TextView) super.getView(pos, convert, parent);
                t.setTextColor(Ui.TEXT);
                t.setTextSize(13);
                return t;
            }
            @Override
            public View getDropDownView(int pos, View convert, android.view.ViewGroup parent) {
                TextView t = (TextView) super.getDropDownView(pos, convert, parent);
                t.setTextColor(Color.BLACK);
                return t;
            }
        };
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        sp.setAdapter(adapter);
        sp.setSelection(Math.max(0, Math.min(selected, items.length - 1)));
        sp.setBackground(Ui.strokePill(this));
        sp.setPadding(Ui.dp(this, 12), Ui.dp(this, 6), Ui.dp(this, 12), Ui.dp(this, 6));
        return sp;
    }

    private void showCloneSettings(final int clone) {
        final CloneStore.Settings s = CloneStore.readSettings(this, clone);
        ScrollView scroll = new ScrollView(this);
        LinearLayout sheet = Ui.col(this);
        sheet.setBackground(Ui.bgGradient());
        sheet.setPadding(Ui.dp(this, 20), Ui.dp(this, 18), Ui.dp(this, 20), Ui.dp(this, 20));
        scroll.addView(sheet, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT));

        LinearLayout head = Ui.row(this);
        head.addView(Ui.text(this, "Pengaturan Clone " + clone, 20, Ui.TEXT, true),
                Ui.wrapWrap());
        TextView active = Ui.text(this,
                CloneStore.hasSession(this, clone) ? "  ● Aktif" : "  ○ Belum aktif",
                12, Ui.ACCENT, true);
        head.addView(active, Ui.wrapWrap());
        sheet.addView(head, Ui.matchWrap());

        sheet.addView(sectionLabel("Label Clone"), Ui.matchWrap());
        final EditText label = styledInput(CloneStore.readName(this, clone));
        label.setHint("Contoh: Akun Utama IG");
        sheet.addView(label, Ui.matchWrap());

        sheet.addView(sectionLabel("Konfigurasi Proxy & IP"), Ui.matchWrap());
        LinearLayout proxyRow = Ui.row(this);
        proxyRow.setBackground(Ui.cardBg(this));
        proxyRow.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
        proxyRow.addView(Ui.text(this, "Proxy khusus per clone", 14, Ui.MUTED, false),
                Ui.weight(1f));
        TextView soon = Ui.text(this, "Menyusul", 12, Ui.ACCENT, true);
        soon.setBackground(Ui.strokePill(this));
        soon.setPadding(Ui.dp(this, 10), Ui.dp(this, 4), Ui.dp(this, 10), Ui.dp(this, 4));
        proxyRow.addView(soon, Ui.wrapWrap());
        sheet.addView(proxyRow, Ui.matchWrap());

        sheet.addView(sectionLabel("Sidik Jari & Perangkat (Fingerprint)"), Ui.matchWrap());
        final Spinner ua = styledSpinner(Fingerprint.UA_NAMES, s.uaPreset);
        LinearLayout uaRow = Ui.row(this);
        uaRow.addView(ua, Ui.weight(1f));
        Button random = Ui.pill(this, "⇄ Acak", false);
        LinearLayout.LayoutParams rLp = Ui.lp(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rLp.leftMargin = Ui.dp(this, 8);
        uaRow.addView(random, rLp);
        sheet.addView(uaRow, Ui.matchWrap());

        LinearLayout two = Ui.row(this);
        LinearLayout left = Ui.col(this);
        left.addView(sectionLabel("Resolusi Layar"), Ui.matchWrap());
        final Spinner screen = styledSpinner(Fingerprint.SCREEN_NAMES, s.screenPreset);
        left.addView(screen, Ui.matchWrap());
        LinearLayout right = Ui.col(this);
        right.addView(sectionLabel("Bahasa & Zona Waktu"), Ui.matchWrap());
        final Spinner locale = styledSpinner(Fingerprint.LOCALE_NAMES, s.localePreset);
        right.addView(locale, Ui.matchWrap());
        LinearLayout.LayoutParams llp = Ui.weight(1f);
        llp.rightMargin = Ui.dp(this, 5);
        two.addView(left, llp);
        LinearLayout.LayoutParams rlp2 = Ui.weight(1f);
        rlp2.leftMargin = Ui.dp(this, 5);
        two.addView(right, rlp2);
        sheet.addView(two, Ui.matchWrap());

        random.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Random r = new Random();
                ua.setSelection(1 + r.nextInt(Fingerprint.UA_NAMES.length - 1));
                screen.setSelection(1 + r.nextInt(Fingerprint.SCREEN_NAMES.length - 1));
                locale.setSelection(1 + r.nextInt(Fingerprint.LOCALE_NAMES.length - 1));
                Toast.makeText(MainActivity.this, "Fingerprint diacak",
                        Toast.LENGTH_SHORT).show();
            }
        });

        final Switch canvas = Ui.toggle(this, s.canvasSpoof);
        sheet.addView(toggleRow("Canvas & WebRTC Spoofing",
                "Acak sidik jari canvas, blokir WebRTC", canvas));
        final Switch adBlock = Ui.toggle(this, s.adBlock);
        sheet.addView(toggleRow("Blokir Pelacak & Iklan", null, adBlock));

        sheet.addView(sectionLabel("Otomatisasi & Keamanan Sesi"), Ui.matchWrap());
        final Switch autoClear = Ui.toggle(this, s.autoClearCache);
        sheet.addView(toggleRow("Auto-Hapus Cache Saat Tutup", null, autoClear));

        sheet.addView(sectionLabel(s.pinHash.isEmpty()
                ? "Kunci PIN untuk Clone Ini" : "Kunci PIN aktif — isi untuk mengganti"));
        final EditText pin = styledInput("");
        pin.setHint("PIN 4–8 digit (kosongkan jika tidak diubah)");
        pin.setInputType(InputType.TYPE_CLASS_NUMBER
                | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        sheet.addView(pin, Ui.matchWrap());
        final Switch removePin = Ui.toggle(this, false);
        if (!s.pinHash.isEmpty()) {
            sheet.addView(toggleRow("Hapus Kunci PIN", null, removePin));
        }

        LinearLayout cookieRow = Ui.row(this);
        LinearLayout.LayoutParams crLp = Ui.lp(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        crLp.topMargin = Ui.dp(this, 16);
        Button imp = Ui.pill(this, "Impor JSON", false);
        imp.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openClone(clone, "import"); }
        });
        cookieRow.addView(imp, Ui.weight(1f));
        Button exp = Ui.pill(this, "Ekspor Cookie", false);
        exp.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openClone(clone, "export"); }
        });
        cookieRow.addView(exp, Ui.weight(1f));
        Button reset = Ui.pill(this, "⚠ Reset Sesi", false);
        reset.setTextColor(Ui.DANGER);
        reset.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openClone(clone, "reset"); }
        });
        cookieRow.addView(reset, Ui.weight(1f));
        sheet.addView(cookieRow, crLp);

        final AlertDialog[] holder = new AlertDialog[1];
        Button saveOpen = Ui.pill(this, "➤ Simpan & Buka Clone " + clone, true);
        saveOpen.setTextSize(15);
        LinearLayout.LayoutParams soLp = Ui.lp(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 54));
        soLp.topMargin = Ui.dp(this, 16);
        saveOpen.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (saveCloneSettings(clone, s, label, ua, screen, locale,
                        canvas, adBlock, autoClear, pin, removePin)) {
                    if (holder[0] != null) holder[0].dismiss();
                    openClone(clone, null);
                }
            }
        });
        sheet.addView(saveOpen, soLp);

        Button saveOnly = Ui.pill(this, "Simpan Saja", false);
        LinearLayout.LayoutParams sLp = Ui.lp(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        sLp.topMargin = Ui.dp(this, 10);
        saveOnly.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (saveCloneSettings(clone, s, label, ua, screen, locale,
                        canvas, adBlock, autoClear, pin, removePin)) {
                    if (holder[0] != null) holder[0].dismiss();
                    showTab(tab);
                }
            }
        });
        sheet.addView(saveOnly, sLp);

        // Saat kolom label/PIN difokuskan, geser sheet agar kolom dan
        // tombol Simpan tidak tertutup keyboard.
        label.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean hasFocus) {
                if (hasFocus) {
                    scroll.post(new Runnable() {
                        @Override public void run() {
                            scroll.smoothScrollTo(0, 0);
                        }
                    });
                }
            }
        });
        pin.setOnFocusChangeListener(new View.OnFocusChangeListener() {
            @Override public void onFocusChange(View v, boolean hasFocus) {
                if (hasFocus) {
                    scroll.post(new Runnable() {
                        @Override public void run() {
                            scroll.smoothScrollTo(0, sheet.getHeight());
                        }
                    });
                }
            }
        });

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(scroll)
                .create();
        holder[0] = dialog;
        dialog.show();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(Ui.rounded(Ui.BG2, 24, this));
            // Jendela sheet menyusut saat keyboard tampil (bukan
            // tertutup keyboard), isinya tetap bisa di-scroll.
            dialog.getWindow().setSoftInputMode(
                    WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }
    }

    private TextView sectionLabel(String s) {
        TextView t = Ui.text(this, s, 12, Ui.MUTED, true);
        t.setPadding(0, Ui.dp(this, 18), 0, Ui.dp(this, 8));
        return t;
    }

    private boolean saveCloneSettings(int clone, CloneStore.Settings s, EditText label,
                                      Spinner ua, Spinner screen, Spinner locale,
                                      Switch canvas, Switch adBlock, Switch autoClear,
                                      EditText pin, Switch removePin) {
        String name = label.getText().toString().trim();
        if (name.isEmpty()) name = CloneStore.defaultName(clone);
        if (name.length() > 40) name = name.substring(0, 40);
        CloneStore.writeName(this, clone, name);
        s.uaPreset = ua.getSelectedItemPosition();
        s.screenPreset = screen.getSelectedItemPosition();
        s.localePreset = locale.getSelectedItemPosition();
        s.canvasSpoof = canvas.isChecked();
        s.adBlock = adBlock.isChecked();
        s.autoClearCache = autoClear.isChecked();
        String pinText = pin.getText().toString().trim();
        if (removePin.isChecked()) {
            s.pinHash = "";
        } else if (!pinText.isEmpty()) {
            if (pinText.length() < 4 || pinText.length() > 8) {
                Toast.makeText(this, "PIN harus 4–8 digit", Toast.LENGTH_SHORT).show();
                return false;
            }
            s.pinHash = CloneStore.hashPin(clone, pinText);
        }
        CloneStore.writeSettings(this, clone, s);
        Toast.makeText(this, "Pengaturan Clone " + clone + " disimpan",
                Toast.LENGTH_SHORT).show();
        return true;
    }

    // ---------------- Cache ----------------

    private void clearAllCaches() {
        int cleared = 0;
        try { cleared += deleteRecursive(getCacheDir()) ? 1 : 0; }
        catch (Exception ignored) {}
        File dataDir = getDataDir();
        if (dataDir != null) {
            File[] children = dataDir.listFiles();
            if (children != null) {
                for (File child : children) {
                    if (child.getName().startsWith("app_webview")) {
                        File[] subs = child.listFiles();
                        if (subs != null) {
                            for (File sub : subs) {
                                String n = sub.getName().toLowerCase();
                                if (n.contains("cache")) {
                                    if (deleteRecursive(sub)) cleared++;
                                }
                            }
                        }
                    }
                }
            }
        }
        Toast.makeText(this, "Cache dibersihkan (" + cleared + " folder)",
                Toast.LENGTH_SHORT).show();
    }

    private boolean deleteRecursive(File f) {
        if (f == null || !f.exists()) return false;
        boolean ok = true;
        if (f.isDirectory()) {
            File[] kids = f.listFiles();
            if (kids != null) for (File k : kids) ok &= deleteRecursive(k);
        }
        return f.delete() && ok;
    }
}
