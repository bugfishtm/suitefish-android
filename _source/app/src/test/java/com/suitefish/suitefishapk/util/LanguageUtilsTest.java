package com.suitefish.suitefishapk.util;

import static org.junit.Assert.assertEquals;

import org.junit.After;
import org.junit.Test;

import java.util.Locale;

public class LanguageUtilsTest {

    private final Locale before = Locale.getDefault();

    @After
    public void restore() {
        Locale.setDefault(before);
    }

    private static String codeFor(String language) {
        Locale.setDefault(new Locale(language));
        return LanguageUtils.apiLanguageCode();
    }

    @Test
    public void codesOfTheServer() {
        assertEquals("de", codeFor("de"));
        assertEquals("kr", codeFor("ko"));
        assertEquals("in", codeFor("hi"));
        assertEquals("en", codeFor("nl"));
    }

    /** "in" is Indonesian on a device, but Hindi on the server. */
    @Test
    public void indonesianIsNotHindi() {
        assertEquals("en", codeFor("in"));
        assertEquals("en", codeFor("id"));
    }
}
