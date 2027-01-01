package com.example.mymod;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

public class MyMenuScreen extends Screen {
    private static final String[] NAMES = {"Mods", "Ayarlar", "Profil", "Harita", "Efektler", "Hakkinda"};
    private static final int EFFECTS = 4;

    public static boolean outlineOn = true;
    public static int outlineR = 255;
    public static int outlineG = 80;
    public static int outlineB = 80;

    private final float[] hover = new float[NAMES.length];
    private float open = 0f;
    private boolean effectsOpen = false;
    private boolean colorOpen = false;
    private float panelHover = 0f;

    public MyMenuScreen() {
        super(Text.literal("Menu"));
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    private void circle(DrawContext c, int cx, int cy, int r, int color) {
        for (int dy = -r; dy <= r; dy++) {
            int dx = (int) Math.sqrt(r * r - dy * dy);
            c.fill(cx - dx, cy + dy, cx + dx + 1, cy + dy + 1, color);
        }
    }

    private int mix(int a, int b, float t) {
        int r = (int) (((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int g = (int) (((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        int bl = (int) ((a & 255) * (1 - t) + (b & 255) * t);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }

    private int panelX() { return this.width / 2 + 150; }
    private int panelY() { return this.height / 2 - 40; }
    private int toggleX() { return panelX(); }
    private int toggleY() { return panelY() + 20; }
    private static final int TW = 150;
    private static final int TH = 24;

    private boolean inToggle(double mx, double my) {
        return mx >= toggleX() && mx <= toggleX() + TW && my >= toggleY() && my <= toggleY() + TH;
    }

    private int sliderY(int i) { return panelY() + 80 + i * 22; }

    private boolean inSlider(double mx, double my, int i) {
        return mx >= panelX() && mx <= panelX() + TW && my >= sliderY(i) && my <= sliderY(i) + 14;
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        double mx = click.x();
        double my = click.y();
        int button = click.button();

        int cx = this.width / 2;
        int cy = this.height / 2;
        int ring = (int) (90 * open);

        for (int i = 0; i < NAMES.length; i++) {
            double angle = -Math.PI / 2 + i * 2 * Math.PI / NAMES.length;
            int bx = cx + (int) (Math.cos(angle) * ring);
            int by = cy + (int) (Math.sin(angle) * ring);
            double dx = mx - bx;
            double dy = my - by;
            if (Math.sqrt(dx * dx + dy * dy) < 26 && button == 0) {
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
                } else if (button == 1) {
                    colorOpen = !colorOpen;
                }
                return true;
            }
            if (colorOpen && button == 0) {
                for (int i = 0; i < 3; i++) {
                    if (inSlider(mx, my, i)) {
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
        double mx = click.x();
        double my = click.y();
        int button = click.button();

        if (effectsOpen && colorOpen && button == 0) {
            for (int i = 0; i < 3; i++) {
                if (my >= sliderY(i) - 4 && my <= sliderY(i) + 18 && mx >= panelX() - 10 && mx <= panelX() + TW + 10) {
                    setSlider(i, mx);
                    return true;
                }
            }
        }
        return super.mouseDragged(click, dx, dy);
    }

    private void setSlider(int i, double mx) {
        double t = (mx - panelX()) / TW;
        int v = (int) Math.max(0, Math.min(255, t * 255));
        if (i == 0) outlineR = v;
        if (i == 1) outlineG = v;
        if (i == 2) outlineB = v;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        open += (1f - open) * 0.12f;
        context.fill(0, 0, this.width, this.height, 0x99000000);

        int cx = this.width / 2;
        int cy = this.height / 2;
        int ring = (int) (90 * open);
        String label = "Menu";

        circle(context, cx, cy, (int) (36 * open), 0xCC1B1B2F);

        for (int i = 0; i < NAMES.length; i++) {
            double angle = -Math.PI / 2 + i * 2 * Math.PI / NAMES.length;
            int bx = cx + (int) (Math.cos(angle) * ring);
            int by = cy + (int) (Math.sin(angle) * ring);

            double dx = mouseX - bx;
            double dy = mouseY - by;
            boolean over = Math.sqrt(dx * dx + dy * dy) < 26;
            hover[i] += ((over ? 1f : 0f) - hover[i]) * 0.2f;
            if (over) label = NAMES[i];

            int r = (int) ((22 + 6 * hover[i]) * open);
            int glowAlpha = (int) (110 * hover[i]);
            if (glowAlpha > 0) {
                circle(context, bx, by, r + 7, (glowAlpha << 24) | 0x5599FF);
            }
            int base = (i == EFFECTS && effectsOpen) ? 0x3A5FCF : 0x2B2D4F;
            circle(context, bx, by, r, mix(base, 0x4F7CFF, hover[i]));

            if (open > 0.85f) {
                context.drawCenteredTextWithShadow(this.textRenderer, NAMES[i],
                        bx, by + r + 9, 0xFFFFFFFF);
            }
        }

        context.drawCenteredTextWithShadow(this.textRenderer, label,
                cx, cy - 4, 0xFFFFFFFF);

        if (effectsOpen) {
            renderEffectsPanel(context, mouseX, mouseY);
        }

        super.render(context, mouseX, mouseY, delta);
    }

    private void renderEffectsPanel(DrawContext context, int mouseX, int mouseY) {
        int px = panelX();
        int py = panelY();

        context.fill(px - 10, py - 10, px + TW + 10, py + (colorOpen ? 160 : 60), 0xDD1B1B2F);
        context.drawTextWithShadow(this.textRenderer, "Efektler", px, py, 0xFFFFFFFF);

        boolean over = inToggle(mouseX, mouseY);
        panelHover += ((over ? 1f : 0f) - panelHover) * 0.2f;

        int grow = (int) (3 * panelHover);
        int glow = (int) (110 * panelHover);
        if (glow > 0) {
            context.fill(toggleX() - grow - 3, toggleY() - grow - 3,
                    toggleX() + TW + grow + 3, toggleY() + TH + grow + 3,
                    (glow << 24) | 0x5599FF);
        }
        int color = mix(outlineOn ? 0x2E7D4F : 0x7D2E2E, 0x4F7CFF, panelHover * 0.5f);
        context.fill(toggleX() - grow, toggleY() - grow,
                toggleX() + TW + grow, toggleY() + TH + grow, color);
        String t = "Blok Cercevesi: " + (outlineOn ? "Acik" : "Kapali");
        context.drawCenteredTextWithShadow(this.textRenderer, t,
                toggleX() + TW / 2, toggleY() + 8, 0xFFFFFFFF);

        context.drawTextWithShadow(this.textRenderer,
                "Sag tik: renk ayari", px, py + 52, 0xFFAAAAAA);

        if (colorOpen) {
            String[] n = {"Kirmizi", "Yesil", "Mavi"};
            int[] v = {outlineR, outlineG, outlineB};
            int[] c = {0xFFFF5555, 0xFF55FF55, 0xFF5577FF};
            for (int i = 0; i < 3; i++) {
                int sy = sliderY(i);
                context.drawTextWithShadow(this.textRenderer, n[i], px, sy - 10, 0xFFFFFFFF);
                context.fill(px, sy, px + TW, sy + 8, 0xFF333344);
                context.fill(px, sy, px + (int) (TW * v[i] / 255f), sy + 8, c[i]);
            }
            int preview = 0xFF000000 | (outlineR << 16) | (outlineG << 8) | outlineB;
            context.fill(px + TW - 30, py + 142, px + TW, py + 156, preview);
        }
    }
}
