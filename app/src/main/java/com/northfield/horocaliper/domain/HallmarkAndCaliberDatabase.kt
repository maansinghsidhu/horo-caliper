package com.northfield.horocaliper.domain

enum class HallmarkOrigin(val label: String) {
    ALL("All Origins"),
    SWISS("Swiss"),
    FRENCH("French"),
    UK("United Kingdom"),
}

enum class PreciousMetal(val label: String) {
    ALL("All Metals"),
    GOLD("Gold"),
    SILVER("Silver"),
    PLATINUM("Platinum"),
}

data class HallmarkEntry(
    val id: String,
    val name: String,
    val origin: HallmarkOrigin,
    val metal: PreciousMetal,
    val purityCode: String,
    val karatLabel: String,
    val motifDescription: String,
    val eraRange: String,
    val assayNote: String,
)

data class CaliberEntry(
    val id: String,
    val maker: String,
    val caliberName: String,
    val beatRateVph: Int,
    val jewels: Int,
    val powerReserveHours: Int,
    val diameterMm: Double,
    val heightMm: Double,
    val era: String,
    val complication: String,
    val serviceNote: String,
)

enum class WatchHouse(val id: String, val displayName: String, val placeholder: String) {
    OMEGA("omega", "Omega", "e.g. 24501999"),
    ROLEX("rolex", "Rolex", "e.g. 3948100 or R412000"),
    LONGINES("longines", "Longines", "e.g. 12450100"),
    SEIKO("seiko", "Seiko (6-digit)", "e.g. 7N0412"),
    TISSOT("tissot", "Tissot", "e.g. 11850200"),
    ZENITH("zenith", "Zenith", "e.g. 6410200"),
}

data class SerialEstimateResult(
    val house: WatchHouse,
    val normalizedInput: String,
    val estimatedPeriod: String,
    val confidenceNote: String,
)

/**
 * Offline horological reference catalog for Swiss, French, and UK precious-metal hallmarks,
 * vintage/modern movement calibers, and serial-year estimation.
 */
object HallmarkAndCaliberDatabase {
    val hallmarks: List<HallmarkEntry>
        get() = HallmarkCatalogData.entries

    val calibers: List<CaliberEntry>
        get() = CaliberCatalogData.entries

    fun searchHallmarks(
        query: String,
        origin: HallmarkOrigin = HallmarkOrigin.ALL,
        metal: PreciousMetal = PreciousMetal.ALL,
    ): List<HallmarkEntry> {
        val q = query.trim().lowercase()
        return hallmarks.filter { entry ->
            (origin == HallmarkOrigin.ALL || entry.origin == origin) &&
                (metal == PreciousMetal.ALL || entry.metal == metal) &&
                (
                    q.isEmpty() ||
                        entry.name.lowercase().contains(q) ||
                        entry.purityCode.lowercase().contains(q) ||
                        entry.karatLabel.lowercase().contains(q) ||
                        entry.motifDescription.lowercase().contains(q)
                    )
        }
    }

    fun searchCalibers(query: String): List<CaliberEntry> {
        val tokens = query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return calibers
        return calibers.filter { entry ->
            val searchable =
                "${entry.maker} ${entry.caliberName} ${entry.complication} ${entry.beatRateVph}".lowercase()
            tokens.all { token -> searchable.contains(token) }
        }
    }

    fun estimateSerialYear(house: WatchHouse, rawSerial: String): SerialEstimateResult? {
        val clean = rawSerial.trim().uppercase().replace(" ", "")
        if (clean.length < 4) return null
        return when (house) {
            WatchHouse.SEIKO -> estimateSeikoSerial(clean)
            WatchHouse.OMEGA -> estimateNumericRange(house, clean, omegaBrackets)
            WatchHouse.ROLEX -> estimateRolexSerial(clean)
            WatchHouse.LONGINES -> estimateNumericRange(house, clean, longinesBrackets)
            WatchHouse.TISSOT -> estimateNumericRange(house, clean, tissotBrackets)
            WatchHouse.ZENITH -> estimateNumericRange(house, clean, zenithBrackets)
        }
    }

    private fun estimateSeikoSerial(clean: String): SerialEstimateResult? {
        if (clean.length < 6 || !clean[0].isDigit()) return null
        val decadeDigit = clean[0].digitToInt()
        val monthLabel = seikoMonths[clean[1]] ?: return null
        val years = listOf(1960 + decadeDigit, 1970 + decadeDigit, 1980 + decadeDigit, 1990 + decadeDigit)
        return SerialEstimateResult(
            house = WatchHouse.SEIKO,
            normalizedInput = clean,
            estimatedPeriod = "$monthLabel (${years.joinToString(" / ")})",
            confidenceNote = "Match exact decade against movement caliber era (e.g. 6139 -> 1970s, 7S26 -> 1996+).",
        )
    }

    private fun estimateRolexSerial(clean: String): SerialEstimateResult? {
        val letterEra = rolexLetterEras[clean.first()]
        if (letterEra != null) {
            return SerialEstimateResult(
                house = WatchHouse.ROLEX,
                normalizedInput = clean,
                estimatedPeriod = "c. $letterEra",
                confidenceNote = "Letter-prefixed Rolex serial approximation; random 8-char serials began c. 2010.",
            )
        }
        return estimateNumericRange(WatchHouse.ROLEX, clean, rolexNumericBrackets)
    }

    private fun estimateNumericRange(
        house: WatchHouse,
        clean: String,
        brackets: List<Pair<Long, String>>,
    ): SerialEstimateResult? {
        val num = clean.filter { it.isDigit() }.toLongOrNull() ?: return null
        val matched = brackets.lastOrNull { num >= it.first } ?: brackets.first()
        val estimate =
            if (num < brackets.first().first) {
                "Pre-${brackets.first().second.removePrefix("c. ")}"
            } else {
                matched.second
            }
        return SerialEstimateResult(
            house = house,
            normalizedInput = clean,
            estimatedPeriod = estimate,
            confidenceNote = "Reference approximation from published movement serial tables; verify via extract.",
        )
    }

    private val seikoMonths =
        mapOf(
            '1' to "January",
            '2' to "February",
            '3' to "March",
            '4' to "April",
            '5' to "May",
            '6' to "June",
            '7' to "July",
            '8' to "August",
            '9' to "September",
            'O' to "October",
            'N' to "November",
            'D' to "December",
        )

    private val rolexLetterEras =
        mapOf(
            'R' to "1987 - 1988",
            'L' to "1988 - 1990",
            'E' to "1990 - 1991",
            'X' to "1991",
            'N' to "1991",
            'C' to "1992",
            'S' to "1993 - 1994",
            'W' to "1994 - 1995",
            'T' to "1996",
            'U' to "1997 - 1998",
            'A' to "1998 - 1999",
            'P' to "2000",
            'K' to "2001 - 2002",
            'Y' to "2002 - 2003",
            'F' to "2003 - 2005",
            'D' to "2005 - 2006",
            'Z' to "2006 - 2007",
            'M' to "2007 - 2008",
            'V' to "2008 - 2010",
            'G' to "2010 - 2011",
        )

    private val omegaBrackets =
        listOf(
            1_000_000L to "c. 1900 - 1938",
            9_000_000L to "c. 1939 - 1944",
            10_000_000L to "c. 1944 - 1947",
            12_000_000L to "c. 1950 - 1953",
            15_000_000L to "c. 1956 - 1958",
            18_000_000L to "c. 1961 - 1962",
            22_000_000L to "c. 1965 - 1966",
            27_000_000L to "c. 1968 - 1969",
            32_000_000L to "c. 1970 - 1972",
            38_000_000L to "c. 1974 - 1975",
            44_000_000L to "c. 1980 - 1983",
            50_000_000L to "c. 1986 - 1990",
            60_000_000L to "c. 1998 - 2000",
            80_000_000L to "c. 2006 - 2010",
        )

    private val rolexNumericBrackets =
        listOf(
            500_000L to "c. 1946 - 1947",
            1_000_000L to "c. 1954",
            2_000_000L to "c. 1968 - 1969",
            3_500_000L to "c. 1972 - 1973",
            5_500_000L to "c. 1978",
            7_000_000L to "c. 1981 - 1982",
            9_000_000L to "c. 1985 - 1987",
        )

    private val longinesBrackets =
        listOf(
            3_000_000L to "c. 1913 - 1922",
            5_000_000L to "c. 1930 - 1936",
            7_000_000L to "c. 1945 - 1949",
            9_000_000L to "c. 1953 - 1956",
            11_000_000L to "c. 1959 - 1962",
            14_000_000L to "c. 1967 - 1969",
            17_000_000L to "c. 1973 - 1977",
            25_000_000L to "c. 1986 - 1994",
        )

    private val tissotBrackets =
        listOf(
            1_000_000L to "c. 1940 - 1948",
            3_000_000L to "c. 1953 - 1958",
            6_000_000L to "c. 1963 - 1966",
            12_000_000L to "c. 1970 - 1972",
            18_000_000L to "c. 1975 - 1978",
        )

    private val zenithBrackets =
        listOf(
            2_000_000L to "c. 1920 - 1936",
            4_000_000L to "c. 1950 - 1956",
            5_500_000L to "c. 1960 - 1965",
            6_800_000L to "c. 1969 - 1973",
        )
}
