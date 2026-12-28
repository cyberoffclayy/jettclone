# JettClone

Satu aplikasi Android berisi **8 browser clone**. Setiap clone punya cookie,
sesi login, localStorage, cache, dan riwayatnya sendiri — jadi kamu bisa
login akun berbeda di situs yang sama secara bersamaan. Contoh: Clone 1 untuk
akun utama, Clone 2 untuk akun kedua, dan seterusnya.

JettClone adalah **browser multi-sesi**, bukan pengganda aplikasi Android yang
terpasang. Ia tidak meng-clone WhatsApp/Instagram versi aplikasi; yang
digandakan adalah sesi browsernya.

## Cara kerja isolasi cookie

Setiap clone berjalan sebagai proses Android terpisah (`:clone1` sampai
`:clone8`). Sebelum WebView dibuat di proses itu, aplikasi memanggil
`WebView.setDataDirectorySuffix("cloneN")`, sehingga data WebView tiap clone
tersimpan di folder yang berbeda. Cookie dan sesi login antar-clone tidak
saling bocor, dan menghapus data satu clone tidak menyentuh clone lain.

## Instal APK

1. Unduh `JettClone.apk` ke HP Android (minimal Android 9).
2. Ketuk berkas APK untuk menginstal.
3. Karena APK ini tidak berasal dari Play Store, Android akan meminta izin
   "instal aplikasi tidak dikenal" untuk aplikasi yang kamu pakai membuka APK
   (mis. Files/Chrome). Izinkan, lalu lanjutkan instalasi.
4. Buka **JettClone** dari daftar aplikasi.

APK ini ditandatangani dengan kunci debug, jadi bisa langsung diinstal untuk
pemakaian pribadi. Untuk rilis Play Store perlu kunci rilis sendiri.

## Cara pakai

- Layar utama menampilkan 8 clone. Ketuk clone untuk membukanya.
- Ketik alamat di kolom atas (boleh tanpa `https://`, mis. `facebook.com`),
  atau ketik kata kunci untuk mencari.
- Tombol bawah: **Kembali**, **Maju**, **Muat ulang**, **Beranda**.
- Tombol **Back** Android menavigasi riwayat WebView dulu sebelum keluar.
- Clone mengingat URL terakhirnya dan membukanya lagi saat dibuka kembali.
- Menu (kanan atas di dalam clone):
  - **Tes cookie** — halaman pembuktian isolasi (lihat di bawah).
  - **Ganti nama clone** — nama baru tampil juga di layar utama.
  - **Hapus data clone ini** — menghapus cookie/sesi/cache clone itu saja.
  - **Tentang isolasi clone** — penjelasan singkat.

### Tes cookie (bukti isolasi)

1. Buka Clone 1 → Menu → **Tes cookie**. Hitungan kunjungan mulai dari 1,
   cookie `jettclone_clone=1` tersimpan.
2. Tutup, buka lagi Clone 1 → Tes cookie. Hitungan lanjut ke 2, 3, dst.
   (data tersimpan).
3. Buka Clone 2 → Tes cookie. Hitungan mulai dari 1 lagi dan cookie-nya
   `jettclone_clone=2`. Artinya data Clone 2 benar-benar terpisah dari
   Clone 1.

## Performa: dibuat seringan mungkin

- Java + framework Android saja, **tanpa library tambahan** — APK kecil
  (ratusan KB) dan tidak ada beban library berat.
- WebView **hanya dibuat saat clone dibuka**. Layar utama tidak memuat
  WebView sama sekali, dan clone yang belum dibuka tidak di-preload.
- Satu WebView per clone, dihancurkan bersih saat clone ditutup, timer
  WebView dijeda saat clone tidak di depan (aman karena tiap clone prosesnya
  sendiri).
- Hardware acceleration aktif, mode cache bawaan, tanpa animasi/efek berat.

Kalau terasa berat/ngelag, biasanya penyebabnya situsnya sendiri yang berat
atau terlalu banyak clone terbuka sekaligus. Yang bisa dilakukan:

1. **Tutup clone yang tidak dipakai** dari layar aplikasi terakhir (recent
   apps) — geser kartunya. Sesi login tetap tersimpan karena cookie
   persisten, jadi tidak perlu login ulang.
2. **Hapus data clone** yang sudah menumpuk cache (Menu → Hapus data clone
   ini), lalu login lagi seperlunya.
3. **Update Android System WebView dan Chrome** dari Play Store — mesin
   browser JettClone mengikuti komponen itu, versi baru biasanya lebih
   lancar dan aman.
4. Di HP RAM kecil, membuka 8 clone sekaligus akan membuat Android menutup
   proses clone latar secara otomatis. Itu normal; saat dibuka lagi clone
   memuat ulang halaman terakhir, sesi login tetap ada.

## Batasan yang perlu diketahui

- Butuh **Android 9 (API 28) atau lebih baru**.
- Instal dari luar Play Store perlu izin "instal aplikasi tidak dikenal".
- Beberapa layanan menolak login lewat WebView. Contoh paling umum: **login
  Google** sering menampilkan pesan "browser ini mungkin tidak aman". Itu
  kebijakan layanan tersebut, bukan kerusakan JettClone. Situs lain umumnya
  bisa login normal, tapi tidak ada jaminan untuk semua situs.
- Notifikasi push dari situs (mis. pesan WhatsApp Web) tidak berjalan seperti
  aplikasi asli.
- Unduhan diserahkan ke aplikasi lain; unggah berkas dasar didukung.

## Build ulang lewat GitHub Actions

Project ini sudah berisi workflow `.github/workflows/build-apk.yml` yang
membangun APK secara otomatis.

Repository project ini: <https://github.com/cyberoffclayy/jettclone>.
Package name aplikasi `io.github.cyberoffclayy.jettclone` memakai konvensi
reverse-domain GitHub Pages, jadi tidak butuh domain berbayar.

Untuk push ulang dari komputer lokal:

```bash
cd jettclone
git init
git add .
git commit -m "JettClone v1.0"
git branch -M main
git remote add origin https://github.com/cyberoffclayy/jettclone.git
git push -u origin main
```

3. Di GitHub, buka tab **Actions**. Workflow **Build JettClone APK** berjalan
   otomatis setiap push ke `main`, atau jalankan manual lewat tombol
   **Run workflow**.
4. Setelah selesai, unduh artifact **JettClone** di halaman run tersebut —
   isinya `JettClone.apk` siap instal.

## Build lokal

Butuh JDK 17 dan Android SDK (platform 34, build-tools 34):

```bash
./gradlew assembleDebug
# hasil: app/build/outputs/apk/debug/app-debug.apk
```

## Struktur singkat

- `JettCloneApp` — menentukan suffix direktori data WebView per proses clone.
- `MainActivity` — daftar 8 clone (tanpa WebView, ringan).
- `BaseCloneActivity` + `Clone1Activity`..`Clone8Activity` — layar browser
  tiap clone, masing-masing di proses `:cloneN`.
- `CloneStore` — nama clone & URL terakhir per clone (file kecil per clone,
  aman antar-proses).
