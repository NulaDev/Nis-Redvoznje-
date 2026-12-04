package com.nisredvoznje.app.data

/** What kind of place, for its icon. */
enum class PlaceKind { CENTER, TRANSPORT, HEALTH, SHOPPING, STUDY, SIGHT, SPORT, MARKET }

/**
 * A place people in Niš go to, by the name they actually say ("Kod konja", not "Trg kralja Milana").
 * [sr] / [en] = name in each language, [detail] = where it is, [aliases] = other ways people say or type it.
 * Coordinates are taken from the nearest bus stop or the place itself.
 */
class PopularPlace(
    val sr: String,
    val en: String,
    val detail: String,
    val kind: PlaceKind,
    val lat: Double,
    val lon: Double,
    val aliases: List<String> = emptyList(),
) {
    fun name(serbian: Boolean) = if (serbian) sr else en

    /** Every name it can be found by, ready for matching. */
    val keys: List<String> by lazy { (listOf(sr, en, detail) + aliases).map { it.searchKey() } }
}

/** Most used first: shown when the search is empty. Edit freely. */
object PopularPlaces {
    val all: List<PopularPlace> = listOf(
        PopularPlace("Kod konja", "Kod konja (city centre)", "Centar, Trg kralja Milana", PlaceKind.CENTER, 43.32100, 21.89585,
            listOf("centar", "grad", "trg", "konj", "spomenik", "ambasador", "city center", "centre", "downtown")),
        PopularPlace("Tvrđava", "Niš Fortress", "Niška tvrđava, Stambol kapija", PlaceKind.SIGHT, 43.32330, 21.89580,
            listOf("tvrdjava", "stambol kapija", "fortress", "letnja pozornica")),
        PopularPlace("Kalča", "Kalča shopping centre", "TC Kalča, centar", PlaceKind.SHOPPING, 43.32030, 21.89750,
            listOf("kalca", "tc kalča", "pasaž")),
        PopularPlace("Autobuska stanica", "Bus station", "Međugradska, Niš-ekspres", PlaceKind.TRANSPORT, 43.32388, 21.89001,
            listOf("bas", "autobuska", "nis ekspres", "međugradska", "bus station", "coach")),
        PopularPlace("Železnička stanica", "Train station", "Glavna stanica", PlaceKind.TRANSPORT, 43.31559, 21.87872,
            listOf("zeleznicka", "voz", "železnica", "train", "railway")),
        PopularPlace("Klinički centar", "Clinical Centre", "KC, Bulevar dr Zorana Đinđića", PlaceKind.HEALTH, 43.31560, 21.91614,
            listOf("kc", "klinika", "bolnica", "urgentni", "hitna", "hospital", "medicinski fakultet")),
        PopularPlace("Delta Planet", "Delta Planet", "Tržni centri, Bulevar Medijana", PlaceKind.SHOPPING, 43.32118, 21.93544,
            listOf("delta", "trzni centri", "stop shop", "shopping", "mall")),
        PopularPlace("Univerzitet (tehnički fakulteti)", "University (engineering)", "Elektronski, Mašinski, Građevinski fakultet", PlaceKind.STUDY, 43.32959, 21.89071,
            listOf("elfak", "etf", "elektronski", "mašinac", "masinski", "građevinski", "fakultet", "faks", "university")),
        PopularPlace("Ćele kula", "Ćele Kula (Skull Tower)", "Bulevar dr Zorana Đinđića", PlaceKind.SIGHT, 43.31181, 21.92643,
            listOf("cele kula", "skull tower")),
        PopularPlace("Čair", "Čair (stadium & park)", "Stadion, bazen, sportski centar", PlaceKind.SPORT, 43.31400, 21.90500,
            listOf("cair", "stadion", "bazen", "sportski centar", "stadium", "pool")),
        PopularPlace("Niška Banja", "Niška Banja (spa)", "Banja", PlaceKind.SIGHT, 43.29290, 22.00532,
            listOf("banja", "spa")),
        PopularPlace("Aerodrom", "Airport", "Aerodrom Konstantin Veliki", PlaceKind.TRANSPORT, 43.33803, 21.86626,
            listOf("airport", "konstantin veliki", "avion")),
        PopularPlace("Ekonomski fakultet", "Faculty of Economics", "Trg kralja Aleksandra", PlaceKind.STUDY, 43.31827, 21.89181,
            listOf("ekonomski", "ekonomija", "economics")),
        PopularPlace("Vojna bolnica", "Military hospital", "Bulevar dr Zorana Đinđića", PlaceKind.HEALTH, 43.31339, 21.92132,
            listOf("vojna", "vma")),
        PopularPlace("Gradska bolnica", "City hospital", "Vizantijski bulevar", PlaceKind.HEALTH, 43.31810, 21.91056,
            listOf("bolnica", "hospital")),
        PopularPlace("Palilulska pijaca", "Palilula market", "Palilula", PlaceKind.MARKET, 43.31251, 21.89951,
            listOf("pijaca", "palilula", "market")),
        PopularPlace("Pijaca Duvanište", "Duvanište market", "Duvanište", PlaceKind.MARKET, 43.32328, 21.92774,
            listOf("pijaca", "duvaniste", "market")),
        PopularPlace("Pijaca Durlan", "Durlan market", "Durlan", PlaceKind.MARKET, 43.32956, 21.92969,
            listOf("pijaca", "market")),
        PopularPlace("TC Roda", "Roda shopping centre", "Bulevar Nemanjića", PlaceKind.SHOPPING, 43.32138, 21.92315,
            listOf("roda", "tempo", "shopping")),
        PopularPlace("Bubanj", "Bubanj memorial park", "Spomen-park Bubanj", PlaceKind.SIGHT, 43.30712, 21.86830,
            listOf("spomen park", "tri pesnice", "park")),
    )

    fun find(key: String): List<PopularPlace> =
        if (key.isBlank()) all else all.filter { p -> p.keys.any { key in it } }
}
