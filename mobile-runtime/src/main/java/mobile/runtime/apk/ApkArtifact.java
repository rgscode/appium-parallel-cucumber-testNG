package mobile.runtime.apk;

import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.Locale;

/**
 * Represents an Android APK artifact with its metadata.
 * Provides utilities for version comparison and matching.
 */
public class ApkArtifact {
    private final Path path;
    private final String packageName;
    private final String groupKey;
    private final String versionName;
    private final Long versionCode;

    /**
     * Constructs an ApkArtifact.
     *
     * @param path the filesystem path to the APK
     * @param packageName the Android package name
     * @param groupKey a key for grouping related APKs (e.g., app name)
     * @param versionName the human-readable version string
     * @param versionCode the numeric version code
     */
    public ApkArtifact(Path path, String packageName, String groupKey, String versionName, Long versionCode) {
        this.path = path;
        this.packageName = clean(packageName);
        this.groupKey = clean(groupKey).isBlank() ? fallbackGroup(path) : clean(groupKey);
        this.versionName = clean(versionName);
        this.versionCode = versionCode;
    }

    /**
     * @return the path to the APK file
     */
    public Path path() {
        return path;
    }

    /**
     * @return the Android package name
     */
    public String packageName() {
        return packageName;
    }

    /**
     * @return the grouping key for this artifact
     */
    public String groupKey() {
        return groupKey;
    }

    /**
     * @return the version name string
     */
    public String versionName() {
        return versionName;
    }

    /**
     * @return the version code
     */
    public Long versionCode() {
        return versionCode;
    }

    /**
     * Returns a formatted string for display purposes.
     *
     * @return a string combining version name and code if available
     */
    public String displayVersion() {
        if (!versionName.isBlank() && versionCode != null) {
            return versionName + " (" + versionCode + ")";
        }
        if (!versionName.isBlank()) {
            return versionName;
        }
        if (versionCode != null) {
            return String.valueOf(versionCode);
        }
        return path.getFileName().toString();
    }

    /**
     * Checks if the artifact matches a requested version string.
     *
     * @param requestedVersion the version string to match against
     * @return true if it matches version name, version code, or filename
     */
    public boolean matchesVersion(String requestedVersion) {
        String requested = clean(requestedVersion);
        if (requested.isBlank()) {
            return false;
        }
        return requested.equals(versionName)
                || requested.equals(String.valueOf(versionCode))
                || requested.equals(path.getFileName().toString());
    }

    /**
     * Compares this artifact's version with another.
     * Priority: version code, then natural comparison of version name, then last modified time.
     *
     * @param other the other artifact to compare
     * @return a negative integer, zero, or a positive integer as this artifact
     *         is older than, equal to, or newer than the specified artifact
     */
    public int compareVersion(ApkArtifact other) {
        if (versionCode != null && other.versionCode != null) {
            int result = Long.compare(versionCode, other.versionCode);
            if (result != 0) {
                return result;
            }
        }

        int result = compareNatural(versionName, other.versionName);
        if (result != 0) {
            return result;
        }

        result = Long.compare(lastModified(path), lastModified(other.path));
        if (result != 0) {
            return result;
        }
        return path.toString().compareTo(other.path.toString());
    }

    /**
     * @return a comparator for sorting artifacts by version, newest first
     */
    public static Comparator<ApkArtifact> newestFirst() {
        return (left, right) -> right.compareVersion(left);
    }

    /**
     * @return a comparator for sorting artifacts by version, oldest first
     */
    public static Comparator<ApkArtifact> oldestFirst() {
        return ApkArtifact::compareVersion;
    }

    /**
     * Performs a natural comparison of two strings, handling embedded numbers.
     * This ensures that "app-10.apk" is considered newer than "app-2.apk".
     *
     * @param left the first string
     * @param right the second string
     * @return comparison result
     */
    private static int compareNatural(String left, String right) {
        String a = clean(left);
        String b = clean(right);
        if (a.isBlank() && b.isBlank()) {
            return 0;
        }
        if (a.isBlank()) {
            return -1;
        }
        if (b.isBlank()) {
            return 1;
        }

        int ai = 0;
        int bi = 0;
        while (ai < a.length() && bi < b.length()) {
            char ac = a.charAt(ai);
            char bc = b.charAt(bi);
            if (Character.isDigit(ac) && Character.isDigit(bc)) {
                int aj = consumeDigits(a, ai);
                int bj = consumeDigits(b, bi);
                BigInteger an = new BigInteger(a.substring(ai, aj));
                BigInteger bn = new BigInteger(b.substring(bi, bj));
                int result = an.compareTo(bn);
                if (result != 0) {
                    return result;
                }
                ai = aj;
                bi = bj;
            } else {
                int result = Character.compare(
                        Character.toLowerCase(ac),
                        Character.toLowerCase(bc)
                );
                if (result != 0) {
                    return result;
                }
                ai++;
                bi++;
            }
        }
        return Integer.compare(a.length(), b.length());
    }

    /**
     * Consumes consecutive digit characters in a string.
     *
     * @param value the string to scan
     * @param index the starting index
     * @return the index after the last consecutive digit
     */
    private static int consumeDigits(String value, int index) {
        int cursor = index;
        while (cursor < value.length() && Character.isDigit(value.charAt(cursor))) {
            cursor++;
        }
        return cursor;
    }

    /**
     * Gets the last modified time of a file.
     *
     * @param path the path to the file
     * @return last modified time in milliseconds, or 0 if an error occurs
     */
    private static long lastModified(Path path) {
        try {
            return Files.getLastModifiedTime(path).toMillis();
        } catch (Exception ignored) {
            return 0;
        }
    }

    private static String clean(String value) {
        return value == null ? "" : value.trim();
    }

    /**
     * Generates a fallback group key from the filename if none is provided.
     * It removes common versioning patterns and extensions.
     *
     * @param path the path to the APK
     * @return a stem filename suitable for grouping
     */
    private static String fallbackGroup(Path path) {
        String fileName = path.getFileName().toString();
        int apkIndex = fileName.toLowerCase(Locale.ROOT).lastIndexOf(".apk");
        String stem = apkIndex >= 0 ? fileName.substring(0, apkIndex) : fileName;
        return stem.replaceAll("(?i)[_\\s-]*v\\d.*$", "").trim();
    }
}
