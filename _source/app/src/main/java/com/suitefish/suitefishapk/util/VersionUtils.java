package com.suitefish.suitefishapk.util;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Compares app versions the way people read them: "1.0.10-pro" is newer than
 * "1.0.9-pro", "1.2" equals "1.2.0", and "1.2.0-beta" comes before "1.2.0".
 * Never fails, whatever a server or an app uses as its version.
 */
public final class VersionUtils {

    /** The numbers at the start ("1.0.10"), then everything else ("-pro"). */
    private static final Pattern PARTS = Pattern.compile("[vV]?(\\d+(?:\\.\\d+)*)(.*)", Pattern.DOTALL);
    private static final Pattern TOKEN = Pattern.compile("\\d+|\\p{L}+");
    private static final Set<String> BEFORE_RELEASE = new HashSet<>(Arrays.asList(
            "alpha", "beta", "rc", "pre", "preview", "dev", "snapshot", "nightly", "canary"));

    private VersionUtils() {
    }

    /**
     * @return negative if a &lt; b, 0 if equal, positive if a &gt; b.
     */
    public static int compare(String a, String b) {
        String[] pa = split(a);
        String[] pb = split(b);
        int cmp = compareNumbers(pa[0], pb[0]);
        return cmp != 0 ? cmp : compareSuffix(pa[1], pb[1]);
    }

    /** @return true if remote is strictly newer than installed. */
    public static boolean isNewer(String remote, String installed) {
        return compare(remote, installed) > 0;
    }

    private static String[] split(String version) {
        String v = version == null ? "" : version.trim();
        Matcher m = PARTS.matcher(v);
        return m.matches() ? new String[]{m.group(1), m.group(2)} : new String[]{"", v};
    }

    private static int compareNumbers(String a, String b) {
        String[] na = a.split("\\.");
        String[] nb = b.split("\\.");
        for (int i = 0; i < Math.max(na.length, nb.length); i++) {
            int cmp = compareNumber(i < na.length ? na[i] : "", i < nb.length ? nb[i] : "");
            if (cmp != 0) return cmp;
        }
        return 0;
    }

    /** Works for any length, for example for dates such as 20261228235959. */
    private static int compareNumber(String a, String b) {
        String x = a.replaceFirst("^0+", "");
        String y = b.replaceFirst("^0+", "");
        return x.length() != y.length() ? Integer.compare(x.length(), y.length()) : x.compareTo(y);
    }

    private static int compareSuffix(String a, String b) {
        List<String> ta = tokens(a);
        List<String> tb = tokens(b);
        int cmp = Integer.compare(rank(ta), rank(tb));
        for (int i = 0; cmp == 0 && i < Math.max(ta.size(), tb.size()); i++) {
            if (i >= ta.size() || i >= tb.size()) return Integer.compare(ta.size(), tb.size());
            String x = ta.get(i);
            String y = tb.get(i);
            boolean numbers = Character.isDigit(x.charAt(0)) && Character.isDigit(y.charAt(0));
            cmp = numbers ? compareNumber(x, y) : x.compareTo(y);
        }
        return cmp;
    }

    private static List<String> tokens(String suffix) {
        List<String> out = new ArrayList<>();
        Matcher m = TOKEN.matcher(suffix.toLowerCase(Locale.ROOT));
        while (m.find()) out.add(m.group());
        return out;
    }

    /** Pre-releases come before the plain version, any other addition after it. */
    private static int rank(List<String> tokens) {
        if (tokens.isEmpty()) return 0;
        for (String t : tokens) {
            if (BEFORE_RELEASE.contains(t)) return -1;
        }
        return 1;
    }
}
