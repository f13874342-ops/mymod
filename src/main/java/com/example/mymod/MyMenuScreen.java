package com.example.mymod;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

public class MyMenuScreen extends Screen {
    private static final String[] NAMES = {"Mods", "Ayarlar", "Profil", "Harita", "Efektler", "Hakkinda"};
    private static final int[] COLORS = {0xFF8A5C, 0x5CC8FF, 0x7CE38B, 0xFFD35C, 0xC77DFF, 0xFF6FA5};
    private static final int EFFECTS = 4;
    private static final int TW = 150;
    private static final int TH = 24;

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

    private void clickSound() {
        ClickableWidget.playClickSound(this.client.getSoundManager());
    }

    // ---------- konumlar ----------

    private int panelX() {
        int target = Math.min(this.width / 2 + 150, this.width - TW - 14);
        // acilirken sagdan kayarak gelir
        return target + (int) ((1f - easeOutBack(panelAnim)) * 80);
    }

    private int panelY() { return this.height / 2 - 40; }
    private int toggleX() { return panelX(); }
    private int toggleY() { return panelY() + 20; }
    private int sliderY(int i) { return panelY() + 80 + i * 22; }

    // dar ekranda panel acilinca yuvarlaklar sola kayar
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

    // ---------- girdi ----------

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (closing) return true;
        double mx = click.x();
        double my = click.y();
        int button = click.button();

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
        // FPS'ten bagimsiz zaman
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

        float fade = clamp(openTime / 0.35f);
        context.fill(0, 0, this.width, this.height, alpha(0x07071A, 0.65f * fade));
        renderStars(context, fade);

        int cx = centerX();
        int cy = this.height / 2;

        // merkez: nabiz atan cekirdek ve donen halkalar
        float core = easeOutBack(clamp(openTime / 0.45f));
        float pulse = (float) Math.sin(time * 3f);
        circle(context, cx, cy, Math.max(0, (int) ((42 + 3 * pulse) * core)), alpha(0x6C63FF, 0.18f * fade));
        circle(context, cx, cy, Math.max(0, (int) (36 * core)), alpha(0x1B1B2F, 0.92f * fade));
        dottedRing(context, cx, cy, 44 * core, 24, time * 0.8f, alpha(0x8FA8FF, 0.8f * fade));
        dottedRing(context, cx, cy, 124 * core, 64, -time * 0.15f, alpha(0x8FA8FF, 0.25f * fade));

        String label = "Menu";
        int labelColor = 0xFFFFFF;

        for (int i = 0; i < NAMES.length; i++) {
            float t = clamp((openTime - i * 0.06f) / 0.5f);
            float e = easeOutBack(t);
            // spiral cizerek acilir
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

            // merkezden butona akan noktalar
            if (hover[i] > 0.05f) {
                for (int k = 0; k < 5; k++) {
                    float f = (k / 5f + time * 0.9f) % 1f;
                    dot(context, cx + (bx[i] - cx) * f, cy + (by[i] - cy) * f, 3, alpha(color, hover[i]));
                }
                circle(context, bx[i], by[i], r + 8, alpha(color, 0.18f * hover[i]));
