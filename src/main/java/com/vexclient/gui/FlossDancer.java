package com.vexclient.gui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Identifier;
import org.joml.Matrix3x2fStack;

import java.util.Locale;

/**
 * Draws the local player's REAL skin as a full-body character doing the floss.
 *
 * It slices the 64x64 skin texture into body parts (head, torso, arms, legs plus
 * their outer layers) and animates each part with 2D transforms, so it works with
 * any skin (classic or slim) and doesn't depend on the entity renderer.
 */
public final class FlossDancer {
    private static final Identifier FALLBACK =
            Identifier.of("minecraft", "textures/entity/player/wide/steve.png");

    private FlossDancer() {
    }

    // ------------------------------------------------------------ skin lookup
    // These two are the only places that touch the player-skin API, so if a
    // Minecraft update renames something, this is the only spot to fix.

    private static Identifier skin(MinecraftClient mc) {
        try {
            if (mc.player != null) {
                return mc.player.getSkin().body().texturePath();
            }
        } catch (Throwable ignored) {
            // fall through to Steve
        }
        return FALLBACK;
    }

    private static boolean isSlim(MinecraftClient mc) {
        try {
            if (mc.player != null) {
                return String.valueOf(mc.player.getSkin().model())
                        .toUpperCase(Locale.ROOT).contains("SLIM");
            }
        } catch (Throwable ignored) {
            // classic arms
        }
        return false;
    }

    // ---------------------------------------------------------------- drawing

    /**
     * @param cx    screen X of the figure's center
     * @param cy    screen Y of the figure's center
     * @param scale pixels per skin pixel (the figure is 32 skin-pixels tall)
     * @param time  seconds, drives the animation
     */
    public static void draw(DrawContext ctx, MinecraftClient mc, float cx, float cy, float scale, float time) {
        Identifier tex = skin(mc);
        int aw = isSlim(mc) ? 3 : 4;
        float armX = 4f + aw / 2f;

        // --- floss animation: arms + hips swing in opposite directions ---
        float f = time * 8.5f;                       // ~1.35 swings per second
        float s = (float) Math.sin(f);
        float bounce = Math.abs((float) Math.cos(f));
        float hip = s * 2.8f;                        // hips slide one way...
        float armAng = s * 0.95f;                    // ...arms swing the other
        float tilt = s * 0.07f;
        float k = 1f - 0.06f * (1f - bounce);        // little knee bounce

        Matrix3x2fStack m = ctx.getMatrices();

        // ground shadow
        m.pushMatrix();
        m.translate(cx, cy + 16f * scale + scale * 0.4f);
        m.scale(1f, 0.22f);
        Draw.circle(ctx, 0, 0, Math.round(9f * scale), Draw.argb(0x000000, 0.30f));
        Draw.circle(ctx, 0, 0, Math.round(6f * scale), Draw.argb(0x000000, 0.25f));
        m.popMatrix();

        // root: origin at the waist
        m.pushMatrix();
        m.translate(cx, cy + 4f * scale);
        m.scale(scale, scale);

        // ---- legs ----
        m.pushMatrix();
        m.translate(hip, 0f);
        m.scale(1f, k);
        part(ctx, tex, -4f, 0f, 4, 12, 4, 20);   // right leg
        part(ctx, tex, -4f, 0f, 4, 12, 4, 36);   // right pants
        part(ctx, tex, 0f, 0f, 4, 12, 20, 52);   // left leg
        part(ctx, tex, 0f, 0f, 4, 12, 4, 52);    // left pants
        m.popMatrix();

        // ---- torso group (counter-moves against the hips) ----
        m.pushMatrix();
        m.translate(-hip * 0.55f, 12f * (k - 1f));
        m.rotate(tilt);

        part(ctx, tex, -4f, -12f, 8, 12, 20, 20); // body
        part(ctx, tex, -4f, -12f, 8, 12, 20, 36); // jacket
        part(ctx, tex, -4f, -20f, 8, 8, 8, 8);    // head
        part(ctx, tex, -4f, -20f, 8, 8, 40, 8);   // hat layer

        // right arm (viewer's left)
        m.pushMatrix();
        m.translate(-armX, -10f);
        m.rotate(armAng);
        part(ctx, tex, -aw / 2f, -2f, aw, 12, 44, 20);
        part(ctx, tex, -aw / 2f, -2f, aw, 12, 44, 36);
        m.popMatrix();

        // left arm (viewer's right) - lags a touch for a looser feel
        m.pushMatrix();
        m.translate(armX, -10f);
        m.rotate(armAng * 0.92f);
        part(ctx, tex, -aw / 2f, -2f, aw, 12, 36, 52);
        part(ctx, tex, -aw / 2f, -2f, aw, 12, 52, 52);
        m.popMatrix();

        m.popMatrix(); // torso group
        m.popMatrix(); // root
    }

    /** Draws one rectangle of the skin texture at (x, y) in the current transform. */
    private static void part(DrawContext ctx, Identifier tex, float x, float y, int w, int h, int u, int v) {
        Matrix3x2fStack m = ctx.getMatrices();
        m.pushMatrix();
        m.translate(x, y);
        ctx.drawTexture(RenderPipelines.GUI_TEXTURED, tex, 0, 0, (float) u, (float) v, w, h, w, h, 64, 64);
        m.popMatrix();
    }
}
