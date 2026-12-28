# JettClone v2.1.3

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

## Fitur v2.1.3

Baru di v2.1.3: **perbaikan kompatibilitas instal** — ikon launcher kini
punya fallback PNG semua densitas selain adaptive icon, dan elemen
`monochrome` (Android 13) dihapus dari adaptive icon agar penginstal
OEM lama tidak tersandung. Fitur lain sama dengan v2.1.2.

## Fitur v2.1.2

Baru di v2.1.2: **pindah ke jendela ngambang tanpa reload** — WebView
yang sama dipertahankan hidup dan dipindah dari layar penuh ke
jendela ngambang (dan sebaliknya lewat tombol ⛶), jadi video yang
sedang diputar, formulir, dan posisi scroll tidak me-reset. Bubble
juga tidak menghancurkan WebView. **Logo baru (logo B)**: dua jendela
clone tumpang tindih di latar gradasi gelap teal, dipakai di ikon
launcher, header, dan bubble. **Logo situs akses cepat** (Google,
YouTube, Facebook, Instagram, WhatsApp, X, TikTok, Telegram) kini
tile seragam gelap teal dengan glyph besar di tengah, digambar lokal
tanpa unduhan internet, di beranda clone dan akses cepat jendela
ngambang.

Baru di v2.1.1: **pengerasan keamanan** (lihat bagian Keamanan) dan
**optimasi kelancaran 60fps**: animasi berbasis vsync dengan
interpolator halus, geser/ubah ukuran jendela ngambang dikoalesi
maksimal sekali per frame, tanpa alokasi objek di jalur gambar/sentuh
panas, dan overdraw scroll dikurangi. (Target desain; kelancaran
nyata tetap bergantung perangkat.)
Baru di v2.1.0: **jendela ngambang per clone** di atas aplikasi lain.

### Jendela ngambang

Setiap clone bisa ditampilkan sebagai jendela kecil yang melayang di
atas aplikasi lain (WhatsApp, game, dll), dan **dua clone atau lebih
bisa ngambang bersamaan** — misalnya Clone 1 dan Clone 2 berdampingan
dengan sesi login masing-masing. Secara desain sampai 8 jendela bisa
dibuka, tapi tiap jendela adalah browser penuh: makin banyak yang
ngambang, makin besar pemakaian RAM dan baterai, dan Android bisa
menutup jendela bila memori menipis. Aplikasi memberi peringatan
sebelum membuka jendela keempat dan seterusnya.

Cara pakai:

1. Di beranda, ketuk menu **⋮** pada kartu clone > **Jendela
   ngambang**. Atau dari dalam clone: **Menu > Jendela ngambang**
   (halaman yang sedang dibuka ikut pindah ke jendela kecil).
2. Pertama kali, Android meminta izin **"Tampil di atas aplikasi
   lain"**. Ikuti tombol "Buka pengaturan", aktifkan izin untuk
   JettClone, lalu kembali dan coba lagi. Di Android 13+ aplikasi
   juga meminta izin notifikasi untuk notifikasi kecil penanda
   jendela ngambang; menolaknya tidak menghalangi jendela tampil.
3. Jendela membuka situs terakhir clone itu (atau akses cepat bila
   belum ada). Cookie/sesi persis sama dengan clone layar penuh
   karena jendela berjalan di proses clone yang sama. Pengaturan
   fingerprint dan Blokir Pelacak & Iklan per clone ikut berlaku,
   dan clone ber-PIN tetap meminta PIN sebelum jendelanya dibuka.
4. **Geser header** jendela untuk memindah, **pegangan ⤡** di pojok
   kanan bawah untuk mengubah ukuran. Posisi dan ukuran terakhir
   diingat per clone.
5. Tombol **—** mengecilkan jendela jadi **bubble** lingkaran logo dua jendela clone
   + nomor clone (bisa digeser; ketuk untuk membuka lagi). Tombol
   **⛶** membuka clone layar penuh dan menutup jendela ngambang.
   Tombol **✕** menutup jendela clone itu saja. Jendela juga bisa
   ditutup dari notifikasinya.

Catatan jendela ngambang:

- Mengetik di form web dan address bar mini berfungsi; keyboard
  tampil di atas aplikasi lain seperti biasa. Di sebagian HP,
  keyboard bisa menutupi sebagian jendela — geser jendelanya ke atas.
- Video layar penuh (fullscreen) dan unggah berkas dari jendela
  ngambang tidak didukung; buka clone layar penuh (⛶) untuk itu.
- Sentuhan di luar jendela tetap diteruskan ke aplikasi di bawahnya.

## Fitur sebelumnya

Perbaikan v2.0.3: toolbar bawah clone (dan bottom nav layar
utama) disembunyikan halus saat keyboard tampil, jadi tidak lagi
naik ke atas keyboard dan menutupi tombol halaman web seperti
"Berikutnya" di login Google; toolbar muncul lagi saat keyboard
turun. Sheet Pengaturan Clone juga menyusut (adjustResize) dan
menggeser isi saat kolom label/PIN difokuskan agar tombol Simpan
tetap terjangkau.

Perbaikan v2.0.2: logo akses cepat (Google, WhatsApp, TikTok, dll)
digambar ulang agar rapi dan mudah dikenali; animasi tekan halus pada
kartu/tombol, transisi antar-layar fade/slide ringan, dan WebView
dibuat lazy saat pertama dibutuhkan agar membuka clone lebih smooth.

Perbaikan v2.0.1: beranda yang kosong di v2.0 (spacer layout membuat
header memenuhi layar) diperbaiki; header dua baris agar muat layar
sempit, semua LayoutParams eksplisit.

Desain gelap teal premium dengan empat tab bawah: **Beranda**,
**Proxy & IP**, **Cookie Manager**, dan **Pengaturan**.

- **Beranda**: grid 8 kartu clone (angka besar, label, status sesi, chip
  `IP: Direct`, tombol Buka, menu ⋮), bar status "X Aktif • 8 Slot",
  filter Semua/Aktif/Proxy, tombol Hapus Cache.
- **Pengaturan per clone** (menu ⋮ > Pengaturan clone):
  - Label clone bebas (mis. "Akun Utama IG").
  - **Fingerprint**: preset user-agent (Android Chrome, iPhone Safari,
    Desktop Chrome, dll), tombol **Acak**, preset resolusi layar, dan
    preset bahasa & zona waktu.
  - **Canvas & WebRTC Spoofing**: mengacak sidik jari canvas dan
    memblokir WebRTC agar IP lokal tidak bocor.
  - **Blokir Pelacak & Iklan**: memblokir domain iklan/pelacak umum.
  - **Auto-Hapus Cache Saat Tutup**.
  - **Kunci PIN** per clone (disimpan sebagai hash SHA-256, bukan PIN polos).
  - **Impor JSON / Ekspor Cookie / Reset Sesi**, lalu tombol besar
    **Simpan & Buka Clone**.
- **Cookie Manager**: lihat, ekspor, impor, dan reset cookie tiap clone.
- **Pengaturan global**: default blokir iklan & auto-hapus cache, hapus
  cache semua clone, tentang aplikasi.
- **Di dalam clone**: tombol kembali ke daftar clone selalu terlihat
  (panah ‹ di header + tombol **Daftar** di toolbar bawah), efek sentuhan
  ripple, beranda clone dengan akses cepat berlogo situs (Google, YouTube,
  Facebook, Instagram, WhatsApp, X, TikTok, Telegram) yang digambar dan
  ditanam lokal di aplikasi — tidak mengambil gambar dari internet.
- Menu **Tes cookie** untuk membuktikan isolasi antar-clone.

### Proxy per clone: menyusul

Tab **Proxy & IP** dan bagian proxy di pengaturan clone saat ini berstatus
**menyusul / belum aktif**. Semua clone berjalan **Direct** memakai IP
perangkat. Tidak ada IP atau ping contoh yang ditampilkan seolah nyata.

### Keterbatasan yang jujur

- **Fingerprint** adalah penyamaran di permukaan (user-agent,
  `navigator.language`, zona waktu `Intl`, `screen`, canvas, WebRTC).
  Situs dengan deteksi canggih masih bisa melihat sinyal lain; ini bukan
  jaminan anti-deteksi penuh.
- **Ekspor cookie** mengambil cookie yang terbaca untuk domain situs
  terakhir clone tersebut (API `CookieManager` Android tidak menyediakan
  daftar semua cookie semua domain). Format berkas JSON:
  `[{"name":"...","value":"...","domain":"...","path":"/"}]`.
  Berkas ekspor berisi data sesi sensitif — simpan baik-baik, jangan
  dibagikan.
- **Impor cookie** memasang cookie dari berkas JSON format yang sama ke
  clone yang dipilih.
- Login Google di WebView kadang ditolak Google ("browser ini mungkin
  tidak aman"). Itu kebijakan Google, bukan kerusakan aplikasi.
- Notifikasi push situs tidak berjalan seperti aplikasi asli.

## Keamanan

- **HTTPS wajib** (sejak v2.1.1): lalu lintas HTTP polos (cleartext)
  dimatikan di manifest + `network_security_config`. Alamat `http://`
  yang diketik atau tautan `http://` yang diketuk otomatis di-upgrade
  ke `https://`. Konsekuensinya jujur: **situs yang hanya menyediakan
  HTTP tidak akan terbuka** — aplikasi menampilkan pesan jelas, bukan
  membuka koneksi tidak terenkripsi diam-diam.
- **Konten campuran ditolak** (`MIXED_CONTENT_NEVER_ALLOW`): halaman
  HTTPS tidak boleh memuat skrip/gambar HTTP.
- **Safe Browsing** WebView aktif untuk peringatan situs berbahaya.
- **Sertifikat SSL tidak valid selalu dibatalkan**, tidak pernah
  diteruskan (`handler.cancel()`).
- WebView tidak boleh membaca berkas lokal/content provider,
  geolokasi mati, dan aplikasi tidak menyimpan password/formulir —
  sesi login cukup lewat cookie tiap clone. Unggah berkas tetap
  berfungsi lewat pemilih berkas sistem.
- **Cookie tersimpan lokal di HP**, terpisah per clone, tanpa server
  JettClone. `allowBackup=false`, komponen yang diekspor hanya
  MainActivity, dan tidak ada jembatan JavaScript
  (`addJavascriptInterface`) ke kode aplikasi.
- Batasan jujur: semua clone keluar dari **IP dan perangkat yang
  sama**. Google/situs lain tetap bisa melihat banyak akun berasal
  dari jaringan yang sama dan meminta verifikasi; fingerprint
  JettClone adalah penyamaran permukaan, bukan anti-deteksi penuh.
  Proxy per clone (menyusul) yang akan menutup celah IP ini.
  Aktifkan verifikasi 2 langkah dan PIN clone untuk akun penting,
  dan jangan bagikan berkas ekspor cookie ke siapa pun.

## Instal / update APK

1. Unduh `JettClone.apk` ke HP Android (minimal Android 9).
2. Ketuk berkas APK untuk menginstal. Untuk update dari v1.0, instal
   menimpa aplikasi lama — data clone tetap tersimpan karena tanda
   tangannya sama.
3. Karena APK ini tidak berasal dari Play Store, Android akan meminta izin
   "instal aplikasi tidak dikenal". Izinkan, lalu lanjutkan.
4. Buka **JettClone** dari daftar aplikasi.

Catatan: APK hasil artifact GitHub Actions ditandatangani kunci debug milik
runner GitHub yang berbeda. Jangan memasang artifact Actions menimpa APK
lokal (akan gagal / meminta uninstall yang menghapus data).

## Performa

- Layar utama tidak membuat WebView; WebView hanya dibuat saat clone dibuka.
- Satu WebView per clone, hardware layer + offscreen pre-raster aktif.
- Clone lain tidak di-preload. WebView dihancurkan bersih saat clone ditutup.
- Tanpa dependensi eksternal: Java murni + framework Android, APK kecil.

## Build

Project Gradle standar (AGP 8.5.2, Gradle 8.7, JDK 17, compileSdk 34):

```bash
gradle assembleDebug
```

Atau push ke GitHub: workflow **Build JettClone APK** di
`.github/workflows/build-apk.yml` membangun APK debug dan mengunggahnya
sebagai artifact bernama `JettClone`.

Package: `io.github.cyberoffclayy.jettclone` • versionCode 9 • versionName 2.1.3
• Android 9+ (minSdk 28).
