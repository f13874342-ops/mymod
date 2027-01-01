package com.example.mymod;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

public class MyMenuScreen extends Screen {
    private static final String[] NAMES = {"Mods", "Ayarlar", "Profil", "Harita", "Efektler", "Hakkinda"};
    private final float[] hover = new float[NAMES.length];
    private float open = 0f;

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
            circle(context, bx, by, r, mix(0x2B2D4F, 0x4F7CFF, hover[i]));

            if (open > 0.85f) {
                context.drawCenteredTextWithShadow(this.textRenderer, NAMES[i],
                        bx, by + r + 9, 0xFFFFFFFF);
            }
        }

        context.drawCenteredTextWithShadow(this.textRenderer, label,
                cx, cy - 4, 0xFFFFFFFF);
        super.render(context, mouseX, mouseY, delta);
    }
}
