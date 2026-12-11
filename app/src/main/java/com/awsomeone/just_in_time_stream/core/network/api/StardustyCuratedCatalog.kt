package com.awsomeone.just_in_time_stream.core.network.api

import androidx.compose.runtime.Immutable

@Immutable
data class MarketRegion(
    val code: String,
    val name: String
) {
    val displayLabel: String
        get() = if (code == "GLOBAL") "Global" else "$name ($code)"
}

@Immutable
data class OttPlatformItem(
    val id: String,
    val name: String,
    val badge: String,
    val tagline: String,
    val accentHex: Long,
    val matchGenres: List<String> = emptyList(),
    val matchKeywords: List<String> = emptyList()
)

@Immutable
data class StudioItem(
    val id: String,
    val name: String,
    val badge: String,
    val accentHex: Long,
    val matchGenres: List<String>,
    val preferredGenres: List<String>,
    val matchCategories: List<String>,
    val matchKeywords: List<String>
)

/**
 * UI filter, 40-country market list (pe), 45+ OTT platform tiles (Kr), and 10 Studio profiles (Yr).
 * Strictly zero static media catalog titles — all titles come dynamically from live APIs.
 */
object StardustyCuratedCatalog {

    val markets: List<MarketRegion> = listOf(
        MarketRegion("GLOBAL", "Global"),
        MarketRegion("US", "United States"),
        MarketRegion("PK", "Pakistan"),
        MarketRegion("IN", "India"),
        MarketRegion("GB", "United Kingdom"),
        MarketRegion("KR", "South Korea"),
        MarketRegion("JP", "Japan"),
        MarketRegion("CA", "Canada"),
        MarketRegion("AU", "Australia"),
        MarketRegion("AE", "United Arab Emirates"),
        MarketRegion("SA", "Saudi Arabia"),
        MarketRegion("DE", "Germany"),
        MarketRegion("FR", "France"),
        MarketRegion("ES", "Spain"),
        MarketRegion("IT", "Italy"),
        MarketRegion("TR", "Turkey"),
        MarketRegion("BR", "Brazil"),
        MarketRegion("MX", "Mexico"),
        MarketRegion("AR", "Argentina"),
        MarketRegion("CO", "Colombia"),
        MarketRegion("ID", "Indonesia"),
        MarketRegion("TH", "Thailand"),
        MarketRegion("PH", "Philippines"),
        MarketRegion("VN", "Vietnam"),
        MarketRegion("MY", "Malaysia"),
        MarketRegion("SG", "Singapore"),
        MarketRegion("BD", "Bangladesh"),
        MarketRegion("LK", "Sri Lanka"),
        MarketRegion("NP", "Nepal"),
        MarketRegion("EG", "Egypt"),
        MarketRegion("ZA", "South Africa"),
        MarketRegion("NZ", "New Zealand"),
        MarketRegion("IE", "Ireland"),
        MarketRegion("NL", "Netherlands"),
        MarketRegion("BE", "Belgium"),
        MarketRegion("CH", "Switzerland"),
        MarketRegion("SE", "Sweden"),
        MarketRegion("NO", "Norway"),
        MarketRegion("DK", "Denmark"),
        MarketRegion("FI", "Finland"),
        MarketRegion("PL", "Poland")
    )

    val regionOptions: List<String> = markets.map { it.name }

    fun findMarket(codeOrName: String): MarketRegion =
        markets.firstOrNull {
            it.code.equals(codeOrName, ignoreCase = true) ||
                it.name.equals(codeOrName, ignoreCase = true)
        } ?: markets.first()

    val ottPlatforms: List<OttPlatformItem> = listOf(
        OttPlatformItem("netflix", "Netflix", "N", "Global Originals & 4K Hits", 0xFFE50914),
        OttPlatformItem("prime_video", "Amazon Prime Video", "prime", "Top Movies & Indian Originals", 0xFF00A8E1),
        OttPlatformItem("jio_hotstar", "JioHotstar", "HOTSTAR", "Disney, HBO & Blockbusters", 0xFF15347A),
        OttPlatformItem("zee5", "ZEE5", "Z5", "Indian Originals & Dramas", 0xFF8230C6),
        OttPlatformItem("sony_liv", "SonyLIV", "SONY LIV", "Scam Series & Hindi Cinema", 0xFF1F2937),
        OttPlatformItem("apple_tv", "Apple TV+", "tv+", "Prestige Sci-Fi & 4K HDR", 0xFF27272A),
        OttPlatformItem("crunchyroll", "Crunchyroll", "CR", "Simulcast Anime & Classics", 0xFFF47521),
        OttPlatformItem("hulu", "Hulu", "hulu", "FX Originals & Series", 0xFF1CE783),
        OttPlatformItem("max", "Max", "MAX", "HBO, DC & A24 Cinema", 0xFF002BE7),
        OttPlatformItem("disney_plus", "Disney+", "D+", "Marvel, Pixar & Star Wars", 0xFF113CCF),
        OttPlatformItem("paramount_plus", "Paramount+", "P+", "Showtime & Paramount Hits", 0xFF0064FF),
        OttPlatformItem("peacock", "Peacock", "PEACOCK", "NBCUniversal & Exclusives", 0xFF18181B),
        OttPlatformItem("sun_nxt", "Sun NXT", "SUN", "Tamil, Telugu & Malayalam", 0xFFE11D48),
        OttPlatformItem("aha", "aha", "AHA", "Telugu & Tamil Originals", 0xFFFF6D00),
        OttPlatformItem("hoichoi", "Hoichoi", "HOI", "Bengali Cinema & Series", 0xFFD9232E),
        OttPlatformItem("mubi", "MUBI", "MUBI", "Curated Auteur Cinema", 0xFF001489),
        OttPlatformItem("tubi_tv", "Tubi", "tubi", "Free Movies & Cult Classics", 0xFFFA382F),
        OttPlatformItem("discovery_plus", "discovery+", "d+", "Science, True Crime & Docs", 0xFF0284C7),
        OttPlatformItem("curiosity_stream", "Curiosity Stream", "CS", "Award-Winning Documentaries", 0xFF0F766E),
        OttPlatformItem("guidedoc", "GuideDoc", "GD", "Independent Documentaries", 0xFF334155),
        OttPlatformItem("docsville", "Docsville", "DOCS", "Festival Non-Fiction", 0xFF475569),
        OttPlatformItem("magellan_tv", "MagellanTV", "MTV", "History, Space & Nature Docs", 0xFF1E3A8A),
        OttPlatformItem("goldmines_play", "Goldmines", "GOLD", "Hindi Dubbed South Hits", 0xFFB45309),
        OttPlatformItem("shemaroome", "ShemarooMe", "SHM", "Bollywood & Gujarati Hits", 0xFFEA580C),
        OttPlatformItem("mx_player", "MX Player", "MX", "Hindi Web Series & Dramas", 0xFF2563EB),
        OttPlatformItem("altbalaji", "ALTT", "ALTT", "Desi Thriller & Drama", 0xFFBE123C),
        OttPlatformItem("voot", "Voot", "VOOT", "Colors & Indian Originals", 0xFF7C3AED),
        OttPlatformItem("ullu", "Ullu", "ULLU", "Indian Regional Web Series", 0xFF9F1239),
        OttPlatformItem("eros_now", "Eros Now", "EROS", "Classic & Modern Bollywood", 0xFF0D9488),
        OttPlatformItem("hungama", "Hungama Play", "HNG", "Bollywood & Regional Films", 0xFFDC2626),
        OttPlatformItem("lionsgate_play", "Lionsgate Play", "LGP", "Action & Hollywood Franchises", 0xFF1E293B),
        OttPlatformItem("fancode", "FanCode", "FC", "Cricket & Sports Documentaries", 0xFFEA580C),
        OttPlatformItem("dazn", "DAZN", "DAZN", "Boxing, MMA & Sports Docs", 0xFF18181B),
        OttPlatformItem("espn_plus", "ESPN+", "ESPN+", "30 for 30 & Sports Features", 0xFFDC2626),
        OttPlatformItem("shudder", "Shudder", "SHUD", "Horror, Thriller & Mystery", 0xFF7F1D1D),
        OttPlatformItem("criterion", "Criterion Channel", "CC", "Classic & World Cinema", 0xFF27272A),
        OttPlatformItem("kanopy", "Kanopy", "KAN", "Festival & Indie Films", 0xFF047857),
        OttPlatformItem("rakuten_viki", "Viki", "VIKI", "K-Dramas & Asian Romance", 0xFF0284C7),
        OttPlatformItem("iqiyi", "iQIYI", "iQ", "C-Drama, K-Drama & Anime", 0xFF16A34A),
        OttPlatformItem("wetv", "WeTV", "WeTV", "Asian Dramas & Variety", 0xFFEA580C),
        OttPlatformItem("hidive", "HIDIVE", "HDV", "Uncut & Simulcast Anime", 0xFF0284C7),
        OttPlatformItem("funimation", "Funimation", "FUN", "Dubbed Anime Classics", 0xFF5B21B6),
        OttPlatformItem("plex", "Plex", "PLEX", "Free Ad-Supported Cinema", 0xFFD97706),
        OttPlatformItem("pluto_tv", "Pluto TV", "PLUTO", "On-Demand Movies & Series", 0xFF1D4ED8),
        OttPlatformItem("roku_channel", "The Roku Channel", "ROKU", "Originals & Popular Hits", 0xFF6D28D9),
        OttPlatformItem("britbox", "BritBox", "BRIT", "British Crime & Mystery", 0xFF1E40AF)
    )

    val studios: List<StudioItem> = listOf(
        StudioItem(
            id = "marvel",
            name = "Marvel Studios",
            badge = "MARVEL",
            accentHex = 0xFFE62429,
            matchGenres = listOf("Action", "Sci-Fi", "Adventure"),
            preferredGenres = listOf("Action", "Sci-Fi"),
            matchCategories = emptyList(),
            matchKeywords = listOf("avengers", "spider-man", "deadpool", "iron man", "captain america", "thor", "guardians", "loki", "wandavision", "daredevil", "x-men", "venom")
        ),
        StudioItem(
            id = "a24",
            name = "A24",
            badge = "A24",
            accentHex = 0xFF3F3F46,
            matchGenres = listOf("Drama", "Mystery", "Horror"),
            preferredGenres = listOf("Drama", "Mystery"),
            matchCategories = emptyList(),
            matchKeywords = listOf("everything everywhere", "hereditary", "midsommar", "past lives", "moonlight", "ex machina", "civil war", "talk to me", "lighthouse", "uncut gems")
        ),
        StudioItem(
            id = "pixar",
            name = "Pixar",
            badge = "PIXAR",
            accentHex = 0xFF0284C7,
            matchGenres = listOf("Animation", "Family", "Adventure"),
            preferredGenres = listOf("Animation", "Family"),
            matchCategories = emptyList(),
            matchKeywords = listOf("inside out", "toy story", "coco", "incredibles", "finding nemo", "ratatouille", "wall-e", "soul", "up", "monsters")
        ),
        StudioItem(
            id = "ghibli",
            name = "Studio Ghibli",
            badge = "GHIBLI",
            accentHex = 0xFF059669,
            matchGenres = listOf("Anime", "Animation", "Fantasy"),
            preferredGenres = listOf("Anime", "Fantasy"),
            matchCategories = listOf("anime"),
            matchKeywords = listOf("spirited away", "totoro", "howl", "mononoke", "ponyo", "kiki", "boy and the heron", "nausicaa", "castle in the sky")
        ),
        StudioItem(
            id = "warner",
            name = "Warner Bros.",
            badge = "WB",
            accentHex = 0xFF1D4ED8,
            matchGenres = listOf("Sci-Fi", "Adventure", "Action"),
            preferredGenres = listOf("Sci-Fi", "Adventure"),
            matchCategories = emptyList(),
            matchKeywords = listOf("dune", "harry potter", "blade runner", "matrix", "inception", "interstellar", "lord of the rings", "mad max", "barbie", "tenet")
        ),
        StudioItem(
            id = "dharma",
            name = "Dharma Productions",
            badge = "DHARMA",
            accentHex = 0xFFF59E0B,
            matchGenres = listOf("Bollywood", "Drama", "Romance"),
            preferredGenres = listOf("Bollywood", "Drama"),
            matchCategories = listOf("bollywood"),
            matchKeywords = listOf("yeh jawaani", "kabhi khushi", "kuch kuch", "brahmastra", "shershaah", "rocky aur rani", "raazi", "student of the year", "kal ho naa ho")
        ),
        StudioItem(
            id = "hbo",
            name = "HBO",
            badge = "HBO",
            accentHex = 0xFF4C1D95,
            matchGenres = listOf("Drama", "Crime", "Sci-Fi & Fantasy"),
            preferredGenres = listOf("Drama", "Crime"),
            matchCategories = emptyList(),
            matchKeywords = listOf("game of thrones", "house of the dragon", "last of us", "succession", "chernobyl", "sopranos", "wire", "euphoria", "true detective", "white lotus", "penguin")
        ),
        StudioItem(
            id = "yrf",
            name = "Yash Raj Films",
            badge = "YRF",
            accentHex = 0xFFBE123C,
            matchGenres = listOf("Bollywood", "Action", "Thriller"),
            preferredGenres = listOf("Bollywood", "Action"),
            matchCategories = listOf("bollywood"),
            matchKeywords = listOf("pathaan", "tiger", "war", "dhoom", "ddlj", "dilwale", "sultan", "chak de", "ek tha tiger", "fighter")
        ),
        StudioItem(
            id = "sony",
            name = "Sony Pictures",
            badge = "SONY",
            accentHex = 0xFF0F766E,
            matchGenres = listOf("Action", "Animation", "Crime"),
            preferredGenres = listOf("Action", "Animation"),
            matchCategories = emptyList(),
            matchKeywords = listOf("spider-verse", "spider-man", "breaking bad", "better call saul", "the boys", "bad boys", "uncharted", "jumanji", "ghostbusters")
        ),
        StudioItem(
            id = "dc",
            name = "DC Studios",
            badge = "DC",
            accentHex = 0xFF0369A1,
            matchGenres = listOf("Action", "Crime", "Thriller"),
            preferredGenres = listOf("Action", "Crime"),
            matchCategories = emptyList(),
            matchKeywords = listOf("batman", "dark knight", "joker", "superman", "aquaman", "justice league", "flash", "peacemaker", "penguin", "suicide squad")
        )
    )
}
