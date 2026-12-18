package com.vexclient.gui;

import net.minecraft.client.gui.DrawContext;

/**
 * Small 2D drawing + easing helpers built only on DrawContext.fill(...)
 * so they stay compatible across rendering changes.
 */
public final class Draw {
    private Draw() {
    }

    // ---------------------------------------------------------------- math

    public static float clamp01(float v) {
        return v < 0f ? 0f : Math.min(v, 1f);
    }

    public static float easeOutCubic(float x) {
        float t = 1f - clamp01(x);
        return 1f - t * t * t;
    }

    public static float easeOutBack(float x) {
        x = clamp01(x);
        float c1 = 1.70158f;
        float c3 = c1 + 1f;
        float t = x - 1f;
        return 1f + c3 * t * t * t + c1 * t * t;
    }

    public static float smooth(float x) {
        x = clamp01(x);
        return x * x * (3f - 2f * x);
    }

    // --------------------------------------------------------------- colors

    /** Builds an ARGB color from an RGB value and a 0..1 alpha. */
    public static int argb(int rgb, float alpha) {
        int a = (int) (clamp01(alpha) * 255f + 0.5f);
        return (a << 24) | (rgb & 0xFFFFFF);
    }

    public static int mix(int rgbA, int rgbB, float t) {
        t = clamp01(t);
        int r = (int) (((rgbA >> 16) & 0xFF) * (1f - t) + ((rgbB >> 16) & 0xFF) * t);
        int g = (int) (((rgbA >> 8) & 0xFF) * (1f - t) + ((rgbB >> 8) & 0xFF) * t);
        int b = (int) ((rgbA & 0xFF) * (1f - t) + (rgbB & 0xFF) * t);
        return (r << 16) | (g << 8) | b;
    }

    // --------------------------------------------------------------- shapes

    /**
     * Filled circle with sub-pixel position/radius and anti-aliased edges on all
     * sides. Because radius and center are floats, growing/shrinking is perfectly
     * smooth instead of stepping a whole pixel at a time.
     */
    public static void circle(DrawContext c, float cx, float cy, float r, int argb) {
        if (r <= 0.25f) {
            return;
        }
        int alpha = argb >>> 24;
        int rgb = argb & 0xFFFFFF;
        int y0 = (int) Math.floor(cy - r);
        int y1 = (int) Math.ceil(cy + r);
        for (int y = y0; y < y1; y++) {
            float dyc = (y + 0.5f) - cy;
            float vc = clamp01(r - Math.abs(dyc) + 0.5f);
            if (vc <= 0f) {
                continue;
            }
            float dx = (float) Math.sqrt(Math.max(0f, r * r - dyc * dyc));
            float left = cx - dx;
            float right = cx + dx;
            int li = (int) Math.ceil(left);
            int ri = (int) Math.floor(right);
            int ra = (int) (alpha * vc);
            if (ra <= 0) {
                continue;
            }
            if (ri > li) {
                c.fill(li, y, ri, y + 1, (ra << 24) | rgb);
            }
            if (ri >= li) {
                float lc = li - left;
                if (lc > 0.04f) {
                    c.fill(li - 1, y, li, y + 1, (((int) (ra * lc)) << 24) | rgb);
                }
                float rc = right - ri;
                if (rc > 0.04f) {
                    c.fill(ri, y, ri + 1, y + 1, (((int) (ra * rc)) << 24) | rgb);
                }
            } else {
                float cov = right - left;
                if (cov > 0.04f) {
                    c.fill(li - 1, y, li, y + 1, (((int) (ra * cov)) << 24) | rgb);
                }
            }
        }
    }

    /** Ring (circle outline) of the given thickness. */
    public static void ring(DrawContext c, int cx, int cy, int r, int thickness, int argb) {
        if (r <= 0) {
            return;
        }
        int rin = Math.max(0, r - thickness);
        for (int dy = -r; dy < r; dy++) {
            double yy = dy + 0.5;
            int outer = (int) Math.round(Math.sqrt(Math.max(0.0, (double) r * r - yy * yy)));
            int y = cy + dy;
            if (Math.abs(yy) >= rin) {
                c.fill(cx - outer, y, cx + outer, y + 1, argb);
            } else {
                int inner = (int) Math.round(Math.sqrt(Math.max(0.0, (double) rin * rin - yy * yy)));
                c.fill(cx - outer, y, cx - inner, y + 1, argb);
                c.fill(cx + inner, y, cx + outer, y + 1, argb);
            }
        }
    }

    public static void roundRect(DrawContext c, int x, int y, int w, int h, int r, int argb) {
        r = Math.max(0, Math.min(r, Math.min(w, h) / 2));
        for (int i = 0; i < h; i++) {
            int inset = 0;
            int j = -1;
            if (i < r) {
                j = i;
            } else if (i >= h - r) {
                j = h - 1 - i;
            }
            if (j >= 0) {
                double d = r - j - 0.5;
                inset = r - (int) Math.round(Math.sqrt(Math.max(0.0, (double) r * r - d * d)));
            }
            c.fill(x + inset, y + i, x + w - inset, y + i + 1, argb);
        }
    }

    /** A little four-point twinkle. */
    public static void sparkle(DrawContext c, int x, int y, int size, float alpha, int rgb) {
        c.fill(x, y, x + 1, y + 1, argb(rgb, alpha));
        for (int k = 1; k <= size; k++) {
            int col = argb(rgb, alpha * (1f - (k - 1) / (float) size) * 0.8f);
            c.fill(x + k, y, x + k + 1, y + 1, col);
            c.fill(x - k, y, x - k + 1, y + 1, col);
            c.fill(x, y + k, x + 1, y + k + 1, col);
            c.fill(x, y - k, x + 1, y - k + 1, col);
        }
    }
}
