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
    public static final int MAX_VALUES = 32;
    public static final int MAX_INFO = 128;

    private IcsRorSamples() {}
    public record Sample(double value,String unit) {}

    public static Map<String, Double> sample(String[] advertised,
                                              Function<String, String> valueReader) {
        var result=new LinkedHashMap<String,Double>();
        typed(advertised,valueReader).forEach((key,sample)->result.put(key,sample.value()));
        return Map.copyOf(result);
    }

    public static Map<String,Sample> typed(String[] advertised, Function<String,String> valueReader) {
        Objects.requireNonNull(valueReader, "valueReader");
        if (advertised == null) return Map.of();
        var result = new LinkedHashMap<String, Sample>();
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
                // The provider may be case-sensitive. Use its exact advertised getter,
                // then the normalized spelling only if that getter is unavailable.
                String text = valueReader.apply(entry);
                Sample sample=parse(text);
                if(sample==null&&!entry.equals("VAL:"+token))sample=parse(valueReader.apply("VAL:"+token));
                if(sample!=null)result.put("hbm_"+token,sample);
            } catch (RuntimeException ignored) {
                // Individual metric absent or incompatible with this HBM version.
            }
        }
        return Map.copyOf(result);
    }
    private static Sample parse(String text){
        if(text==null||text.isBlank()||text.length()>48)return null;
        String clean=text.trim();
        if(clean.equalsIgnoreCase("true")||clean.equalsIgnoreCase("on"))return new Sample(1,"bool");
        if(clean.equalsIgnoreCase("false")||clean.equalsIgnoreCase("off"))return new Sample(0,"bool");
        try{double value=Double.parseDouble(clean);return Double.isFinite(value)?new Sample(value,""):null;}
        catch(NumberFormatException ignored){return null;}
    }
}
