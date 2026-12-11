package com.example.model

import com.example.R

object CatalogSeed {

    val tracks: List<Track> = listOf(
        Track(
            id = "kovara_01",
            title = "Midnight Emerald",
            artist = "Kovara Collective",
            album = "Obsidian Echoes",
            genre = "Synthwave",
            durationMs = 214_000L, // 3:34 full track
            coverResId = R.drawable.img_cover_midnight,
            synthesisProfile = SynthesisProfile(
                rootHz = 196.0,
                scaleIntervals = listOf(0, 3, 7, 10, 12, 15),
                tempoBpm = 104,
                warmth = 0.65,
                shimmer = 0.75,
                hasPulseBeat = true
            )
        ),
        Track(
            id = "kovara_02",
            title = "Aurora Pines",
            artist = "Norden Drift",
            album = "Silent Canopy",
            genre = "Ambient",
            durationMs = 242_000L, // 4:02 full track
            coverResId = R.drawable.img_cover_forest,
            synthesisProfile = SynthesisProfile(
                rootHz = 174.61,
                scaleIntervals = listOf(0, 2, 4, 7, 9, 12),
                tempoBpm = 72,
                warmth = 0.90,
                shimmer = 0.45,
                hasPulseBeat = false
            )
        ),
        Track(
            id = "kovara_03",
            title = "Golden Tide",
            artist = "Solstice Harbor",
            album = "Horizon Tapes",
            genre = "Chill-Hop",
            durationMs = 198_000L, // 3:18 full track
            coverResId = R.drawable.img_cover_horizon,
            synthesisProfile = SynthesisProfile(
                rootHz = 220.0,
                scaleIntervals = listOf(0, 4, 7, 11, 12, 16),
                tempoBpm = 86,
                warmth = 0.80,
                shimmer = 0.35,
                hasPulseBeat = true
            )
        ),
        Track(
            id = "kovara_04",
            title = "Neon Rings",
            artist = "Vespera",
            album = "Obsidian Echoes",
            genre = "Electronic",
            durationMs = 228_000L, // 3:48 full track
            coverResId = R.drawable.img_cover_midnight,
            synthesisProfile = SynthesisProfile(
                rootHz = 246.94,
                scaleIntervals = listOf(0, 3, 5, 7, 10, 12),
                tempoBpm = 118,
                warmth = 0.50,
                shimmer = 0.85,
                hasPulseBeat = true
            )
        ),
        Track(
            id = "kovara_05",
            title = "Bosphorus Mist",
            artist = "Aylin & Mira",
            album = "Anatolia Chill",
            genre = "Lo-Fi",
            durationMs = 186_000L, // 3:06 full track
            coverResId = R.drawable.img_cover_forest,
            synthesisProfile = SynthesisProfile(
                rootHz = 164.81,
                scaleIntervals = listOf(0, 1, 4, 5, 7, 8, 12),
                tempoBpm = 80,
                warmth = 0.85,
                shimmer = 0.40,
                hasPulseBeat = true
            )
        ),
        Track(
            id = "kovara_06",
            title = "Amber Boulevard",
            artist = "Solstice Harbor",
            album = "Horizon Tapes",
            genre = "Indie",
            durationMs = 205_000L, // 3:25 full track
            coverResId = R.drawable.img_cover_horizon,
            synthesisProfile = SynthesisProfile(
                rootHz = 261.63,
                scaleIntervals = listOf(0, 2, 4, 7, 9, 12),
                tempoBpm = 94,
                warmth = 0.72,
                shimmer = 0.55,
                hasPulseBeat = true
            )
        ),
        Track(
            id = "kovara_07",
            title = "Velvet Frequency",
            artist = "Kovara Collective",
            album = "Deep Focus",
            genre = "Deep Focus",
            durationMs = 255_000L, // 4:15 full track
            coverResId = R.drawable.img_hero_kovara,
            synthesisProfile = SynthesisProfile(
                rootHz = 146.83,
                scaleIntervals = listOf(0, 3, 7, 10, 14),
                tempoBpm = 68,
                warmth = 0.92,
                shimmer = 0.30,
                hasPulseBeat = false
            )
        ),
        Track(
            id = "kovara_08",
            title = "Starlight Lake",
            artist = "Norden Drift",
            album = "Silent Canopy",
            genre = "Acoustic",
            durationMs = 192_000L, // 3:12 full track
            coverResId = R.drawable.img_cover_forest,
            synthesisProfile = SynthesisProfile(
                rootHz = 196.0,
                scaleIntervals = listOf(0, 2, 4, 7, 11, 12),
                tempoBpm = 76,
                warmth = 0.82,
                shimmer = 0.50,
                hasPulseBeat = false
            )
        ),
        Track(
            id = "kovara_09",
            title = "Cyber Pulse 99",
            artist = "Vespera",
            album = "Night Drive",
            genre = "Synthwave",
            durationMs = 221_000L, // 3:41 full track
            coverResId = R.drawable.img_cover_midnight,
            synthesisProfile = SynthesisProfile(
                rootHz = 207.65,
                scaleIntervals = listOf(0, 3, 5, 7, 10, 12),
                tempoBpm = 122,
                warmth = 0.45,
                shimmer = 0.90,
                hasPulseBeat = true
            )
        ),
        Track(
            id = "kovara_10",
            title = "Coral Horizon",
            artist = "Mira Sol",
            album = "Horizon Tapes",
            genre = "Chill-Hop",
            durationMs = 179_000L, // 2:59 full track
            coverResId = R.drawable.img_cover_horizon,
            synthesisProfile = SynthesisProfile(
                rootHz = 233.08,
                scaleIntervals = listOf(0, 4, 7, 9, 12, 16),
                tempoBpm = 88,
                warmth = 0.78,
                shimmer = 0.48,
                hasPulseBeat = true
            )
        ),
        Track(
            id = "kovara_11",
            title = "Glass Cathedral",
            artist = "Kovara Collective",
            album = "Deep Focus",
            genre = "Ambient",
            durationMs = 248_000L, // 4:08 full track
            coverResId = R.drawable.img_hero_kovara,
            synthesisProfile = SynthesisProfile(
                rootHz = 164.81,
                scaleIntervals = listOf(0, 4, 7, 11, 14, 19),
                tempoBpm = 64,
                warmth = 0.88,
                shimmer = 0.60,
                hasPulseBeat = false
            )
        ),
        Track(
            id = "kovara_12",
            title = "Emerald Velocity",
            artist = "Aylin & Mira",
            album = "Night Drive",
            genre = "Electronic",
            durationMs = 209_000L, // 3:29 full track
            coverResId = R.drawable.img_hero_kovara,
            synthesisProfile = SynthesisProfile(
                rootHz = 220.0,
                scaleIntervals = listOf(0, 3, 7, 8, 12, 15),
                tempoBpm = 114,
                warmth = 0.60,
                shimmer = 0.80,
                hasPulseBeat = true
            )
        )
    )

    val playlists: List<Playlist> = listOf(
        Playlist(
            id = "pl_night_drive",
            title = "Midnight Drive",
            subtitle = "Synthwave & Electronic • Full Length",
            coverResId = R.drawable.img_cover_midnight,
            trackIds = listOf("kovara_01", "kovara_04", "kovara_09", "kovara_12")
        ),
        Playlist(
            id = "pl_deep_forest",
            title = "Aurora & Focus",
            subtitle = "Ambient & Acoustic • Ad-Free",
            coverResId = R.drawable.img_cover_forest,
            trackIds = listOf("kovara_02", "kovara_05", "kovara_07", "kovara_08", "kovara_11")
        ),
        Playlist(
            id = "pl_sunset_chill",
            title = "Sunset Horizon",
            subtitle = "Chill-Hop & Indie Grooves",
            coverResId = R.drawable.img_cover_horizon,
            trackIds = listOf("kovara_03", "kovara_06", "kovara_10")
        ),
        Playlist(
            id = "pl_all_originals",
            title = "Kovara Complete",
            subtitle = "12 Full-Length Tracks • Offline Ready",
            coverResId = R.drawable.img_hero_kovara,
            trackIds = tracks.map { it.id }
        )
    )
}
