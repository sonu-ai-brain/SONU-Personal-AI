package com.sonu.assistant;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * "সোনু" wake-word detection for on-device speech-recognition text. Pure Java so it can be unit-tested.
 * Accepts the name at the start, after a short greeting/filler ("আচ্ছা সোনু ..."), or at the end
 * ("... সোনু"); it does not fire for the name used inside ordinary sentences or inside longer words.
 */
public final class WakeWord {
    private WakeWord() { }

    private static final String NAME = "(?:সোনু|সোনূ|সনু|সোনো|সোনুউ|sonu|sonoo|sono|sunu|sonoo)";
    private static final String FILLER = "(?:আচ্ছা|ওই|এই|হে|হ্যালো|হেই|শোনো|শুনো|শুনছ|শুনছো|ও|hey|hi|hello|ok|okay|ওকে)";
    private static final String SEP = "[,،:ঃ.!?\\s-]+";
    private static final int F = Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE;
    private static final String BEFORE = "(?<![\\p{L}\\p{M}])";
    private static final String AFTER = "(?![\\p{L}\\p{M}])";

    private static final Pattern START = Pattern.compile("^\\s*(?:" + FILLER + SEP + "){0,2}" + BEFORE + NAME + AFTER + "(?:" + SEP + "|$)", F);
    private static final Pattern END = Pattern.compile("(?:^|" + SEP + ")" + BEFORE + NAME + AFTER + "[,،:ঃ.!?\\s-]*$", F);

    /** Returns the command with the wake word removed, or the input unchanged when no wake word is present. */
    public static String strip(String value) {
        if (value == null) return "";
        Matcher s = START.matcher(value);
        if (s.find()) return value.substring(s.end()).trim();
        Matcher e = END.matcher(value);
        if (e.find()) return value.substring(0, e.start()).trim();
        return value;
    }

    public static boolean hasWake(String value) {
        return value != null && !strip(value).equals(value);
    }

    static String normalize(String v) { return v == null ? "" : v.toLowerCase(Locale.ROOT); }
}
