package com.pickem.app.util;

import java.text.Normalizer;
import java.util.Map;
import java.util.Set;

public final class TeamNameNormalizer {

    private TeamNameNormalizer() {}

    /**
     * Strict NFL exact mappings — always checked FIRST to prevent CFB crossfire
     * (e.g., Miami Dolphins vs Miami FL, Pittsburgh Steelers vs Pitt, Buffalo Bills vs Buffalo).
     */
    private static final Map<String, String> NFL_EXACT_ALIASES = Map.ofEntries(
            Map.entry("arizona cardinals", "arizona_cardinals"), Map.entry("ari cardinals", "arizona_cardinals"), Map.entry("az cardinals", "arizona_cardinals"), Map.entry("ari", "arizona_cardinals"),
            Map.entry("atlanta falcons", "atlanta_falcons"), Map.entry("atl falcons", "atlanta_falcons"), Map.entry("atl", "atlanta_falcons"),
            Map.entry("baltimore ravens", "baltimore_ravens"), Map.entry("bal ravens", "baltimore_ravens"), Map.entry("bal", "baltimore_ravens"),
            Map.entry("buffalo bills", "buffalo_bills"), Map.entry("buf bills", "buffalo_bills"), Map.entry("buf", "buffalo_bills"),
            Map.entry("carolina panthers", "carolina_panthers"), Map.entry("car panthers", "carolina_panthers"), Map.entry("car", "carolina_panthers"),
            Map.entry("chicago bears", "chicago_bears"), Map.entry("chi bears", "chicago_bears"), Map.entry("chi", "chicago_bears"),
            Map.entry("cincinnati bengals", "cincinnati_bengals"), Map.entry("cin bengals", "cincinnati_bengals"), Map.entry("cin", "cincinnati_bengals"),
            Map.entry("cleveland browns", "cleveland_browns"), Map.entry("cle browns", "cleveland_browns"), Map.entry("cle", "cleveland_browns"),
            Map.entry("dallas cowboys", "dallas_cowboys"), Map.entry("dal cowboys", "dallas_cowboys"), Map.entry("dal", "dallas_cowboys"),
            Map.entry("denver broncos", "denver_broncos"), Map.entry("den broncos", "denver_broncos"), Map.entry("den", "denver_broncos"),
            Map.entry("detroit lions", "detroit_lions"), Map.entry("det lions", "detroit_lions"), Map.entry("det", "detroit_lions"),
            Map.entry("green bay packers", "green_bay_packers"), Map.entry("gb packers", "green_bay_packers"), Map.entry("gb", "green_bay_packers"),
            Map.entry("houston texans", "houston_texans"), Map.entry("hou texans", "houston_texans"), Map.entry("hou", "houston_texans"),
            Map.entry("indianapolis colts", "indianapolis_colts"), Map.entry("ind colts", "indianapolis_colts"), Map.entry("ind", "indianapolis_colts"),
            Map.entry("jacksonville jaguars", "jacksonville_jaguars"), Map.entry("jax jaguars", "jacksonville_jaguars"), Map.entry("jax", "jacksonville_jaguars"),
            Map.entry("kansas city chiefs", "kansas_city_chiefs"), Map.entry("kc chiefs", "kansas_city_chiefs"), Map.entry("kc", "kansas_city_chiefs"),
            Map.entry("las vegas raiders", "las_vegas_raiders"), Map.entry("lv raiders", "las_vegas_raiders"), Map.entry("lv", "las_vegas_raiders"),
            Map.entry("los angeles chargers", "los_angeles_chargers"), Map.entry("la chargers", "los_angeles_chargers"), Map.entry("lac chargers", "los_angeles_chargers"), Map.entry("lac", "los_angeles_chargers"),
            Map.entry("los angeles rams", "los_angeles_rams"), Map.entry("la rams", "los_angeles_rams"), Map.entry("lar rams", "los_angeles_rams"), Map.entry("lar", "los_angeles_rams"),
            Map.entry("miami dolphins", "miami_dolphins"), Map.entry("mia dolphins", "miami_dolphins"), Map.entry("mia", "miami_dolphins"),
            Map.entry("minnesota vikings", "minnesota_vikings"), Map.entry("min vikings", "minnesota_vikings"), Map.entry("min", "minnesota_vikings"),
            Map.entry("new england patriots", "new_england_patriots"), Map.entry("ne patriots", "new_england_patriots"), Map.entry("ne", "new_england_patriots"),
            Map.entry("new orleans saints", "new_orleans_saints"), Map.entry("no saints", "new_orleans_saints"), Map.entry("no", "new_orleans_saints"),
            Map.entry("new york giants", "new_york_giants"), Map.entry("ny giants", "new_york_giants"), Map.entry("nyg giants", "new_york_giants"), Map.entry("nyg", "new_york_giants"),
            Map.entry("new york jets", "new_york_jets"), Map.entry("ny jets", "new_york_jets"), Map.entry("nyj jets", "new_york_jets"), Map.entry("nyj", "new_york_jets"),
            Map.entry("philadelphia eagles", "philadelphia_eagles"), Map.entry("phi eagles", "philadelphia_eagles"), Map.entry("phi", "philadelphia_eagles"),
            Map.entry("pittsburgh steelers", "pittsburgh_steelers"), Map.entry("pit steelers", "pittsburgh_steelers"), Map.entry("pit", "pittsburgh_steelers"),
            Map.entry("san francisco 49ers", "san_francisco_49ers"), Map.entry("sf 49ers", "san_francisco_49ers"), Map.entry("niners", "san_francisco_49ers"), Map.entry("sf", "san_francisco_49ers"),
            Map.entry("seattle seahawks", "seattle_seahawks"), Map.entry("sea seahawks", "seattle_seahawks"), Map.entry("sea", "seattle_seahawks"),
            Map.entry("tampa bay buccaneers", "tampa_bay_buccaneers"), Map.entry("tb buccaneers", "tampa_bay_buccaneers"), Map.entry("bucs", "tampa_bay_buccaneers"), Map.entry("tb", "tampa_bay_buccaneers"),
            Map.entry("tennessee titans", "tennessee_titans"), Map.entry("ten titans", "tennessee_titans"), Map.entry("ten", "tennessee_titans"),
            Map.entry("washington commanders", "washington_commanders"), Map.entry("was commanders", "washington_commanders"), Map.entry("was", "washington_commanders")
    );

    /**
     * Tokens that distinguish a different university rather than a mascot suffix.
     * Prevents "Georgia" from fuzzy-matching "Georgia Tech" or "Michigan" from matching "Michigan State".
     */
    private static final Set<String> SCHOOL_QUALIFIERS = Set.of(
            "state", "tech", "southern", "northern", "eastern", "western", "central",
            "atlantic", "international", "a", "am", "oh", "ohio", "fl", "florida",
            "monroe", "lafayette", "birmingham", "el", "san", "christian", "poly",
            "college", "university", "valley", "coastal", "dominion", "mexico"
    );

    public static String canonicalKey(String rawName) {
        if (rawName == null || rawName.isBlank()) {
            return "";
        }

        // 1. Strip accents (San José -> San Jose), drop apostrophes (Hawai'i -> Hawaii)
        String s = Normalizer.normalize(rawName, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase()
                .replace("'", "")
                .replace("&", " and ")
                .replaceAll("[^a-z0-9 ]", " ")
                .replaceAll("\\s+", " ")
                .trim();

        // 2. Expand standalone "st" -> "state" (e.g., Jacksonville St -> Jacksonville State)
        s = s.replaceAll("\\bst\\b", "state");

        // 3. Check strict NFL names FIRST so Dolphins/Steelers/Bills/Texans never hit CFB rules
        String nflMatch = NFL_EXACT_ALIASES.get(s);
        if (nflMatch != null) {
            return nflMatch;
        }

        // 4. Miami disambiguation (check Ohio/RedHawks BEFORE Florida/Hurricanes)
        if (hasPhrase(s, "miami")) {
            if (hasPhrase(s, "ohio") || hasPhrase(s, "oh") || hasPhrase(s, "redhawks") || hasPhrase(s, "redhawk")) {
                return "miami_oh";
            }
            return "miami_fl";
        }

        // 5. College Football explicit mappings (word-boundary safe; supports ESPN mascot suffixes)
        if (hasPhrase(s, "lsu") || hasPhrase(s, "louisiana state")) return "lsu";
        if (hasPhrase(s, "ole miss") || hasPhrase(s, "mississippi rebels") || s.equals("mississippi")) return "ole_miss";
        if (hasPhrase(s, "uconn") || hasPhrase(s, "connecticut")) return "uconn";
        if (hasPhrase(s, "liu") || hasPhrase(s, "long island")) return "liu";
        if (hasPhrase(s, "umass") || hasPhrase(s, "massachusetts")) return "umass";
        if (hasPhrase(s, "appalachian state") || hasPhrase(s, "app state")) return "app_state";
        if (hasPhrase(s, "nc state") || hasPhrase(s, "north carolina state")) return "nc_state";
        if (hasPhrase(s, "ul monroe") || hasPhrase(s, "louisiana monroe") || s.equals("ulm")) return "ul_monroe";
        if (hasPhrase(s, "louisiana ragin") || hasPhrase(s, "louisiana lafayette") || s.equals("louisiana")) return "louisiana";
        if (hasPhrase(s, "fiu") || hasPhrase(s, "florida international")) return "fiu";
        if (hasPhrase(s, "fau") || hasPhrase(s, "florida atlantic")) return "fau";
        if (hasPhrase(s, "hawaii") || hasPhrase(s, "hawai i")) return "hawaii";
        if (hasPhrase(s, "pitt") || hasPhrase(s, "pittsburgh")) return "pittsburgh";
        if (hasPhrase(s, "usc") || hasPhrase(s, "southern california")) return "usc";
        if (hasPhrase(s, "western kentucky") || s.equals("wku")) return "western_kentucky";
        if (hasPhrase(s, "middle tennessee") || s.equals("mtsu")) return "middle_tennessee";
        if (hasPhrase(s, "merrimack")) return "merrimack";
        if (hasPhrase(s, "sam houston")) return "sam_houston";
        if (hasPhrase(s, "jacksonville state")) return "jacksonville_state";
        if (hasPhrase(s, "west virginia") || s.equals("wvu") || hasPhrase(s, "w virginia")) return "west_virginia";
        if (hasPhrase(s, "texas tech") || s.equals("ttu")) return "texas_tech";
        if (hasPhrase(s, "notre dame") || s.equals("nd")) return "notre_dame";
        if (hasPhrase(s, "texas a and m") || hasPhrase(s, "texas am") || hasPhrase(s, "texas aandm") || s.equals("tamu")) return "texas_am";
        if (hasPhrase(s, "san jose state") || hasPhrase(s, "san jos state") || s.equals("sjsu")) return "san_jose_state";
        if (hasPhrase(s, "uab") || hasPhrase(s, "alabama birmingham")) return "uab";
        if (hasPhrase(s, "charlotte")) return "charlotte";
        if (hasPhrase(s, "unlv") || hasPhrase(s, "nevada las vegas")) return "unlv";
        if (hasPhrase(s, "southern miss") || hasPhrase(s, "southern mississippi")) return "southern_miss";
        if (hasPhrase(s, "army")) return "army";
        if (hasPhrase(s, "georgia tech")) return "georgia_tech";
        if (hasPhrase(s, "utep") || hasPhrase(s, "texas el paso")) return "utep";
        if (hasPhrase(s, "north dakota state") || s.equals("ndsu")) return "north_dakota_state";
        if (hasPhrase(s, "sacramento state") || hasPhrase(s, "sac state")) return "sacramento_state";
        if (hasPhrase(s, "ualbany") || s.equals("albany") || hasPhrase(s, "albany great danes")) return "ualbany";
        if (hasPhrase(s, "the citadel") || hasPhrase(s, "citadel bulldogs") || s.equals("citadel")) return "the_citadel";
        if (hasPhrase(s, "nicholls")) return "nicholls";
        if (hasPhrase(s, "southeastern louisiana")) return "southeastern_louisiana";
        if (s.equals("cal") || hasPhrase(s, "cal golden bears") || hasPhrase(s, "california golden bears") || s.equals("california")) return "california";

        return s.replace(" ", "_");
    }

    /**
     * Maps canonical keys to official CFBD school strings when calling or matching CFBD endpoints.
     */
    public static String toCfbdSchoolName(String rawName) {
        return switch (canonicalKey(rawName)) {
            case "miami_fl" -> "Miami";
            case "miami_oh" -> "Miami (OH)";
            case "app_state" -> "App State";
            case "ul_monroe" -> "UL Monroe";
            case "louisiana" -> "Louisiana";
            case "hawaii" -> "Hawai'i";
            case "san_jose_state" -> "San José State";
            case "nc_state" -> "NC State";
            case "ole_miss" -> "Ole Miss";
            case "pittsburgh" -> "Pittsburgh";
            case "texas_am" -> "Texas A&M";
            case "sam_houston" -> "Sam Houston";
            case "uconn" -> "UConn";
            case "umass" -> "UMass";
            case "usc" -> "USC";
            case "lsu" -> "LSU";
            case "fiu" -> "FIU";
            case "fau" -> "FAU";
            case "uab" -> "UAB";
            case "unlv" -> "UNLV";
            case "utep" -> "UTEP";
            case "southern_miss" -> "Southern Miss";
            case "western_kentucky" -> "Western Kentucky";
            case "middle_tennessee" -> "Middle Tennessee";
            case "jacksonville_state" -> "Jacksonville State";
            case "west_virginia" -> "West Virginia";
            case "texas_tech" -> "Texas Tech";
            case "notre_dame" -> "Notre Dame";
            case "california" -> "California";
            default -> rawName;
        };
    }

    /**
     * Safe team equality check across SharpAPI, CFBD, and ESPN (with mascot suffix support).
     */
    public static boolean isSameTeam(String nameA, String nameB) {
        String a = canonicalKey(nameA);
        String b = canonicalKey(nameB);
        if (a.isEmpty() || b.isEmpty()) {
            return false;
        }
        if (a.equals(b)) {
            return true;
        }
        return isMascotSuffixMatch(a, b) || isMascotSuffixMatch(b, a);
    }

    private static boolean isMascotSuffixMatch(String shorter, String longer) {
        if (!longer.startsWith(shorter + "_")) {
            return false;
        }
        String remainder = longer.substring(shorter.length() + 1);
        String firstNextToken = remainder.contains("_")
                ? remainder.substring(0, remainder.indexOf('_'))
                : remainder;
        return !SCHOOL_QUALIFIERS.contains(firstNextToken);
    }

    private static boolean hasPhrase(String normalizedSpaceText, String phrase) {
        return (" " + normalizedSpaceText + " ").contains(" " + phrase + " ");
    }
}