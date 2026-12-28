package io.github.cyberoffclayy.jettclone;

import android.content.Context;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.StringReader;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Properties;

/**
 * Penyimpanan kecil antar-proses: nama clone, URL terakhir, pengaturan
 * per clone, dan pengaturan global (clone 0).
 * File lama v1 (name/lasturl) tetap terbaca apa adanya.
 */
final class CloneStore {

    static final int CLONE_COUNT = 8;

    private CloneStore() {}

    private static File dir(Context ctx) {
        File d = new File(ctx.getFilesDir(), "jettclone");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    private static File file(Context ctx, int clone, String kind) {
        return new File(dir(ctx), "clone" + clone + "_" + kind + ".txt");
    }

    private static String read(Context ctx, int clone, String kind) {
        File f = file(ctx, clone, kind);
        if (!f.isFile()) return null;
        try (FileInputStream in = new FileInputStream(f)) {
            byte[] buf = new byte[(int) Math.min(f.length(), 65536)];
            int n = in.read(buf);
            if (n <= 0) return null;
            String s = new String(buf, 0, n, StandardCharsets.UTF_8).trim();
            return s.isEmpty() ? null : s;
        } catch (Exception e) {
            return null;
        }
    }

    private static void write(Context ctx, int clone, String kind, String value) {
        File target = file(ctx, clone, kind);
        File tmp = new File(dir(ctx), target.getName() + ".tmp");
        try (FileOutputStream out = new FileOutputStream(tmp)) {
            out.write(value.getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            return;
        }
        if (!tmp.renameTo(target)) {
            try (FileOutputStream out = new FileOutputStream(target)) {
                out.write(value.getBytes(StandardCharsets.UTF_8));
            } catch (Exception ignored) {}
            tmp.delete();
        }
    }

    static String defaultName(int clone) { return "Clone " + clone; }

    static String readName(Context ctx, int clone) {
        String name = read(ctx, clone, "name");
        return name != null ? name : defaultName(clone);
    }

    static void writeName(Context ctx, int clone, String name) {
        write(ctx, clone, "name", name);
    }

    static String readLastUrl(Context ctx, int clone) {
        return read(ctx, clone, "lasturl");
    }

    static void writeLastUrl(Context ctx, int clone, String url) {
        write(ctx, clone, "lasturl", url);
    }

    static void clearLastUrl(Context ctx, int clone) {
        file(ctx, clone, "lasturl").delete();
    }

    static boolean hasSession(Context ctx, int clone) {
        String u = readLastUrl(ctx, clone);
        return u != null && (u.startsWith("http://") || u.startsWith("https://"));
    }

    static final class Settings {
        int uaPreset = 0;
        int screenPreset = 0;
        int localePreset = 0;
        boolean canvasSpoof = false;
        boolean adBlock = true;
        boolean autoClearCache = false;
        String pinHash = "";

        Properties toProps() {
            Properties p = new Properties();
            p.setProperty("ua", String.valueOf(uaPreset));
            p.setProperty("screen", String.valueOf(screenPreset));
            p.setProperty("locale", String.valueOf(localePreset));
            p.setProperty("canvas", canvasSpoof ? "1" : "0");
            p.setProperty("adblock", adBlock ? "1" : "0");
            p.setProperty("autoclear", autoClearCache ? "1" : "0");
            p.setProperty("pin", pinHash == null ? "" : pinHash);
            return p;
        }

        static Settings fromProps(Properties p, Settings base) {
            Settings s = new Settings();
            s.uaPreset = parseInt(p.getProperty("ua"), base.uaPreset);
            s.screenPreset = parseInt(p.getProperty("screen"), base.screenPreset);
            s.localePreset = parseInt(p.getProperty("locale"), base.localePreset);
            s.canvasSpoof = "1".equals(p.getProperty("canvas", base.canvasSpoof ? "1" : "0"));
            s.adBlock = "1".equals(p.getProperty("adblock", base.adBlock ? "1" : "0"));
            s.autoClearCache = "1".equals(p.getProperty("autoclear", base.autoClearCache ? "1" : "0"));
            s.pinHash = p.getProperty("pin", "");
            return s;
        }

        static int parseInt(String v, int def) {
            try { return v == null ? def : Integer.parseInt(v.trim()); }
            catch (Exception e) { return def; }
        }
    }

    static Settings readGlobal(Context ctx) {
        return readSettingsRaw(ctx, 0, new Settings());
    }

    static void writeGlobal(Context ctx, Settings s) {
        writeSettingsRaw(ctx, 0, s);
    }

    static Settings readSettings(Context ctx, int clone) {
        Settings base = readGlobal(ctx);
        base.pinHash = "";
        base.uaPreset = 0; base.screenPreset = 0; base.localePreset = 0;
        base.canvasSpoof = false;
        return readSettingsRaw(ctx, clone, base);
    }

    static void writeSettings(Context ctx, int clone, Settings s) {
        writeSettingsRaw(ctx, clone, s);
    }

    private static Settings readSettingsRaw(Context ctx, int clone, Settings base) {
        String raw = read(ctx, clone, "settings");
        if (raw == null) return Settings.fromProps(new Properties(), base);
        try {
            Properties p = new Properties();
            p.load(new StringReader(raw));
            return Settings.fromProps(p, base);
        } catch (Exception e) {
            return base;
        }
    }

    private static void writeSettingsRaw(Context ctx, int clone, Settings s) {
        try {
            StringWriter w = new StringWriter();
            s.toProps().store(w, "jettclone");
            write(ctx, clone, "settings", w.toString());
        } catch (Exception ignored) {}
    }

    // ---------------- Geometri jendela ngambang ----------------

    /** Posisi & ukuran terakhir jendela ngambang per clone (px). -1 = belum ada. */
    static final class FloatGeom {
        int x = -1, y = -1, w = -1, h = -1, bubbleX = -1, bubbleY = -1;
    }

    static FloatGeom readFloatGeom(Context ctx, int clone) {
        FloatGeom g = new FloatGeom();
        String raw = read(ctx, clone, "floatgeom");
        if (raw == null) return g;
        try {
            Properties p = new Properties();
            p.load(new StringReader(raw));
            g.x = Settings.parseInt(p.getProperty("x"), -1);
            g.y = Settings.parseInt(p.getProperty("y"), -1);
            g.w = Settings.parseInt(p.getProperty("w"), -1);
            g.h = Settings.parseInt(p.getProperty("h"), -1);
            g.bubbleX = Settings.parseInt(p.getProperty("bx"), -1);
            g.bubbleY = Settings.parseInt(p.getProperty("by"), -1);
        } catch (Exception ignored) {}
        return g;
    }

    static void writeFloatGeom(Context ctx, int clone, FloatGeom g) {
        try {
            Properties p = new Properties();
            p.setProperty("x", String.valueOf(g.x));
            p.setProperty("y", String.valueOf(g.y));
            p.setProperty("w", String.valueOf(g.w));
            p.setProperty("h", String.valueOf(g.h));
            p.setProperty("bx", String.valueOf(g.bubbleX));
            p.setProperty("by", String.valueOf(g.bubbleY));
            StringWriter w = new StringWriter();
            p.store(w, "jettclone float");
            write(ctx, clone, "floatgeom", w.toString());
        } catch (Exception ignored) {}
    }

    static String hashPin(int clone, String pin) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] d = md.digest(("jettclone:" + clone + ":" + pin)
                    .getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : d) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            return "";
        }
    }
}
