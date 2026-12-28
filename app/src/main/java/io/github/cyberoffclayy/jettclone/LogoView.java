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

    private void drawJett(Canvas cv, float cx, float cy, float s) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        // J berlapis: lapisan belakang redup, depan mint terang + titik.
        p.setColor(0x662EE6C8);
        p.setStrokeWidth(s * 0.09f);
        Path back = new Path();
        back.moveTo(cx + s * 0.30f, cy - s * 0.28f);
        back.lineTo(cx + s * 0.30f, cy + s * 0.16f);
        back.arcTo(new RectF(cx - s * 0.22f, cy - s * 0.10f,
                cx + s * 0.30f, cy + s * 0.42f), 0, 180);
        cv.drawPath(back, p);
        p.setColor(Ui.ACCENT);
        p.setStrokeWidth(s * 0.115f);
        Path front = new Path();
        front.moveTo(cx + s * 0.14f, cy - s * 0.38f);
        front.lineTo(cx + s * 0.14f, cy + s * 0.10f);
        front.arcTo(new RectF(cx - s * 0.34f, cy - s * 0.14f,
                cx + s * 0.14f, cy + s * 0.34f), 0, 180);
        cv.drawPath(front, p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFF0D79A);
        cv.drawCircle(cx + s * 0.30f, cy - s * 0.40f, s * 0.075f, p);
    }

    private void drawGoogle(Canvas cv, float cx, float cy, float s) {
        float r = s * 0.36f;
        RectF box = new RectF(cx - r, cy - r, cx + r, cy + r);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(s * 0.17f);
        p.setStrokeCap(Paint.Cap.BUTT);
        p.setColor(0xFFEA4335); cv.drawArc(box, 180, 90, false, p);
        p.setColor(0xFFFBBC05); cv.drawArc(box, 90, 90, false, p);
        p.setColor(0xFF34A853); cv.drawArc(box, 20, 70, false, p);
        p.setColor(0xFF4285F4); cv.drawArc(box, -55, 75, false, p);
        p.setStyle(Paint.Style.FILL);
        cv.drawRect(cx, cy - s * 0.085f, cx + r + s * 0.085f, cy + s * 0.085f, p);
    }

    private void drawYouTube(Canvas cv, float cx, float cy, float s) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFFF0000);
        cv.drawRoundRect(new RectF(cx - s * 0.44f, cy - s * 0.31f,
                cx + s * 0.44f, cy + s * 0.31f), s * 0.14f, s * 0.14f, p);
        p.setColor(Color.WHITE);
        Path tri = new Path();
        tri.moveTo(cx - s * 0.11f, cy - s * 0.16f);
        tri.lineTo(cx - s * 0.11f, cy + s * 0.16f);
        tri.lineTo(cx + s * 0.18f, cy);
        tri.close();
        cv.drawPath(tri, p);
    }

    private void drawFacebook(Canvas cv, float cx, float cy, float s) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFF1877F2);
        cv.drawCircle(cx, cy, s * 0.44f, p);
        p.setColor(Color.WHITE);
        p.setTypeface(Typeface.DEFAULT_BOLD);
        p.setTextSize(s * 0.72f);
        p.setTextAlign(Paint.Align.CENTER);
        cv.drawText("f", cx + s * 0.06f, cy + s * 0.38f, p);
    }

    private void drawInstagram(Canvas cv, float cx, float cy, float s) {
        p.setStyle(Paint.Style.FILL);
        p.setShader(new LinearGradient(cx - s / 2, cy + s / 2, cx + s / 2, cy - s / 2,
                new int[]{0xFFFEDA75, 0xFFFA7E1E, 0xFFD62976, 0xFF962FBF},
                null, Shader.TileMode.CLAMP));
        cv.drawRoundRect(new RectF(cx - s * 0.42f, cy - s * 0.42f,
                cx + s * 0.42f, cy + s * 0.42f), s * 0.24f, s * 0.24f, p);
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        p.setColor(Color.WHITE);
        p.setStrokeWidth(s * 0.07f);
        cv.drawCircle(cx, cy, s * 0.19f, p);
        p.setStyle(Paint.Style.FILL);
        cv.drawCircle(cx + s * 0.26f, cy - s * 0.26f, s * 0.055f, p);
    }

    private void drawWhatsApp(Canvas cv, float cx, float cy, float s) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFF25D366);
        cv.drawCircle(cx, cy, s * 0.44f, p);
        p.setColor(Color.WHITE);
        Path bubble = new Path();
        bubble.addCircle(cx, cy - s * 0.03f, s * 0.27f, Path.Direction.CW);
        cv.drawPath(bubble, p);
        Path tail = new Path();
        tail.moveTo(cx - s * 0.20f, cy + s * 0.16f);
        tail.lineTo(cx - s * 0.30f, cy + s * 0.34f);
        tail.lineTo(cx - s * 0.04f, cy + s * 0.24f);
        tail.close();
        cv.drawPath(tail, p);
        p.setColor(0xFF25D366);
        p.setTypeface(Typeface.DEFAULT_BOLD);
        p.setTextSize(s * 0.34f);
        p.setTextAlign(Paint.Align.CENTER);
        cv.drawText("✆", cx, cy + s * 0.10f, p);
    }

    private void drawX(Canvas cv, float cx, float cy, float s) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFF111111);
        cv.drawCircle(cx, cy, s * 0.44f, p);
        p.setColor(Color.WHITE);
        p.setTypeface(Typeface.DEFAULT_BOLD);
        p.setTextSize(s * 0.58f);
        p.setTextAlign(Paint.Align.CENTER);
        cv.drawText("X", cx, cy + s * 0.21f, p);
    }

    private void drawTikTok(Canvas cv, float cx, float cy, float s) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFF111111);
        cv.drawCircle(cx, cy, s * 0.44f, p);
        p.setTypeface(Typeface.DEFAULT_BOLD);
        p.setTextSize(s * 0.62f);
        p.setTextAlign(Paint.Align.CENTER);
        p.setColor(0xFF25F4EE);
        cv.drawText("♪", cx - s * 0.035f, cy + s * 0.24f, p);
        p.setColor(0xFFFE2C55);
        cv.drawText("♪", cx + s * 0.035f, cy + s * 0.24f, p);
        p.setColor(Color.WHITE);
        cv.drawText("♪", cx, cy + s * 0.24f, p);
    }

    private void drawTelegram(Canvas cv, float cx, float cy, float s) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFF26A5E4);
        cv.drawCircle(cx, cy, s * 0.44f, p);
        p.setColor(Color.WHITE);
        Path plane = new Path();
        plane.moveTo(cx + s * 0.30f, cy - s * 0.24f);
        plane.lineTo(cx - s * 0.30f, cy - s * 0.02f);
        plane.lineTo(cx - s * 0.10f, cy + s * 0.06f);
        plane.lineTo(cx - s * 0.05f, cy + s * 0.28f);
        plane.lineTo(cx + s * 0.04f, cy + s * 0.14f);
        plane.lineTo(cx + s * 0.18f, cy + s * 0.24f);
        plane.close();
        cv.drawPath(plane, p);
    }
}
