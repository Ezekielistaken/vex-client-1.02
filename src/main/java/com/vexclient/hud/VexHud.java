package com.vexclient.hud;

import com.vexclient.VexClient;
import com.vexclient.feature.Feature;
import com.vexclient.feature.Features;
import com.vexclient.gui.Draw;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Always-visible VEX Client overlay. */
public final class VexHud {
    private static final int ACCENT = 0x8B5CF6;
    private static final int ACCENT2 = 0xC4B5FD;

    private static long lastFrame = System.nanoTime();
    private static float smoothFps = 60f;

    private VexHud() {
    }

    public static void register() {
        HudElementRegistry.addLast(Identifier.of(VexClient.MOD_ID, "overlay"), VexHud::render);
    }

    private static void render(DrawContext ctx, RenderTickCounter tickCounter) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.options.hudHidden || mc.player == null) {
            return;
        }
        TextRenderer tr = mc.textRenderer;

        // own FPS measurement (avoids depending on a specific client getter)
        long now = System.nanoTime();
        float frameMs = (now - lastFrame) / 1.0e6f;
        lastFrame = now;
        if (frameMs > 0.01f) {
            smoothFps += (1000f / frameMs - smoothFps) * 0.05f;
        }

        int x = 6;
        int y = 6;

        if (Features.WATERMARK.enabled) {
            Text vex = Text.literal("VEX").formatted(Formatting.BOLD);
            String tail = " Client";
            int wv = tr.getWidth(vex);
            int wt = tr.getWidth(tail);
            int boxW = wv + wt + 14;
            int boxH = 16;
            Draw.roundRect(ctx, x, y, boxW, boxH, 4, Draw.argb(0x0D0A1A, 0.78f));
            ctx.fill(x, y + 3, x + 2, y + boxH - 3, Draw.argb(ACCENT, 1f));
            ctx.drawTextWithShadow(tr, vex, x + 8, y + 4, 0xFFA78BFA);
            ctx.drawTextWithShadow(tr, tail, x + 8 + wv, y + 4, 0xFFFFFFFF);
            y += boxH + 5;
        }

        if (Features.FPS.enabled) {
            ctx.drawTextWithShadow(tr, "FPS " + Math.round(smoothFps), x + 2, y, 0xFFE9E5FF);
            y += 10;
        }
        if (Features.COORDS.enabled) {
            String xyz = String.format(Locale.ROOT, "XYZ %.1f  %.1f  %.1f",
                    mc.player.getX(), mc.player.getY(), mc.player.getZ());
            ctx.drawTextWithShadow(tr, xyz, x + 2, y, 0xFFE9E5FF);
        }

        if (Features.MODULE_LIST.enabled) {
            List<Feature> active = new ArrayList<>();
            for (Feature f : Features.ALL) {
                if (f.enabled && f.listed && f.implemented) {
                    active.add(f);
                }
            }
            active.sort((a, b) -> Integer.compare(tr.getWidth(b.name), tr.getWidth(a.name)));
            int sw = ctx.getScaledWindowWidth();
            int ry = 6;
            for (Feature f : active) {
                int w = tr.getWidth(f.name);
                int rx = sw - w - 10;
                ctx.fill(rx - 3, ry - 1, sw, ry + 10, Draw.argb(0x0D0A1A, 0.65f));
                ctx.fill(sw - 2, ry - 1, sw, ry + 10, Draw.argb(ACCENT, 1f));
                ctx.drawTextWithShadow(tr, f.name, rx, ry + 1, 0xFF000000 | ACCENT2);
                ry += 11;
            }
        }
    }
}
