# AndroLink v2 (mandiri, tanpa Termux)
- `andro/` = file asli (py + C + tinyalsa_min.h), tidak diubah. Dipakai sebagai acuan; HTML di `app/src/main/assets/` diambil persis dari string HTML file py asli.
- APK menjalankan layanan latar depan dengan dua server di 127.0.0.1:
  - Patchbay 8x8 -> port 8899 (padanan androlink_ui.py)
  - Router + monitor -> port 8898 (padanan app.py)
- Biner C dibuat di CI (andro/build_native.sh), dibungkus ke APK, lalu dipasang otomatis ke /data/local/tmp lewat root saat layanan mulai.
- Perlu: root (Magisk) -> izinkan AndroLink saat diminta. Jangan jalankan server Python Termux bersamaan di port 8899.
- Layanan ikut hidup saat HP boot (BOOT_COMPLETED).
