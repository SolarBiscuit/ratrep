package com.solarbiscuit.ratrep.client;

import com.solarbiscuit.ratrep.config.RatRepClientConfig;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import net.minecraft.client.gui.GuiGraphics;

public final class GuiTheme {
    /** Font.drawString treats alpha 0..3 as "no alpha" and draws fully opaque; skip such text instead. */
    public static final int MIN_TEXT_ALPHA = 4;

    /** sRGB channel → linear light, built once with StrictMath so results match on every JDK. */
    private static final double[] LINEAR = new double[256];

    static {
        for (int i = 0; i < 256; i++) {
            double c = i / 255.0;
            LINEAR[i] = c <= 0.03928 ? c / 12.92 : StrictMath.pow((c + 0.055) / 1.055, 2.4);
        }
    }

    // readable() is pure; memoize per GUI mode. Render thread only.
    private static final Int2IntOpenHashMap READABLE_DARK = new Int2IntOpenHashMap();
    private static final Int2IntOpenHashMap READABLE_LIGHT = new Int2IntOpenHashMap();

    private GuiTheme() {}

    public static boolean dark() {
        return RatRepClientConfig.darkGui();
    }

    public static int text() {
        return dark() ? 0xFFFFFF : 0x202018;
    }

    public static int muted() {
        return dark() ? 0xAAAAAA : 0x5A5648;
    }

    public static int rowPanel() {
        return dark() ? 0xCC101018 : 0xCCE8E0D0;
    }

    public static int dropdownFill() {
        return dark() ? 0x990A0A10 : 0x99F7F1E4;
    }

    public static int positiveHeader() {
        return dark() ? 0x8BC34A : 0x2E7D32;
    }

    public static int negativeHeader() {
        return dark() ? 0xEF9A9A : 0xC62828;
    }

    public static int scrollTrack() {
        return dark() ? 0x66000000 : 0x33000000;
    }

    public static int scrollThumb() {
        return dark() ? 0xFFB0B0B8 : 0xFF5A5648;
    }

    /** True if text drawn with this ARGB color is actually (partly) visible. */
    public static boolean visibleText(int argb) {
        return (argb >>> 24) >= MIN_TEXT_ALPHA;
    }

    /** {@code alpha * factor / 255}, rounded; used to fade an ARGB color instead of OR-ing alpha bits. */
    public static int scaleAlpha(int argb, int factor) {
        int a = ((argb >>> 24) * factor + 127) / 255;
        return (a << 24) | (argb & 0x00FFFFFF);
    }

    /** Nudges a text color toward white (dark GUI) or black (light GUI) until it reads on the row panel. */
    public static int readable(int color) {
        boolean dark = dark();
        Int2IntOpenHashMap cache = dark ? READABLE_DARK : READABLE_LIGHT;
        int rgb = color & 0xFFFFFF;
        if (cache.containsKey(rgb)) {
            return cache.get(rgb);
        }
        int out = readable(rgb, dark);
        cache.put(rgb, out);
        return out;
    }

    static int readable(int color, boolean dark) {
        // Row panels are translucent over a dimmed world, so use the blended shade, not the raw fill.
        int background = dark ? 0x121219 : 0xC8C0B2;
        int target = dark ? 0xFFFFFF : 0x000000;
        int out = color & 0xFFFFFF;
        for (int i = 0; i < 24 && contrast(out, background) < 3.5; i++) {
            out = mix(out, target, 0.1F);
        }
        return out;
    }

    static void clearCaches() {
        READABLE_DARK.clear();
        READABLE_LIGHT.clear();
    }

    private static double contrast(int a, int b) {
        double la = luminance(a);
        double lb = luminance(b);
        return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05);
    }

    static double luminance(int rgb) {
        return 0.2126 * LINEAR[(rgb >> 16) & 0xFF] + 0.7152 * LINEAR[(rgb >> 8) & 0xFF] + 0.0722 * LINEAR[rgb & 0xFF];
    }

    private static int mix(int a, int b, float t) {
        int r = Math.round(((a >> 16) & 0xFF) + (((b >> 16) & 0xFF) - ((a >> 16) & 0xFF)) * t);
        int g = Math.round(((a >> 8) & 0xFF) + (((b >> 8) & 0xFF) - ((a >> 8) & 0xFF)) * t);
        int bl = Math.round((a & 0xFF) + ((b & 0xFF) - (a & 0xFF)) * t);
        return (r << 16) | (g << 8) | bl;
    }

    // (w, h, r) -> relative rects. Coverage is translation-invariant, so shapes are reused. Render thread only.
    private static final it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<int[]> ROUNDED = new it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<>();

    /**
     * Rounded rectangle with exactly the pixel coverage of the original shape (three rects plus
     * four corner circles), drawn as non-overlapping rects so translucent colors no longer double
     * up in the corners, and batched into a single draw call.
     */
    @SuppressWarnings("deprecation") // drawManaged is marked internal-use in 1.20.1 but is the batching hook
    public static void fillRounded(GuiGraphics graphics, int x0, int y0, int x1, int y1, int radius, int color) {
        int r = Math.max(0, Math.min(radius, Math.min((x1 - x0) / 2, (y1 - y0) / 2)));
        if (r <= 0 || x1 <= x0 || y1 <= y0) {
            graphics.fill(x0, y0, x1, y1, color);
            return;
        }
        int w = x1 - x0;
        int h = y1 - y0;
        long key = ((long) w << 40) | ((long) h << 16) | r;
        int[] rects = ROUNDED.get(key);
        if (rects == null) {
            if (ROUNDED.size() > 512) {
                ROUNDED.clear();
            }
            rects = roundedRects(w, h, r);
            ROUNDED.put(key, rects);
        }
        int[] shape = rects;
        graphics.drawManaged(() -> {
            for (int i = 0; i < shape.length; i += 4) {
                graphics.fill(x0 + shape[i], y0 + shape[i + 1], x0 + shape[i + 2], y0 + shape[i + 3], color);
            }
        });
    }

    /**
     * The pixel union of the legacy rounded-rect shapes for a {@code w x h} box at the origin with
     * radius {@code r}, as disjoint rects {@code [x0, y0, x1, y1, ...]}. Rows are merged into
     * runs, so a normal panel becomes 2r + 1 rects.
     */
    static int[] roundedRects(int w, int h, int r) {
        // Legacy shapes, each as (x0, x1, yFrom, yTo) row intervals; circles expand per row.
        java.util.List<int[]> rowShapes = new java.util.ArrayList<>();
        rowShapes.add(new int[]{r, w - r, 0, h});          // centre column
        rowShapes.add(new int[]{0, r, r, h - r});          // left edge
        rowShapes.add(new int[]{w - r, w, r, h - r});      // right edge
        int[][] centres = {{r, r}, {w - r - 1, r}, {r, h - r - 1}, {w - r - 1, h - r - 1}};
        for (int[] c : centres) {
            for (int dy = -r; dy <= r; dy++) {
                int span = (int) Math.round(Math.sqrt((double) r * r - (double) dy * dy));
                rowShapes.add(new int[]{c[0] - span, c[0] + span + 1, c[1] + dy, c[1] + dy + 1});
            }
        }
        int top = Integer.MAX_VALUE;
        int bottom = Integer.MIN_VALUE;
        for (int[] s : rowShapes) {
            if (s[0] < s[1] && s[2] < s[3]) {
                top = Math.min(top, s[2]);
                bottom = Math.max(bottom, s[3]);
            }
        }
        it.unimi.dsi.fastutil.ints.IntArrayList out = new it.unimi.dsi.fastutil.ints.IntArrayList();
        int[] prev = null;
        int runStart = top;
        for (int y = top; y <= bottom; y++) {
            int[] merged = y < bottom ? mergedRow(rowShapes, y) : null;
            if (prev != null && !java.util.Arrays.equals(prev, merged)) {
                for (int i = 0; i < prev.length; i += 2) {
                    out.add(prev[i]);
                    out.add(runStart);
                    out.add(prev[i + 1]);
                    out.add(y);
                }
            }
            if (prev == null || !java.util.Arrays.equals(prev, merged)) {
                runStart = y;
            }
            prev = merged;
        }
        return out.toIntArray();
    }

    private static int[] mergedRow(java.util.List<int[]> rowShapes, int y) {
        java.util.List<int[]> spans = new java.util.ArrayList<>();
        for (int[] s : rowShapes) {
            if (s[0] < s[1] && y >= s[2] && y < s[3]) {
                spans.add(new int[]{s[0], s[1]});
            }
        }
        spans.sort(java.util.Comparator.comparingInt(a -> a[0]));
        it.unimi.dsi.fastutil.ints.IntArrayList merged = new it.unimi.dsi.fastutil.ints.IntArrayList();
        for (int[] span : spans) {
            int n = merged.size();
            if (n > 0 && span[0] <= merged.getInt(n - 1)) {
                merged.set(n - 1, Math.max(merged.getInt(n - 1), span[1]));
            } else {
                merged.add(span[0]);
                merged.add(span[1]);
            }
        }
        return merged.toIntArray();
    }

    public static void fillCircle(GuiGraphics graphics, int cx, int cy, int radius, int color) {
        for (int y = -radius; y <= radius; y++) {
            int span = (int) Math.round(Math.sqrt((double) radius * radius - (double) y * y));
            graphics.fill(cx - span, cy + y, cx + span + 1, cy + y + 1, color);
        }
    }
}
