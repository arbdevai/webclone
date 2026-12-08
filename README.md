# WebClone

Multi-akun web yang **beneran terisolasi** — bukan cookie-swap.

Tiap profil (akun) berjalan di proses Android sendiri (`:web1` … `:web20`)
dan memakai direktori data WebView sendiri lewat
`WebView.setDataDirectorySuffix("slot<N>")`. Artinya tiap akun punya
profil Chromium sendiri: cookie, localStorage, IndexedDB, cache, dan
service worker terpisah. Buka akun A tidak pernah menyentuh data akun B,
dan tidak ada kode yang menyalin cookie antar profil — di v1 bahkan
tidak ada import/export cookie sama sekali.

Dibuat sebagai jawaban atas bedah `ngewed clone 0.3.8`, yang ternyata
hanya menukar cookie di satu WebView bersama (lihat
`docs/ngewed-analysis.md` — ringkasan, bukan kode).

## Batas yang jujur

Isolasi ini = **profil Chromium terpisah per akun**. Bukan UID Android
terpisah (itu butuh work profile / aplikasi clone sistem) dan bukan
identitas perangkat berbeda: IP, Android ID, dan fingerprint WebView
masih sama di semua profil. Layanan yang ketat soal multi-akun tetap
bisa mengaitkan akun-akun itu sebagai satu perangkat.

Batasan lain:

- Maksimal **20 profil** di v1 (20 slot proses). Kalau penuh, tambah
  profil ditolak dengan pesan yang jelas.
- Hapus profil melepaskan slot-nya dan menghapus direktori data WebView
  slot itu sebisanya (`app_webview_slot<N>`). Kalau proses slot itu
  masih hidup saat dihapus, penghapusan file bisa gagal — prosesnya
  dimatikan dulu sebisanya lewat `KILL_BACKGROUND_PROCESSES`, tapi
  tidak ada jaminan sistem langsung membunuhnya. Slot yang datanya
  gagal terhapus tetap bisa dipakai ulang; data lamanya akan tertimpa
  oleh profil baru yang memakai slot itu.
- `setDataDirectorySuffix` butuh API 28+, jadi minSdk 28.

## Build

Build hanya lewat GitHub Actions (`.github/workflows/build.yml`):
tiap push ke `main` membangun debug APK dan mengunggahnya sebagai
artifact. Tidak ada build lokal.

## Part berikutnya (rencana)

- Part 2: polish UI (ikon layanan, favorit, pencarian), backup profil
  terenkripsi (bukan cookie mentah), hapus slot yang lebih kuat.
- Part 3: slot tambahan di atas 20, WebView per-profil user-agent
  (opsional), mode desktop per profil.
