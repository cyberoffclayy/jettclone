package io.github.cyberoffclayy.jettclone;

import android.app.Application;
import android.webkit.WebView;

/**
 * Inti isolasi JettClone.
 *
 * Setiap clone berjalan di prosesnya sendiri (:clone1 .. :clone8, lihat
 * AndroidManifest). Di sini, sebelum WebView apa pun dibuat di proses itu,
 * kita beri suffix direktori data yang berbeda lewat
 * WebView.setDataDirectorySuffix(). Akibatnya cookie, localStorage,
 * IndexedDB, cache, dan riwayat tiap clone tersimpan di folder terpisah
 * dan tidak saling bocor.
 *
 * Proses utama (daftar clone) tidak membuat WebView sama sekali, jadi
 * membuka aplikasi tetap ringan.
 */
public class JettCloneApp extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        String process = Application.getProcessName();
        if (process != null) {
            int sep = process.indexOf(':');
            if (sep >= 0 && sep + 1 < process.length()) {
                String suffix = process.substring(sep + 1); // contoh: "clone3"
                if (suffix.startsWith("clone")) {
                    // Harus dipanggil sebelum WebView pertama dibuat di proses ini.
                    WebView.setDataDirectorySuffix(suffix);
                }
            }
        }
    }
}
