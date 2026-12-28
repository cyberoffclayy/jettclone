package io.github.cyberoffclayy.jettclone;

import android.content.Context;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;

/**
 * Penyimpanan kecil antar-proses: nama clone dan URL terakhir.
 *
 * SharedPreferences tidak aman dipakai dari banyak proses, jadi kita pakai
 * satu file kecil per clone per data. Clone N hanya menulis file miliknya,
 * proses utama hanya membaca. Penulisan lewat file sementara lalu rename
 * supaya pembaca tidak pernah melihat file setengah jadi.
 */
final class CloneStore {

    static final int CLONE_COUNT = 8;

    private CloneStore() {
    }

    private static File dir(Context ctx) {
        File d = new File(ctx.getFilesDir(), "jettclone");
        if (!d.exists()) {
            //noinspection ResultOfMethodCallIgnored
            d.mkdirs();
        }
        return d;
    }

    private static File file(Context ctx, int clone, String kind) {
        return new File(dir(ctx), "clone" + clone + "_" + kind + ".txt");
    }

    private static String read(Context ctx, int clone, String kind) {
        File f = file(ctx, clone, kind);
        if (!f.isFile()) return null;
        try (FileInputStream in = new FileInputStream(f)) {
            byte[] buf = new byte[(int) Math.min(f.length(), 8192)];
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
            // Rename gagal (jarang): tulis langsung sebagai cadangan.
            try (FileOutputStream out = new FileOutputStream(target)) {
                out.write(value.getBytes(StandardCharsets.UTF_8));
            } catch (Exception ignored) {
            }
            //noinspection ResultOfMethodCallIgnored
            tmp.delete();
        }
    }

    static String defaultName(int clone) {
        return "Clone " + clone;
    }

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
        //noinspection ResultOfMethodCallIgnored
        file(ctx, clone, "lasturl").delete();
    }
}
