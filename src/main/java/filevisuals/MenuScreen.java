package filevisuals;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import net.minecraft.util.Util;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

public class MenuScreen extends Screen {
    private static final String[] TABS = {"Combat", "Movement", "Visuals", "Configs", "Friends", "WayPoints", "Team"};
    private static final int W = 400, H = 250, SIDE = 110, TAB_H = 18, TABS_TOP = 36;
    private static final int LEFT = SIDE + 12, RIGHT = W - 12;
    private static final long GROW_MS = 150;
    private static int selected = 0;

    private long openedAt = -1;
    private Module binding;   // для какой функции ждём клавишу
    private Module sliding;   // какой ползунок тянем

    public MenuScreen() {
        super(Text.literal("FileVisuals"));
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    private float fit() {
        return Math.min(1f, Math.min((width - 10f) / W, (height - 10f) / H));
    }

    private double localX(double x) {
        return (x - width / 2.0) / fit() + W / 2.0;
    }

    private double localY(double y) {
        return (y - height / 2.0) / fit() + H / 2.0;
    }

    private static boolean hasSlider(Module m) {
        return m == Module.TAPE_MOUSE || m == Module.ZOOM;
    }

    private static List<Module> modules() {
        List<Module> out = new ArrayList<>();
        for (Module m : Module.values()) if (m.tab == selected) out.add(m);
        return out;
    }

    private static int rowY(List<Module> list, int index) {
        int y = 14;
        for (int i = 0; i < index; i++) y += hasSlider(list.get(i)) ? 46 : 26;
        return y;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        if (openedAt < 0) openedAt = Util.getMeasuringTimeMs();
        float t = Math.min(1f, (Util.getMeasuringTimeMs() - openedAt) / (float) GROW_MS);
        float scale = Math.max(0.05f, 1f - (1f - t) * (1f - t)) * fit();

        context.getMatrices().pushMatrix();
        context.getMatrices().translate(width / 2f, height / 2f);
        context.getMatrices().scale(scale, scale);
        context.getMatrices().translate(-W / 2f, -H / 2f);

        context.fill(0, 0, W, H, 0xFF2C2C31);
        context.fill(1, 1, SIDE, H - 1, 0xFF111114);
        context.fill(SIDE, 1, W - 1, H - 1, 0xFF0B0B0D);
        context.drawText(textRenderer, "FileVisuals", 12, 12, 0xFFFFFFFF, false);

        for (int i = 0; i < TABS.length; i++) {
            int y = TABS_TOP + i * (TAB_H + 3);
            if (i == selected) context.fill(6, y, SIDE - 6, y + TAB_H, 0xFF232328);
            context.drawText(textRenderer, TABS[i], 14, y + 5, i == selected ? 0xFFFFFFFF : 0xFFA6A6AD, false);
        }

        String nick = client.getSession().getUsername();
        context.fill(6, H - 34, SIDE - 6, H - 33, 0xFF2C2C31);
        context.drawText(textRenderer, textRenderer.trimToWidth(nick, SIDE - 20), 12, H - 26, 0xFFFFFFFF, false);
        context.drawText(textRenderer, "ваш ник", 12, H - 15, 0xFF77777F, false);

        List<Module> list = modules();
        for (int i = 0; i < list.size(); i++) {
            Module m = list.get(i);
            int y = rowY(list, i);
            context.drawText(textRenderer, m.title, LEFT, y + 5, 0xFFFFFFFF, false);
            button(context, RIGHT - 100, y, 56, binding == m ? "..." : Keys.name(m.key()), 0xFF232328);
            button(context, RIGHT - 38, y, 38, m.enabled() ? "ВКЛ" : "ВЫКЛ", m.enabled() ? 0xFF2F7D46 : 0xFF45454B);
            if (hasSlider(m)) {
                boolean tape = m == Module.TAPE_MOUSE;
                float value = tape ? Config.get().tapeDelay : Config.get().zoomStrength;
                float max = tape ? 10f : 1f;
                String label = (tape ? "Задержка: " : "Сила: ") + String.format("%.1f", value) + (tape ? " сек" : "");
                context.drawText(textRenderer, label, LEFT, y + 22, 0xFFA6A6AD, false);
                int filled = (int) ((value - 0.1f) / (max - 0.1f) * (RIGHT - LEFT));
                context.fill(LEFT, y + 34, RIGHT, y + 37, 0xFF35353B);
                context.fill(LEFT, y + 34, LEFT + filled, y + 37, 0xFFFFFFFF);
            }
        }

        if (selected == 2) button(context, LEFT, H - 30, RIGHT - LEFT, "Переместить мини-меню HUD", 0xFF232328);
        if (selected == 3) {
            context.drawText(textRenderer, "Настройки сохраняются сами.", LEFT, 18, 0xFFA6A6AD, false);
            button(context, LEFT, 36, RIGHT - LEFT, "Сбросить все настройки", 0xFF5A2A2A);
        }
        if (selected >= 4) context.drawText(textRenderer, "Скоро", LEFT, 18, 0xFFA6A6AD, false);
        if (binding != null) {
            context.drawText(textRenderer, "Нажми клавишу. Del: убрать, Esc: отмена", LEFT, H - 46, 0xFFFFD966, false);
        }

        context.getMatrices().popMatrix();
    }

    private void button(DrawContext context, int x, int y, int w, String label, int color) {
        context.fill(x, y, x + w, y + 18, color);
        String text = textRenderer.trimToWidth(label, w - 4);
        context.drawText(textRenderer, text, x + (w - textRenderer.getWidth(text)) / 2, y + 5, 0xFFFFFFFF, false);
    }

    private static boolean inside(double x, double y, int left, int top, int w, int h) {
        return x >= left && x < left + w && y >= top && y < top + h;
    }

    private void slide(double x) {
        float part = (float) Math.clamp((x - LEFT) / (RIGHT - LEFT), 0.0, 1.0);
        boolean tape = sliding == Module.TAPE_MOUSE;
        float max = tape ? 10f : 1f;
        float value = Math.round((0.1f + part * (max - 0.1f)) * 10) / 10f;
        if (tape) Config.get().tapeDelay = value; else Config.get().zoomStrength = value;
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (click.button() != 0) return super.mouseClicked(click, doubled);
        double x = localX(click.x()), y = localY(click.y());

        for (int i = 0; i < TABS.length; i++) {
            if (inside(x, y, 6, TABS_TOP + i * (TAB_H + 3), SIDE - 12, TAB_H)) {
                selected = i;
                binding = null;
                return true;
            }
        }
        List<Module> list = modules();
        for (int i = 0; i < list.size(); i++) {
            Module m = list.get(i);
            int top = rowY(list, i);
            if (inside(x, y, RIGHT - 100, top, 56, 18)) { binding = m; return true; }
            if (inside(x, y, RIGHT - 38, top, 38, 18)) { m.toggle(); return true; }
            if (hasSlider(m) && inside(x, y, LEFT, top + 30, RIGHT - LEFT + 1, 11)) {
                sliding = m;
                slide(x);
                return true;
            }
        }
        if (selected == 2 && inside(x, y, LEFT, H - 30, RIGHT - LEFT, 18)) {
            client.setScreen(new HudEditScreen());
            return true;
        }
        if (selected == 3 && inside(x, y, LEFT, 36, RIGHT - LEFT, 18)) {
            Config.reset();
            Hud.notify("Настройки сброшены.");
            return true;
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseDragged(Click click, double dx, double dy) {
        if (sliding == null) return super.mouseDragged(click, dx, dy);
        slide(localX(click.x()));
        return true;
    }

    @Override
    public boolean mouseReleased(Click click) {
        if (sliding != null) {
            sliding = null;
            Config.save();
        }
        return super.mouseReleased(click);
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (binding != null) {
            int key = input.key();
            if (key == GLFW.GLFW_KEY_DELETE) binding.setKey(-1);
            else if (key != GLFW.GLFW_KEY_ESCAPE && key != GLFW.GLFW_KEY_UNKNOWN
                    && !FileVisualsClient.openKey.matchesKey(input)) binding.setKey(key);
            binding = null;
            return true;
        }
        if (FileVisualsClient.openKey.matchesKey(input)) {
            close();
            return true;
        }
        return super.keyPressed(input);
    }

    @Override
    public void removed() {
        Config.save();
    }
}
