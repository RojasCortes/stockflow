package com.stockflow.shared.web;

import java.util.Locale;

/** Builds "contains" patterns for LIKE, to be compared with a lower-case column. */
public final class LikePattern {

    public static final char ESCAPE = '\\';

    private LikePattern() {
    }

    /** Makes % and _ match themselves instead of acting as wildcards. */
    public static String contains(String text) {
        String escaped = text.strip().toLowerCase(Locale.ROOT)
                .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        return "%" + escaped + "%";
    }
}
