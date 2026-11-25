package me.phoenixra.multiversion.gradle.common.framework.version;

import org.gradle.api.GradleException;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;


public record VersionRange(String from, @Nullable String to) {
    private static final String VERSION = "[0-9]+(?:[.][0-9]+)+";
    private static final Pattern NAME = Pattern.compile("(" + VERSION + ")(?:-(" + VERSION + ")|([+]))?");


    public static VersionRange parse(String name) {
        Matcher matcher = NAME.matcher(name);
        if (!matcher.matches()) {
            throw new GradleException(name + " is not a version range. Correct pattern examples: 1.20.1-1.21.1, 1.21.5+ or 26.2.");
        }
        String from = matcher.group(1);
        String to = matcher.group(3) != null ? null : matcher.group(2) != null ? matcher.group(2) : from;
        if (to != null && McVersionInfo.compare(from, to) > 0) {
            throw new GradleException(name + " is not a version range: " + to + " is before " + from + ".");
        }
        return new VersionRange(from, to);
    }

    public boolean contains(String version) {
        return McVersionInfo.compare(version, from) >= 0 && (to == null || McVersionInfo.compare(version, to) <= 0);
    }

    public List<String> bounds() {
        return to == null || to.equals(from) ? List.of(from) : List.of(from, to);
    }

    @Override
    public String toString() {
        return to == null ? from + "+" : to.equals(from) ? from : from + "-" + to;
    }
}
