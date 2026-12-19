package com.mans.maqtanyati;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.mans.maqtanyati.update.UpdateChecker;

import org.junit.Test;

public class UpdateCheckerTest {

    @Test
    public void newerVersionsWin() {
        assertTrue(UpdateChecker.isNewer("1.0.1", "1.0.0"));
        assertTrue(UpdateChecker.isNewer("v1.1.0", "1.0.9"));
        assertTrue(UpdateChecker.isNewer("2.0", "1.99.99"));
        assertTrue(UpdateChecker.isNewer("1.0.10", "1.0.9"));
    }

    @Test
    public void sameOrOlderDoesNotWin() {
        assertFalse(UpdateChecker.isNewer("1.0.0", "1.0.0"));
        assertFalse(UpdateChecker.isNewer("v1.0.0", "1.0.0"));
        assertFalse(UpdateChecker.isNewer("1.0.0", "1.0.1"));
        assertFalse(UpdateChecker.isNewer("", "1.0.0"));
    }
}
