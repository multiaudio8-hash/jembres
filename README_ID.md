# MULTI AUDIO Android — BLE v2.78

Proyek Android awal untuk kontrol firmware MULTI AUDIO DLMS MINI BLE v2.78.

## Fitur yang sudah diimplementasikan pada source
- Scan dan koneksi BLE ke perangkat bernama `DLMS MINI`.
- UUID GATT service/RX/TX sesuai firmware v2.77/v2.78.
- Reassembly notifikasi status 0x52 dan JSON STATE 0x53 (15 byte/chunk).
- Kontrol ROUTE, GAIN input/output, MUTE/INVERT, EQ 10-band, CROSSOVER, DELAY, GATE, LIMIT, PRESET.

## Build APK
Unggah seluruh isi folder ini ke repository GitHub, lalu buka Actions dan jalankan
workflow `Build MULTI AUDIO APK`. Hasil debug APK akan tersedia sebagai Artifact.

## Catatan penting
- Ini adalah build DEBUG awal; belum ditandatangani dengan release keystore MULTI AUDIO.
- Belum diuji pada HP/perangkat ESP32 fisik.
- Firmware v2.78 membatasi SET command menjadi 180 karakter; perintah di aplikasi mengikuti format tersebut.
- Kontrol EQ frequency/Q belum ditampilkan pada UI awal; hanya gain band.
- OTA BLE belum dimasukkan ke aplikasi pada paket awal ini. Perlu tahap terpisah dengan file picker,
  CRC32, stop-and-wait ACK, pemeriksaan mute semua output, dan penanganan kegagalan.
- Untuk APK release bertanda tangan, buat dan simpan keystore pribadi. Jangan unggah ke repository.
