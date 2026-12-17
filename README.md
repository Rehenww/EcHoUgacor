# EchoUI V1.3 - Premium GUI Experience
Fabric 1.21.1 - client-side - Java 21 - butuh Fabric API.

## Fitur
- **GUI khusus** (tombol `O`, atau tombol "EchoUI" di Options > Music & Sounds): 4 tab Suara / Tema / Preset / Opsi.
- **Animasi menu**: buka/tutup (fade + geser + zoom halus), pindah tab, hover, slider halus, transisi tema. Level: Mati / Ringan / Penuh, plus **Auto-Lite** otomatis saat FPS turun.
- **Visual sound settings**: mixer 10 kategori suara dengan slider + meter level langsung (peak-hold) yang bereaksi pada suara game.
- **Tema** (7): Echo Night, Midnight, Emerald, Amethyst, Sunset, Paper (terang), AMOLED Black (hemat baterai).
- **Preset**: 5 bawaan (Balanced, Night, Focus, Cinematic, Battery saver) + 3 slot preset sendiri. Ada tombol **Batalkan** setelah menerapkan preset.
- Bahasa: English + Indonesia.

## Desain ringan untuk HP / RAM kecil
- Tanpa mixin, tanpa registry, tanpa entrypoint server.
- Tanpa tekstur baru, tanpa shader, tanpa blur background vanilla - semua digambar dengan `fill()`.
- Tanpa widget vanilla dan tanpa alokasi di loop render. String dihitung sekali saat layout.
- Item di luar layar tidak digambar; konten di-scissor ke viewport.
- Meter TIDAK memproses sampel audio. Hanya mendengarkan event "suara mulai" (seperti Subtitles), listener hanya aktif saat layar EchoUI terbuka.
- Config ditulis hanya saat ada perubahan (`config/echoui.json`).
- Sentuhan: tap = klik, geser area kosong / geser vertikal dari slider = scroll, geser horizontal di slider = ubah volume. Tap di luar panel = tutup.

## Cara build
Butuh JDK 21. `gradle build` (atau `./gradlew build` kalau kamu menambahkan wrapper).
Hasil: `build/libs/echoui-1.3.0.jar` (bukan yang `-sources`). Letakkan di folder `mods/` bersama Fabric API.

### Build tanpa PC (GitHub Actions)
1. Buat repo di GitHub, upload file `echoui-v1.3-source.zip` (cukup satu file itu).
2. Buat file `.github/workflows/build.yml`, isi dengan `build.yml` yang disertakan.
3. Buka tab Actions > run terakhir > Artifacts > `echoui-1.3.0`.

## Catatan
- Mod 1.0.0 yang kamu upload berisi nama kelas Mojang yang belum di-remap (tidak ada refmap), jadi kemungkinan besar tidak bisa dimuat di launcher biasa. Proyek ini memakai Loom sehingga `remapJar` otomatis jalan.
- Mixin contoh dan registrasi sound event dihapus. Suara UI tetap memakai `sounds.json` dan 3 file ogg lama.
- `fabricloader` diturunkan ke `>=0.15.0` dan Minecraft dikunci `1.21.1` supaya cocok dengan launcher HP.
