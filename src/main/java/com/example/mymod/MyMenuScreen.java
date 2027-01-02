package com.example.mymod;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.util.DefaultSkinHelper;
import net.minecraft.client.util.SkinTextures;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

public class MyMenuScreen extends Screen {
    private static final String[] NAMES = {"Mods", "Ayarlar", "Profil", "Harita", "Efektler", "Hakkinda"};
    private static final int[] COLORS = {0xFF8A5C, 0x5CC8FF, 0x7CE38B, 0xFFD35C, 0xC77DFF, 0xFF6FA5};
    private static final int GOLD = 0xFFD700;
    private static final int EFFECTS = 4;
    private static final int TW = 150;
    private static final int TH = 24;
    private static final int HEAD_SIZE = 44;

    public static boolean outlineOn = true;
    public static int outlineR = 255;
    public static int outlineG = 80;
    public static int outlineB = 80;

    private static final class Particle {
        float x, y, vx, vy, life = 1f;
        int color;
    }

    private static final class Ripple {
        float x, y, age;
        int color;
    }

    private final Random random = new Random();
    private final List<Particle> particles = new ArrayList<>();
    private final List<Ripple> ripples = new ArrayList<>();
    private final float[] hover = new float[NAMES.length];
    private final float[] press = new float[NAMES.length];
    private final int[] bx = new int[NAMES.length];
    private final int[] by = new int[NAMES.length];

    private SkinTextures skin;
    private float headYaw, headPitch, headBounce, sparkleTimer;
    private int headCx, headCy;

    private long lastNanos = 0L;
    private float time = 0f;
    private float openTime = 0f;
    private float panelAnim = 0f;
    private float colorAnim = 0f;
    private float knob = outlineOn ? 1f : 0f;
    private float panelHover = 0f;
    private boolean closing = false;
    private boolean effectsOpen = false;
    private boolean colorOpen = false;
    private int dragging = -1;

    public MyMenuScreen() {
        super(Text.literal("Menu"));
    }

    @Override
    protected void init() {
        super.init();
        var player = this.client.player;
        if (player == null) return;
        var handler = this.client.getNetworkHandler();
        var entry = handler != null ? handler.getPlayerListEntry(player.getUuid()) : null;
        skin = entry != null ? entry.getSkinTextures() : DefaultSkinHelper.getSkinTextures(player.getUuid());
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    // ESC: once kapanma animasyonu, sonra ekran kapanir
    @Override
    public void close() {
        closing = true;
        openTime = Math.min(openTime, 0.8f);
    }

    // ---------- yardimcilar ----------

    private static float clamp(float v) {
        return Math.max(0f, Math.min(1f, v));
    }

    private static float clampSym(float v) {
        return Math.max(-1f, Math.min(1f, v));
    }

    private static float easeOutBack(float t) {
        float u = t - 1f;
        return 1f + 2.70158f * u * u * u + 1.70158f * u * u;
    }

    private static float approach(float value, float target, float speed, float dt) {
        return value + (target - value) * (1f - (float) Math.exp(-speed * dt));
    }

    private static int alpha(int rgb, float a) {
        return ((int) (clamp(a) * 255) << 24) | (rgb & 0xFFFFFF);
    }

    private int mix(int a, int b, float t) {
        int r = (int) (((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int g = (int) (((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        int bl = (int) ((a & 255) * (1 - t) + (b & 255) * t);
        return (r << 16) | (g << 8) | bl;
    }

    private void circle(DrawContext c, int cx, int cy, int r, int color) {
        for (int dy = -r; dy <= r; dy++) {
            int dx = (int) Math.sqrt(r * r - dy * dy);
            c.fill(cx - dx, cy + dy, cx + dx + 1, cy + dy + 1, color);
        }
    }

    private void dot(DrawContext c, double x, double y, int size, int color) {
        int ix = (int) Math.round(x) - size / 2;
        int iy = (int) Math.round(y) - size / 2;
        c.fill(ix, iy, ix + size, iy + size, color);
    }

    private void dottedRing(DrawContext c, int cx, int cy, float r, int count, float rot, int color) {
        for (int i = 0; i < count; i++) {
            double a = rot + i * 2 * Math.PI / count;
            dot(c, cx + Math.cos(a) * r, cy + Math.sin(a) * r, 2, color);
        }
    }

    private void burst(float x, float y, int color, int count) {
        for (int i = 0; i < count; i++) {
            Particle p = new Particle();
            double a = random.nextDouble() * Math.PI * 2;
            float speed = 40 + random.nextFloat() * 110;
            p.x = x;
            p.y = y;
            p.vx = (float) Math.cos(a) * speed;
            p.vy = (float) Math.sin(a) * speed;
            p.color = color;
            particles.add(p);
        }
        Ripple r = new Ripple();
        r.x = x;
        r.y = y;
        r.color = color;
        ripples.add(r);
    }

    // kafanin etrafinda yukari suzulen altin kivilcim
    private void spawnSparkle(int cx, int cy) {
        Particle p = new Particle();
        double a = random.nextDouble() * Math.PI * 2;
        float r = 30 + random.nextFloat() * 22;
        p.x = cx + (float) Math.cos(a) * r;
        p.y = cy + (float) Math.sin(a) * r;
        p.vx = (float) Math.cos(a) * 8f;
        p.vy = -12f - random.nextFloat() * 10f;
        p.color = random.nextBoolean() ? GOLD : 0xFFFFFF;
        particles.add(p);
    }

    private void clickSound() {
        ClickableWidget.playClickSound(this.client.getSoundManager());
    }

    // ---------- konumlar ----------

    private int panelX() {
        int target = Math.min(this.width / 2 + 150, this.width - TW - 14);
        return target + (int) ((1f - easeOutBack(panelAnim)) * 80);
    }

    private int panelY() { return this.height / 2 - 40; }
    private int toggleX() { return panelX(); }
    private int toggleY() { return panelY() + 20; }
    private int sliderY(int i) { return panelY() + 80 + i * 22; }

    private int centerX() {
        int target = Math.min(this.width / 2 + 150, this.width - TW - 14);
        int shift = Math.max(0, this.width / 2 + 132 - target);
        return this.width / 2 - (int) (shift * panelAnim);
    }

    private boolean inToggle(double mx, double my) {
        return mx >= toggleX() && mx <= toggleX() + TW && my >= toggleY() && my <= toggleY() + TH;
    }

    private boolean inSlider(double mx, double my, int i) {
        return mx >= panelX() && mx <= panelX() + TW && my >= sliderY(i) - 3 && my <= sliderY(i) + 11;
    }

    private boolean overButton(double mx, double my, int i) {
        double dx = mx - bx[i];
        double dy = my - by[i];
        return dx * dx + dy * dy < 26 * 26;
    }

    private boolean overHead(double mx, double my) {
        double dx = mx - headCx;
        double dy = my - headCy;
        return dx * dx + dy * dy < 28 * 28;
    }

    // ---------- girdi ----------

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (closing) return true;
        double mx = click.x();
        double my = click.y();
        int button = click.button();

        // kafaya tiklayinca zipla ve altin patlama
        if (button == 0 && overHead(mx, my)) {
            headBounce = 1f;
            burst(headCx, headCy, GOLD, 30);
            clickSound();
            return true;
        }

        for (int i = 0; i < NAMES.length; i++) {
            if (button == 0 && overButton(mx, my, i)) {
                press[i] = 1f;
                burst(bx[i], by[i], COLORS[i], 24);
                clickSound();
                if (i == EFFECTS) {
                    effectsOpen = !effectsOpen;
                    if (!effectsOpen) colorOpen = false;
                }
                return true;
            }
        }

        if (effectsOpen) {
            if (inToggle(mx, my)) {
                if (button == 0) {
                    outlineOn = !outlineOn;
                    burst((float) mx, (float) my, outlineOn ? 0x55FF99 : 0xFF5555, 18);
                    clickSound();
                } else if (button == 1) {
                    colorOpen = !colorOpen;
                    burst((float) mx, (float) my, 0xC77DFF, 12);
                    clickSound();
                }
                return true;
            }
            if (colorOpen && button == 0) {
                for (int i = 0; i < 3; i++) {
                    if (inSlider(mx, my, i)) {
                        dragging = i;
                        setSlider(i, mx);
                        return true;
                    }
                }
            }
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseDragged(Click click, double dx, double dy) {
        if (dragging >= 0 && click.button() == 0) {
            setSlider(dragging, click.x());
            return true;
        }
        return super.mouseDragged(click, dx, dy);
    }

    @Override
    public boolean mouseReleased(Click click) {
        dragging = -1;
        return super.mouseReleased(click);
    }

    private void setSlider(int i, double mx) {
        double t = (mx - panelX()) / TW;
        int v = (int) Math.max(0, Math.min(255, t * 255));
        if (i == 0) outlineR = v;
        if (i == 1) outlineG = v;
        if (i == 2) outlineB = v;
    }

    // ---------- cizim ----------

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        long now = System.nanoTime();
        float dt = lastNanos == 0L ? 0f : Math.min(0.05f, (now - lastNanos) / 1_000_000_000f);
        lastNanos = now;
        time += dt;
        openTime += closing ? -dt * 2.2f : dt;

        if (closing && openTime <= 0f) {
            super.close();
            return;
        }

        panelAnim = approach(panelAnim, effectsOpen && !closing ? 1f : 0f, 10f, dt);
        colorAnim = approach(colorAnim, colorOpen ? 1f : 0f, 12f, dt);
        knob = approach(knob, outlineOn ? 1f : 0f, 14f, dt);
        headBounce = approach(headBounce, 0f, 6f, dt);

        float fade = clamp(openTime / 0.35f);
        context.fill(0, 0, this.width, this.height, alpha(0x07071A, 0.65f * fade));
        renderStars(context, fade);

        int cx = centerX();
        int cy = this.height / 2;
        headCx = cx;
        headCy = cy;

        // merkez: nabiz atan cekirdek ve donen halkalar
        float core = easeOutBack(clamp(openTime / 0.45f));
        float pulse = (float) Math.sin(time * 3f);
        circle(context, cx, cy, Math.max(0, (int) ((42 + 3 * pulse) * core)), alpha(0x6C63FF, 0.18f * fade));
        circle(context, cx, cy, Math.max(0, (int) (36 * core)), alpha(0x1B1B2F, 0.92f * fade));
        dottedRing(context, cx, cy, 44 * core, 24, time * 0.8f, alpha(0x8FA8FF, 0.8f * fade));
        dottedRing(context, cx, cy, 124 * core, 64, -time * 0.15f, alpha(0x8FA8FF, 0.25f * fade));

        renderVipHead(context, cx, cy, fade, mouseX, mouseY, dt);

        String label = "VIP MENU";
        int labelColor = GOLD;

        for (int i = 0; i < NAMES.length; i++) {
            float t = clamp((openTime - i * 0.06f) / 0.5f);
            float e = easeOutBack(t);
            double angle = -Math.PI / 2 + i * 2 * Math.PI / NAMES.length - (1f - t) * 2.2;
            float bob = (float) Math.sin(time * 2f + i) * 2f;
            bx[i] = cx + (int) (Math.cos(angle) * 90 * e);
            by[i] = cy + (int) (Math.sin(angle) * 90 * e + bob * t);

            boolean over = !closing && overButton(mouseX, mouseY, i);
            hover[i] = approach(hover[i], over ? 1f : 0f, 14f, dt);
            press[i] = approach(press[i], 0f, 9f, dt);
            if (t <= 0f) continue;

            int color = COLORS[i];
            if (over) {
                label = NAMES[i];
                labelColor = color;
            }

            int r = Math.max(0, (int) ((21 + 6 * hover[i] - 5 * press[i]) * e));

            if (hover[i] > 0.05f) {
                for (int k = 0; k < 5; k++) {
                    float f = (k / 5f + time * 0.9f) % 1f;
                    dot(context, cx + (bx[i] - cx) * f, cy + (by[i] - cy) * f, 3, alpha(color, hover[i]));
                }
                circle(context, bx[i], by[i], r + 8, alpha(color, 0.18f * hover[i]));
                circle(context, bx[i], by[i], r + 4, alpha(color, 0.30f * hover[i]));
                dottedRing(context, bx[i], by[i], r + 11, 12, time * 2.5f, alpha(color, hover[i]));
            }

            boolean active = i == EFFECTS && effectsOpen;
            circle(context, bx[i], by[i], r + 2, alpha(color, fade));
            int inside = mix(0x202342, color, active ? 0.6f : 0.15f + 0.45f * hover[i]);
            circle(context, bx[i], by[i], r, alpha(inside, fade));

            drawIcon(context, i, bx[i], by[i], e * (1f + 0.25f * hover[i] - 0.25f * press[i]),
                    alpha(mix(color, 0xFFFFFF, 0.35f + 0.65f * hover[i]), fade), alpha(inside, fade));

            if (t >= 1f && !closing) {
                context.drawCenteredTextWithShadow(this.textRenderer, NAMES[i],
                        bx[i], by[i] + r + 9, alpha(mix(0xFFFFFF, color, hover[i]), 1f));
            }
        }

        if (fade > 0.1f) {
            context.drawCenteredTextWithShadow(this.textRenderer, label, cx, cy + 40, alpha(labelColor, fade));
        }

        if (panelAnim > 0.05f) {
            renderEffectsPanel(context, mouseX, mouseY, dt);
        }

        renderParticles(context, dt);
        super.render(context, mouseX, mouseY, delta);
    }

    // kafa: fareye bakar, altin halo, kivilcimlar ve VIP yazisi
    private void renderVipHead(DrawContext c, int cx, int cy, float fade, int mouseX, int mouseY, float dt) {
        if (closing || fade < 0.5f) return;

        float pulse = 0.5f + 0.5f * (float) Math.sin(time * 2.5f);
        circle(c, cx, cy, (int) (50 + 4 * pulse), alpha(GOLD, 0.08f * fade));
        dottedRing(c, cx, cy, 38f, 32, time * 1.2f, alpha(GOLD, 0.9f * fade));
        dottedRing(c, cx, cy, 50f, 20, -time * 0.7f, alpha(0xFFFFFF, 0.5f * fade));

        sparkleTimer += dt;
        while (sparkleTimer > 0.05f) {
            sparkleTimer -= 0.05f;
            spawnSparkle(cx, cy);
        }

        // fareye dogru don: yatay ve dikey acilar
        headYaw = approach(headYaw, clampSym((mouseX - cx) / 200f), 8f, dt);
        headPitch = approach(headPitch, clampSym((mouseY - cy) / 200f), 8f, dt);

        if (skin != null) {
            float sx = (float) Math.cos(headYaw * 0.7f);
            float sy = (float) Math.cos(headPitch * 0.5f);
            float s = 1f + 0.15f * headBounce;
            var m = c.getMatrices();
            m.pushMatrix();
            m.translate(cx, cy + (float) Math.sin(time * 2f) * 2f);
            m.scale(s * sx, s * sy);
            m.translate(-HEAD_SIZE / 2f, -HEAD_SIZE / 2f);
            PlayerSkinDrawer.draw(c, skin, 0, 0, HEAD_SIZE);
            m.popMatrix();
        }

        c.drawCenteredTextWithShadow(this.textRenderer, "VIP", cx, cy - 54, alpha(GOLD, fade));
    }

    // arka planda yukari suzulen isiklar
    private void renderStars(DrawContext context, float fade) {
        for (int i = 0; i < 45; i++) {
            float x = (i * 137.5f + (float) Math.sin(time * 0.6f + i) * 10f) % this.width;
            float speed = 6f + (i % 5) * 4f;
            float y = this.height - ((i * 61f + time * speed) % (this.height + 10));
            float a = 0.25f + 0.25f * (float) Math.sin(time * 2f + i * 1.7f);
            dot(context, x, y, i % 7 == 0 ? 3 : 2, alpha(COLORS[i % COLORS.length], a * fade));
        }
    }

    private void drawIcon(DrawContext c, int i, int x, int y, float scale, int color, int bg) {
        var m = c.getMatrices();
        m.pushMatrix();
        m.translate(x, y);
        m.scale(scale, scale);
        switch (i) {
            case 0 -> {
                c.fill(-9, -9, -1, -1, color);
                c.fill(1, -9, 9, -1, color);
                c.fill(-9, 1, -1, 9, color);
                c.fill(1, 1, 9, 9, color);
            }
            case 1 -> {
                m.rotate(time * (0.6f + 3f * hover[i]));
                for (int k = 0; k < 4; k++) {
                    c.fill(-2, -11, 2, 11, color);
                    m.rotate((float) (Math.PI / 4));
                }
                circle(c, 0, 0, 7, color);
                circle(c, 0, 0, 3, bg);
            }
            case 2 -> {
                circle(c, 0, -5, 5, color);
                c.fill(-5, 2, 6, 3, color);
                c.fill(-8, 3, 9, 10, color);
            }
            case 3 -> {
                circle(c, 0, -3, 7, color);
                for (int k = 0; k < 7; k++) {
                    c.fill(-6 + k, 1 + k, 7 - k, 2 + k, color);
                }
                circle(c, 0, -3, 3, bg);
            }
            case 4 -> {
                m.rotate((float) Math.sin(time * 1.5f) * 0.5f);
                for (int k = -11; k <= 11; k++) {
                    int w = (int) Math.round(Math.pow(1 - Math.abs(k) / 11.0, 2) * 7);
                    c.fill(-w, k, w + 1, k + 1, color);
                    c.fill(k, -w, k + 1, w + 1, color);
                }
            }
            default -> {
                circle(c, 0, -7, 2, color);
                c.fill(-2, -2, 3, 10, color);
                c.fill(-4, -2, -2, 0, color);
                c.fill(-4, 8, 5, 10, color);
            }
        }
        m.popMatrix();
    }

    private void renderEffectsPanel(DrawContext context, int mouseX, int mouseY, float dt) {
        int px = panelX();
        int py = panelY();
        float a = clamp(panelAnim);
        int bottom = py + 66 + (int) (96 * colorAnim);
        int outline = (outlineR << 16) | (outlineG << 8) | outlineB;

        // cerceve artik gokkusagi gibi donuyor
        int border = java.awt.Color.HSBtoRGB((time * 0.15f) % 1f, 0.8f, 1f) & 0xFFFFFF;
        context.fill(px - 12, py - 12, px + TW + 12, bottom + 2, alpha(border, 0.75f * a));
        context.fill(px - 10, py - 10, px + TW + 10, bottom, alpha(0x1B1B2F, 0.95f * a));
        context.drawTextWithShadow(this.textRenderer, "Efektler", px, py, alpha(0xFFFFFF, Math.max(0.1f, a)));

        var m = context.getMatrices();
        m.pushMatrix();
        m.translate(px + TW - 8, py + 4);
        m.rotate(time * 1.5f);
        context.fill(-6, -6, 6, 6, alpha(outlineOn ? outline : 0x666666, a));
        context.fill(-4, -4, 4, 4, alpha(0x1B1B2F, a));
        m.popMatrix();

        panelHover = approach(panelHover, inToggle(mouseX, mouseY) ? 1f : 0f, 14f, dt);
        int tx = toggleX();
        int ty = toggleY();
        int grow = (int) (3 * panelHover);
        if (panelHover > 0.05f) {
            context.fill(tx - grow - 3, ty - grow - 3, tx + TW + grow + 3, ty + TH + grow + 3,
                    alpha(0x5599FF, 0.4f * panelHover * a));
        }
        int color = mix(mix(0x7D2E2E, 0x2E7D4F, knob), 0x4F7CFF, panelHover * 0.4f);
        context.fill(tx - grow, ty - grow, tx + TW + grow, ty + TH + grow, alpha(color, a));

        context.drawTextWithShadow(this.textRenderer, "Blok Cercevesi", tx + 8, ty + 8,
                alpha(0xFFFFFF, Math.max(0.1f, a)));
        int sx = tx + TW - 38;
        circle(context, sx + 6, ty + 12, 6, alpha(0x11111F, a));
        circle(context, sx + 24, ty + 12, 6, alpha(0x11111F, a));
        context.fill(sx + 6, ty + 6, sx + 25, ty + 19, alpha(0x11111F, a));
        int kx = sx + 6 + (int) (18 * knob);
        circle(context, kx, ty + 12, 5, alpha(mix(0xBBBBBB, 0x66FF99, knob), a));

        float blink = 0.6f + 0.4f * (float) Math.sin(time * 3f);
        context.drawTextWithShadow(this.textRenderer, "Sag tik: renk ayari", px, py + 52,
                alpha(0xAAAAAA, Math.max(0.1f, blink * a)));

        if (colorAnim > 0.05f) {
            String[] n = {"Kirmizi", "Yesil", "Mavi"};
            int[] v = {outlineR, outlineG, outlineB};
            int[] c = {0xFF5555, 0x55FF55, 0x5577FF};
            context.enableScissor(px - 10, py + 62, px + TW + 10, bottom);
            for (int i = 0; i < 3; i++) {
                int sy = sliderY(i);
                int w = (int) (TW * v[i] / 255f);
                context.drawTextWithShadow(this.textRenderer, n[i] + ": " + v[i], px, sy - 10, 0xFFFFFFFF);
                context.fill(px, sy, px + TW, sy + 8, 0xFF333344);
                context.fill(px, sy, px + w, sy + 8, alpha(c[i], 1f));
                circle(context, px + w, sy + 4, dragging == i ? 7 : 5, 0xFFFFFFFF);
                circle(context, px + w, sy + 4, dragging == i ? 4 : 3, alpha(c[i], 1f));
            }
            float glow = 0.25f + 0.2f * (float) Math.sin(time * 4f);
            context.fill(px - 2, py + 140, px + TW + 2, py + 158, alpha(outline, glow));
            context.fill(px, py + 142, px + TW, py + 156, alpha(outline, 1f));
            context.disableScissor();
        }
    }

    private void renderParticles(DrawContext context, float dt) {
        for (Iterator<Ripple> it = ripples.iterator(); it.hasNext(); ) {
            Ripple r = it.next();
            r.age += dt * 2.2f;
            if (r.age >= 1f) {
                it.remove();
                continue;
            }
            float radius = 20 + 55 * (1f - (1f - r.age) * (1f - r.age));
            dottedRing(context, (int) r.x, (int) r.y, radius, 48, 0f, alpha(r.color, 1f - r.age));
        }
        for (Iterator<Particle> it = particles.iterator(); it.hasNext(); ) {
            Particle p = it.next();
            p.life -= dt * 1.6f;
            if (p.life <= 0f) {
                it.remove();
                continue;
            }
            p.x += p.vx * dt;
            p.y += p.vy * dt;
            p.vy += 90f * dt;
            p.vx *= (float) Math.exp(-1.5f * dt);
            dot(context, p.x, p.y, p.life > 0.5f ? 3 : 2, alpha(p.color, p.life));
        }
    }
}
