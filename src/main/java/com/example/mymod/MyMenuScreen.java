package com.example.mymod;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

public class MyMenuScreen extends Screen {
    public MyMenuScreen() {
        super(Text.literal("Menu"));
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(this.textRenderer, "Menu",
                this.width / 2, this.height / 2, 0xFFFFFFFF);
    }
}
