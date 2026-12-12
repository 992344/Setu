package com.setu.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TransliterateTest {
    @Test
    void marathiNamesBecomeRollSpellings() {
        assertEquals("kanase", Transliterate.toLatin("कणसे"));
        assertEquals("bhaskar", Transliterate.toLatin("भास्कर"));
        assertEquals("dipak gaikavad", Transliterate.toLatin("दीपक गाइकवाड"));
        assertEquals("sunita mane", Transliterate.toLatin("सुनीता माने"));
        assertEquals("Kanase", Transliterate.toLatin("Kanase"));
    }
}
