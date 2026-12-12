package dev.feng.appstore27

/** Terjemahan label UI (bukan konten katalog). Kunci = teks Inggris. */
private val ID = mapOf(
    "Today" to "Hari Ini", "Games" to "Game", "Apps" to "Aplikasi", "Arcade" to "Arcade", "Search" to "Cari",
    "See All" to "Lihat Semua", "Back" to "Kembali", "Done" to "Selesai", "Cancel" to "Batal", "Clear" to "Hapus",
    "Retry" to "Coba Lagi", "Install via" to "Pasang lewat", "Updates for Google Play apps are handled by Aurora Store or Google Play" to "Pembaruan aplikasi Google Play ditangani oleh Aurora Store atau Google Play", "Catalog Unavailable" to "Katalog Tidak Tersedia", "Loading…" to "Memuat…", "Cannot Connect" to "Tidak Dapat Terhubung",
    "Check your internet connection and try again." to "Periksa koneksi internet lalu coba lagi.",
    "Get" to "Unduh", "Open" to "Buka", "Update" to "Perbarui", "GET" to "UNDUH", "OPEN" to "BUKA", "UPDATE" to "PERBARUI",
    "Verifying…" to "Memverifikasi…", "Installing…" to "Memasang…",
    "Featured" to "Pilihan", "Recommended for You" to "Rekomendasi untuk Anda", "Popular Apps" to "Aplikasi Populer",
    "New Apps" to "Aplikasi Baru", "Editor's Choice" to "Pilihan Editor", "Top Categories" to "Kategori Teratas",
    "Featured Games" to "Game Pilihan", "Puzzle & Board" to "Puzzle & Papan", "Strategy & Simulation" to "Strategi & Simulasi",
    "Racing & Action" to "Balap & Aksi", "Retro & Arcade" to "Retro & Arcade", "Platformers" to "Platformer", "Emulators" to "Emulator",
    "APP OF THE DAY" to "APLIKASI HARI INI", "NOW AVAILABLE" to "TERSEDIA SEKARANG", "GAME OF THE DAY" to "GAME HARI INI",
    "ESSENTIALS" to "ESENSIAL", "OUR FAVOURITES" to "FAVORIT KAMI",
    "Social" to "Sosial", "Entertainment" to "Hiburan", "Photography" to "Fotografi", "Productivity" to "Produktivitas",
    "Education" to "Pendidikan", "Finance" to "Keuangan", "Music" to "Musik", "Utilities" to "Utilitas", "Personalization" to "Personalisasi",
    "Recent Searches" to "Pencarian Terakhir", "Suggested" to "Disarankan", "Categories" to "Kategori",
    "Games, Apps, Stories and More" to "Game, Aplikasi, dan Lainnya", "No Results" to "Tidak Ada Hasil", "Try a different search." to "Coba kata kunci lain.",
    "All" to "Semua", "Free" to "Gratis", "Paid" to "Berbayar", "Any category" to "Semua kategori",
    "All apps from these sources are free." to "Semua aplikasi dari sumber ini gratis.",
    "What's New" to "Yang Baru", "Information" to "Informasi", "Source" to "Sumber", "Package" to "Paket", "Size" to "Ukuran",
    "Version" to "Versi", "Price" to "Harga", "Signature (SHA-256)" to "Tanda Tangan (SHA-256)", "Checked on download" to "Diperiksa saat unduh",
    "SOURCE" to "SUMBER", "SIZE" to "UKURAN", "DEVELOPER" to "DEVELOPER", "RATINGS" to "RATING", "more" to "selengkapnya",
    "Paused" to "Dijeda", "Downloading" to "Mengunduh", "Pause" to "Jeda", "Resume" to "Lanjut",
    "Account" to "Akun", "Feng ID" to "Feng ID", "Installed Apps" to "Aplikasi Terpasang", "Updates" to "Pembaruan",
    "Download History" to "Riwayat Unduhan", "Wishlist" to "Wishlist", "Settings" to "Pengaturan",
    "Edit Profile" to "Ubah Profil", "Choose Photo" to "Pilih Foto", "Remove Photo" to "Hapus Foto", "Username" to "Nama Pengguna",
    "Local profile · stored on this device" to "Profil lokal · tersimpan di perangkat ini",
    "All apps are up to date" to "Semua aplikasi sudah terbaru", "Update All" to "Perbarui Semua",
    "No downloads yet" to "Belum ada unduhan", "Installed" to "Terpasang", "Failed" to "Gagal",
    "Tap the heart on an app to save it here" to "Ketuk hati pada aplikasi untuk menyimpannya di sini",
    "Appearance" to "Tampilan", "Theme" to "Tema", "Language" to "Bahasa", "System" to "Sistem", "Light" to "Terang", "Dark" to "Gelap",
    "English" to "English", "Indonesian" to "Indonesia", "Catalog Sources" to "Sumber Katalog", "Diagnostics" to "Diagnostik",
    "Run Tests" to "Jalankan Tes", "Running…" to "Menjalankan…", "About" to "Tentang",
    "Your Feng ID is created automatically and stays on this device. It is not a Google account." to
        "Feng ID dibuat otomatis dan hanya tersimpan di perangkat ini. Ini bukan akun Google.",
    "Loading apps…" to "Memuat aplikasi…", "No user-installed apps found" to "Tidak ada aplikasi terpasang",
    "Apps you installed on this device" to "Aplikasi yang Anda pasang di perangkat ini",
)

fun tr(s: String): String = if (Store.langCode() == "id") ID[s] ?: s else s
