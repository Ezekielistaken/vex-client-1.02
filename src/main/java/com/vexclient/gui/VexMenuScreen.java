package com.vexclient.gui;

import com.vexclient.feature.Category;
import com.vexclient.feature.Feature;
import com.vexclient.feature.Features;
import com.vexclient.feature.Setting;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.joml.Matrix3x2fStack;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * VEX Client radial menu.
 *
 * - Bubbles spiral out when opened and back in when closed.
 * - Hovering a bubble makes it spring up in size (smooth, sub-pixel).
 * - Left-click a bubble to open its module list.
 * - Left-click a module to toggle it. Right-click it for settings + hotkey.
 * - Mouse wheel scrolls long lists.
 *
 * All mouse/keyboard input is polled from GLFW so it doesn't depend on the
 * (frequently changing) Screen input method signatures.
 */
public class VexMenuScreen extends Screen {
    private static final float OPEN_DUR = 0.65f;
    private static final float CLOSE_DUR = 0.28f;
    private static final int ROW = 22;

    private static final int ACCENT = 0x8B5CF6;
    private static final int ACCENT2 = 0xC4B5FD;
    private static final int BG = 0x0D0A1A;

    private static final float[][] SPARKS = makeSparks();

    private enum View { LIST, SETTINGS }

    private final long openedAt = System.nanoTime();
    private long lastFrame = openedAt;
    private float time;
    private float danceTime;
    private float lin;
    private float fade;

    private boolean closing;
    private boolean finished;
    private long closeStart;
    private float closeFrom = 1f;

    // selection / panel
    private Category selected;
    private Category panelCat;
    private float panelAnim;
    private View view = View.LIST;
    private Feature editing;
    private float scroll;
    private float scrollTarget;
    private float contentH;
    private float panelH = 120f;

    // bubble animation state
    private final int count = Category.values().length;
    private final float[] sc = new float[count];     // spring scale
    private final float[] scv = new float[count];    // spring velocity
    private final float[] glow = new float[count];
    private final float[] bubbleX = new float[count];
    private final float[] bubbleY = new float[count];
    private final float[] bubbleR = new float[count];

    // parallax
    private float parX;
    private float parY;

    // input (polled)
    private boolean prevL;
    private boolean prevR;
    private boolean leftClick;
    private boolean rightClick;
    private boolean leftHeld;
    private boolean clickConsumed;
    private Setting dragging;
    private Feature bindingFor;
    private final boolean[] prevKeys = new boolean[GLFW.GLFW_KEY_LAST + 1];

    // layout
    private int cx;
    private int cy;
    private int ringR;
    private int br;
    private int panelW;

    public VexMenuScreen() {
        super(Text.literal("VEX Client"));
        for (int i = 0; i < count; i++) {
            sc[i] = 1f;
        }
    }

    private static float[][] makeSparks() {
        Random r = new Random(1337L);
        float[][] out = new float[22][4];
        for (float[] s : out) {
            s[0] = r.nextFloat();
            s[1] = r.nextFloat();
            s[2] = r.nextFloat();
            s[3] = 0.4f + r.nextFloat() * 0.6f;
        }
        return out;
    }

    // ------------------------------------------------------------ screen api

    public boolean isBinding() {
        return bindingFor != null;
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return bindingFor == null;
    }

    @Override
    public void close() {
        if (!closing) {
            closing = true;
            closeStart = System.nanoTime();
            closeFrom = Math.max(0.05f, lin);
        }
    }

    @Override
    public void tick() {
        if (finished && client != null) {
            finished = false;
            client.setScreen(null);
        }
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        // we paint our own backdrop in render()
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        scrollTarget -= (float) verticalAmount * 30f;
        return true;
    }

    // ----------------------------------------------------------------- input

    private void pollInput() {
        if (client == null || client.getWindow() == null) {
            return;
        }
        long h = client.getWindow().getHandle();
        boolean l = GLFW.glfwGetMouseButton(h, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
        boolean r = GLFW.glfwGetMouseButton(h, GLFW.GLFW_MOUSE_BUTTON_RIGHT) == GLFW.GLFW_PRESS;
        leftClick = !closing && l && !prevL;
        rightClick = !closing && r && !prevR;
        leftHeld = l;
        prevL = l;
        prevR = r;
        clickConsumed = false;

        if (!l && dragging != null) {
            dragging = null;
            Features.save();
        }

        if (bindingFor != null) {
            boolean handled = false;
            for (int k = GLFW.GLFW_KEY_SPACE; k <= GLFW.GLFW_KEY_LAST; k++) {
                boolean d = GLFW.glfwGetKey(h, k) == GLFW.GLFW_PRESS;
                if (d && !prevKeys[k] && !handled) {
                    if (k == GLFW.GLFW_KEY_ESCAPE) {
                        handled = true;
                    } else if (k == GLFW.GLFW_KEY_BACKSPACE) {
                        bindingFor.key = -1;
                        handled = true;
                    } else if (k != GLFW.GLFW_KEY_RIGHT_SHIFT) {
                        bindingFor.key = k;
                        handled = true;
                    }
                }
                prevKeys[k] = d;
            }
            if (handled) {
                bindingFor = null;
                Features.save();
            }
        }
    }

    private void startBinding(Feature f) {
        bindingFor = f;
        long h = client.getWindow().getHandle();
        for (int k = GLFW.GLFW_KEY_SPACE; k <= GLFW.GLFW_KEY_LAST; k++) {
            prevKeys[k] = GLFW.glfwGetKey(h, k) == GLFW.GLFW_PRESS;
        }
    }

    private void openSettings(Feature f) {
        view = View.SETTINGS;
        editing = f;
        scroll = 0f;
        scrollTarget = 0f;
    }

    private void goBack() {
        view = View.LIST;
        editing = null;
        bindingFor = null;
        scroll = 0f;
        scrollTarget = 0f;
    }

    // ---------------------------------------------------------------- render

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        long now = System.nanoTime();
        float dt = Math.min(0.033f, (now - lastFrame) / 1.0e9f);
        lastFrame = now;
        time = (now - openedAt) / 1.0e9f;

        if (closing) {
            float ct = (now - closeStart) / 1.0e9f / CLOSE_DUR;
            lin = closeFrom * (1f - Draw.clamp01(ct));
            if (ct >= 1f) {
                finished = true;
            }
        } else {
            lin = Draw.clamp01(time / OPEN_DUR);
        }
        fade = Draw.clamp01(lin * 1.6f);

        pollInput();

        panelAnim += ((selected != null ? 1f : 0f) - panelAnim) * Math.min(1f, dt * 9f);
        float pe = Draw.smooth(panelAnim);

        float mxn = (mouseX - width / 2f) / Math.max(1f, width);
        float myn = (mouseY - height / 2f) / Math.max(1f, height);
        float pk = Math.min(1f, dt * 5f);
        parX += (mxn - parX) * pk;
        parY += (myn - parY) * pk;
        danceTime += dt * (float) Features.DANCER.get("Speed").v;

        layout(pe);

        drawBackdrop(ctx);
        drawRing(ctx);
        if (Features.SPARKLES.enabled) {
            drawSparkles(ctx);
        }
        drawDancer(ctx);
        drawBubbles(ctx, mouseX, mouseY, dt);
        drawPanel(ctx, mouseX, mouseY, dt, pe);
        drawTitle(ctx);

        String hint = selected != null
                ? "Left-click: toggle     Right-click: settings & hotkey     Right Shift: close"
                : "Click a bubble to open it     Right Shift: close";
        ctx.drawCenteredTextWithShadow(textRenderer, hint, width / 2, height - 14,
                Draw.argb(0xFFFFFF, 0.35f * fade));
    }

    private void layout(float pe) {
        int w = width;
        int h = height;
        ringR = (int) Math.min(Math.min(h * 0.33f, w * 0.27f), (h - 120f) / 2.4f);
        ringR = Math.max(ringR, 56);
        br = Math.max(19, Math.min(34, Math.round(ringR * 0.21f)));
        panelW = Math.round(Math.max(170f, Math.min(230f, w * 0.30f)));
        float shift = (panelW + 18) / 2f * pe;
        cx = Math.round(w / 2f - shift);
        cx = Math.max(cx, ringR + br + 6);
        cy = Math.round(h * 0.5f - 18f);
    }

    private float parx() {
        return Features.PARALLAX.enabled ? parX : 0f;
    }

    private float pary() {
        return Features.PARALLAX.enabled ? parY : 0f;
    }

    private void drawBackdrop(DrawContext ctx) {
        ctx.fillGradient(0, 0, width, height,
                Draw.argb(0x1A0B38, 0.62f * fade), Draw.argb(0x020106, 0.86f * fade));

        float gr = (ringR + br) * (0.55f + 0.45f * Draw.easeOutCubic(fade));
        for (int i = 0; i < 5; i++) {
            Draw.circle(ctx, cx, cy, gr * (1f - i * 0.14f), Draw.argb(ACCENT, 0.04f * fade));
        }
    }

    private void drawRing(DrawContext ctx) {
        float rp = Draw.easeOutCubic(Draw.clamp01(lin * 1.3f));
        int rr = Math.round(ringR * (0.35f + 0.65f * rp));
        Draw.ring(ctx, cx, cy, rr, 2, Draw.argb(0xFFFFFF, 0.10f * fade));
        Draw.ring(ctx, cx, cy, Math.max(1, rr - 5), 1, Draw.argb(ACCENT, 0.18f * fade));

        int dots = 72;
        for (int k = 0; k < dots; k++) {
            double ang = k * (Math.PI * 2.0 / dots) + time * 0.25;
            float pulse = 0.5f + 0.5f * (float) Math.sin(ang * 4.0 - time * 2.2);
            int x = cx + (int) Math.round(Math.cos(ang) * (rr + 7));
            int y = cy + (int) Math.round(Math.sin(ang) * (rr + 7));
            ctx.fill(x, y, x + 2, y + 2, Draw.argb(ACCENT2, (0.05f + 0.35f * pulse * pulse) * fade));
        }
    }

    private void drawSparkles(DrawContext ctx) {
        for (float[] s : SPARKS) {
            float tw = 0.5f + 0.5f * (float) Math.sin(time * (1.2f + s[2]) + s[2] * 10f);
            int x = Math.round(s[0] * width + parx() * 40f * s[3]);
            int y = Math.round(s[1] * height + pary() * 40f * s[3]);
            Draw.sparkle(ctx, x, y, 2 + Math.round(s[3] * 3f * tw), 0.85f * tw * fade, 0xFFFFFF);
        }
    }

    private void drawDancer(DrawContext ctx) {
        if (!Features.DANCER.enabled || fade < 0.04f) {
            return;
        }
        float freeR = ringR - br - 8;
        float ds = Math.max(1.5f, freeR * 1.55f / 32f)
                * (0.5f + 0.5f * Draw.easeOutBack(Draw.clamp01(lin * 1.25f)));
        FlossDancer.draw(ctx, client, cx - parx() * 10f, cy - pary() * 8f, ds, danceTime);
    }

    private void drawBubbles(DrawContext ctx, int mouseX, int mouseY, float dt) {
        Category[] cats = Category.values();
        Matrix3x2fStack m = ctx.getMatrices();
        float zoom = Features.HOVER_ZOOM.enabled ? (float) Features.HOVER_ZOOM.get("Scale").v : 1.0f;
        float floatAmp = Features.FLOAT.enabled ? 1.8f : 0f;

        float gmax = 0f;
        for (float g : glow) {
            gmax = Math.max(gmax, g);
        }

        for (int i = 0; i < count; i++) {
            Category cat = cats[i];
            float local = Draw.clamp01((lin - i * 0.045f) / 0.55f);
            float pop = Draw.easeOutBack(local);
            float alpha = Draw.clamp01(local * 1.8f);
            double ang = -Math.PI / 2.0 + i * (Math.PI * 2.0 / count) - (1f - Draw.easeOutCubic(local)) * 0.9;
            float dist = ringR * Draw.easeOutCubic(local);
            float bob = (float) Math.sin(time * 1.5 + i * 0.9) * floatAmp * local;
            float bx = cx + (float) Math.cos(ang) * dist + parx() * 12f;
            float by = cy + (float) Math.sin(ang) * dist + pary() * 12f + bob;

            boolean sel = cat == selected;
            boolean over = !closing && local >= 1f && Math.hypot(mouseX - bx, mouseY - by) <= bubbleR[i] + 2f;

            // critically-underdamped spring -> smooth grow with a tiny bounce
            float target = over ? zoom : (sel ? 1.08f : 1f);
            float acc = 260f * (target - sc[i]) - 26f * scv[i];
            scv[i] += acc * dt;
            sc[i] += scv[i] * dt;
            glow[i] += ((over ? 1f : 0f) - glow[i]) * Math.min(1f, dt * 10f);
            float gl = glow[i];

            float s = Math.max(0.01f, pop) * sc[i];
            float rad = br * s;
            bubbleX[i] = bx;
            bubbleY[i] = by;
            bubbleR[i] = rad;

            if (over && leftClick && !clickConsumed) {
                clickConsumed = true;
                if (sel) {
                    selected = null;
                } else {
                    selected = cat;
                    panelCat = cat;
                    goBack();
                }
            }

            float dim = 1f - 0.25f * gmax * (1f - gl);
            float al = alpha * dim;
            int accent = sel ? ACCENT2 : ACCENT;
            float boost = sel ? 0.10f : 0f;

            for (int g = 0; g < 6; g++) {
                float rr = rad + 2f + g * (3f + 2f * gl);
                float ga = (0.05f + 0.07f * gl + boost) * (1f - g * 0.15f) * al;
                Draw.circle(ctx, bx, by, rr, Draw.argb(accent, ga));
            }
            Draw.circle(ctx, bx, by, rad + 1.3f,
                    Draw.argb(sel || gl > 0.5f ? accent : 0xFFFFFF, (0.55f + 0.45f * gl) * al));
            Draw.circle(ctx, bx, by, rad, Draw.argb(0x0E0A1C, 0.96f * al));
            Draw.circle(ctx, bx, by - rad * 0.18f, Math.max(1f, rad - 6f * s), Draw.argb(0x2B2150, 0.45f * al));

            if (alpha > 0.55f) {
                int iconY = -Math.round(br * 0.62f);
                m.pushMatrix();
                m.translate(bx, by);
                m.scale(s, s);
                ctx.drawItem(new ItemStack(cat.icon), -8, iconY);

                String label = cat.label;
                float tw = Math.max(1, textRenderer.getWidth(label));
                float ls = Math.min(0.85f, (br * 1.75f) / tw);
                m.pushMatrix();
                m.translate(0f, iconY + 18f);
                m.scale(ls, ls);
                ctx.drawCenteredTextWithShadow(textRenderer, label, 0, 0,
                        Draw.argb(0xFFFFFF, (0.8f + 0.2f * gl) * dim));
                m.popMatrix();
                m.popMatrix();
            }
        }
    }

    // ----------------------------------------------------------------- panel

    private static boolean inside(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private static String spaced(String s) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            if (i > 0) {
                sb.append(' ');
            }
            sb.append(s.charAt(i));
        }
        return sb.toString();
    }

    private void drawPanel(DrawContext ctx, int mx, int my, float dt, float pe) {
        if (pe < 0.02f || panelCat == null) {
            return;
        }
        float a = pe * fade;
        final int head = 38;
        int pw = panelW;
        int maxView = height - 40 - head;
        float targetView = Math.max(50f, Math.min(contentH + 6f, maxView));
        panelH += ((targetView + head + 8f) - panelH) * Math.min(1f, dt * 12f);
        int ph = Math.round(panelH);
        int px = cx + ringR + br + 16 + Math.round((1f - pe) * 26f);
        px = Math.min(px, width - pw - 6);
        int py = Math.max(10, Math.min(cy - ph / 2, height - ph - 10));
        int clipTop = py + head;
        int clipBot = py + ph - 8;
        boolean hot = pe > 0.8f && !closing;
        Matrix3x2fStack m = ctx.getMatrices();

        Draw.roundRect(ctx, px - 1, py - 1, pw + 2, ph + 2, 10, Draw.argb(ACCENT, 0.50f * a));
        Draw.roundRect(ctx, px, py, pw, ph, 9, Draw.argb(BG, 0.95f * a));

        // ---- header ----
        if (view == View.LIST) {
            m.pushMatrix();
            m.translate(px + 11f, py + 11f);
            m.scale(0.75f, 0.75f);
            ctx.drawItem(new ItemStack(panelCat.icon), 0, 0);
            m.popMatrix();
            String title = textRenderer.trimToWidth(spaced(panelCat.label.toUpperCase(Locale.ROOT)), pw - 50);
            ctx.drawTextWithShadow(textRenderer, Text.literal(title).formatted(Formatting.BOLD),
                    px + 30, py + 14, Draw.argb(0xFFFFFF, a));
        } else if (editing != null) {
            boolean backHot = hot && inside(mx, my, px + 4, py + 6, 26, 26);
            ctx.drawTextWithShadow(textRenderer, "<", px + 13, py + 14,
                    Draw.argb(backHot ? ACCENT2 : 0xFFFFFF, a));
            String title = textRenderer.trimToWidth(spaced(editing.name.toUpperCase(Locale.ROOT)), pw - 50);
            ctx.drawTextWithShadow(textRenderer, Text.literal(title).formatted(Formatting.BOLD),
                    px + 30, py + 14, Draw.argb(0xFFFFFF, a));
            boolean headerHot = hot && inside(mx, my, px, py, pw, head);
            if (!clickConsumed && ((backHot && leftClick) || (headerHot && rightClick))) {
                clickConsumed = true;
                goBack();
            }
        }
        ctx.fill(px + 10, py + head - 4, px + pw - 10, py + head - 3, Draw.argb(ACCENT, 0.45f * a));

        // ---- scroll bookkeeping (uses last frame's content height) ----
        float viewH = clipBot - clipTop;
        float maxScroll = Math.max(0f, contentH - viewH);
        scrollTarget = Math.max(0f, Math.min(scrollTarget, maxScroll));
        scroll += (scrollTarget - scroll) * Math.min(1f, dt * 14f);
        if (scroll > maxScroll) {
            scroll = maxScroll;
        }

        // ---- body (clipped) ----
        ctx.enableScissor(px, clipTop, px + pw, clipBot);
        float ch;
        if (view == View.LIST) {
            ch = drawList(ctx, px, pw, clipTop, clipBot, mx, my, dt, a, hot);
        } else {
            ch = drawSettings(ctx, px, pw, clipTop, clipBot, mx, my, dt, a, hot);
        }
        ctx.disableScissor();
        contentH = ch;

        if (maxScroll > 0f) {
            float barH = Math.max(18f, viewH * viewH / contentH);
            float barY = clipTop + (scroll / maxScroll) * (viewH - barH);
            ctx.fill(px + pw - 6, Math.round(barY), px + pw - 4, Math.round(barY + barH), Draw.argb(ACCENT2, 0.55f * a));
        }
    }

    private float drawList(DrawContext ctx, int px, int pw, int clipTop, int clipBot,
                           int mx, int my, float dt, float a, boolean hot) {
        List<Feature> list = Features.of(panelCat);
        if (list.isEmpty()) {
            ctx.drawCenteredTextWithShadow(textRenderer, "No modules yet",
                    px + pw / 2, clipTop + 10, Draw.argb(0xFFFFFF, 0.8f * a));
            ctx.drawCenteredTextWithShadow(textRenderer, "Coming soon",
                    px + pw / 2, clipTop + 24, Draw.argb(ACCENT2, 0.7f * a));
            return 50f;
        }
        float y = clipTop + 4 - scroll;
        for (Feature f : list) {
            int ry = Math.round(y);
            if (ry + ROW > clipTop && ry < clipBot) {
                drawRow(ctx, f, px, pw, ry, mx, my, clipTop, clipBot, dt, a, hot);
            } else {
                f.anim += ((f.enabled ? 1f : 0f) - f.anim) * Math.min(1f, dt * 14f);
            }
            y += ROW;
        }
        return list.size() * ROW + 8f;
    }

    private void drawRow(DrawContext ctx, Feature f, int px, int pw, int ry, int mx, int my,
                         int clipTop, int clipBot, float dt, float a, boolean hot) {
        Matrix3x2fStack m = ctx.getMatrices();
        int x = px + 6;
        int w = pw - 12;
        int h = ROW - 2;
        boolean hov = hot && my >= clipTop && my < clipBot && inside(mx, my, x, ry, w, h);

        f.hoverAnim += ((hov ? 1f : 0f) - f.hoverAnim) * Math.min(1f, dt * 16f);
        f.anim += ((f.enabled ? 1f : 0f) - f.anim) * Math.min(1f, dt * 14f);

        if (hov && !clickConsumed) {
            if (leftClick) {
                clickConsumed = true;
                if (f.implemented) {
                    f.toggle();
                    Features.save();
                }
            } else if (rightClick) {
                clickConsumed = true;
                if (f.implemented) {
                    openSettings(f);
                }
            }
        }

        if (f.anim > 0.01f) {
            float e = f.anim * a;
            Draw.roundRect(ctx, x - 1, ry - 1, w + 2, h + 2, 7, Draw.argb(ACCENT2, 0.45f * e));
            Draw.roundRect(ctx, x, ry, w, h, 6, Draw.argb(BG, 0.97f * e));
            Draw.roundRect(ctx, x, ry, w, h, 6, Draw.argb(ACCENT, 0.20f * e));
            ctx.fill(x + 3, ry + 4, x + 5, ry + h - 4, Draw.argb(ACCENT2, e));
        }
        if (f.hoverAnim > 0.01f) {
            Draw.roundRect(ctx, x, ry, w, h, 6, Draw.argb(0xFFFFFF, 0.07f * f.hoverAnim * a));
        }

        int tcol = !f.implemented ? 0x8A84A6 : (f.enabled ? 0xFFFFFF : 0xD9D3F2);
        int tx = x + 10 + Math.round(f.hoverAnim * 3f) + Math.round(f.anim * 2f);
        ctx.drawTextWithShadow(textRenderer, f.name, tx, ry + 6,
                Draw.argb(tcol, (f.implemented ? 1f : 0.75f) * a));

        String tag = null;
        int tagCol = ACCENT2;
        if (!f.implemented) {
            tag = "SOON";
            tagCol = 0x6E6890;
        } else if (f.key != -1) {
            tag = keyName(f.key);
        } else if (f.spOnly) {
            tag = "SP";
            tagCol = 0x8A84A6;
        }
        if (tag != null) {
            float ts = 0.75f;
            int tw = Math.round(textRenderer.getWidth(tag) * ts);
            m.pushMatrix();
            m.translate((float) (x + w - 8 - tw), (float) (ry + 7));
            m.scale(ts, ts);
            ctx.drawTextWithShadow(textRenderer, tag, 0, 0, Draw.argb(tagCol, 0.9f * a));
            m.popMatrix();
        }
    }

    private void drawToggle(DrawContext ctx, int x, int y, float anim, float a) {
        Draw.roundRect(ctx, x, y, 26, 12, 6, Draw.argb(Draw.mix(0x3B3556, ACCENT, anim), a));
        Draw.circle(ctx, x + 6f + anim * 14f, y + 6f, 5f, Draw.argb(0xFFFFFF, a));
    }

    private boolean rowHot(boolean hot, int mx, int my, int x, int y, int w, int h, int clipTop, int clipBot) {
        return hot && my >= clipTop && my < clipBot && inside(mx, my, x, y, w, h);
    }

    private float drawSettings(DrawContext ctx, int px, int pw, int clipTop, int clipBot,
                               int mx, int my, float dt, float a, boolean hot) {
        Feature f = editing;
        if (f == null) {
            return 0f;
        }
        int rx = px + 10;
        int rw = pw - 20;
        float startY = clipTop + 4 - scroll;
        float y = startY;
        float lerp = Math.min(1f, dt * 14f);

        // description
        int lines = textRenderer.wrapLines(Text.literal(f.description), rw).size();
        ctx.drawWrappedTextWithShadow(textRenderer, Text.literal(f.description), rx, Math.round(y) + 2, rw,
                Draw.argb(0xB8B0D6, 0.85f * a));
        y += lines * 10f + 8f;

        // Enabled
        {
            int ry = Math.round(y);
            boolean hov = rowHot(hot, mx, my, rx - 4, ry, rw + 8, 22, clipTop, clipBot);
            f.anim += ((f.enabled ? 1f : 0f) - f.anim) * lerp;
            if (hov) {
                Draw.roundRect(ctx, rx - 4, ry, rw + 8, 22, 5, Draw.argb(0xFFFFFF, 0.06f * a));
                if (leftClick && !clickConsumed) {
                    clickConsumed = true;
                    f.toggle();
                    Features.save();
                }
            }
            ctx.drawTextWithShadow(textRenderer, "Enabled", rx, ry + 7, Draw.argb(0xFFFFFF, a));
            drawToggle(ctx, rx + rw - 28, ry + 5, f.anim, a);
            y += 24f;
        }

        for (Setting s : f.settings) {
            int ry = Math.round(y);
            switch (s.type) {
                case BOOL: {
                    boolean hov = rowHot(hot, mx, my, rx - 4, ry, rw + 8, 22, clipTop, clipBot);
                    s.anim += ((s.b ? 1f : 0f) - s.anim) * lerp;
                    if (hov) {
                        Draw.roundRect(ctx, rx - 4, ry, rw + 8, 22, 5, Draw.argb(0xFFFFFF, 0.06f * a));
                        if (leftClick && !clickConsumed) {
                            clickConsumed = true;
                            s.b = !s.b;
                            Features.save();
                        }
                    }
                    ctx.drawTextWithShadow(textRenderer, s.name, rx, ry + 7, Draw.argb(0xFFFFFF, a));
                    drawToggle(ctx, rx + rw - 28, ry + 5, s.anim, a);
                    y += 24f;
                    break;
                }
                case MODE: {
                    boolean hov = rowHot(hot, mx, my, rx - 4, ry, rw + 8, 22, clipTop, clipBot);
                    if (hov) {
                        Draw.roundRect(ctx, rx - 4, ry, rw + 8, 22, 5, Draw.argb(0xFFFFFF, 0.06f * a));
                        if (!clickConsumed && (leftClick || rightClick)) {
                            clickConsumed = true;
                            s.cycle(leftClick ? 1 : -1);
                            Features.save();
                        }
                    }
                    ctx.drawTextWithShadow(textRenderer, s.name, rx, ry + 7, Draw.argb(0xFFFFFF, a));
                    String val = "< " + s.display() + " >";
                    ctx.drawTextWithShadow(textRenderer, val, rx + rw - textRenderer.getWidth(val), ry + 7,
                            Draw.argb(ACCENT2, a));
                    y += 24f;
                    break;
                }
                default: { // NUM slider
                    int tx0 = rx + 2;
                    int tw = rw - 4;
                    ctx.drawTextWithShadow(textRenderer, s.name, rx, ry + 3, Draw.argb(0xFFFFFF, a));
                    String val = s.display();
                    ctx.drawTextWithShadow(textRenderer, val, rx + rw - textRenderer.getWidth(val), ry + 3,
                            Draw.argb(ACCENT2, a));
                    int ty = ry + 20;
                    float fr = (float) s.fraction();
                    Draw.roundRect(ctx, tx0, ty, tw, 4, 2, Draw.argb(0x3B3556, a));
                    int fw = Math.max(3, Math.round(tw * fr));
                    Draw.roundRect(ctx, tx0, ty, fw, 4, 2, Draw.argb(ACCENT, a));
                    Draw.circle(ctx, tx0 + tw * fr, ty + 2f, dragging == s ? 7f : 5.5f, Draw.argb(0xFFFFFF, a));
                    boolean onSlider = rowHot(hot, mx, my, tx0 - 6, ry + 12, tw + 12, 20, clipTop, clipBot);
                    if (onSlider && leftClick && !clickConsumed) {
                        clickConsumed = true;
                        dragging = s;
                    }
                    if (dragging == s && leftHeld) {
                        s.setFromFraction((mx - tx0) / (double) tw);
                    }
                    y += 36f;
                    break;
                }
            }
        }

        // Keybind
        {
            int ry = Math.round(y);
            boolean hov = rowHot(hot, mx, my, rx - 4, ry, rw + 8, 22, clipTop, clipBot);
            if (hov) {
                Draw.roundRect(ctx, rx - 4, ry, rw + 8, 22, 5, Draw.argb(0xFFFFFF, 0.06f * a));
                if (!clickConsumed) {
                    if (leftClick) {
                        clickConsumed = true;
                        startBinding(f);
                    } else if (rightClick) {
                        clickConsumed = true;
                        f.key = -1;
                        Features.save();
                    }
                }
            }
            boolean binding = bindingFor == f;
            String keyText = binding ? "Press a key..." : (f.key == -1 ? "None" : keyName(f.key));
            int bw = Math.max(56, textRenderer.getWidth(keyText) + 14);
            int bx = rx + rw - bw;
            ctx.drawTextWithShadow(textRenderer, "Hotkey", rx, ry + 7, Draw.argb(0xFFFFFF, a));
            Draw.roundRect(ctx, bx, ry + 1, bw, 20, 5, Draw.argb(binding ? ACCENT : 0x2B2547, a));
            ctx.drawCenteredTextWithShadow(textRenderer, keyText, bx + bw / 2, ry + 7, Draw.argb(0xFFFFFF, a));
            y += 26f;

            ctx.drawTextWithShadow(textRenderer, "Click to bind  -  Right-click clears  -  Esc cancels",
                    rx, Math.round(y), Draw.argb(0x8A84A6, 0.8f * a));
            y += 14f;
        }

        if (f.spOnly) {
            ctx.drawTextWithShadow(textRenderer, "Single-player and your allowed servers only", rx, Math.round(y) + 2,
                    Draw.argb(ACCENT2, 0.7f * a));
            y += 14f;
        }

        return y - startY + 8f;
    }

    // ----------------------------------------------------------------- title

    private void drawTitle(DrawContext ctx) {
        float ta = Draw.easeOutCubic(fade);
        int ty = cy + ringR + br + 12 + Math.round((1f - ta) * 16f);
        Matrix3x2fStack m = ctx.getMatrices();

        Text[] letters = {
                Text.literal("V").formatted(Formatting.BOLD),
                Text.literal("E").formatted(Formatting.BOLD),
                Text.literal("X").formatted(Formatting.BOLD)
        };
        int[] cols = {0xC4B5FD, 0xA78BFA, 0x8B5CF6};
        int gap = 1;
        int total = -gap;
        for (Text t : letters) {
            total += textRenderer.getWidth(t) + gap;
        }

        m.pushMatrix();
        m.translate((float) cx, (float) ty);
        m.scale(4f, 4f);
        int x = -total / 2;
        for (int k = 0; k < letters.length; k++) {
            ctx.drawTextWithShadow(textRenderer, letters[k], x, 0, Draw.argb(cols[k], ta));
            x += textRenderer.getWidth(letters[k]) + gap;
        }
        m.popMatrix();

        String sub = "C L I E N T";
        int sw = textRenderer.getWidth(sub);
        int sy = ty + 40;
        ctx.drawCenteredTextWithShadow(textRenderer, sub, cx, sy, Draw.argb(0xFFFFFF, 0.9f * ta));
        int lineW = 28;
        ctx.fill(cx - sw / 2 - 8 - lineW, sy + 4, cx - sw / 2 - 8, sy + 5, Draw.argb(ACCENT, 0.8f * ta));
        ctx.fill(cx + sw / 2 + 8, sy + 4, cx + sw / 2 + 8 + lineW, sy + 5, Draw.argb(ACCENT, 0.8f * ta));
    }

    // ------------------------------------------------------------- key names

    public static String keyName(int key) {
        switch (key) {
            case GLFW.GLFW_KEY_SPACE: return "SPACE";
            case GLFW.GLFW_KEY_ENTER: return "ENTER";
            case GLFW.GLFW_KEY_TAB: return "TAB";
            case GLFW.GLFW_KEY_BACKSPACE: return "BKSP";
            case GLFW.GLFW_KEY_INSERT: return "INS";
            case GLFW.GLFW_KEY_DELETE: return "DEL";
            case GLFW.GLFW_KEY_HOME: return "HOME";
            case GLFW.GLFW_KEY_END: return "END";
            case GLFW.GLFW_KEY_PAGE_UP: return "PGUP";
            case GLFW.GLFW_KEY_PAGE_DOWN: return "PGDN";
            case GLFW.GLFW_KEY_UP: return "UP";
            case GLFW.GLFW_KEY_DOWN: return "DOWN";
            case GLFW.GLFW_KEY_LEFT: return "LEFT";
            case GLFW.GLFW_KEY_RIGHT: return "RIGHT";
            case GLFW.GLFW_KEY_LEFT_SHIFT: return "L-SHIFT";
            case GLFW.GLFW_KEY_RIGHT_SHIFT: return "R-SHIFT";
            case GLFW.GLFW_KEY_LEFT_CONTROL: return "L-CTRL";
            case GLFW.GLFW_KEY_RIGHT_CONTROL: return "R-CTRL";
            case GLFW.GLFW_KEY_LEFT_ALT: return "L-ALT";
            case GLFW.GLFW_KEY_RIGHT_ALT: return "R-ALT";
            case GLFW.GLFW_KEY_CAPS_LOCK: return "CAPS";
            default: break;
        }
        if (key >= GLFW.GLFW_KEY_F1 && key <= GLFW.GLFW_KEY_F12) {
            return "F" + (key - GLFW.GLFW_KEY_F1 + 1);
        }
        if (key >= GLFW.GLFW_KEY_KP_0 && key <= GLFW.GLFW_KEY_KP_9) {
            return "NUM" + (key - GLFW.GLFW_KEY_KP_0);
        }
        String n = GLFW.glfwGetKeyName(key, 0);
        if (n != null) {
            return n.toUpperCase(Locale.ROOT);
        }
        return "KEY" + key;
    }
}
