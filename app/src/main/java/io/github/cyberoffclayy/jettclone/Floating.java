package io.github.cyberoffclayy.jettclone;

import android.Manifest;
import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.widget.Toast;

import java.util.List;

/**
 * Peluncur jendela ngambang per clone.
 *
 * Jendela dijalankan oleh FloatingCloneNService di proses clone-nya
 * sendiri (:cloneN), jadi cookie/sesi tetap terpisah persis seperti
 * clone biasa. Beberapa clone bisa ngambang bersamaan di atas
 * aplikasi lain (minimal 2 sesuai kebutuhan, sampai 8 secara desain).
 */
final class Floating {

    private Floating() {}

    static final Class<?>[] SERVICES = {
            FloatingClone1Service.class, FloatingClone2Service.class,
            FloatingClone3Service.class, FloatingClone4Service.class,
            FloatingClone5Service.class, FloatingClone6Service.class,
            FloatingClone7Service.class, FloatingClone8Service.class
    };

    private static final int REQ_NOTIFICATIONS = 2001;
    /** Di atas jumlah ini, beri peringatan RAM sebelum membuka lagi. */
    private static final int RAM_WARN_AT = 3;

    static boolean canOverlay(Context ctx) {
        return Settings.canDrawOverlays(ctx);
    }

    /** Apakah jendela ngambang clone ini sedang berjalan. */
    static boolean isRunning(Context ctx, int clone) {
        return runningClones(ctx)[clone - 1];
    }

    static int runningCount(Context ctx) {
        int n = 0;
        for (boolean b : runningClones(ctx)) if (b) n++;
        return n;
    }

    /**
     * getRunningServices memang deprecated, tapi untuk service milik
     * aplikasi sendiri hasilnya tetap dikembalikan dan itu cukup
     * untuk menghitung jendela ngambang yang aktif.
     */
    @SuppressWarnings("deprecation")
    private static boolean[] runningClones(Context ctx) {
        boolean[] out = new boolean[CloneStore.CLONE_COUNT];
        try {
            ActivityManager am = (ActivityManager)
                    ctx.getSystemService(Context.ACTIVITY_SERVICE);
            if (am == null) return out;
            List<ActivityManager.RunningServiceInfo> list =
                    am.getRunningServices(Integer.MAX_VALUE);
            if (list == null) return out;
            for (ActivityManager.RunningServiceInfo info : list) {
                String cls = info.service.getClassName();
                for (int i = 0; i < SERVICES.length; i++) {
                    if (SERVICES[i].getName().equals(cls)) out[i] = true;
                }
            }
        } catch (Exception ignored) {}
        return out;
    }

    /**
     * Buka jendela ngambang untuk clone. PIN harus sudah diverifikasi
     * pemanggil (di dalam clone: sudah terbuka; di beranda: dialog PIN
     * dulu). afterLaunch dijalankan hanya bila service benar-benar
     * dimulai (mis. menutup activity clone agar tidak ada dua WebView
     * clone yang sama aktif bersamaan).
     */
    static void launch(final Activity act, final int clone, final String url,
                       final Runnable afterLaunch) {
        launch(act, clone, url, afterLaunch, null);
    }

    /**
     * onAbort dijalankan bila jendela TIDAK jadi dibuka (izin belum
     * ada, peringatan RAM dibatalkan, service gagal start) agar
     * pemanggil bisa membatalkan persiapan pemindahan WebView.
     */
    static void launch(final Activity act, final int clone, final String url,
                       final Runnable afterLaunch, final Runnable onAbort) {
        if (!canOverlay(act)) {
            if (onAbort != null) onAbort.run();
            explainOverlayPermission(act, clone);
            return;
        }
        // Izin notifikasi Android 13+: diminta, tapi tidak menghalangi.
        // Bila ditolak, service tetap jalan, hanya notifikasinya
        // tidak tampil di panel (tetap terlihat di pengelola tugas).
        if (Build.VERSION.SDK_INT >= 33
                && act.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                        != PackageManager.PERMISSION_GRANTED) {
            try {
                act.requestPermissions(
                        new String[]{Manifest.permission.POST_NOTIFICATIONS},
                        REQ_NOTIFICATIONS);
            } catch (Exception ignored) {}
        }
        int running = runningCount(act);
        if (running >= RAM_WARN_AT && !isRunning(act, clone)) {
            new AlertDialog.Builder(act)
                    .setTitle("Sudah ada " + running + " jendela ngambang")
                    .setMessage("Setiap jendela ngambang adalah browser "
                            + "penuh dan memakai RAM serta baterai. Membuka "
                            + "terlalu banyak sekaligus bisa membuat HP "
                            + "melambat atau jendela ditutup Android.\n\n"
                            + "Tetap buka " + CloneStore.readName(act, clone)
                            + " sebagai jendela ngambang?")
                    .setPositiveButton("Tetap buka", (d, w) ->
                            start(act, clone, url, afterLaunch, onAbort))
                    .setNegativeButton("Batal", (d, w) -> {
                        if (onAbort != null) onAbort.run();
                    })
                    .show();
            return;
        }
        start(act, clone, url, afterLaunch, onAbort);
    }

    /**
     * Clone sedang ngambang dan pengguna menekan Buka di beranda:
     * perbesar jendela yang ada ke layar penuh (WebView yang sama,
     * tanpa reload), jangan buat WebView kedua.
     */
    static void expand(Context ctx, int clone) {
        try {
            Intent i = new Intent(ctx, SERVICES[clone - 1]);
            i.setAction(FloatingCloneService.ACTION_EXPAND);
            ctx.startForegroundService(i);
        } catch (Exception e) {
            Toast.makeText(ctx, "Clone gagal dibuka: " + e.getMessage(),
                    Toast.LENGTH_LONG).show();
        }
    }

    private static void start(Activity act, int clone, String url,
                              Runnable afterLaunch, Runnable onAbort) {
        try {
            Intent i = new Intent(act, SERVICES[clone - 1]);
            if (url != null && (url.startsWith("http://")
                    || url.startsWith("https://"))) {
                i.putExtra(FloatingCloneService.EXTRA_URL, url);
            }
            act.startForegroundService(i);
            Toast.makeText(act, CloneStore.readName(act, clone)
                    + " sekarang ngambang. Geser header-nya untuk memindah.",
                    Toast.LENGTH_LONG).show();
            if (afterLaunch != null) afterLaunch.run();
        } catch (Exception e) {
            if (onAbort != null) onAbort.run();
            Toast.makeText(act, "Jendela ngambang gagal dibuka: "
                    + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private static void explainOverlayPermission(final Activity act, int clone) {
        new AlertDialog.Builder(act)
                .setTitle("Izin jendela ngambang")
                .setMessage("Agar " + CloneStore.readName(act, clone)
                        + " bisa tampil sebagai jendela kecil di atas "
                        + "aplikasi lain, Android meminta izin khusus "
                        + "\"Tampil di atas aplikasi lain\".\n\n"
                        + "Ketuk \"Buka pengaturan\", aktifkan izin untuk "
                        + "JettClone, lalu kembali dan coba lagi.")
                .setPositiveButton("Buka pengaturan", (d, w) -> {
                    try {
                        Intent i = new Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:" + act.getPackageName()));
                        act.startActivity(i);
                    } catch (Exception e) {
                        try {
                            act.startActivity(new Intent(
                                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION));
                        } catch (Exception ignored) {
                            Toast.makeText(act,
                                    "Pengaturan izin tidak bisa dibuka",
                                    Toast.LENGTH_LONG).show();
                        }
                    }
                })
                .setNegativeButton("Nanti saja", null)
                .show();
    }
}
