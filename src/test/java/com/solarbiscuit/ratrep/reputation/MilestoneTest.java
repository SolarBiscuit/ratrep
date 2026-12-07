package com.solarbiscuit.ratrep.reputation;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pins {@link ReputationThresholds#crossedMilestone} against a brute-force definition and shows
 * that every difference from the 1.1.0 implementation is one of the two documented bug fixes.
 */
class MilestoneTest {
    private static final int RANGE = 1100;
    private static final int M = ReputationThresholds.MILESTONE;

    /** The 1.1.0 implementation, verbatim. */
    private static boolean legacy(int oldValue, int newValue) {
        if (oldValue == newValue) {
            return false;
        }
        int lo = Math.min(oldValue, newValue);
        int hi = Math.max(oldValue, newValue);
        int first = ((lo + M - 1) / M) * M;
        if (first == lo) {
            first += M;
        }
        for (int mark = first; mark <= hi; mark += M) {
            if (mark != oldValue && ((oldValue < mark && newValue >= mark) || (oldValue > mark && newValue <= mark))) {
                return true;
            }
        }
        return oldValue != 0 && newValue == 0;
    }

    /** Definition: some multiple of 25 in (old, new] going up, or in [new, old) going down. */
    private static boolean spec(int oldValue, int newValue) {
        int lo = Math.min(oldValue, newValue);
        int hi = Math.max(oldValue, newValue);
        for (int v = lo; v <= hi; v++) {
            if (Math.floorMod(v, M) != 0) {
                continue;
            }
            if (newValue > oldValue && v > oldValue && v <= newValue) {
                return true;
            }
            if (newValue < oldValue && v >= newValue && v < oldValue) {
                return true;
            }
        }
        return false;
    }

    @Test
    void matchesDefinitionEverywhere() {
        for (int o = -RANGE; o <= RANGE; o++) {
            for (int n = -RANGE; n <= RANGE; n++) {
                assertEquals(specFast(o, n), ReputationThresholds.crossedMilestone(o, n), "old=" + o + " new=" + n);
            }
        }
    }

    /**
     * {@link #spec} phrased differently from production (smallest mark above old / smallest mark at
     * or above new), so the two can't share a mistake. Checked against brute force below.
     */
    private static boolean specFast(int o, int n) {
        if (n > o) {
            int firstAboveOld = (Math.floorDiv(o, M) + 1) * M;
            return firstAboveOld <= n;
        }
        if (n < o) {
            int firstAtOrAboveNew = -Math.floorDiv(-n, M) * M;
            return firstAtOrAboveNew < o;
        }
        return false;
    }

    @Test
    void specFastMatchesBruteForce() {
        for (int o = -200; o <= 200; o++) {
            for (int n = -200; n <= 200; n++) {
                assertEquals(spec(o, n), specFast(o, n), "old=" + o + " new=" + n);
            }
        }
    }

    @Test
    void closedFormMatchesBruteForce() {
        for (int o = -200; o <= 200; o++) {
            for (int n = -200; n <= 200; n++) {
                assertEquals(spec(o, n), ReputationThresholds.crossedMilestone(o, n), "old=" + o + " new=" + n);
            }
        }
    }

    @Test
    void onlyDocumentedDifferencesFromLegacy() {
        int changed = 0;
        for (int o = -RANGE; o <= RANGE; o++) {
            for (int n = -RANGE; n <= RANGE; n++) {
                boolean now = ReputationThresholds.crossedMilestone(o, n);
                boolean before = legacy(o, n);
                if (now == before) {
                    continue;
                }
                changed++;
                // 1.1.0 never fired where it shouldn't; it only missed crossings.
                assertTrue(now && !before, "old=" + o + " new=" + n);
                boolean negativeRange = Math.min(o, n) < 0;
                boolean landedGoingDown = n < o && Math.floorMod(n, M) == 0;
                assertTrue(negativeRange || landedGoingDown,
                        "unexpected difference at old=" + o + " new=" + n);
            }
        }
        assertTrue(changed > 0);
    }

    @Test
    void regressionExamples() {
        assertTrue(ReputationThresholds.crossedMilestone(-20, -30));   // missed -25 in 1.1.0
        assertTrue(ReputationThresholds.crossedMilestone(-48, -50));   // missed -50 in 1.1.0
        assertTrue(ReputationThresholds.crossedMilestone(52, 50));     // landing on 50 going down
        assertTrue(ReputationThresholds.crossedMilestone(10, 0));      // back to 0
        assertTrue(ReputationThresholds.crossedMilestone(-10, 0));
        assertTrue(ReputationThresholds.crossedMilestone(24, 25));
        assertFalse(ReputationThresholds.crossedMilestone(25, 26));
        assertFalse(ReputationThresholds.crossedMilestone(-25, -26));
        assertFalse(ReputationThresholds.crossedMilestone(5, 5));
        assertTrue(ReputationThresholds.crossedMilestone(Integer.MIN_VALUE, Integer.MAX_VALUE));
        assertTrue(ReputationThresholds.crossedMilestone(Integer.MAX_VALUE, Integer.MIN_VALUE));
    }

    @Test
    void saturatingAdd() {
        assertEquals(Integer.MAX_VALUE, ReputationService.saturatedAdd(1000, Integer.MAX_VALUE));
        assertEquals(Integer.MIN_VALUE, ReputationService.saturatedAdd(-1000, Integer.MIN_VALUE));
        assertEquals(998, ReputationService.saturatedAdd(1000, -2));
    }
}
