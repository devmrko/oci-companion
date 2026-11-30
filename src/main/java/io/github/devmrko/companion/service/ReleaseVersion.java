package io.github.devmrko.companion.service;

import java.math.BigInteger;
import java.util.*;
import java.util.regex.Pattern;

/** SemVer precedence; build metadata never causes a redeployment. */
public record ReleaseVersion(BigInteger major, BigInteger minor, BigInteger patch, List<String> pre)
        implements Comparable<ReleaseVersion> {
    private static final Pattern VERSION = Pattern.compile("^v?(0|[1-9][0-9]{0,19})\\.(0|[1-9][0-9]{0,19})\\.(0|[1-9][0-9]{0,19})(?:-([0-9A-Za-z-]+(?:\\.[0-9A-Za-z-]+)*))?(?:\\+[0-9A-Za-z-]+(?:\\.[0-9A-Za-z-]+)*)?$");
    public static Optional<ReleaseVersion> parse(String tag) {
        if (tag == null || tag.length() > 255) return Optional.empty();
        var m = VERSION.matcher(tag);
        if (!m.matches()) return Optional.empty();
        var pre = m.group(4) == null ? List.<String>of() : List.of(m.group(4).split("\\."));
        if (pre.stream().anyMatch(x -> x.matches("[0-9]+") && x.length() > 1 && x.startsWith("0"))) return Optional.empty();
        return Optional.of(new ReleaseVersion(new BigInteger(m.group(1)), new BigInteger(m.group(2)), new BigInteger(m.group(3)), pre));
    }
    public int compareTo(ReleaseVersion other) {
        for (int c : new int[]{major.compareTo(other.major), minor.compareTo(other.minor), patch.compareTo(other.patch)}) if (c != 0) return c;
        if (pre.isEmpty() || other.pre.isEmpty()) return pre.isEmpty() == other.pre.isEmpty() ? 0 : pre.isEmpty() ? 1 : -1;
        for (int i = 0; i < Math.min(pre.size(), other.pre.size()); i++) {
            String a = pre.get(i), b = other.pre.get(i); boolean an = a.matches("[0-9]+"), bn = b.matches("[0-9]+");
            int c = an && bn ? new BigInteger(a).compareTo(new BigInteger(b)) : an != bn ? an ? -1 : 1 : a.compareTo(b);
            if (c != 0) return c;
        }
        return Integer.compare(pre.size(), other.pre.size());
    }
}
