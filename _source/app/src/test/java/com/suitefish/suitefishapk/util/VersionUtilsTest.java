package com.suitefish.suitefishapk.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class VersionUtilsTest {

    private static void newer(String high, String low) {
        assertTrue(high + " > " + low, VersionUtils.compare(high, low) > 0);
        assertTrue(low + " < " + high, VersionUtils.compare(low, high) < 0);
    }

    private static void same(String a, String b) {
        assertEquals(a + " = " + b, 0, VersionUtils.compare(a, b));
        assertEquals(b + " = " + a, 0, VersionUtils.compare(b, a));
    }

    @Test
    public void numbersAreComparedAsNumbers() {
        newer("1.0.5", "1.0.4");
        newer("1.10", "1.9");
        newer("2.0", "1.99.99");
        newer("20261228235959", "20251228235959"); // does not fit into an int
        same("1.2", "1.2.0");
        same("v1.2", "1.2");
        same("01.2", "1.2");
    }

    /** RSS Reader Advanced in the official store uses versions like these. */
    @Test
    public void suffixDoesNotTurnNumbersIntoText() {
        newer("1.0.10-pro", "1.0.9-pro");
        newer("1.0.2-pro", "1.0.1");
        newer("1.0.2", "1.0.1-pro");
        same("1.0.1-pro", "1.0.1-pro");
        same("1.0.1-PRO", "1.0.1-pro");
    }

    @Test
    public void preReleasesComeFirst() {
        newer("1.2.0", "1.2.0-beta");
        newer("1.2.0-rc1", "1.2.0-beta2");
        newer("1.2.0-beta10", "1.2.0-beta9");
        newer("1.2.1-beta", "1.2.0");
    }

    @Test
    public void strangeVersionsNeverFail() {
        for (String s : new String[]{null, "", " ", ".", "...", "-", "beta", "1..2", "1.2.", "\u4e00", "1.0 (5)"}) {
            assertEquals(0, VersionUtils.compare(s, s));
            assertEquals(Integer.signum(VersionUtils.compare(s, "1.0")),
                    -Integer.signum(VersionUtils.compare("1.0", s)));
        }
        assertTrue(VersionUtils.isNewer("1.0", null));
        assertFalse(VersionUtils.isNewer(null, "1.0"));
    }
}
