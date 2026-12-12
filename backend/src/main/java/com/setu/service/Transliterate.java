package com.setu.service;

import java.util.Map;

/**
 * Rough Devanagari (Marathi) to English-letters conversion so a name typed as "कणसे" can be
 * matched against "KANASE" on the roll. It only has to be close: the trigram search tolerates
 * small differences (KANASE / KANSE).
 */
public final class Transliterate {
    private Transliterate() {}

    private static final Map<Character, String> CONSONANTS = Map.ofEntries(
            Map.entry('क', "k"), Map.entry('ख', "kh"), Map.entry('ग', "g"), Map.entry('घ', "gh"), Map.entry('ङ', "n"),
            Map.entry('च', "ch"), Map.entry('छ', "chh"), Map.entry('ज', "j"), Map.entry('झ', "jh"), Map.entry('ञ', "n"),
            Map.entry('ट', "t"), Map.entry('ठ', "th"), Map.entry('ड', "d"), Map.entry('ढ', "dh"), Map.entry('ण', "n"),
            Map.entry('त', "t"), Map.entry('थ', "th"), Map.entry('द', "d"), Map.entry('ध', "dh"), Map.entry('न', "n"),
            Map.entry('प', "p"), Map.entry('फ', "ph"), Map.entry('ब', "b"), Map.entry('भ', "bh"), Map.entry('म', "m"),
            Map.entry('य', "y"), Map.entry('र', "r"), Map.entry('ल', "l"), Map.entry('ळ', "l"), Map.entry('व', "v"),
            Map.entry('श', "sh"), Map.entry('ष', "sh"), Map.entry('स', "s"), Map.entry('ह', "h"));

    private static final Map<Character, String> VOWELS = Map.ofEntries(
            Map.entry('अ', "a"), Map.entry('आ', "a"), Map.entry('इ', "i"), Map.entry('ई', "i"), Map.entry('उ', "u"),
            Map.entry('ऊ', "u"), Map.entry('ऋ', "ru"), Map.entry('ए', "e"), Map.entry('ऐ', "ai"), Map.entry('ओ', "o"),
            Map.entry('औ', "au"), Map.entry('ऍ', "e"), Map.entry('ऑ', "o"));

    private static final Map<Character, String> SIGNS = Map.ofEntries(
            Map.entry('ा', "a"), Map.entry('ि', "i"), Map.entry('ी', "i"), Map.entry('ु', "u"), Map.entry('ू', "u"),
            Map.entry('ृ', "ru"), Map.entry('े', "e"), Map.entry('ै', "ai"), Map.entry('ो', "o"), Map.entry('ौ', "au"),
            Map.entry('ॅ', "e"), Map.entry('ॉ', "o"));

    private static final char VIRAMA = '्', ANUSVARA = 'ं', NUKTA = '़';

    /** Text without Devanagari is returned unchanged. */
    public static String toLatin(String s) {
        if (s == null || s.chars().noneMatch(c -> c >= 0x0900 && c <= 0x097F)) return s;
        StringBuilder out = new StringBuilder();
        int n = s.length();
        for (int i = 0; i < n; i++) {
            char c = s.charAt(i);
            String cons = CONSONANTS.get(c);
            if (cons != null) {
                out.append(cons);
                int j = i + 1;
                if (j < n && s.charAt(j) == NUKTA) j++;
                char next = j < n ? s.charAt(j) : ' ';
                if (SIGNS.containsKey(next)) {
                    out.append(SIGNS.get(next));
                    i = j;
                } else if (next == VIRAMA) {
                    i = j;
                } else {
                    // Inherent "a", dropped at the end of a word as Marathi speakers do (कणसे -> kanase, भास्कर -> bhaskar).
                    boolean endOfWord = !(Character.isLetter(next) || next == ANUSVARA) || isWordEnd(s, j);
                    if (!endOfWord) out.append('a');
                    i = j - 1;
                }
            } else if (VOWELS.containsKey(c)) {
                out.append(VOWELS.get(c));
            } else if (c == ANUSVARA) {
                out.append('n');
            } else if (SIGNS.containsKey(c) || c == VIRAMA || c == NUKTA || c == 'ँ' || c == 'ः') {
                // stray sign: skip
            } else {
                out.append(c);
            }
        }
        return out.toString();
    }

    private static boolean isWordEnd(String s, int j) {
        return j >= s.length() || !Character.isLetter(s.charAt(j));
    }
}
