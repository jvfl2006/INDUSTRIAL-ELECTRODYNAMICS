package io.github.jvfl2006.industrialelectrodynamics.ics;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;

/**
 * Pure parser for third-party ROR advertised VALUE getters. It will NEVER
 * interpret FUN: entries, invoke a setter, or forward free-text radio commands.
 *
 * HBM exposes ROR metrics as "VAL:name" strings. The provider may change
 * between beta versions, so all content is untrusted and strictly bounded.
 */
public final class IcsRorSamples {
    public static final int MAX_VALUES = 16;
    public static final int MAX_INFO = 96;

    private IcsRorSamples() {}

    public static Map<String, Double> sample(String[] advertised,
                                              Function<String, String> valueReader) {
        Objects.requireNonNull(valueReader, "valueReader");
        if (advertised == null) return Map.of();
        var result = new LinkedHashMap<String, Double>();
        for (int i = 0; i < Math.min(MAX_INFO, advertised.length)
                && result.size() < MAX_VALUES; i++) {
            String entry = advertised[i];
            if (entry == null || entry.length() > 52 || !entry.startsWith("VAL:"))
                continue;
            String token = entry.substring(4).toLowerCase(Locale.ROOT);
            if (!token.matches("[a-z][a-z0-9_]{0,23}")
                    || result.containsKey("hbm_" + token)) continue;
            try {
                // Only the advertised VALUE method is used; NEVER runRORFunction.
                String text = valueReader.apply("VAL:" + token);
                if (text == null || text.isBlank() || text.length() > 48) continue;
                double value = Double.parseDouble(text.trim());
                if (Double.isFinite(value)) result.put("hbm_" + token, value);
            } catch (RuntimeException ignored) {
                // Individual metric absent or incompatible with this HBM version.
            }
        }
        return Map.copyOf(result);
    }
}
