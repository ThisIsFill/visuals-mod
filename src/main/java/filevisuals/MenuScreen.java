package filevisuals;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import net.minecraft.util.Util;

public class MenuScreen extends Screen {
    private static final String[] TABS = {"Movement", "Visuals", "Configs", "Friends", "WayPoints"};
    private static final int W = 400, H = 250, SIDE = 110, TAB_H = 20, TABS_TOP = 70;
    private static final long DOT_MS = 2000, GROW_MS = 350;
    private static int selected = 0;

    private long openedAt = -1;

    public MenuScreen() {
        super(Text.literal("FileVisuals"));
    }

    // Убираем стандартное размытие и затемнение
    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    private long elapsed() {
        return openedAt < 0 ? 0 : Util.getMeasuringTimeMs() - openedAt;
    }

    // Размер меню уменьшается, если окно игры маленькое
    private float fit() {
        return Math.min(1f, Math.min((width - 10f) / W, (height - 10f) / H));
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        if (openedAt < 0) openedAt = Util.getMeasuringTimeMs();
        long time = elapsed();

        // 1) маленькая точка в центре 2 секунды
        if (time < DOT_MS) {
            int cx = width / 2, cy = height / 2;
            context.fill(cx - 1, cy - 1, cx + 1, cy + 1, 0xFF000000);
            return;
        }

        // 2) меню плавно вырастает из точки
        float t = Math.min(1f, (time - DOT_MS) / (float) GROW_MS);
        float ease = 1f - (1f - t) * (1f - t) * (1f - t);
        float scale = Math.max(0.01f, ease) * fit();

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(width / 2f, height / 2f);
        context.getMatrices().scale(scale, scale);
        context.getMatrices().translate(-W / 2f, -H / 2f);

        context.fill(0, 0, W, H, 0xFF2C2C31);                  // рамка
        context.fill(1, 1, SIDE, H - 1, 0xFF111114);           // левая панель
        context.fill(SIDE, 1, W - 1, H - 1, 0xFF0B0B0D);       // пустая чёрная часть

        context.drawText(textRenderer, "FileVisuals", 12, 12, 0xFFFFFFFF, false);

        for (int i = 0; i < TABS.length; i++) {
            int y = TABS_TOP + i * (TAB_H + 3);
            if (i == selected) context.fill(6, y, SIDE - 6, y + TAB_H, 0xFF232328);
            context.drawText(textRenderer, TABS[i], 14, y + 6,
                    i == selected ? 0xFFFFFFFF : 0xFFA6A6AD, false);
        }

        // Ник аккаунта, под которым запущена игра
        String nick = client.getSession().getUsername();
        context.fill(6, H - 34, SIDE - 6, H - 33, 0xFF2C2C31);
        context.drawText(textRenderer, textRenderer.trimToWidth(nick, SIDE - 20), 12, H - 26, 0xFFFFFFFF, false);
        context.drawText(textRenderer, "ваш ник", 12, H - 15, 0xFF77777F, false);

        context.getMatrices().popMatrix();
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (click.button() == 0 && elapsed() >= DOT_MS + GROW_MS) {
            double x = (click.x() - width / 2.0) / fit() + W / 2.0;
            double y = (click.y() - height / 2.0) / fit() + H / 2.0;
            for (int i = 0; i < TABS.length; i++) {
                int top = TABS_TOP + i * (TAB_H + 3);
                if (x >= 6 && x < SIDE - 6 && y >= top && y < top + TAB_H) {
                    selected = i;
                    return true;
                }
            }
        }
        return super.mouseClicked(click, doubled);
    }

    // Правый Shift закрывает меню (Esc тоже)
    @Override
    public boolean keyPressed(KeyInput input) {
        if (FileVisualsClient.openKey.matchesKey(input)) {
            close();
            return true;
        }
        return super.keyPressed(input);
    }
}
