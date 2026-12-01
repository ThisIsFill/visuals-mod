package filevisuals;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

public class HudEditScreen extends Screen {
    private int dragging = -1, offsetX, offsetY;

    public HudEditScreen() {
        super(Text.literal("HUD"));
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        Hud.drawPanels(context, true);
        UI.center(context, "Перетаскивай мини-меню мышкой. Esc: сохранить", width / 2, height / 2 - 30, UI.TEXT);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        for (int p = 0; p < Hud.PANELS; p++) {
            int[] size = Hud.size(p, true), at = Hud.shownAt(p, size, width, height);
            if (click.x() >= at[0] && click.x() < at[0] + size[0] && click.y() >= at[1] && click.y() < at[1] + size[1]) {
                dragging = p;
                offsetX = (int) click.x() - at[0];
                offsetY = (int) click.y() - at[1];
                return true;
            }
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseDragged(Click click, double dx, double dy) {
        if (dragging < 0) return super.mouseDragged(click, dx, dy);
        int[] size = Hud.size(dragging, true);
        int x = Math.max(0, Math.min(width - size[0], (int) click.x() - offsetX));
        int y = Math.max(0, Math.min(height - size[1], (int) click.y() - offsetY));
        Hud.setPos(dragging, x, y);
        return true;
    }

    @Override
    public boolean mouseReleased(Click click) {
        dragging = -1;
        Config.save();
        return super.mouseReleased(click);
    }

    @Override
    public void removed() {
        Config.save();
    }
}
