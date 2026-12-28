package io.github.cyberoffclayy.jettclone;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

/** Bahasa visual JettClone v2: gelap teal premium, kartu kaca, aksen mint. */
final class Ui {
    static final int BG = 0xFF06110F;
    static final int BG2 = 0xFF0A1F1C;
    static final int CARD = 0xE6122422;
    static final int CARD2 = 0xE6182E2B;
    static final int STROKE = 0x5534E0C0;
    static final int TEXT = 0xFFF2F7F5;
    static final int MUTED = 0xFF9DB8B2;
    static final int ACCENT = 0xFF2EE6C8;
    static final int ACCENT_DARK = 0xFF06302A;
    static final int DANGER = 0xFFFF6B6B;

    private Ui() {}

    static int dp(Context c, float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                c.getResources().getDisplayMetrics());
    }

    static GradientDrawable bgGradient() {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF0C2B27, 0xFF06110F, 0xFF04100E});
        return g;
    }

    static GradientDrawable rounded(int color, float radiusDp, Context c) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(c, radiusDp));
        return g;
    }

    static GradientDrawable cardBg(Context c) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{CARD2, CARD});
        g.setCornerRadius(dp(c, 18));
        g.setStroke(Math.max(1, dp(c, 1)), STROKE);
        return g;
    }

    /**
     * Ripple + animasi tekan halus (scale 0.97) untuk efek sentuhan
     * yang smooth. Animasi ringan berbasis properti, aman di HP kentang.
     */
    static void ripple(final View v, Context c, float radiusDp) {
        GradientDrawable mask = rounded(Color.WHITE, radiusDp, c);
        RippleDrawable r = new RippleDrawable(
                ColorStateList.valueOf(0x332EE6C8), null, mask);
        v.setForeground(r);
        v.setClickable(true);
        v.setOnTouchListener(new View.OnTouchListener() {
            @Override public boolean onTouch(View view, MotionEvent e) {
                switch (e.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        view.animate().scaleX(0.97f).scaleY(0.97f)
                                .setDuration(90)
                                .setInterpolator(new DecelerateInterpolator())
                                .start();
                        break;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        view.animate().scaleX(1f).scaleY(1f)
                                .setDuration(160)
                                .setInterpolator(new DecelerateInterpolator())
                                .start();
                        break;
                    default:
                        break;
                }
                return false; // klik & ripple tetap jalan
            }
        });
    }

    static TextView text(Context c, String s, float size, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    static Button pill(Context c, String s, boolean primary) {
        Button b = new Button(c);
        b.setText(s);
        b.setTextSize(13);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setAllCaps(false);
        b.setTextColor(primary ? 0xFF03211C : TEXT);
        b.setBackground(primary
                ? rounded(ACCENT, 999, c)
                : strokePill(c));
        b.setPadding(dp(c, 20), dp(c, 7), dp(c, 20), dp(c, 7));
        b.setMinHeight(dp(c, 40));
        b.setMinimumHeight(dp(c, 40));
        b.setMinWidth(dp(c, 68));
        ripple(b, c, 999);
        return b;
    }

    static GradientDrawable strokePill(Context c) {
        GradientDrawable g = rounded(0xCC122422, 999, c);
        g.setStroke(Math.max(1, dp(c, 1)), STROKE);
        return g;
    }

    static Button chip(Context c, String s, boolean active) {
        Button b = new Button(c);
        b.setText(s);
        b.setTextSize(12);
        b.setAllCaps(false);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextColor(active ? ACCENT : MUTED);
        GradientDrawable g = rounded(active ? 0xFF0A3A33 : 0x00000000, 999, c);
        if (active) g.setStroke(Math.max(1, dp(c, 1)), STROKE);
        b.setBackground(g);
        b.setPadding(dp(c, 14), dp(c, 6), dp(c, 14), dp(c, 6));
        b.setMinHeight(dp(c, 36));
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        ripple(b, c, 999);
        return b;
    }

    static Switch toggle(Context c, boolean checked) {
        Switch s = new Switch(c);
        s.setChecked(checked);
        s.setShowText(false);
        s.setThumbTintList(new ColorStateList(
                new int[][]{{android.R.attr.state_checked}, {}},
                new int[]{Color.WHITE, 0xFFB9CFC9}));
        s.setTrackTintList(new ColorStateList(
                new int[][]{{android.R.attr.state_checked}, {}},
                new int[]{0xFF00C896, 0xFF2A3F3B}));
        return s;
    }

    static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    static LinearLayout col(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setGravity(Gravity.TOP | Gravity.START);
        return l;
    }

    /**
     * Spacer fleksibel untuk row. WAJIB tinggi eksplisit 1dp:
     * View polos dengan tinggi WRAP_CONTENT diukur setinggi spec AT_MOST
     * (View.getDefaultSize), sehingga row-nya memenuhi layar dan
     * mendorong saudara-saudaranya keluar layar (bug beranda v2.0).
     */
    static View spacer(Context c) {
        View v = new View(c);
        v.setLayoutParams(new LinearLayout.LayoutParams(0, dp(c, 1), 1f));
        return v;
    }

    static LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
    }

    static LinearLayout.LayoutParams wrapWrap() {
        return new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
    }

    static LinearLayout.LayoutParams lp(int w, int h) {
        return new LinearLayout.LayoutParams(w, h);
    }

    static LinearLayout.LayoutParams weight(float w) {
        return new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, w);
    }
}
