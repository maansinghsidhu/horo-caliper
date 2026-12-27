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
    val hallmarks: List<HallmarkEntry> = listOf(
        HallmarkEntry(
            id = "ch_st_bernard",
            name = "St. Bernard Dog Head",
            origin = HallmarkOrigin.SWISS,
            metal = PreciousMetal.GOLD,
            purityCode = "750 / 916 / 999",
            karatLabel = "18K / 22K / 24K Gold & Pt/Ag",
            motifDescription = "Profile of a St. Bernard dog inside an octagonal shield with assay office letter.",
            eraRange = "1995 - Present",
            assayNote = "Unified Swiss Federal Precious Metals Control standard punch across all four metals.",
        ),
        HallmarkEntry(
            id = "ch_helvetia",
            name = "Helvetia Bust",
            origin = HallmarkOrigin.SWISS,
            metal = PreciousMetal.GOLD,
            purityCode = "750",
            karatLabel = "18K Gold",
            motifDescription = "Profile bust of Helvetia wearing braided crown facing left inside lozenge/shield.",
            eraRange = "1880 - 1995",
            assayNote = "Classic vintage 18K Swiss watch case punch seen inside snap and screw casebacks.",
        ),
        HallmarkEntry(
            id = "ch_squirrel",
            name = "Squirrel (Ecureuil)",
            origin = HallmarkOrigin.SWISS,
            metal = PreciousMetal.GOLD,
            purityCode = "585",
            karatLabel = "14K Gold",
            motifDescription = "Seated squirrel facing right inside an indented shield frame.",
            eraRange = "1880 - 1995",
            assayNote = "Standard vintage 14K Swiss export gold mark common on mid-century dress watches.",
        ),
        HallmarkEntry(
            id = "ch_grouse",
            name = "Capercaillie / Wood Grouse",
            origin = HallmarkOrigin.SWISS,
            metal = PreciousMetal.SILVER,
            purityCode = "800",
            karatLabel = ".800 Silver",
            motifDescription = "Standing grouse profile inside a rounded shield.",
            eraRange = "1882 - 1934",
            assayNote = "Used on early pocket watch and trench-watch .800 silver cases.",
        ),
        HallmarkEntry(
            id = "ch_bear",
            name = "Rampant Bear",
            origin = HallmarkOrigin.SWISS,
            metal = PreciousMetal.SILVER,
            purityCode = "875 / 925",
            karatLabel = ".875 - .925 Sterling",
            motifDescription = "Standing Swiss bear facing left inside rounded shield.",
            eraRange = "1882 - 1934",
            assayNote = "Indicates higher-grade silver watch cases above .875 fineness.",
        ),
        HallmarkEntry(
            id = "ch_ibex",
            name = "Alpine Ibex Head",
            origin = HallmarkOrigin.SWISS,
            metal = PreciousMetal.PLATINUM,
            purityCode = "950",
            karatLabel = ".950 Platinum",
            motifDescription = "Horned alpine ibex head facing right in vertical shield.",
            eraRange = "1914 - 1995",
            assayNote = "Pre-1995 Swiss platinum case punch; replaced by St. Bernard mark in 1995.",
        ),
        HallmarkEntry(
            id = "ch_geneva_key",
            name = "Geneva Key (Poincon de Maitre)",
            origin = HallmarkOrigin.SWISS,
            metal = PreciousMetal.GOLD,
            purityCode = "750 / 950",
            karatLabel = "Case Maker Mark",
            motifDescription = "Key outline containing numerical maker code (e.g. 103, 136, 170) inside a shield.",
            eraRange = "1934 - Present",
            assayNote = "Identifies the Swiss watch case casemaker (e.g. Favre-Perret, Borgel, Spillmann).",
        ),
        HallmarkEntry(
            id = "fr_eagle",
            name = "Eagle's Head (Tete d'Aigle)",
            origin = HallmarkOrigin.FRENCH,
            metal = PreciousMetal.GOLD,
            purityCode = "750",
            karatLabel = "18K Gold",
            motifDescription = "Eagle's head facing right inside clipped hexagonal contour.",
            eraRange = "1838 - Present",
            assayNote = "French state guarantee for 18K gold; often struck on exterior lug or crown side.",
        ),
        HallmarkEntry(
            id = "fr_owl",
            name = "Owl (Hibou)",
            origin = HallmarkOrigin.FRENCH,
            metal = PreciousMetal.GOLD,
            purityCode = "750",
            karatLabel = "18K Imported Gold",
            motifDescription = "Front-facing owl with large eyes inside oval shield.",
            eraRange = "1893 - Present",
            assayNote = "French import duty hallmark for foreign (usually Swiss) 18K gold watches.",
        ),
        HallmarkEntry(
            id = "fr_crab",
            name = "Crab (Crabe)",
            origin = HallmarkOrigin.FRENCH,
            metal = PreciousMetal.SILVER,
            purityCode = "800",
            karatLabel = ".800 Silver",
            motifDescription = "Top-down crab silhouette in oval reserve.",
            eraRange = "1838 - Present",
            assayNote = "French provincial small-work .800 silver mark on early wristwatches.",
        ),
        HallmarkEntry(
            id = "fr_dog_head",
            name = "Dog's Head (Tete de Chien)",
            origin = HallmarkOrigin.FRENCH,
            metal = PreciousMetal.PLATINUM,
            purityCode = "950",
            karatLabel = ".950 Platinum",
            motifDescription = "Pointer dog head facing left in clipped hexagonal outline.",
            eraRange = "1912 - Present",
            assayNote = "French national assay punch for 950 platinum cases.",
        ),
        HallmarkEntry(
            id = "uk_leopard",
            name = "Leopard's Head (London Assay)",
            origin = HallmarkOrigin.UK,
            metal = PreciousMetal.GOLD,
            purityCode = "375 / 750",
            karatLabel = "9K / 18K Gold & Silver",
            motifDescription = "Front-facing uncrowned leopard head with London assay shield.",
            eraRange = "1821 - Present",
            assayNote = "Frequently found inside Dennison or Shackman cased vintage Rolex & Omega watches.",
        ),
        HallmarkEntry(
            id = "uk_anchor",
            name = "Anchor (Birmingham Assay)",
            origin = HallmarkOrigin.UK,
            metal = PreciousMetal.GOLD,
            purityCode = "375 / 750",
            karatLabel = "9K / 18K Gold & Silver",
            motifDescription = "Vertical fouled anchor mark in rectangular or clipped punch.",
            eraRange = "1773 - Present",
            assayNote = "Birmingham Assay Office mark; very common on A.L.D. (Dennison) watch cases.",
        ),
        HallmarkEntry(
            id = "uk_crown_375",
            name = "Crown + 375 / 750",
            origin = HallmarkOrigin.UK,
            metal = PreciousMetal.GOLD,
            purityCode = "375 / 750",
            karatLabel = "9K (375) / 18K (750)",
            motifDescription = "Three-pointed British crown paired with millesimal fineness stamp.",
            eraRange = "1798 - 1999",
            assayNote = "Standard British gold assay mark alongside city town punch and date letter.",
        ),
        HallmarkEntry(
            id = "uk_lion_passant",
            name = "Lion Passant",
            origin = HallmarkOrigin.UK,
            metal = PreciousMetal.SILVER,
            purityCode = "925",
            karatLabel = ".925 Sterling Silver",
            motifDescription = "Walking lion facing left with raised right forepaw.",
            eraRange = "1544 - Present",
            assayNote = "British sterling silver hallmark seen on WWI/1920s Borgel and Dennison cases.",
        ),
        HallmarkEntry(
            id = "uk_orb_950",
            name = "Orb & Cross",
            origin = HallmarkOrigin.UK,
            metal = PreciousMetal.PLATINUM,
            purityCode = "950",
            karatLabel = ".950 Platinum",
            motifDescription = "Sovereign's orb topped by a cross inside pentagonal shield.",
            eraRange = "1975 - Present",
            assayNote = "Official UK Assay Office punch for platinum cases alongside 950.",
        ),
    )

    val calibers: List<CaliberEntry> = listOf(
        CaliberEntry(
            id = "valjoux_72",
            maker = "Valjoux",
            caliberName = "Cal. 72",
            beatRateVph = 18000,
            jewels = 17,
            powerReserveHours = 46,
            diameterMm = 29.5,
            heightMm = 6.25,
            era = "1946 - 1974",
            complication = "Manual Column-Wheel 3-Register Chrono",
            serviceNote = "Check column-wheel pillar wear and horizontal clutch depth during overhaul.",
        ),
        CaliberEntry(
            id = "valjoux_7750",
            maker = "ETA / Valjoux",
            caliberName = "Cal. 7750",
            beatRateVph = 28800,
            jewels = 25,
            powerReserveHours = 48,
            diameterMm = 30.0,
            heightMm = 7.9,
            era = "1974 - Present",
            complication = "Automatic Cam Chronograph Day-Date",
            serviceNote = "Unidirectional rotor wobble is normal; inspect oscillating pinion & mainspring.",
        ),
        CaliberEntry(
            id = "omega_321",
            maker = "Omega / Lemania",
            caliberName = "Cal. 321 (CH 27 C12)",
            beatRateVph = 18000,
            jewels = 17,
            powerReserveHours = 44,
            diameterMm = 27.0,
            heightMm = 6.74,
            era = "1946 - 1968",
            complication = "Manual Column-Wheel Chronograph",
            serviceNote = "Breguet overcoil hairspring; verify driving wheel tension & brake lever clearance.",
        ),
        CaliberEntry(
            id = "omega_861",
            maker = "Omega / Lemania",
            caliberName = "Cal. 861 / 1861",
            beatRateVph = 21600,
            jewels = 18,
            powerReserveHours = 48,
            diameterMm = 27.0,
            heightMm = 6.87,
            era = "1968 - 2021",
            complication = "Manual Cam-Shuttle Chronograph",
            serviceNote = "Early 861 uses Delrin chrono brake; later 1861 uses metal brake and rhodium finish.",
        ),
        CaliberEntry(
            id = "omega_564",
            maker = "Omega",
            caliberName = "Cal. 564",
            beatRateVph = 19800,
            jewels = 24,
            powerReserveHours = 50,
            diameterMm = 27.9,
            heightMm = 5.05,
            era = "1965 - 1972",
            complication = "Chronometer Automatic Quick-Set Date",
            serviceNote = "Pull crown repeatedly to actuate date; avoid forcing reversing wheels.",
        ),
        CaliberEntry(
            id = "eta_2824",
            maker = "ETA",
            caliberName = "Cal. 2824-2",
            beatRateVph = 28800,
            jewels = 25,
            powerReserveHours = 38,
            diameterMm = 25.6,
            heightMm = 4.6,
            era = "1982 - Present",
            complication = "Automatic 3-Hand Quick-Set Date",
            serviceNote = "Keep crown winding smooth; reversing-wheel teeth wear if hand-wound aggressively.",
        ),
        CaliberEntry(
            id = "eta_2892",
            maker = "ETA",
            caliberName = "Cal. 2892-A2",
            beatRateVph = 28800,
            jewels = 21,
            powerReserveHours = 42,
            diameterMm = 25.6,
            heightMm = 3.6,
            era = "1983 - Present",
            complication = "Slim Automatic Chronometer Base",
            serviceNote = "Slim profile fits dress cases; verify barrel arbor endshake to preserve amplitude.",
        ),
        CaliberEntry(
            id = "sellita_sw200",
            maker = "Sellita",
            caliberName = "Cal. SW200-1",
            beatRateVph = 28800,
            jewels = 26,
            powerReserveHours = 38,
            diameterMm = 25.6,
            heightMm = 4.6,
            era = "2008 - Present",
            complication = "Automatic 3-Hand Date",
            serviceNote = "Extra jewel on ratchet wheel reduces friction over early 2824 clones.",
        ),
        CaliberEntry(
            id = "unitas_6497",
            maker = "ETA / Unitas",
            caliberName = "Cal. 6497-1",
            beatRateVph = 18000,
            jewels = 17,
            powerReserveHours = 46,
            diameterMm = 36.6,
            heightMm = 4.5,
            era = "1950 - Present",
            complication = "Manual Large-Format Small Seconds",
            serviceNote = "Pocket-watch architecture; exceptionally easy to regulate within +3 s/day.",
        ),
        CaliberEntry(
            id = "peseux_7001",
            maker = "ETA / Peseux",
            caliberName = "Cal. 7001",
            beatRateVph = 21600,
            jewels = 17,
            powerReserveHours = 42,
            diameterMm = 23.3,
            heightMm = 2.5,
            era = "1971 - Present",
            complication = "Ultra-Thin Manual Small Seconds",
            serviceNote = "2.5 mm height enables sub-8 mm vintage & neo-vintage dress watch cases.",
        ),
        CaliberEntry(
            id = "rolex_1570",
            maker = "Rolex",
            caliberName = "Cal. 1570 / 1575",
            beatRateVph = 19800,
            jewels = 26,
            powerReserveHours = 48,
            diameterMm = 28.5,
            heightMm = 6.3,
            era = "1965 - 1988",
            complication = "Free-Sprung Microstella Automatic",
            serviceNote = "Breguet overcoil with Microstella timing screws; check red Teflon reversing wheels.",
        ),
        CaliberEntry(
            id = "rolex_3135",
            maker = "Rolex",
            caliberName = "Cal. 3135",
            beatRateVph = 28800,
            jewels = 31,
            powerReserveHours = 48,
            diameterMm = 28.5,
            heightMm = 6.0,
            era = "1988 - 2020",
            complication = "Full Balance Bridge Automatic Date",
            serviceNote = "Inspect rotor axle wear against jewel/steel bushing before full disassembly.",
        ),
        CaliberEntry(
            id = "seiko_6139",
            maker = "Seiko",
            caliberName = "Cal. 6139B",
            beatRateVph = 21600,
            jewels = 17,
            powerReserveHours = 45,
            diameterMm = 27.0,
            heightMm = 6.5,
            era = "1969 - 1978",
            complication = "Automatic Vertical-Clutch Chrono",
            serviceNote = "Keep vertical clutch engaged continuously if chrono drift drops amplitude.",
        ),
        CaliberEntry(
            id = "seiko_7s26",
            maker = "Seiko",
            caliberName = "Cal. 7S26",
            beatRateVph = 21600,
            jewels = 21,
            powerReserveHours = 41,
            diameterMm = 27.4,
            heightMm = 4.9,
            era = "1996 - 2020",
            complication = "Magic-Lever Automatic Day-Date",
            serviceNote = "Non-hacking, non-hand-winding; magic lever winds efficiently on wrist motion.",
        ),
        CaliberEntry(
            id = "seiko_4r36",
            maker = "Seiko",
            caliberName = "Cal. 4R36 / NH36",
            beatRateVph = 21600,
            jewels = 24,
            powerReserveHours = 41,
            diameterMm = 27.4,
            heightMm = 5.32,
            era = "2011 - Present",
            complication = "Hacking + Hand-Winding Day-Date",
            serviceNote = "Drop-in mechanical upgrade for many 7S26 tool divers with stem swap.",
        ),
        CaliberEntry(
            id = "zenith_400",
            maker = "Zenith",
            caliberName = "El Primero Cal. 400",
            beatRateVph = 36000,
            jewels = 31,
            powerReserveHours = 50,
            diameterMm = 30.0,
            heightMm = 6.5,
            era = "1986 - Present",
            complication = "5 Hz High-Beat Column-Wheel Chrono",
            serviceNote = "Requires dry-lubricated escapement or Moebius 9415 tailored for 36,000 vph.",
        ),
        CaliberEntry(
            id = "miyota_9015",
            maker = "Citizen / Miyota",
            caliberName = "Cal. 9015",
            beatRateVph = 28800,
            jewels = 24,
            powerReserveHours = 42,
            diameterMm = 26.0,
            heightMm = 3.9,
            era = "2009 - Present",
            complication = "Slim Unidirectional Automatic",
            serviceNote = "High-beat microbrand staple; unidirectional rotor spins audibly when shaken.",
        ),
        CaliberEntry(
            id = "longines_13zn",
            maker = "Longines",
            caliberName = "Cal. 13ZN",
            beatRateVph = 18000,
            jewels = 18,
            powerReserveHours = 40,
            diameterMm = 29.8,
            heightMm = 6.05,
            era = "1936 - 1947",
            complication = "Early Flyback Column-Wheel Chrono",
            serviceNote = "Collector-grade historic flyback; inspect heart cams and flyback lever spring.",
        ),
    )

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
        val q = query.trim().lowercase()
        if (q.isEmpty()) return calibers
        return calibers.filter { entry ->
            entry.maker.lowercase().contains(q) ||
                entry.caliberName.lowercase().contains(q) ||
                entry.complication.lowercase().contains(q) ||
                entry.beatRateVph.toString().contains(q)
        }
    }

    fun estimateSerialYear(house: WatchHouse, rawSerial: String): SerialEstimateResult? {
        val clean = rawSerial.trim().uppercase().replace(" ", "")
        if (clean.length < 4) return null
        return when (house) {
            WatchHouse.SEIKO -> estimateSeikoSerial(clean)
            WatchHouse.OMEGA -> estimateNumericRange(
                house,
                clean,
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
                ),
            )
            WatchHouse.ROLEX -> estimateRolexSerial(clean)
            WatchHouse.LONGINES -> estimateNumericRange(
                house,
                clean,
                listOf(
                    3_000_000L to "c. 1913 - 1922",
                    5_000_000L to "c. 1930 - 1936",
                    7_000_000L to "c. 1945 - 1949",
                    9_000_000L to "c. 1953 - 1956",
                    11_000_000L to "c. 1959 - 1962",
                    14_000_000L to "c. 1967 - 1969",
                    17_000_000L to "c. 1973 - 1977",
                    25_000_000L to "c. 1986 - 1994",
                ),
            )
            WatchHouse.TISSOT -> estimateNumericRange(
                house,
                clean,
                listOf(
                    1_000_000L to "c. 1940 - 1948",
                    3_000_000L to "c. 1953 - 1958",
                    6_000_000L to "c. 1963 - 1966",
                    12_000_000L to "c. 1970 - 1972",
                    18_000_000L to "c. 1975 - 1978",
                ),
            )
            WatchHouse.ZENITH -> estimateNumericRange(
                house,
                clean,
                listOf(
                    2_000_000L to "c. 1920 - 1936",
                    4_000_000L to "c. 1950 - 1956",
                    5_500_000L to "c. 1960 - 1965",
                    6_800_000L to "c. 1969 - 1973",
                ),
            )
        }
    }

    private fun estimateSeikoSerial(clean: String): SerialEstimateResult? {
        if (clean.length < 6 || !clean[0].isDigit()) return null
        val decadeDigit = clean[0].digitToInt()
        val monthChar = clean[1]
        val monthLabel =
            when (monthChar) {
                '1' -> "January"
                '2' -> "February"
                '3' -> "March"
                '4' -> "April"
                '5' -> "May"
                '6' -> "June"
                '7' -> "July"
                '8' -> "August"
                '9' -> "September"
                'O' -> "October"
                'N' -> "November"
                'D' -> "December"
                else -> return null
            }
        val years = listOf(1960 + decadeDigit, 1970 + decadeDigit, 1980 + decadeDigit, 1990 + decadeDigit)
        return SerialEstimateResult(
            house = WatchHouse.SEIKO,
            normalizedInput = clean,
            estimatedPeriod = "$monthLabel (${years.joinToString(" / ")})",
            confidenceNote = "Match exact decade against movement caliber era (e.g. 6139 -> 1970s, 7S26 -> 1996+).",
        )
    }

    private fun estimateRolexSerial(clean: String): SerialEstimateResult? {
        val letterMap = mapOf(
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
        val first = clean.first()
        if (first in letterMap) {
            return SerialEstimateResult(
                house = WatchHouse.ROLEX,
                normalizedInput = clean,
                estimatedPeriod = "c. ${letterMap[first]}",
                confidenceNote = "Letter-prefixed Rolex serial approximation; random 8-char serials began c. 2010.",
            )
        }
        return estimateNumericRange(
            WatchHouse.ROLEX,
            clean,
            listOf(
                500_000L to "c. 1946 - 1947",
                1_000_000L to "c. 1954",
                2_000_000L to "c. 1968 - 1969",
                3_500_000L to "c. 1972 - 1973",
                5_500_000L to "c. 1978",
                7_000_000L to "c. 1981 - 1982",
                9_000_000L to "c. 1985 - 1987",
            ),
        )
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
}
