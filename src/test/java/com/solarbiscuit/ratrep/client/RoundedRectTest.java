package com.solarbiscuit.ratrep.client;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The new rounded rect must cover exactly the pixels the 1.1.0 version covered (byte-identical
 * with opaque colors) while never covering a pixel twice (no darker corners with translucent ones).
 */
class RoundedRectTest {
    private static final int PAD = 4;

    @Test
    void sameCoverageNoOverlap() {
        for (int r = 1; r <= 8; r++) {
            for (int w = 1; w <= 40; w++) {
                for (int h = 1; h <= 40; h++) {
                    int radius = Math.max(0, Math.min(r, Math.min(w / 2, h / 2)));
                    if (radius <= 0) {
                        continue;
                    }
                    int[][] legacy = new int[h + 2 * PAD][w + 2 * PAD];
                    paintLegacy(legacy, w, h, radius);
                    int[][] now = new int[h + 2 * PAD][w + 2 * PAD];
                    int[] rects = GuiTheme.roundedRects(w, h, radius);
                    assertEquals(0, rects.length % 4);
                    for (int i = 0; i < rects.length; i += 4) {
                        fill(now, rects[i], rects[i + 1], rects[i + 2], rects[i + 3]);
                    }
                    for (int y = 0; y < legacy.length; y++) {
                        for (int x = 0; x < legacy[y].length; x++) {
                            String at = "w=" + w + " h=" + h + " r=" + radius + " x=" + (x - PAD) + " y=" + (y - PAD);
                            assertEquals(legacy[y][x] > 0, now[y][x] > 0, "coverage differs at " + at);
                            assertTrue(now[y][x] <= 1, "pixel drawn twice at " + at);
                        }
                    }
                }
            }
        }
    }

    @Test
    void typicalPanelIsAtMostTwoRPlusOneRects() {
        // Rows with equal spans merge, so often fewer (r=6 gives 9) instead of the legacy ~55 fills.
        int[] rects = GuiTheme.roundedRects(400, 56, 6);
        assertTrue(rects.length / 4 <= 2 * 6 + 1, "rects: " + rects.length / 4);
    }

    @Test
    void deterministic() {
        assertArrayEquals(GuiTheme.roundedRects(37, 23, 5), GuiTheme.roundedRects(37, 23, 5));
    }

    /** 1.1.0 GuiTheme.fillRounded/fillCircle, painting into a grid instead of GuiGraphics. */
    private static void paintLegacy(int[][] grid, int w, int h, int r) {
        int x0 = 0;
        int y0 = 0;
        int x1 = w;
        int y1 = h;
        fill(grid, x0 + r, y0, x1 - r, y1);
        fill(grid, x0, y0 + r, x0 + r, y1 - r);
        fill(grid, x1 - r, y0 + r, x1, y1 - r);
        circle(grid, x0 + r, y0 + r, r);
        circle(grid, x1 - r - 1, y0 + r, r);
        circle(grid, x0 + r, y1 - r - 1, r);
        circle(grid, x1 - r - 1, y1 - r - 1, r);
    }

    private static void circle(int[][] grid, int cx, int cy, int radius) {
        for (int y = -radius; y <= radius; y++) {
            int span = (int) Math.round(Math.sqrt((double) radius * radius - (double) y * y));
            fill(grid, cx - span, cy + y, cx + span + 1, cy + y + 1);
        }
    }

    /** GuiGraphics.fill semantics, including its swap of reversed corners. */
    private static void fill(int[][] grid, int ax, int ay, int bx, int by) {
        int minX = Math.min(ax, bx);
        int maxX = Math.max(ax, bx);
        int minY = Math.min(ay, by);
        int maxY = Math.max(ay, by);
        for (int y = minY; y < maxY; y++) {
            for (int x = minX; x < maxX; x++) {
                grid[y + PAD][x + PAD]++;
            }
        }
    }
}
