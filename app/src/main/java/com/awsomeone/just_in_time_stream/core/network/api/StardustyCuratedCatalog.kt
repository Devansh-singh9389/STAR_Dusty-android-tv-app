package com.awsomeone.just_in_time_stream.core.network.api

import androidx.compose.runtime.Immutable
import com.awsomeone.just_in_time_stream.model.MediaItem
import com.awsomeone.just_in_time_stream.model.MediaType

@Immutable
data class OttPlatformItem(
    val id: String,
    val name: String,
    val badge: String,
    val tagline: String,
    val accentHex: Long,
    val matchGenres: List<String>,
    val matchKeywords: List<String>
)

@Immutable
data class StudioItem(
    val id: String,
    val name: String,
    val badge: String,
    val accentHex: Long,
    val matchGenres: List<String>,
    val matchKeywords: List<String>
)

/**
 * Instant 0-ms curated showcase & regional catalog matching https://stardusty.net/
 * so Home, Movies, Series, and Anime & Regional tabs render rich shelves immediately
 * even before external Cinemeta/Kitsu/TMDB feeds finish or if TMDB is ISP-blocked.
 */
object StardustyCuratedCatalog {

    private fun tmdbImg(path: String, size: String = "w780"): String =
        "https://stardusty.net/api/img?url=https%3A%2F%2Fimage.tmdb.org%2Ft%2Fp%2F$size$path"

    val heroItems: List<MediaItem> = listOf(
        MediaItem(
            id = 95396, tmdbId = 95396, imdbId = "tt11280740",
            title = "Severance", type = MediaType.SERIES, rating = "8.4", year = "2022",
            duration = "2 Seasons", ageRating = "TV-MA",
            genres = listOf("Sci-Fi", "Mystery", "Drama"),
            synopsis = "Mark leads a team of office workers whose memories have been surgically divided between their work and personal lives.",
            cardImageUrl = tmdbImg("/qpin8cASXEVtwhzNsprHYFiOAGk.jpg", "w780"),
            posterImageUrl = tmdbImg("/lFf6LLrQjYldcZItzOkGmMMigP7.jpg", "w500"),
            backgroundImageUrl = tmdbImg("/qpin8cASXEVtwhzNsprHYFiOAGk.jpg", "w1280"),
            has4K = true, hasHindiDub = true
        ),
        MediaItem(
            id = 335984, tmdbId = 335984, imdbId = "tt1856101",
            title = "Blade Runner 2049", type = MediaType.MOVIE, rating = "7.6", year = "2017",
            duration = "2h 44m", ageRating = "R",
            genres = listOf("Sci-Fi", "Drama"),
            synopsis = "Young Blade Runner K's discovery of a long-buried secret leads him to track down former Blade Runner Rick Deckard.",
            cardImageUrl = tmdbImg("/ilRyazdMJwN05exqhwK4tMKBYZs.jpg", "w780"),
            posterImageUrl = tmdbImg("/gajva2L0rPYkEWjzgFlBXCAVBE5.jpg", "w500"),
            backgroundImageUrl = tmdbImg("/ilRyazdMJwN05exqhwK4tMKBYZs.jpg", "w1280"),
            has4K = true, hasHindiDub = true
        ),
        MediaItem(
            id = 119051, tmdbId = 119051, imdbId = "tt13443470",
            title = "Wednesday", type = MediaType.SERIES, rating = "8.4", year = "2022",
            duration = "2 Seasons", ageRating = "TV-14",
            genres = listOf("Sci-Fi", "Mystery", "Comedy"),
            synopsis = "Wednesday Addams investigates a murder spree while navigating her years as a student at Nevermore Academy.",
            cardImageUrl = tmdbImg("/iHSwvRVsRyxpX7FE7GbviaDvgGZ.jpg", "w780"),
            posterImageUrl = tmdbImg("/9PFonBhy4cQy7Jz20NpMygczOkv.jpg", "w500"),
            backgroundImageUrl = tmdbImg("/iHSwvRVsRyxpX7FE7GbviaDvgGZ.jpg", "w1280"),
            has4K = true, hasHindiDub = true
        ),
        MediaItem(
            id = 533535, tmdbId = 533535, imdbId = "tt6263850",
            title = "Deadpool & Wolverine", type = MediaType.MOVIE, rating = "7.7", year = "2024",
            duration = "2h 08m", ageRating = "R",
            genres = listOf("Action", "Comedy", "Sci-Fi"),
            synopsis = "A listless Wade Wilson toils away in civilian life until his homeworld faces an existential threat.",
            cardImageUrl = tmdbImg("/yDHYTfA3R0jFYba16jBB1ef8oIt.jpg", "w780"),
            posterImageUrl = tmdbImg("/8cdWjvZQUExUUTzyp4t6EDMubfO.jpg", "w500"),
            backgroundImageUrl = tmdbImg("/yDHYTfA3R0jFYba16jBB1ef8oIt.jpg", "w1280"),
            has4K = true, hasHindiDub = true
        ),
        MediaItem(
            id = 693134, tmdbId = 693134, imdbId = "tt15239678",
            title = "Dune: Part Two", type = MediaType.MOVIE, rating = "8.6", year = "2024",
            duration = "2h 46m", ageRating = "PG-13",
            genres = listOf("Sci-Fi", "Adventure", "Drama"),
            synopsis = "Paul Atreides unites with Chani and the Fremen while seeking revenge against the conspirators who destroyed his family.",
            cardImageUrl = tmdbImg("/xOMo8BRK7PfcJv9JCnx7s5hj0PX.jpg", "w780"),
            posterImageUrl = tmdbImg("/1pdfLvkbY9ohJlCjQH2CZjjYVvJ.jpg", "w500"),
            backgroundImageUrl = tmdbImg("/xOMo8BRK7PfcJv9JCnx7s5hj0PX.jpg", "w1280"),
            has4K = true, hasHindiDub = true
        )
    )

    val bollywoodItems: List<MediaItem> = listOf(
        MediaItem(
            id = 101352, tmdbId = 101352, imdbId = "tt12004706",
            title = "Panchayat", type = MediaType.SERIES, rating = "9.0", year = "2024",
            duration = "3 Seasons", ageRating = "13+",
            genres = listOf("Bollywood", "Comedy", "Drama"),
            synopsis = "An engineering graduate joins as secretary of a Panchayat office in a remote Uttar Pradesh village.",
            cardImageUrl = tmdbImg("/iZ8EtGAqKWZdRJPzWfFseNfVxjh.jpg", "w780"),
            posterImageUrl = tmdbImg("/8ivTX5q2otqXvH815BcOhxVkTPW.jpg", "w500"),
            backgroundImageUrl = tmdbImg("/iZ8EtGAqKWZdRJPzWfFseNfVxjh.jpg", "w1280"),
            has4K = true, hasHindiDub = true
        ),
        MediaItem(
            id = 84105, tmdbId = 84105, imdbId = "tt6473300",
            title = "Mirzapur", type = MediaType.SERIES, rating = "8.5", year = "2024",
            duration = "3 Seasons", ageRating = "18+",
            genres = listOf("Bollywood", "Crime", "Action", "Thriller"),
            synopsis = "A shocking incident at a wedding procession ignites a chain of events entangling the rule of Kaleen Bhaiya.",
            cardImageUrl = tmdbImg("/7M5eE8L4qG2P6m0c5X0Q2M8yF8x.jpg", "w780"),
            posterImageUrl = tmdbImg("/p0qM8h3cR8cF0d1Q4e6yW5w2vP3.jpg", "w500"),
            backgroundImageUrl = tmdbImg("/7M5eE8L4qG2P6m0c5X0Q2M8yF8x.jpg", "w1280"),
            has4K = true, hasHindiDub = true
        ),
        MediaItem(
            id = 579974, tmdbId = 579974, imdbId = "tt8178634",
            title = "RRR (Rise Roar Revolt)", type = MediaType.MOVIE, rating = "8.0", year = "2022",
            duration = "3h 07m", ageRating = "PG-13",
            genres = listOf("Bollywood", "South Indian", "Action", "Drama"),
            synopsis = "Two legendary revolutionaries forge an unstoppable bond while fighting against British colonial rule.",
            cardImageUrl = tmdbImg("/kj3D3X6jX8m7tO1xM0t4I6w4p7V.jpg", "w780"),
            posterImageUrl = tmdbImg("/nEufeZlyAOLqO2brrs0yeF1lgXO.jpg", "w500"),
            backgroundImageUrl = tmdbImg("/kj3D3X6jX8m7tO1xM0t4I6w4p7V.jpg", "w1280"),
            has4K = true, hasHindiDub = true
        ),
        MediaItem(
            id = 872906, tmdbId = 872906, imdbId = "tt15354916",
            title = "Jawan", type = MediaType.MOVIE, rating = "7.8", year = "2023",
            duration = "2h 49m", ageRating = "UA 16+",
            genres = listOf("Bollywood", "Hindi Movies", "Action", "Thriller"),
            synopsis = "A prison warden recruits inmates to commit outrageous crimes that shed light on corruption and injustice.",
            cardImageUrl = tmdbImg("/ctMserH8g2SeOAnCw5gFjdQF8mo.jpg", "w780"),
            posterImageUrl = tmdbImg("/jFt1gS4BGHlK8xt76Y81Alp4dbt.jpg", "w500"),
            backgroundImageUrl = tmdbImg("/ctMserH8g2SeOAnCw5gFjdQF8mo.jpg", "w1280"),
            has4K = true, hasHindiDub = true
        ),
        MediaItem(
            id = 587092, tmdbId = 587092, imdbId = "tt8999762",
            title = "K.G.F: Chapter 2", type = MediaType.MOVIE, rating = "8.6", year = "2022",
            duration = "2h 48m", ageRating = "UA 16+",
            genres = listOf("Bollywood", "South Indian", "Action", "Drama"),
            synopsis = "Rocky's blood-soaked ascent as kingpin of Kolar Gold Fields draws deadly enemies from across the nation.",
            cardImageUrl = tmdbImg("/lY2DhbA7Hy44fAKddr06UrXWWaQ.jpg", "w780"),
            posterImageUrl = tmdbImg("/khNVygGFPbqLB6i60n9gK28z4lB.jpg", "w500"),
            backgroundImageUrl = tmdbImg("/lY2DhbA7Hy44fAKddr06UrXWWaQ.jpg", "w1280"),
            has4K = true, hasHindiDub = true
        ),
        MediaItem(
            id = 916224, tmdbId = 916224, imdbId = "tt15327088",
            title = "Kantara", type = MediaType.MOVIE, rating = "8.5", year = "2022",
            duration = "2h 30m", ageRating = "UA 16+",
            genres = listOf("Bollywood", "South Indian", "Action", "Drama"),
            synopsis = "When greed paves the way for betrayal and murder, a young tribal reluctantly dons the traditions of his ancestors.",
            cardImageUrl = tmdbImg("/TU9NIjwzjoKPwQHoHshkFcQUCG.jpg", "w780"),
            posterImageUrl = tmdbImg("/j1W4N7c5d3V1qQ1d1g6X8wL7k0C.jpg", "w500"),
            backgroundImageUrl = tmdbImg("/TU9NIjwzjoKPwQHoHshkFcQUCG.jpg", "w1280"),
            has4K = true, hasHindiDub = true
        ),
        MediaItem(
            id = 123463, tmdbId = 123463, imdbId = "tt2469980",
            title = "Carry On Jatta", type = MediaType.MOVIE, rating = "8.3", year = "2012",
            duration = "2h 12m", ageRating = "13+",
            genres = listOf("Bollywood", "Punjabi", "Comedy"),
            synopsis = "Jass tries to marry Mahie who wants an orphan groom, sparking a legendary comedy of mistaken identities.",
            cardImageUrl = tmdbImg("/aGMnsSAps1tSmbWrUbmVEijaJWe.jpg", "w780"),
            posterImageUrl = tmdbImg("/3KJ8UiNloo0Un2osnQOuyXfqNO2.jpg", "w500"),
            backgroundImageUrl = tmdbImg("/aGMnsSAps1tSmbWrUbmVEijaJWe.jpg", "w1280"),
            has4K = false, hasHindiDub = true
        ),
        MediaItem(
            id = 111188, tmdbId = 111188, imdbId = "tt12392504",
            title = "Scam 1992: The Harshad Mehta Story", type = MediaType.SERIES, rating = "9.2", year = "2020",
            duration = "1 Season", ageRating = "16+",
            genres = listOf("Bollywood", "Indian Dramas", "Crime", "Drama"),
            synopsis = "Set in 1980s and 90s Bombay, it follows the meteoric rise and catastrophic downfall of stockbroker Harshad Mehta.",
            cardImageUrl = tmdbImg("/6L6ubKO0pC4o0T3zW3E1S5X1Z6L.jpg", "w780"),
            posterImageUrl = tmdbImg("/8w2Q7M1a4pY5gG9K7d6l3Z1h0F9.jpg", "w500"),
            backgroundImageUrl = tmdbImg("/6L6ubKO0pC4o0T3zW3E1S5X1Z6L.jpg", "w1280"),
            has4K = true, hasHindiDub = true
        ),
        MediaItem(
            id = 20453, tmdbId = 20453, imdbId = "tt1187043",
            title = "3 Idiots", type = MediaType.MOVIE, rating = "8.4", year = "2009",
            duration = "2h 50m", ageRating = "PG-13",
            genres = listOf("Bollywood", "Hindi Movies", "Comedy", "Drama"),
            synopsis = "Two friends embark on a quest for a lost buddy while reminiscing about their inspiring college days.",
            cardImageUrl = tmdbImg("/u7kuUaySqXBVAtqEl9vkTkAzHV9.jpg", "w780"),
            posterImageUrl = tmdbImg("/66A9MqXOyVFCssoloscw79z8Tew.jpg", "w500"),
            backgroundImageUrl = tmdbImg("/u7kuUaySqXBVAtqEl9vkTkAzHV9.jpg", "w1280"),
            has4K = true, hasHindiDub = true
        )
    )

    val pakistaniItems: List<MediaItem> = listOf(
        MediaItem(
            id = 67170, tmdbId = 67170, imdbId = "tt2390729",
            title = "Zindagi Gulzar Hai", type = MediaType.SERIES, rating = "9.1", year = "2012",
            duration = "26 Episodes", ageRating = "13+",
            genres = listOf("Pakistani", "Pakistani Drama", "Romance", "Drama"),
            synopsis = "Kashaf Murtaza, a resilient scholar raised by a single mother, crosses paths with Zaroon Junaid.",
            cardImageUrl = tmdbImg("/93Y7yqk0KdYsZt4n3q7lgQ5pqdg.jpg", "w780"),
            posterImageUrl = tmdbImg("/hssHwWMboXTENQ7QlAj45ojTEmy.jpg", "w500"),
            backgroundImageUrl = tmdbImg("/93Y7yqk0KdYsZt4n3q7lgQ5pqdg.jpg", "w1280"),
            has4K = false, hasHindiDub = true
        ),
        MediaItem(
            id = 65159, tmdbId = 65159, imdbId = "tt2110566",
            title = "Humsafar", type = MediaType.SERIES, rating = "9.0", year = "2011",
            duration = "23 Episodes", ageRating = "13+",
            genres = listOf("Pakistani", "Pakistani Drama", "Romance", "Drama"),
            synopsis = "Ashar and Khirad enter an arranged marriage only to face family conspiracy and heartfelt reconciliation.",
            cardImageUrl = tmdbImg("/jvmhaK1IMtTuDmhLkqxTJTlLhKp.jpg", "w780"),
            posterImageUrl = tmdbImg("/jvmhaK1IMtTuDmhLkqxTJTlLhKp.jpg", "w500"),
            backgroundImageUrl = tmdbImg("/jvmhaK1IMtTuDmhLkqxTJTlLhKp.jpg", "w1280"),
            has4K = false, hasHindiDub = true
        ),
        MediaItem(
            id = 216870, tmdbId = 216870, imdbId = "tt24998780",
            title = "Tere Bin", type = MediaType.SERIES, rating = "8.8", year = "2022",
            duration = "58 Episodes", ageRating = "13+",
            genres = listOf("Pakistani", "Pakistani Drama", "Romance", "Drama"),
            synopsis = "Meerab and Murtasim navigate pride, family rivalry, and unexpected devotion in a sweeping drama.",
            cardImageUrl = tmdbImg("/3yEHM2HT2vrUtO93YzTJNgEfiZG.jpg", "w780"),
            posterImageUrl = tmdbImg("/3yEHM2HT2vrUtO93YzTJNgEfiZG.jpg", "w500"),
            backgroundImageUrl = tmdbImg("/3yEHM2HT2vrUtO93YzTJNgEfiZG.jpg", "w1280"),
            has4K = false, hasHindiDub = true
        ),
        MediaItem(
            id = 130198, tmdbId = 130198, imdbId = "tt15175130",
            title = "Parizaad", type = MediaType.SERIES, rating = "9.3", year = "2021",
            duration = "29 Episodes", ageRating = "13+",
            genres = listOf("Pakistani", "Pakistani Drama", "Drama"),
            synopsis = "A soulful poet faces societal prejudice throughout his life before rising from humble beginnings.",
            cardImageUrl = tmdbImg("/xs1OvZuuKxvwwOcP92RNRs2dkbS.jpg", "w780"),
            posterImageUrl = tmdbImg("/xs1OvZuuKxvwwOcP92RNRs2dkbS.jpg", "w500"),
            backgroundImageUrl = tmdbImg("/xs1OvZuuKxvwwOcP92RNRs2dkbS.jpg", "w1280"),
            has4K = false, hasHindiDub = true
        )
    )

    val kdramaAndGlobal4K: List<MediaItem> = listOf(
        MediaItem(
            id = 93405, tmdbId = 93405, imdbId = "tt10919420",
            title = "Squid Game", type = MediaType.SERIES, rating = "8.0", year = "2024",
            duration = "2 Seasons", ageRating = "TV-MA",
            genres = listOf("K-Drama", "Thriller", "Drama"),
            synopsis = "Hundreds of cash-strapped players accept an invitation to compete in deadly children's games.",
            cardImageUrl = tmdbImg("/2meX1nMdScFOoV4370rqHWKmXhY.jpg", "w780"),
            posterImageUrl = tmdbImg("/dDlEmu3EZ0Pgg93K2SVNLCjCSvE.jpg", "w500"),
            backgroundImageUrl = tmdbImg("/2meX1nMdScFOoV4370rqHWKmXhY.jpg", "w1280"),
            has4K = true, hasHindiDub = true
        ),
        MediaItem(
            id = 94796, tmdbId = 94796, imdbId = "tt10850932",
            title = "Crash Landing on You", type = MediaType.SERIES, rating = "8.7", year = "2019",
            duration = "1 Season", ageRating = "TV-14",
            genres = listOf("K-Drama", "Romance", "Drama"),
            synopsis = "A paragliding mishap drops a South Korean heiress in North Korea and into the life of an army officer.",
            cardImageUrl = tmdbImg("/f1f3k9mB2nQ9X8p7c1wY7w8B1K0.jpg", "w780"),
            posterImageUrl = tmdbImg("/q9q7a8wQ7e4m9V1zK2sP1xN8k5F.jpg", "w500"),
            backgroundImageUrl = tmdbImg("/f1f3k9mB2nQ9X8p7c1wY7w8B1K0.jpg", "w1280"),
            has4K = true, hasHindiDub = true
        ),
        MediaItem(
            id = 94605, tmdbId = 94605, imdbId = "tt11126994",
            title = "Arcane", type = MediaType.SERIES, rating = "9.0", year = "2024",
            duration = "2 Seasons", ageRating = "TV-14",
            genres = listOf("Animation", "Sci-Fi", "Action", "Drama"),
            synopsis = "Amid the stark discord of twin cities Piltover and Zaun, two sisters fight on rival sides.",
            cardImageUrl = tmdbImg("/q8eejfqf0Kx3i4W7Y9b0m6N4e9s.jpg", "w780"),
            posterImageUrl = tmdbImg("/fqldf2t8ztc93wn3kMx8H7G1V6N.jpg", "w500"),
            backgroundImageUrl = tmdbImg("/q8eejfqf0Kx3i4W7Y9b0m6N4e9s.jpg", "w1280"),
            has4K = true, hasHindiDub = true
        ),
        MediaItem(
            id = 66732, tmdbId = 66732, imdbId = "tt4574334",
            title = "Stranger Things", type = MediaType.SERIES, rating = "8.6", year = "2016",
            duration = "4 Seasons", ageRating = "TV-14",
            genres = listOf("Sci-Fi", "Horror", "Mystery", "Drama"),
            synopsis = "When a young boy vanishes, a small town uncovers a mystery involving secret experiments and supernatural forces.",
            cardImageUrl = tmdbImg("/56v2KjBlU4XaOv9rVYEQypROD7P.jpg", "w780"),
            posterImageUrl = tmdbImg("/49WJfeN0moxb9IPfGn8AIqMGskD.jpg", "w500"),
            backgroundImageUrl = tmdbImg("/56v2KjBlU4XaOv9rVYEQypROD7P.jpg", "w1280"),
            has4K = true, hasHindiDub = true
        ),
        MediaItem(
            id = 76479, tmdbId = 76479, imdbId = "tt1190634",
            title = "The Boys", type = MediaType.SERIES, rating = "8.7", year = "2024",
            duration = "4 Seasons", ageRating = "TV-MA",
            genres = listOf("Action", "Sci-Fi", "Crime", "Drama"),
            synopsis = "A group of vigilantes set out to take down corrupt superheroes who abuse their superpowers.",
            cardImageUrl = tmdbImg("/7cqKGQMnNabzOpi7qaIgZvQ7NGV.jpg", "w780"),
            posterImageUrl = tmdbImg("/2zmTngn1tYC1AvfnrFLhxeD82hz.jpg", "w500"),
            backgroundImageUrl = tmdbImg("/7cqKGQMnNabzOpi7qaIgZvQ7NGV.jpg", "w1280"),
            has4K = true, hasHindiDub = true
        ),
        MediaItem(
            id = 872585, tmdbId = 872585, imdbId = "tt15398776",
            title = "Oppenheimer", type = MediaType.MOVIE, rating = "8.9", year = "2023",
            duration = "3h 00m", ageRating = "R",
            genres = listOf("Biography", "Drama", "History"),
            synopsis = "The story of J. Robert Oppenheimer's role in the development of the atomic bomb.",
            cardImageUrl = tmdbImg("/fm6KqXpk3M2HVveHwCrBSSBaO0V.jpg", "w780"),
            posterImageUrl = tmdbImg("/8Gxv8gSFCU0XGDykEGv7zR1n2ua.jpg", "w500"),
            backgroundImageUrl = tmdbImg("/fm6KqXpk3M2HVveHwCrBSSBaO0V.jpg", "w1280"),
            has4K = true, hasHindiDub = true
        ),
        MediaItem(
            id = 569094, tmdbId = 569094, imdbId = "tt9362722",
            title = "Spider-Man: Across the Spider-Verse", type = MediaType.MOVIE, rating = "8.7", year = "2023",
            duration = "2h 20m", ageRating = "PG",
            genres = listOf("Animation", "Action", "Adventure"),
            synopsis = "Miles Morales catapults across the Multiverse with a team of Spider-People.",
            cardImageUrl = tmdbImg("/4HodYYKEIsGOdinkGi2Ucz6X9i0.jpg", "w780"),
            posterImageUrl = tmdbImg("/8Vt6mWEReuy4Of61Lnj5Xj704m8.jpg", "w500"),
            backgroundImageUrl = tmdbImg("/4HodYYKEIsGOdinkGi2Ucz6X9i0.jpg", "w1280"),
            has4K = true, hasHindiDub = true
        ),
        MediaItem(
            id = 1396, tmdbId = 1396, imdbId = "tt0903747",
            title = "Breaking Bad", type = MediaType.SERIES, rating = "9.5", year = "2013",
            duration = "5 Seasons", ageRating = "TV-MA",
            genres = listOf("Crime", "Drama", "Thriller"),
            synopsis = "A chemistry teacher diagnosed with inoperable lung cancer turns to manufacturing methamphetamine.",
            cardImageUrl = tmdbImg("/gc8PfyTqzqltKPW3X0cIVUGmagz.jpg", "w780"),
            posterImageUrl = tmdbImg("/ztkUQFLlC19CCMYHW9o1zWhJRNq.jpg", "w500"),
            backgroundImageUrl = tmdbImg("/gc8PfyTqzqltKPW3X0cIVUGmagz.jpg", "w1280"),
            has4K = true, hasHindiDub = true
        )
    )

    val ottPlatforms: List<OttPlatformItem> = listOf(
        OttPlatformItem("netflix", "Netflix", "N", "Global Originals & 4K Hits", 0xFFE50914, listOf("Thriller", "Sci-Fi", "K-Drama"), listOf("stranger things", "squid game", "wednesday", "arcane", "crash landing")),
        OttPlatformItem("prime", "Amazon Prime Video", "prime", "Top Movies & Indian Originals", 0xFF00A8E1, listOf("Action", "Crime"), listOf("panchayat", "mirzapur", "the boys", "blade runner")),
        OttPlatformItem("hotstar", "JioHotstar", "HOTSTAR", "Disney, HBO & Blockbusters", 0xFF15347A, listOf("Fantasy", "Bollywood"), listOf("deadpool", "spider-man", "harry potter")),
        OttPlatformItem("zee5", "Zee5", "Z5", "Indian Originals & Dramas", 0xFF8230C6, listOf("Bollywood", "Pakistani"), listOf("rrr", "jawan", "zindagi", "humsafar")),
        OttPlatformItem("sonyliv", "Sony Liv", "SONY LIV", "Scam Series & Hindi Cinema", 0xFF1F2937, listOf("Crime", "Drama"), listOf("scam 1992", "3 idiots")),
        OttPlatformItem("appletv", "Apple TV+", "tv+", "Prestige Sci-Fi & 4K HDR", 0xFF27272A, listOf("Sci-Fi", "Mystery"), listOf("severance")),
        OttPlatformItem("crunchyroll", "Crunchyroll", "CR", "Simulcast Anime & Classics", 0xFFF47521, listOf("Anime", "Animation"), listOf("demon slayer", "attack on titan", "bleach", "cyberpunk"))
    )

    val studios: List<StudioItem> = listOf(
        StudioItem("marvel", "Marvel Studios", "MARVEL", 0xFFE62429, listOf("Action", "Sci-Fi"), listOf("deadpool", "spider-man", "avengers")),
        StudioItem("a24", "A24", "A24", 0xFF3F3F46, listOf("Drama", "Mystery"), listOf("everything", "hereditary", "past lives")),
        StudioItem("pixar", "Pixar", "PIXAR", 0xFF0284C7, listOf("Animation", "Family"), listOf("incredibles", "coco", "toy story")),
        StudioItem("ghibli", "Studio Ghibli", "GHIBLI", 0xFF059669, listOf("Anime", "Animation"), listOf("spirited away", "totoro", "howl")),
        StudioItem("warner", "Warner Bros.", "WB", 0xFF1D4ED8, listOf("Sci-Fi", "Adventure"), listOf("dune", "oppenheimer", "harry potter", "blade runner", "dark knight")),
        StudioItem("dharma", "Dharma Productions", "DHARMA", 0xFFF59E0B, listOf("Bollywood", "Drama"), listOf("rrr", "jawan", "3 idiots", "kantara")),
        StudioItem("hbo", "HBO", "HBO", 0xFF4C1D95, listOf("Drama", "Crime"), listOf("breaking bad", "severance", "last of us")),
        StudioItem("yrf", "Yash Raj Films", "YRF", 0xFFBE123C, listOf("Bollywood", "Action"), listOf("jawan", "pathaan", "war", "3 idiots")),
        StudioItem("sony", "Sony Pictures", "SONY", 0xFF0F766E, listOf("Action", "Animation"), listOf("spider-man", "breaking bad")),
        StudioItem("dc", "DC Studios", "DC", 0xFF0369A1, listOf("Action", "Crime"), listOf("batman", "dark knight", "joker"))
    )

    val regionOptions: List<String> = listOf(
        "Global", "Pakistan", "India", "United States", "United Kingdom",
        "South Korea", "Japan", "Canada", "Australia", "UAE"
    )

    val allCurated: List<MediaItem> =
        (heroItems + bollywoodItems + pakistaniItems + kdramaAndGlobal4K).distinctBy { it.id }
}
