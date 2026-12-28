package io.github.cyberoffclayy.jettclone;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.View;

/**
 * Logo situs digambar sendiri dengan Canvas dan ditanam lokal di APK.
 * Tidak mengambil gambar dari internet (terbukti tidak muncul di HP).
 */
final class LogoView extends View {

    static final int JETT = 0, GOOGLE = 1, YOUTUBE = 2, FACEBOOK = 3,
            INSTAGRAM = 4, WHATSAPP = 5, X = 6, TIKTOK = 7, TELEGRAM = 8;

    private final int kind;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    // Objek gambar dipakai ulang: onDraw tidak mengalokasi apa pun,
    // penting saat logo ikut ter-scroll 60fps.
    private final Path path = new Path();
    private final RectF rect = new RectF();
    private LinearGradient igShader;
    private float igShaderKey = -1f;
    private LinearGradient jettShader;
    private float jettShaderKey = -1f;

    private RectF rect(float l, float t, float r, float b) {
        rect.set(l, t, r, b);
        return rect;
    }

    LogoView(Context c, int kind) {
        super(c);
        this.kind = kind;
    }

    @Override
    protected void onDraw(Canvas cv) {
        super.onDraw(cv);
        float w = getWidth(), h = getHeight();
        float s = Math.min(w, h);
        float cx = w / 2f, cy = h / 2f;
        p.reset();
        p.setAntiAlias(true);
        switch (kind) {
            case JETT: drawJett(cv, cx, cy, s); break;
            case GOOGLE: drawGoogle(cv, cx, cy, s); break;
            case YOUTUBE: drawYouTube(cv, cx, cy, s); break;
            case FACEBOOK: drawFacebook(cv, cx, cy, s); break;
            case INSTAGRAM: drawInstagram(cv, cx, cy, s); break;
            case WHATSAPP: drawWhatsApp(cv, cx, cy, s); break;
            case X: drawX(cv, cx, cy, s); break;
            case TIKTOK: drawTikTok(cv, cx, cy, s); break;
            case TELEGRAM: drawTelegram(cv, cx, cy, s); break;
        }
    }

    /**
     * Logo B pilihan Rohan: dua jendela clone tumpang tindih di atas
     * latar gradasi gelap teal membulat. Proporsi persis konsep
     * (viewBox 100): rect belakang x24 y24 42x42 rx12 garis #2dd4bf,
     * rect depan x38 y38 42x42 rx12 isian teal transparan garis
     * #99f6e4, ketebalan garis 7.
     */
    private void drawJett(Canvas cv, float cx, float cy, float s) {
        float u = s / 100f;
        float ox = cx - s / 2f, oy = cy - s / 2f;
        if (jettShader == null || jettShaderKey != s) {
            jettShaderKey = s;
            jettShader = new LinearGradient(ox, oy, ox + s, oy + s,
                    0xFF0A2E35, 0xFF04141A, Shader.TileMode.CLAMP);
        }
        p.setStyle(Paint.Style.FILL);
        p.setShader(jettShader);
        cv.drawRoundRect(rect(ox, oy, ox + s, oy + s),
                24f * u, 24f * u, p);
        p.setShader(null);
        // Jendela belakang.
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(7f * u);
        p.setColor(0xFF2DD4BF);
        cv.drawRoundRect(rect(ox + 24f * u, oy + 24f * u,
                ox + 66f * u, oy + 66f * u), 12f * u, 12f * u, p);
        // Jendela depan: isian teal transparan + garis terang.
        p.setStyle(Paint.Style.FILL);
        p.setColor(0x2E2DD4BF);
        cv.drawRoundRect(rect(ox + 38f * u, oy + 38f * u,
                ox + 80f * u, oy + 80f * u), 12f * u, 12f * u, p);
        p.setStyle(Paint.Style.STROKE);
        p.setColor(0xFF99F6E4);
        cv.drawRoundRect(rect(ox + 38f * u, oy + 38f * u,
                ox + 80f * u, oy + 80f * u), 12f * u, 12f * u, p);
    }

    private void drawGoogle(Canvas cv, float cx, float cy, float s) {
        // G empat warna: merah atas, kuning kiri, hijau bawah, biru
        // kanan + palang horizontal ke tengah. Segmen bertemu rapi
        // tanpa celah/tumpang tindih, glyph besar memenuhi tile.
        float r = s * 0.345f;
        RectF box = rect(cx - r, cy - r, cx + r, cy + r);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(s * 0.17f);
        p.setStrokeCap(Paint.Cap.BUTT);
        p.setColor(0xFFEA4335); cv.drawArc(box, 195, 120, false, p);
        p.setColor(0xFF4285F4); cv.drawArc(box, -45, 90, false, p);
        p.setColor(0xFF34A853); cv.drawArc(box, 45, 80, false, p);
        p.setColor(0xFFFBBC05); cv.drawArc(box, 125, 70, false, p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFF4285F4);
        float barH = s * 0.085f;
        cv.drawRect(cx - s * 0.01f, cy - barH, cx + r + s * 0.085f,
                cy + barH, p);
    }

    private void drawYouTube(Canvas cv, float cx, float cy, float s) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFFF0000);
        cv.drawRoundRect(rect(cx - s * 0.44f, cy - s * 0.315f,
                cx + s * 0.44f, cy + s * 0.315f), s * 0.16f, s * 0.16f, p);
        p.setColor(Color.WHITE);
        Path tri = path; tri.reset();
        tri.moveTo(cx - s * 0.10f, cy - s * 0.155f);
        tri.lineTo(cx - s * 0.10f, cy + s * 0.155f);
        tri.lineTo(cx + s * 0.175f, cy);
        tri.close();
        cv.drawPath(tri, p);
    }

    private void drawFacebook(Canvas cv, float cx, float cy, float s) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFF1877F2);
        cv.drawCircle(cx, cy, s * 0.44f, p);
        p.setColor(Color.WHITE);
        p.setTypeface(Typeface.DEFAULT_BOLD);
        p.setTextSize(s * 0.76f);
        p.setTextAlign(Paint.Align.CENTER);
        cv.drawText("f", cx + s * 0.05f, cy + s * 0.40f, p);
    }

    private void drawInstagram(Canvas cv, float cx, float cy, float s) {
        p.setStyle(Paint.Style.FILL);
        if (igShader == null || igShaderKey != s) {
            igShaderKey = s;
            igShader = new LinearGradient(cx - s / 2, cy + s / 2,
                    cx + s / 2, cy - s / 2,
                    new int[]{0xFFFEDA75, 0xFFFA7E1E, 0xFFD62976,
                            0xFF962FBF},
                    null, Shader.TileMode.CLAMP);
        }
        p.setShader(igShader);
        cv.drawRoundRect(rect(cx - s * 0.42f, cy - s * 0.42f,
                cx + s * 0.42f, cy + s * 0.42f), s * 0.25f, s * 0.25f, p);
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        p.setColor(Color.WHITE);
        p.setStrokeWidth(s * 0.062f);
        cv.drawRoundRect(rect(cx - s * 0.285f, cy - s * 0.285f,
                cx + s * 0.285f, cy + s * 0.285f), s * 0.17f, s * 0.17f, p);
        cv.drawCircle(cx, cy, s * 0.145f, p);
        p.setStyle(Paint.Style.FILL);
        cv.drawCircle(cx + s * 0.20f, cy - s * 0.20f, s * 0.045f, p);
    }

    private void drawWhatsApp(Canvas cv, float cx, float cy, float s) {
        // Lingkaran hijau, gelembung chat putih berekor, gagang telepon
        // hijau digambar path sendiri (tanpa glyph font).
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFF25D366);
        cv.drawCircle(cx, cy, s * 0.44f, p);
        // Ekor gelembung di kiri-bawah.
        p.setColor(Color.WHITE);
        Path tail = path; tail.reset();
        tail.moveTo(cx - s * 0.24f, cy + s * 0.10f);
        tail.lineTo(cx - s * 0.335f, cy + s * 0.335f);
        tail.lineTo(cx - s * 0.045f, cy + s * 0.26f);
        tail.close();
        cv.drawPath(tail, p);
        // Cincin gelembung: putih luar, hijau dalam.
        cv.drawCircle(cx, cy - s * 0.015f, s * 0.305f, p);
        p.setColor(0xFF25D366);
        cv.drawCircle(cx, cy - s * 0.015f, s * 0.245f, p);
        // Gagang telepon putih di dalam gelembung.
        drawHandset(cv, cx, cy - s * 0.015f, s * 0.86f, Color.WHITE);
    }

    /** Gagang telepon klasik: lengkung tebal + dua ujung earpiece. */
    private void drawHandset(Canvas cv, float cx, float cy, float s, int color) {
        p.setColor(color);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeWidth(s * 0.085f);
        Path curve = path; curve.reset();
        curve.moveTo(cx - s * 0.145f, cy - s * 0.155f);
        curve.quadTo(cx - s * 0.175f, cy + s * 0.145f,
                cx + s * 0.155f, cy + s * 0.135f);
        cv.drawPath(curve, p);
        p.setStyle(Paint.Style.FILL);
        // Earpiece atas (tegak) dan bawah (mendatar).
        cv.drawRoundRect(rect(cx - s * 0.20f, cy - s * 0.235f,
                cx - s * 0.09f, cy - s * 0.075f), s * 0.045f, s * 0.045f, p);
        cv.drawRoundRect(rect(cx + s * 0.075f, cy + s * 0.08f,
                cx + s * 0.235f, cy + s * 0.19f), s * 0.045f, s * 0.045f, p);
    }

    private void drawX(Canvas cv, float cx, float cy, float s) {
        // Glyph X putih tegas langsung di tile gelap seragam.
        p.setColor(Color.WHITE);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.BUTT);
        p.setStrokeWidth(s * 0.115f);
        cv.drawLine(cx - s * 0.21f, cy - s * 0.25f,
                cx + s * 0.21f, cy + s * 0.25f, p);
        p.setStrokeWidth(s * 0.082f);
        cv.drawLine(cx + s * 0.21f, cy - s * 0.25f,
                cx - s * 0.21f, cy + s * 0.25f, p);
    }

    private void drawTikTok(Canvas cv, float cx, float cy, float s) {
        // Not musik besar digambar path: kepala not + tangkai + kait,
        // tiga lapis offset cyan/merah/putih khas TikTok, langsung di
        // tile gelap seragam agar offset warnanya terbaca.
        drawNote(cv, cx - s * 0.038f, cy - s * 0.022f, s, 0xFF25F4EE);
        drawNote(cv, cx + s * 0.038f, cy + s * 0.022f, s, 0xFFFE2C55);
        drawNote(cv, cx, cy, s, Color.WHITE);
    }

    private void drawNote(Canvas cv, float cx, float cy, float s, int color) {
        p.setColor(color);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeWidth(s * 0.10f);
        Path stem = path; stem.reset();
        stem.moveTo(cx + s * 0.09f, cy + s * 0.16f);
        stem.lineTo(cx + s * 0.09f, cy - s * 0.33f);
        stem.quadTo(cx + s * 0.11f, cy - s * 0.12f,
                cx + s * 0.30f, cy - s * 0.09f);
        cv.drawPath(stem, p);
        // Kepala not: elips miring di kiri-bawah tangkai.
        p.setStyle(Paint.Style.FILL);
        cv.save();
        cv.rotate(-18, cx - s * 0.045f, cy + s * 0.17f);
        cv.drawOval(rect(cx - s * 0.21f, cy + s * 0.09f,
                cx + s * 0.09f, cy + s * 0.30f), p);
        cv.restore();
    }

    private void drawTelegram(Canvas cv, float cx, float cy, float s) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFF26A5E4);
        cv.drawCircle(cx, cy, s * 0.44f, p);
        // Pesawat kertas putih, pas di tengah lingkaran.
        p.setColor(Color.WHITE);
        Path plane = path; plane.reset();
        plane.moveTo(cx + s * 0.32f, cy - s * 0.26f);
        plane.lineTo(cx - s * 0.32f, cy - s * 0.02f);
        plane.lineTo(cx - s * 0.11f, cy + s * 0.07f);
        plane.lineTo(cx - s * 0.06f, cy + s * 0.30f);
        plane.lineTo(cx + s * 0.05f, cy + s * 0.15f);
        plane.lineTo(cx + s * 0.20f, cy + s * 0.26f);
        plane.close();
        cv.drawPath(plane, p);
        // Lipatan pesawat: segitiga biru muda di tengah.
        p.setColor(0xFFBFE3F7);
        Path fold = path; fold.reset();
        fold.moveTo(cx - s * 0.11f, cy + s * 0.07f);
        fold.lineTo(cx + s * 0.32f, cy - s * 0.26f);
        fold.lineTo(cx + s * 0.05f, cy + s * 0.15f);
        fold.lineTo(cx - s * 0.06f, cy + s * 0.30f);
        fold.close();
        cv.drawPath(fold, p);
    }
}
