<div align="center">

<br/>

<img src="Logo.png" alt="melali.fm app icon" width="180" />

# melali.fm

### Ultra-Light, Apple iOS 26 Liquid Glass YouTube Music Client

<br/>

[![Latest Release](https://img.shields.io/github/v/release/asepatauadhi/melali-fm?style=for-the-badge&color=ffffff&labelColor=0d1117)](https://github.com/asepatauadhi/melali-fm/releases)
[![Android](https://img.shields.io/badge/Android-8.0%2B-1ed760?style=for-the-badge&labelColor=0d1117)](https://github.com/asepatauadhi/melali-fm/releases)
[![License](https://img.shields.io/github/license/asepatauadhi/melali-fm?style=for-the-badge&labelColor=0d1117)](LICENSE)

<br/>

[**Download**](https://github.com/asepatauadhi/melali-fm/releases) · [**Fitur Unggulan**](#-fitur-unggulan) · [**Bahasa Nusantara**](#-dukungan-bahasa-nusantara) · [**Ikon Kustom**](#-22-ikon-kustom-desainer) · [**Credits**](#-credits)

</div>

---

**melali.fm** adalah pemutar musik Android modern berbasis **YouTube Music** yang dirancang dengan estetika **Apple iOS 26 Liquid Glass**, dioptimalkan secara ekstrem agar tetap **super ringan & mulus di HP low-end** maupun saat dipakai sambil bermain game atau tidur, serta dilengkapi fitur-fitur eksklusif seperti **Gaming Mode**, **Imma sleep yo**, **AI Playlist Importer**, **Seamless Transition**, dan **dukungan bahasa daerah Nusantara**.

---

## ✨ Fitur Unggulan

### 🧊 Apple iOS 26 Liquid Glass UI & Zero-Skip Spring Animations
- Seluruh navigasi mengambang, dialog, popup, pemilih bahasa, dan lembar **Import Playlist** hadir dalam gaya **Detached Floating Liquid Glass Sheet** dengan refraksi backdrop langsung, *continuous squircle corners*, *sliding glass segmented controls*, haptics iOS, dan *interactive swipe-down-to-dismiss*.
- **Zero-skip 60/120fps animations** dengan 2-frame pre-warm (`withFrameNanos`) + GPU-cached `ShapeProvider` & `Modifier.liquidGlass` yang bebas *frame drop*.

### 🚀 Optimasi Penuh untuk HP Low-End & Gaming Mode
- **Adaptive Hardware Tier (`DevicePerformance`)**: otomatis menyesuaikan *downscale* blur/Haze/Liquid Glass, cache memori & disk Coil (`RGB_565`), ukuran decode sampul album, serta stabilitas rekomposisi Compose tanpa mengubah keindahan UI.
- **Gaming Mode** *(Settings → Performance → Gaming Mode)*: saat aplikasi berjalan di background sambil bermain game, RAM & CPU dipangkas drastis (membersihkan cache UI, melepas *spare player* menganggur, menghentikan *prefetch*/ticker non-esensial, dan memakai profil buffer ultra-hemat ~2 MB) **tanpa mengganggu audio**.

### 🌙 Imma sleep yo & Interactive Circular Bedtime Dial
- **Imma sleep yo**: saat layar mati, mencegah HP panas dan menekan penggunaan RAM; begitu waktu tidur habis, otomatis menghentikan pemutaran, menyimpan statistik, menutup layanan, dan keluar paksa (*force-exit*) agar CPU benar-benar istirahat.
- **Custom Circular Bedtime Dial**: pengatur waktu tidur interaktif dengan dial putar bercahaya, preset cepat, dan tampilan perkiraan jam berhenti.

### 🤖 Import AI Playlist & Import Spotify
- **Import AI Playlist**: buat playlist pakai **ChatGPT, Gemini, Claude, atau DeepSeek**, salin teksnya, lalu tempel langsung di tab **Library → Playlists → Import AI Playlist**.
  - Dilengkapi tombol **1-Tap Salin Prompt AI**, **1-Tap Tempel**, *live parsed track preview*, *parser* pintar multi-format (Markdown, daftar bernomor, bullet, `Judul - Artis`, `"Judul" by Artis`, hingga JSON), dan pencocokan otomatis paralel ke YouTube Music.
- **Import Spotify**: impor playlist Spotify publik melalui tautan dengan tampilan Liquid Glass dan progres animasi *real-time*.

### 🎧 Kualitas Audio, Seamless Transition & Bluetooth Mobil
- **Seamless Transition**: transisi perpindahan antar lagu yang halus dan menyambung ala Spotify Premium (*equal-power blend*).
- **Enhanced Music Randomizer**: algoritma antrean otomatis (*Infinite Track*) yang lebih cerdas dalam menjaga variasi artis, mood, dan rekomendasi lagu baru.
- **Car Bluetooth AVRCP & Android Auto Ready**: terdeteksi rapi sebagai **`melali.fm`** pada *head unit* mobil.
- Mendukung audio Hi-Res/Lossless, EQ, lirik tersinkronisasi & terjemahan, Listen Together, unduhan offline, dan pemutar musik lokal.

---

## 🇮🇩 Dukungan Bahasa Nusantara

Selain 18 bahasa internasional, **melali.fm** menghadirkan **7 bahasa lokal & santai Nusantara** untuk seluruh tampilan aplikasi (*Settings → Language → App language*):

- **Bahasa Indonesia** (Baku)
- **Indonesia Santai (Ga Baku)**
- **Basa Bali (Andap / Kasar)**
- **Basa Jawa (Ngoko)**
- **Basa Sunda**
- **Melayu Papua**
- **Baso Minang**
- **Bahasa Betawi**

---

## 🎨 22 Ikon Kustom Desainer

Pilih langsung dari *Settings → Appearance → App icon* — setiap varian di-render dengan pencahayaan & tekstur unik (*Pearl Glass*, *Obsidian Glass*, *Aurora Prism*, *Classic Vinyl*, *Chrome CD*, *Brushed Titanium*, *Obsidian Gold*, *Synthwave Dusk*, *Cyber Aqua*, *Laser Pulse*, *Plasma Orbit*, dan lainnya):

<div align="center">
  <img src="docs/custom-icons.png" alt="melali.fm 22 custom designer icons" width="760" />
</div>

---

## 📥 Download & Instalasi

Unduh APK terbaru dari halaman [**GitHub Releases**](https://github.com/asepatauadhi/melali-fm/releases):
- **`arm64-v8a-release.apk`** — direkomendasikan untuk mayoritas HP Android modern (ukuran lebih kecil & ringan).
- **`universal-release.apk`** — mendukung semua arsitektur CPU Android (`arm64-v8a`, `armeabi-v7a`, `x86_64`).

Semua rilis ditandatangani dengan *signing key* permanen sehingga pembaruan versi baru bisa langsung di-install menimpa versi sebelumnya tanpa perlu *uninstall*.

---

## ❤️ Credits

- **Adhi** ([@asepatauadhi](https://github.com/asepatauadhi/melali-fm)) — Creator, UI/UX revamps, low-end & gaming optimization, Nusantara localization, and exclusive features of **melali.fm**.
- **BitChord** ([kushagrasinghx/BitChord](https://github.com/kushagrasinghx/BitChord)) — Original open-source YouTube Music client foundation on which **melali.fm** is built.
- **Kyant0/backdrop** — Liquid Glass backdrop refraction & RenderEffect pipeline.

---

## 📄 License

Licensed under the **GNU General Public License v3.0**. See [LICENSE](LICENSE) for full details.
