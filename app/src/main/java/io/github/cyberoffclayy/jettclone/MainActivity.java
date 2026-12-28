package io.github.cyberoffclayy.jettclone;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * Layar utama: daftar 8 clone. Proses ini TIDAK membuat WebView,
 * jadi aplikasi terbuka cepat dan ringan. WebView baru dibuat saat
 * sebuah clone benar-benar dibuka.
 */
public class MainActivity extends Activity {

    static final int BG = 0xFF101418;
    static final int CARD = 0xFF1B222B;
    static final int TEXT = 0xFFF2F5F8;
    static final int MUTED = 0xFF9FB0BE;
    static final int ACCENT = 0xFF2EC4B6;

    private static final Class<?>[] CLONE_ACTIVITIES = {
            Clone1Activity.class, Clone2Activity.class,
            Clone3Activity.class, Clone4Activity.class,
            Clone5Activity.class, Clone6Activity.class,
            Clone7Activity.class, Clone8Activity.class
    };

    private GridLayout grid;

    private int dp(float v) {
        return (int) TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        root.setPadding(dp(20), dp(28), dp(20), dp(20));

        TextView title = new TextView(this);
        title.setText("JettClone");
        title.setTextColor(TEXT);
        title.setTextSize(30);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("Satu aplikasi, 8 browser clone. Setiap clone punya "
                + "cookie dan sesi login sendiri, jadi bisa login akun berbeda "
                + "di situs yang sama secara bersamaan.");
        subtitle.setTextColor(MUTED);
        subtitle.setTextSize(14);
        subtitle.setPadding(0, dp(6), 0, dp(18));
        root.addView(subtitle);

        grid = new GridLayout(this);
        grid.setColumnCount(2);

        ScrollView scroll = new ScrollView(this);
        scroll.addView(grid);
        root.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        TextView footer = new TextView(this);
        footer.setText("Tip ringan: tutup clone yang tidak dipakai dari layar "
                + "aplikasi terakhir (recent apps). Sesi login tetap tersimpan.");
        footer.setTextColor(MUTED);
        footer.setTextSize(12);
        footer.setPadding(0, dp(14), 0, 0);
        root.addView(footer);

        setContentView(root);
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Baca ulang nama & situs terakhir tiap clone (ditulis proses clone).
        buildCards();
    }

    private void buildCards() {
        grid.removeAllViews();
        for (int i = 1; i <= CloneStore.CLONE_COUNT; i++) {
            final int clone = i;
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(dp(16), dp(16), dp(16), dp(16));
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(CARD);
            bg.setCornerRadius(dp(16));
            bg.setStroke(dp(1), 0xFF2A3542);
            card.setBackground(bg);
            card.setClickable(true);
            card.setFocusable(true);

            TextView num = new TextView(this);
            num.setText(String.valueOf(clone));
            num.setTextColor(ACCENT);
            num.setTextSize(26);
            num.setTypeface(Typeface.DEFAULT_BOLD);
            card.addView(num);

            TextView name = new TextView(this);
            name.setText(CloneStore.readName(this, clone));
            name.setTextColor(TEXT);
            name.setTextSize(17);
            name.setTypeface(Typeface.DEFAULT_BOLD);
            name.setSingleLine(true);
            card.addView(name);

            TextView desc = new TextView(this);
            String last = CloneStore.readLastUrl(this, clone);
            String host = null;
            if (last != null) {
                try {
                    host = Uri.parse(last).getHost();
                } catch (Exception ignored) {
                }
            }
            desc.setText(host != null
                    ? "Terakhir: " + host
                    : "Cookie & sesi terpisah");
            desc.setTextColor(MUTED);
            desc.setTextSize(12);
            desc.setSingleLine(true);
            desc.setPadding(0, dp(4), 0, 0);
            card.addView(desc);

            card.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    startActivity(new Intent(MainActivity.this,
                            CLONE_ACTIVITIES[clone - 1]));
                }
            });

            GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
            lp.width = 0;
            lp.height = GridLayout.LayoutParams.WRAP_CONTENT;
            lp.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
            lp.setMargins(dp(6), dp(6), dp(6), dp(6));
            card.setLayoutParams(lp);
            grid.addView(card);
        }
    }
}
