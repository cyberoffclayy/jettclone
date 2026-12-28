package io.github.cyberoffclayy.jettclone;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;
import android.view.animation.DecelerateInterpolator;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

/** Bahasa visual JettClone v2: gelap teal premium, kartu kaca, aksen mint. */
final class Ui {
    static final int BG = 0xFF06110F;
    static final int BG2 = 0xFF0A1F1C;
    // Opaque (bukan semi-transparan) agar scroll tidak membayar
    // blending/overdraw di tiap frame.
    static final int CARD = 0xFF122422;
    static final int CARD2 = 0xFF182E2B;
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
    /** Interpolator bersama: tanpa alokasi baru tiap sentuhan. */
    static final DecelerateInterpolator EASE_OUT =
            new DecelerateInterpolator(1.6f);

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
                        // ViewPropertyAnimator jalan di vsync
                        // (Choreographer); withLayer mempromosikan
                        // layer hardware hanya selama animasi.
                        view.animate().cancel();
                        view.animate().scaleX(0.97f).scaleY(0.97f)
                                .setDuration(80)
                                .setInterpolator(EASE_OUT)
                                .withLayer()
                                .start();
                        break;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        view.animate().cancel();
                        view.animate().scaleX(1f).scaleY(1f)
                                .setDuration(150)
                                .setInterpolator(EASE_OUT)
                                .withLayer()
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

    // ---------------- Toolbar vs keyboard ----------------

    private static class BarState {
        boolean hidden;
        int height;
        int topMargin;
        int bottomMargin;
        ValueAnimator animator;
    }

    /**
     * Sembunyikan bar bawah (toolbar clone / nav utama) saat keyboard
     * tampil, tampilkan lagi saat keyboard turun.
     *
     * Tanpa ini, dengan adjustResize bar ikut naik ke atas keyboard dan
     * menutupi konten di bawahnya (mis. tombol "Berikutnya" halaman
     * login Google). Bar disembunyikan dengan menganimasikan tinggi +
     * margin + alpha ke 0 lalu GONE, sehingga area konten (WebView)
     * membesar halus dan tombol halaman web tidak tertutup. Header dan
     * address bar tidak disentuh, tetap terlihat.
     *
     * Deteksi: WindowInsets IME di API 30+, fallback membandingkan
     * visible display frame untuk Android 9-10 (minSdk 28). State
     * dijaga agar event beruntun selama animasi keyboard tidak
     * memicu animasi berulang (anti-flicker).
     */
    static void hideBarWhenKeyboard(final View root, final View bar) {
        final BarState st = new BarState();
        if (Build.VERSION.SDK_INT >= 30) {
            root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
                @Override
                public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                    boolean ime = insets.isVisible(WindowInsets.Type.ime())
                            || insets.getInsets(WindowInsets.Type.ime()).bottom
                                    > dp(v.getContext(), 80);
                    setBarHidden(bar, st, ime);
                    return insets; // jangan dikonsumsi, layout tetap normal
                }
            });
        } else {
            root.getViewTreeObserver().addOnGlobalLayoutListener(
                    new android.view.ViewTreeObserver.OnGlobalLayoutListener() {
                        @Override
                        public void onGlobalLayout() {
                            Rect r = new Rect();
                            root.getWindowVisibleDisplayFrame(r);
                            int screenH = root.getRootView().getHeight();
                            int keypadH = screenH - r.bottom;
                            setBarHidden(bar, st, screenH > 0
                                    && keypadH > screenH * 0.15);
                        }
                    });
        }
    }

    private static void setBarHidden(final View bar, final BarState st,
                                     final boolean hidden) {
        if (st.hidden == hidden) return;
        st.hidden = hidden;
        if (st.animator != null) st.animator.cancel();
        if (!(bar.getLayoutParams() instanceof LinearLayout.LayoutParams)) {
            bar.setVisibility(hidden ? View.GONE : View.VISIBLE);
            return;
        }
        final LinearLayout.LayoutParams lp =
                (LinearLayout.LayoutParams) bar.getLayoutParams();
        final int fromH = Math.max(0, bar.getHeight());
        final int fromTop = lp.topMargin;
        final int fromBottom = lp.bottomMargin;
        final float fromAlpha = bar.getAlpha();
        final float fromTy = bar.getTranslationY();
        final int toH;
        final int toTop;
        final int toBottom;
        final float toAlpha;
        final float toTy;
        if (hidden) {
            if (fromH > 0) {
                st.height = fromH;
                st.topMargin = fromTop;
                st.bottomMargin = fromBottom;
            }
            toH = 0;
            toTop = 0;
            toBottom = 0;
            toAlpha = 0f;
            toTy = dp(bar.getContext(), 24);
        } else {
            bar.setVisibility(View.VISIBLE);
            if (st.height <= 0) {
                // Belum pernah disembunyikan: pulihkan apa adanya.
                lp.height = LinearLayout.LayoutParams.WRAP_CONTENT;
                bar.setAlpha(1f);
                bar.setTranslationY(0f);
                bar.requestLayout();
                return;
            }
            toH = st.height;
            toTop = st.topMargin;
            toBottom = st.bottomMargin;
            toAlpha = 1f;
            toTy = 0f;
        }
        ValueAnimator anim = ValueAnimator.ofFloat(0f, 1f);
        anim.setDuration(180);
        anim.setInterpolator(EASE_OUT);
        anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator a) {
                float f = (Float) a.getAnimatedValue();
                int h = Math.round(fromH + (toH - fromH) * f);
                int top = Math.round(fromTop + (toTop - fromTop) * f);
                int bottom = Math.round(
                        fromBottom + (toBottom - fromBottom) * f);
                bar.setAlpha(fromAlpha + (toAlpha - fromAlpha) * f);
                bar.setTranslationY(fromTy + (toTy - fromTy) * f);
                // requestLayout hanya bila ukuran benar-benar berubah
                // frame ini; hindari layout thrash sia-sia.
                if (h != lp.height || top != lp.topMargin
                        || bottom != lp.bottomMargin) {
                    lp.height = h;
                    lp.topMargin = top;
                    lp.bottomMargin = bottom;
                    bar.requestLayout();
                }
            }
        });
        anim.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator a) {
                if (st.hidden) {
                    bar.setVisibility(View.GONE);
                } else {
                    // Kembali ke WRAP_CONTENT agar adaptif rotasi/font.
                    lp.height = LinearLayout.LayoutParams.WRAP_CONTENT;
                    lp.topMargin = st.topMargin;
                    lp.bottomMargin = st.bottomMargin;
                    bar.setAlpha(1f);
                    bar.setTranslationY(0f);
                    bar.requestLayout();
                }
            }
        });
        st.animator = anim;
        anim.start();
    }
}
