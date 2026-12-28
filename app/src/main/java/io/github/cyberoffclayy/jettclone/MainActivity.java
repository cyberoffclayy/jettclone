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
        root.setBackground(Ui.bgGradient());

        // Header
        LinearLayout header = Ui.row(this);
        header.setPadding(Ui.dp(this, 18), Ui.dp(this, 18), Ui.dp(this, 14), Ui.dp(this, 6));
        TextView title = Ui.text(this, "JettClone", 27, Ui.TEXT, true);
        header.addView(title);
        LogoView mark = new LogoView(this, LogoView.JETT);
        LinearLayout.LayoutParams mp = Ui.lp(Ui.dp(this, 30), Ui.dp(this, 30));
        mp.leftMargin = Ui.dp(this, 4);
        header.addView(mark, mp);
        View spacer = new View(this);
        header.addView(spacer, Ui.weight(1f));
        TextView proxyChip = Ui.text(this, "◉ Proxy: Menyusul", 11, Ui.MUTED, true);
        proxyChip.setBackground(Ui.strokePill(this));
        proxyChip.setPadding(Ui.dp(this, 10), Ui.dp(this, 6), Ui.dp(this, 10), Ui.dp(this, 6));
        header.addView(proxyChip);
        Button clearCache = Ui.pill(this, "Hapus Cache", false);
        clearCache.setTextSize(12);
        LinearLayout.LayoutParams ccLp = Ui.lp(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        ccLp.leftMargin = Ui.dp(this, 8);
        clearCache.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { clearAllCaches(); }
        });
        header.addView(clearCache, ccLp);
        Button gear = Ui.pill(this, "⚙", false);
        LinearLayout.LayoutParams gLp = Ui.lp(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        gLp.leftMargin = Ui.dp(this, 8);
        gear.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showTab(3); }
        });
        header.addView(gear, gLp);
        root.addView(header);

        TextView subtitle = Ui.text(this,
                "Satu aplikasi, 8 browser clone. Setiap clone punya cookie dan sesi "
                        + "login sendiri, jadi bisa login akun berbeda di situs yang "
                        + "sama secara bersamaan.", 13, Ui.MUTED, false);
        subtitle.setPadding(Ui.dp(this, 18), Ui.dp(this, 2), Ui.dp(this, 18), Ui.dp(this, 12));
        subtitle.setLineSpacing(0, 1.25f);
        root.addView(subtitle);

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

        setContentView(root);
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
        LinearLayout page = Ui.col(this);
        page.setPadding(Ui.dp(this, 16), Ui.dp(this, 6), Ui.dp(this, 16), Ui.dp(this, 16));
        scroll.addView(page);
        content.addView(scroll);
        if (t == 0) buildHome(page);
        else if (t == 1) buildProxy(page);
        else if (t == 2) buildCookieManager(page);
        else buildGlobalSettings(page);
        buildNav();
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
        statusBar.addView(dot);
        statusBar.addView(Ui.text(this, active + " Aktif • 8 Slot", 13, Ui.TEXT, true));
        View sp = new View(this);
        statusBar.addView(sp, Ui.weight(1f));
        String[] filters = {"Semua", "Aktif", "Proxy"};
        for (int i = 0; i < 3; i++) {
            final int f = i;
            Button chip = Ui.chip(this, filters[i], filter == i);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { filter = f; showTab(0); }
            });
            statusBar.addView(chip);
        }
        page.addView(statusBar);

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
            cp.height = LinearLayout.LayoutParams.MATCH_PARENT;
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
            LinearLayout.LayoutParams fp = Ui.weight(1f);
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
        top.addView(Ui.text(this, String.valueOf(clone), 30, Ui.ACCENT, true));
        View sp = new View(this);
        top.addView(sp, Ui.weight(1f));
        Button menu = new Button(this);
        menu.setText("⋮");
        menu.setTextSize(18);
        menu.setTextColor(Ui.MUTED);
        menu.setBackgroundColor(Color.TRANSPARENT);
        menu.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 4), 0);
        Ui.ripple(menu, this, 999);
        menu.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { cloneMenu(clone); }
        });
        top.addView(menu);
        card.addView(top);

        String name = CloneStore.readName(this, clone);
        TextView nameView = Ui.text(this, name, 16, Ui.TEXT, true);
        nameView.setSingleLine(true);
        card.addView(nameView);
        String last = CloneStore.readLastUrl(this, clone);
        String host = null;
        if (last != null) {
            try { host = android.net.Uri.parse(last).getHost(); }
            catch (Exception ignored) {}
        }
        TextView desc = Ui.text(this, host != null
                ? "Terakhir: " + host : "Cookie & sesi terpisah", 12, Ui.MUTED, false);
        desc.setSingleLine(true);
        card.addView(desc);

        LinearLayout bottom = Ui.row(this);
        LinearLayout.LayoutParams bp = Ui.lp(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        bp.topMargin = Ui.dp(this, 14);
        TextView ip = Ui.text(this, "IP: Direct", 11, Ui.MUTED, true);
        ip.setBackground(Ui.strokePill(this));
        ip.setPadding(Ui.dp(this, 9), Ui.dp(this, 4), Ui.dp(this, 9), Ui.dp(this, 4));
        bottom.addView(ip);
        View sp2 = new View(this);
        bottom.addView(sp2, Ui.weight(1f));
        boolean has = CloneStore.hasSession(this, clone);
        bottom.addView(Ui.text(this, "● ", 11, has ? Ui.ACCENT : 0xFF54655F, true));
        Button open = Ui.pill(this, "Buka", has);
        open.setTextSize(12);
        open.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openClone(clone, null); }
        });
        bottom.addView(open);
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
        card.addView(Ui.text(this, title, 16, Ui.TEXT, true));
        TextView b = Ui.text(this, body, 13, Ui.MUTED, false);
        b.setPadding(0, Ui.dp(this, 6), 0, 0);
        b.setLineSpacing(0, 1.3f);
        card.addView(b);
        return card;
    }

    private void cloneMenu(final int clone) {
        String[] items = {"Pengaturan clone", "Ganti nama", "Reset sesi"};
        new AlertDialog.Builder(this)
                .setTitle(CloneStore.readName(this, clone))
                .setItems(items, (dialog, which) -> {
                    if (which == 0) showCloneSettings(clone);
                    else if (which == 1) renameClone(clone);
                    else openClone(clone, "reset");
                })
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
        Intent i = new Intent(this, CLONE_ACTIVITIES[clone - 1]);
        if (mode != null) i.putExtra("mode", mode);
        startActivity(i);
    }

    // ---------------- Proxy & IP (menyusul) ----------------

    private void buildProxy(LinearLayout page) {
        page.addView(Ui.text(this, "Proxy & IP\nManager", 30, Ui.TEXT, true));
        TextView sub = Ui.text(this,
                "Kelola server proxy & alokasi IP untuk setiap slot browser clone.",
                13, Ui.MUTED, false);
        sub.setPadding(0, Ui.dp(this, 8), 0, 0);
        page.addView(sub);
        page.addView(emptyCard("Proxy per clone menyusul",
                "Fitur ini belum aktif di JettClone v2.0. Semua clone saat ini "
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
        page.addView(Ui.text(this, "Cookie Manager", 26, Ui.TEXT, true));
        TextView sub = Ui.text(this,
                "Lihat, ekspor, impor, atau reset cookie tiap clone. "
                        + "Ekspor cookie berisi data sesi sensitif — simpan baik-baik.",
                13, Ui.MUTED, false);
        sub.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 6));
        sub.setLineSpacing(0, 1.3f);
        page.addView(sub);
        for (int i = 1; i <= CloneStore.CLONE_COUNT; i++) {
            final int clone = i;
            LinearLayout card = Ui.col(this);
            card.setBackground(Ui.cardBg(this));
            card.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 14));
            LinearLayout.LayoutParams lp = Ui.lp(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.topMargin = Ui.dp(this, 10);
            LinearLayout head = Ui.row(this);
            head.addView(Ui.text(this, String.valueOf(clone) + "  ", 20, Ui.ACCENT, true));
            LinearLayout texts = Ui.col(this);
            texts.addView(Ui.text(this, CloneStore.readName(this, clone), 15, Ui.TEXT, true));
            String last = CloneStore.readLastUrl(this, clone);
            String host = null;
            if (last != null) {
                try { host = android.net.Uri.parse(last).getHost(); }
                catch (Exception ignored) {}
            }
            texts.addView(Ui.text(this, host != null ? host : "Belum ada sesi",
                    12, Ui.MUTED, false));
            head.addView(texts, Ui.weight(1f));
            card.addView(head);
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
        page.addView(Ui.text(this, "Pengaturan", 26, Ui.TEXT, true));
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

        page.addView(emptyCard("Tentang JettClone v2.0",
                "8 browser clone dengan cookie & sesi terpisah per clone.\n"
                        + "Proxy per clone menyusul di versi berikutnya.\n"
                        + "Package: io.github.cyberoffclayy.jettclone"));
    }

    private View toggleRow(String title, String desc, Switch toggle) {
        LinearLayout row = Ui.row(this);
        row.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 10));
        LinearLayout texts = Ui.col(this);
        texts.addView(Ui.text(this, title, 14, Ui.TEXT, false));
        if (desc != null) texts.addView(Ui.text(this, desc, 12, Ui.MUTED, false));
        row.addView(texts, Ui.weight(1f));
        row.addView(toggle);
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
        scroll.addView(sheet);

        LinearLayout head = Ui.row(this);
        head.addView(Ui.text(this, "Pengaturan Clone " + clone, 20, Ui.TEXT, true));
        TextView active = Ui.text(this,
                CloneStore.hasSession(this, clone) ? "  ● Aktif" : "  ○ Belum aktif",
                12, Ui.ACCENT, true);
        head.addView(active);
        sheet.addView(head);

        sheet.addView(sectionLabel("Label Clone"));
        final EditText label = styledInput(CloneStore.readName(this, clone));
        label.setHint("Contoh: Akun Utama IG");
        sheet.addView(label);

        sheet.addView(sectionLabel("Konfigurasi Proxy & IP"));
        LinearLayout proxyRow = Ui.row(this);
        proxyRow.setBackground(Ui.cardBg(this));
        proxyRow.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
        proxyRow.addView(Ui.text(this, "Proxy khusus per clone", 14, Ui.MUTED, false),
                Ui.weight(1f));
        TextView soon = Ui.text(this, "Menyusul", 12, Ui.ACCENT, true);
        soon.setBackground(Ui.strokePill(this));
        soon.setPadding(Ui.dp(this, 10), Ui.dp(this, 4), Ui.dp(this, 10), Ui.dp(this, 4));
        proxyRow.addView(soon);
        sheet.addView(proxyRow);

        sheet.addView(sectionLabel("Sidik Jari & Perangkat (Fingerprint)"));
        final Spinner ua = styledSpinner(Fingerprint.UA_NAMES, s.uaPreset);
        LinearLayout uaRow = Ui.row(this);
        uaRow.addView(ua, Ui.weight(1f));
        Button random = Ui.pill(this, "⇄ Acak", false);
        LinearLayout.LayoutParams rLp = Ui.lp(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rLp.leftMargin = Ui.dp(this, 8);
        uaRow.addView(random, rLp);
        sheet.addView(uaRow);

        LinearLayout two = Ui.row(this);
        LinearLayout left = Ui.col(this);
        left.addView(sectionLabel("Resolusi Layar"));
        final Spinner screen = styledSpinner(Fingerprint.SCREEN_NAMES, s.screenPreset);
        left.addView(screen);
        LinearLayout right = Ui.col(this);
        right.addView(sectionLabel("Bahasa & Zona Waktu"));
        final Spinner locale = styledSpinner(Fingerprint.LOCALE_NAMES, s.localePreset);
        right.addView(locale);
        LinearLayout.LayoutParams llp = Ui.weight(1f);
        llp.rightMargin = Ui.dp(this, 5);
        two.addView(left, llp);
        LinearLayout.LayoutParams rlp2 = Ui.weight(1f);
        rlp2.leftMargin = Ui.dp(this, 5);
        two.addView(right, rlp2);
        sheet.addView(two);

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

        sheet.addView(sectionLabel("Otomatisasi & Keamanan Sesi"));
        final Switch autoClear = Ui.toggle(this, s.autoClearCache);
        sheet.addView(toggleRow("Auto-Hapus Cache Saat Tutup", null, autoClear));

        sheet.addView(sectionLabel(s.pinHash.isEmpty()
                ? "Kunci PIN untuk Clone Ini" : "Kunci PIN aktif — isi untuk mengganti"));
        final EditText pin = styledInput("");
        pin.setHint("PIN 4–8 digit (kosongkan jika tidak diubah)");
        pin.setInputType(InputType.TYPE_CLASS_NUMBER
                | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        sheet.addView(pin);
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

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(scroll)
                .create();
        holder[0] = dialog;
        dialog.show();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawable(Ui.rounded(Ui.BG2, 24, this));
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
