package filevisuals;

import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import net.minecraft.util.Util;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

public class MenuScreen extends Screen {
    private static final String[] TABS = {"Combat", "Movement", "Visuals", "Configs", "Friends", "WayPoints", "Team", "Shaders", "Models", "Animations", "Music"};
    private static final int W = 480, H = 330, SIDE = 118;
    private static final int LEFT = SIDE + 10, RIGHT = W - 10, TOP = 36, HALF = (RIGHT - LEFT - 8) / 2;
    private static final long GROW_MS = 150;
    private static int selected = 0;

    // Всё нажимаемое запоминается во время отрисовки
    private record Hit(int x, int y, int w, int h, Runnable action, Consumer<Double> drag) {
    }

    private final List<Hit> hits = new ArrayList<>();
    private long openedAt = -1;
    private IntConsumer binding;            // ждём клавишу для бинда
    private Consumer<Double> dragging;      // тянем ползунок
    private String focus = "";              // активное поле ввода
    private Consumer<String> focusSet;
    private String focusValue = "";
    private int focusMax;
    private String friendInput = "";
    private String pointName = "", pointX = "", pointY = "", pointZ = "";
    private static int visualsPage = 0, combatPage = 0;
    private static boolean ftTimes = false;
    private static String musicTarget = "";
    private String playlistName = "", musicLink = "";   // страница Visuals запоминается
    private static final String[] COMBAT_PAGES = {"Функции", "Smooth PvP", "Zone"};
    private static final String[] PAGES = {"Функции", "HUD", "FT Helper", "Trajectory", "Atmospheric Floor", "Custom Sky", "Эффекты и экран", "Boost FPS"};
    private String configName = "", configSelected = "", armed = "";   // armed: ждём второе нажатие
    private long armedAt;
    private boolean creating = false;     // открыто окно "Создать группу"
    private int page = 0;
    private int onlinePage = 0;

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

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        if (openedAt < 0) openedAt = Util.getMeasuringTimeMs();
        float t = Math.min(1f, (Util.getMeasuringTimeMs() - openedAt) / (float) GROW_MS);
        float scale = (0.9f + 0.1f * t) * fit();
        hits.clear();

        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(width / 2f, height / 2f);
        ctx.getMatrices().scale(scale, scale);
        ctx.getMatrices().translate(-W / 2f, -H / 2f);

        UI.panel(ctx, 0, 0, W, H, 11, UI.BG);
        UI.round(ctx, 1, 1, SIDE, H - 2, 10, UI.SIDE);
        ctx.fill(SIDE, 1, SIDE + 1, H - 1, UI.LINE);

        UI.logo(ctx, 9, 11);
        UI.text(ctx, "FileVisuals", 32, 9, UI.TEXT);
        UI.text(ctx, "версия " + FileVisualsClient.version(), 32, 21, UI.GRAY);
        UI.text(ctx, "Разделы", 12, 38, UI.GRAY);
        for (int i = 0; i < TABS.length; i++) {
            int index = i;
            // Configs и дальше идут во второй группе
            int y = i < 3 ? 52 + i * 21 : 133 + (i - 3) * 19;
            if (i == selected) UI.round(ctx, 7, y, SIDE - 14, 19, 6, UI.ITEM);
            UI.icon(ctx, iconOf(i), 14, y + 5, i == selected ? UI.TEXT : UI.GRAY);
            UI.text(ctx, TABS[i], 29, y + 5, i == selected ? UI.TEXT : 0xFFB0B0B8);
            click(7, y, SIDE - 14, 19, () -> {
                selected = index;
                page = 0;
                binding = null;
                focus = "";
                creating = false;
            });
        }
        UI.text(ctx, "Настройки", 12, 121, UI.GRAY);

        // ник снизу слева
        ctx.fill(8, H - 36, SIDE - 8, H - 35, UI.LINE);
        UI.round(ctx, 10, H - 28, 20, 20, 10, UI.ITEM);
        UI.icon(ctx, 4, 16, H - 22, UI.TEXT);
        UI.text(ctx, UI.trim(client.getSession().getUsername(), SIDE - 44), 36, H - 27, UI.TEXT);
        UI.text(ctx, "ваш ник", 36, H - 16, UI.GRAY);

        // верхняя строка
        UI.panel(ctx, LEFT, 8, RIGHT - LEFT, 21, 7, UI.CARD);
        UI.icon(ctx, iconOf(selected), LEFT + 9, 14, UI.GRAY);
        UI.text(ctx, TABS[selected], LEFT + 24, 14, UI.TEXT);

        switch (selected) {
            case 0 -> {
                int next = (combatPage + 1) % COMBAT_PAGES.length;
                button(ctx, RIGHT - 124, 11, 120, COMBAT_PAGES[next] + " >", () -> {
                    combatPage = next;
                    focus = "";
                });
                switch (combatPage) {
                    case 1 -> smoothPvp(ctx);
                    case 2 -> zonePage(ctx);
                    default -> moduleCards(ctx);
                }
            }
            case 2 -> {
                int next = (visualsPage + 1) % PAGES.length;
                button(ctx, RIGHT - 124, 11, 120, PAGES[next] + " >", () -> {
                    visualsPage = next;
                    focus = "";
                });
                switch (visualsPage) {
                    case 1 -> hudPage(ctx);
                    case 2 -> ftHelper(ctx);
                    case 3 -> trajectoryPage(ctx);
                    case 4 -> atmosphericFloor(ctx);
                    case 5 -> customSky(ctx);
                    case 6 -> extras(ctx);
                    case 7 -> boostOptions(ctx);
                    default -> moduleCards(ctx);
                }
            }
            case 1 -> {
                moduleCards(ctx);
                commands(ctx);
            }
            case 3 -> configs(ctx);
            case 4 -> friends(ctx);
            case 5 -> waypoints(ctx);
            case 6 -> team(ctx);
            case 7 -> shaders(ctx);
            case 8 -> models(ctx);
            case 10 -> music(ctx);
            default -> animations(ctx);
        }

        if (binding != null) {
            UI.round(ctx, LEFT, H - 22, RIGHT - LEFT, 16, 6, 0xFF4A4020);
            UI.center(ctx, "Нажми клавишу.  Del: убрать,  Esc: отмена", (LEFT + RIGHT) / 2, H - 18, 0xFFFFE08A);
        }
        ctx.getMatrices().popMatrix();
    }

    private static int iconOf(int tab) {
        return tab == 7 ? 9 : tab == 8 ? 10 : tab == 9 ? 11 : tab == 10 ? 5 : tab;
    }

    // ---------- элементы ----------

    private void click(int x, int y, int w, int h, Runnable action) {
        hits.add(new Hit(x, y, w, h, action, null));
    }

    private void button(DrawContext ctx, int x, int y, int w, String label, Runnable action) {
        UI.round(ctx, x, y, w, 15, 5, UI.ITEM);
        UI.center(ctx, UI.trim(label, w - 6), x + w / 2, y + 3, UI.TEXT);
        click(x, y, w, 15, action);
    }

    private void toggle(DrawContext ctx, int x, int y, boolean on, Runnable action) {
        UI.round(ctx, x, y, 22, 12, 6, on ? UI.ACCENT : 0xFF3A3A41);
        UI.round(ctx, x + (on ? 12 : 2), y + 2, 8, 8, 4, on ? 0xFF202024 : 0xFFB0B0B8);
        click(x - 3, y - 3, 28, 18, action);
    }

    private void slider(DrawContext ctx, int x, int y, int w, String label, float value, float min, float max, Consumer<Float> set) {
        UI.text(ctx, label, x, y, UI.GRAY);
        // большие диапазоны показываем целыми числами
        boolean whole = min >= 1;
        String shown = whole ? String.valueOf(Math.round(value)) : String.format("%.1f", value);
        UI.text(ctx, shown, x + w - UI.width(shown), y, UI.TEXT);
        UI.round(ctx, x, y + 13, w, 3, 1, 0xFF3A3A41);
        int filled = (int) ((value - min) / (max - min) * w);
        UI.round(ctx, x, y + 13, Math.max(3, filled), 3, 1, UI.ACCENT);
        UI.round(ctx, x + Math.max(0, filled - 3), y + 11, 7, 7, 3, 0xFFFFFFFF);
        hits.add(new Hit(x - 3, y + 8, w + 6, 12, null, mx -> {
            float part = (float) Math.clamp((mx - x) / w, 0.0, 1.0);
            float next = min + part * (max - min);
            set.accept(whole ? Math.round(next) : Math.round(next * 10) / 10f);
        }));
    }

    private void field(DrawContext ctx, String id, int x, int y, int w, String value, String hint, boolean secret,
                       int max, Consumer<String> set) {
        boolean active = focus.equals(id);
        UI.panel(ctx, x, y, w, 16, 5, active ? UI.ITEM : 0xFF161619);
        String shown = secret ? "•".repeat(value.length()) : value;
        while (UI.width(shown) > w - 14) shown = shown.substring(1);
        if (shown.isEmpty() && !active) UI.text(ctx, UI.trim(hint, w - 10), x + 6, y + 4, UI.GRAY);
        else UI.text(ctx, shown + (active ? "_" : ""), x + 6, y + 4, UI.TEXT);
        if (active) {
            focusValue = value;
            focusSet = set;
            focusMax = max;
        }
        click(x, y, w, 16, () -> {
            focus = id;
            focusValue = value;
            focusSet = set;
            focusMax = max;
        });
    }

    // ---------- вкладки ----------

    private static int cardHeight(Module m) {
        return switch (m) {
            case TAPE_MOUSE, ZOOM -> 62;
            case HUD -> 58;
            case CROSSHAIR -> 80;
            case STREAMER -> 96;
            default -> 39;
        };
    }

    private void moduleCards(DrawContext ctx) {
        int[] columns = {TOP, TOP};
        Config c = Config.get();
        for (Module m : Module.values()) {
            if (m.tab != selected) continue;
            // во вкладке Movement справа стоят команды
            int col = selected == 1 || columns[0] <= columns[1] ? 0 : 1;
            int x = LEFT + col * (HALF + 8), y = columns[col], h = cardHeight(m);
            columns[col] += h + 5;

            UI.panel(ctx, x, y, HALF, h, 7, UI.CARD);
            UI.text(ctx, m.title, x + 8, y + 7, UI.TEXT);
            toggle(ctx, x + HALF - 29, y + 5, m.enabled(), m::toggle);
            UI.text(ctx, m == Module.ZOOM ? "Держать" : "Бинд", x + 8, y + 23, UI.GRAY);
            button(ctx, x + HALF - 57, y + 20, 50, Keys.name(m.key()), () -> binding = m::setKey);

            int inner = HALF - 16, sy = y + 39;
            switch (m) {
                case TAPE_MOUSE -> slider(ctx, x + 8, sy, inner, "Задержка, сек", c.tapeDelay, 0.1f, 10f, v -> c.tapeDelay = v);
                case ZOOM -> slider(ctx, x + 8, sy, inner, "Сила", c.zoomStrength, 0.1f, 1f, v -> c.zoomStrength = v);
                case HUD -> button(ctx, x + 8, sy, inner, "Переместить мини-меню", () -> client.setScreen(new HudEditScreen()));
                case CROSSHAIR -> {
                    button(ctx, x + 8, sy, inner / 2 - 2, Crosshair.STYLES[Math.floorMod(c.crossStyle, 3)],
                            () -> c.crossStyle = (c.crossStyle + 1) % Crosshair.STYLES.length);
                    button(ctx, x + 10 + inner / 2, sy, inner / 2 - 2, Crosshair.COLOR_NAMES[Math.floorMod(c.crossColor, 6)],
                            () -> c.crossColor = (c.crossColor + 1) % Crosshair.COLOR_NAMES.length);
                    slider(ctx, x + 8, sy + 19, inner, "Size", c.crossSize, 1f, 10f, v -> c.crossSize = v);
                }
                case STREAMER -> {
                    UI.text(ctx, "Скрывать ник", x + 8, sy + 2, UI.GRAY);
                    toggle(ctx, x + HALF - 29, sy, c.hideNick, () -> c.hideNick = !c.hideNick);
                    field(ctx, "fake", x + 8, sy + 16, inner, c.fakeNick, "Ник вместо твоего", false, 16, v -> c.fakeNick = v);
                    UI.text(ctx, "Скрывать пароль", x + 8, sy + 40, UI.GRAY);
                    toggle(ctx, x + HALF - 29, sy + 38, c.hidePassword, () -> c.hidePassword = !c.hidePassword);
                }
                default -> {
                }
            }
        }
    }

    private void smoothPvp(DrawContext ctx) {
        Config c = Config.get();
        int top = TOP, middle = LEFT + HALF + 4;
        UI.panel(ctx, LEFT, top, RIGHT - LEFT, 200, 7, UI.CARD);
        UI.text(ctx, "Smooth PvP", LEFT + 10, top + 10, UI.TEXT);
        UI.text(ctx, "Бинд", RIGHT - 140, top + 10, UI.GRAY);
        button(ctx, RIGHT - 108, top + 8, 60, Keys.name(Module.SMOOTH_PVP.key()),
                () -> binding = Module.SMOOTH_PVP::setKey);
        toggle(ctx, RIGHT - 32, top + 9, Module.SMOOTH_PVP.enabled(), Module.SMOOTH_PVP::toggle);

        UI.text(ctx, "Плавная камера", LEFT + 10, top + 32, UI.TEXT);
        pvpRow(ctx, LEFT, top + 47, "Без тряски", c.pvpCamera, () -> camera(() -> c.pvpCamera = !c.pvpCamera));
        pvpRow(ctx, LEFT, top + 65, "Ровный FOV", c.pvpFov, () -> camera(() -> c.pvpFov = !c.pvpFov));
        pvpRow(ctx, LEFT, top + 83, "Без искажений", c.pvpNoDistortion,
                () -> camera(() -> c.pvpNoDistortion = !c.pvpNoDistortion));

        UI.text(ctx, "Бой", middle + 6, top + 32, UI.TEXT);
        pvpRow(ctx, middle, top + 47, "Отметка удара", c.pvpHitMarker, () -> c.pvpHitMarker = !c.pvpHitMarker);
        pvpRow(ctx, middle, top + 65, "Мало здоровья", c.pvpLowHealth, () -> c.pvpLowHealth = !c.pvpLowHealth);
        pvpRow(ctx, middle, top + 83, "Оружие краснеет", c.pvpHitWeapon, () -> c.pvpHitWeapon = !c.pvpHitWeapon);
        UI.text(ctx, "Цвет оружия (HEX)", middle + 10, top + 105, UI.GRAY);
        field(ctx, "hitcolor", middle + HALF - 76, top + 101, 66, c.hitColor, "FF3030", false, 6,
                v -> c.hitColor = Config.hex(v, "FF3030"));
        UI.round(ctx, middle + HALF - 92, top + 103, 12, 12, 3, Config.rgb(c.hitColor));

        UI.text(ctx, "При ударе по игроку или мобу слот с оружием в хотбаре", LEFT + 10, top + 130, UI.GRAY);
        UI.text(ctx, "подсвечивается выбранным цветом.", LEFT + 10, top + 142, UI.GRAY);
        UI.text(ctx, "Мини-меню на экране теперь в Visuals, страница HUD.", LEFT + 10, top + 164, UI.GRAY);
        UI.text(ctx, "Для FPS есть Visuals, страница Boost FPS.", LEFT + 10, top + 178, UI.GRAY);
    }

    private void zonePage(DrawContext ctx) {
        Config c = Config.get();
        moduleHeader(ctx, Module.ZONE);
        int inner = RIGHT - LEFT - 20, y = TOP + 40;
        UI.panel(ctx, LEFT, y - 5, RIGHT - LEFT, 190, 7, UI.CARD);
        UI.text(ctx, "Фигура", LEFT + 10, y + 3, UI.GRAY);
        button(ctx, RIGHT - 130, y, 120, Zone.SHAPES[Math.floorMod(c.zoneShape, 2)] + " >",
                () -> c.zoneShape = (c.zoneShape + 1) % 2);
        UI.text(ctx, "Вид", LEFT + 10, y + 26, UI.GRAY);
        button(ctx, RIGHT - 130, y + 23, 120, Zone.STYLES[Math.floorMod(c.zoneStyle, 2)] + " >",
                () -> c.zoneStyle = (c.zoneStyle + 1) % 2);
        slider(ctx, LEFT + 10, y + 50, inner, "Радиус, блоков", c.zoneRadius, 1, 30, v -> c.zoneRadius = v);
        UI.text(ctx, "Цвет, когда пусто (HEX)", LEFT + 10, y + 82, UI.GRAY);
        UI.round(ctx, RIGHT - 106, y + 82, 12, 12, 3, Config.rgb(c.zoneIdle));
        field(ctx, "zoneidle", RIGHT - 86, y + 78, 76, c.zoneIdle, "FFFFFF", false, 6,
                v -> c.zoneIdle = Config.hex(v, "FFFFFF"));
        UI.text(ctx, "Цвет, когда внутри игрок (HEX)", LEFT + 10, y + 106, UI.GRAY);
        UI.round(ctx, RIGHT - 106, y + 106, 12, 12, 3, Config.rgb(c.zoneAlert));
        field(ctx, "zonealert", RIGHT - 86, y + 102, 76, c.zoneAlert, "FF3030", false, 6,
                v -> c.zoneAlert = Config.hex(v, "FF3030"));
        UI.text(ctx, "Заливка: фигура закрашена. 9 линий: кольца с промежутками.", LEFT + 10, y + 134, UI.GRAY);
        UI.text(ctx, "Меняет цвет, когда внутри игрок, которого видно.", LEFT + 10, y + 148, UI.GRAY);
        UI.text(ctx, "Мод только рисует фигуру на земле, ничего не делает за тебя.", LEFT + 10, y + 162, UI.GRAY);
    }

    private void hudPage(DrawContext ctx) {
        Config c = Config.get();
        moduleHeader(ctx, Module.HUD);
        UI.panel(ctx, LEFT, TOP + 35, RIGHT - LEFT, 168, 7, UI.CARD);
        UI.text(ctx, "Мини-меню на экране", LEFT + 10, TOP + 43, UI.TEXT);
        int middle = LEFT + HALF + 4;
        pvpRow(ctx, LEFT, TOP + 62, "Прочность брони", c.pvpArmor, () -> c.pvpArmor = !c.pvpArmor);
        pvpRow(ctx, LEFT, TOP + 82, "Тотемы, яблоки", c.pvpItems, () -> c.pvpItems = !c.pvpItems);
        pvpRow(ctx, LEFT, TOP + 102, "Таймеры эффектов", c.pvpEffects, () -> c.pvpEffects = !c.pvpEffects);
        pvpRow(ctx, LEFT, TOP + 122, "Клавиши и CPS", c.pvpKeys, () -> c.pvpKeys = !c.pvpKeys);
        pvpRow(ctx, middle, TOP + 62, "Музыка", c.hudMusic, () -> c.hudMusic = !c.hudMusic);
        pvpRow(ctx, middle, TOP + 82, "Эффекты цели", c.hudTargetEffects, () -> c.hudTargetEffects = !c.hudTargetEffects);
        pvpRow(ctx, middle, TOP + 102, "Дистанция ударов по мне", c.hudHits, () -> c.hudHits = !c.hudHits);
        button(ctx, LEFT + 10, TOP + 150, RIGHT - LEFT - 20, "Переместить мини-меню",
                () -> client.setScreen(new HudEditScreen()));
        UI.text(ctx, "Эффекты цели: на ком, кого ты бил последним (если виден).", LEFT + 10, TOP + 176, UI.GRAY);
        UI.text(ctx, "Дистанция ударов: красная, если больше 3.3 блока.", LEFT + 10, TOP + 190, UI.GRAY);
    }

    private void pvpRow(DrawContext ctx, int x, int y, String label, boolean on, Runnable action) {
        UI.text(ctx, label, x + 10, y + 2, UI.GRAY);
        toggle(ctx, x + HALF - 32, y, on, action);
    }

    private void camera(Runnable change) {
        change.run();
        SmoothPvp.reapply();
    }

    private void moduleHeader(DrawContext ctx, Module m) {
        UI.panel(ctx, LEFT, TOP, RIGHT - LEFT, 30, 7, UI.CARD);
        UI.text(ctx, m.title, LEFT + 10, TOP + 10, UI.TEXT);
        UI.text(ctx, "Бинд", RIGHT - 140, TOP + 10, UI.GRAY);
        button(ctx, RIGHT - 108, TOP + 8, 60, Keys.name(m.key()), () -> binding = m::setKey);
        toggle(ctx, RIGHT - 32, TOP + 9, m.enabled(), m::toggle);
    }

    private void ftHelper(DrawContext ctx) {
        Config c = Config.get();
        moduleHeader(ctx, Module.FT_HELPER);
        button(ctx, LEFT + 84, TOP + 7, 100, ftTimes ? "Время >" : "Радиусы >", () -> ftTimes = !ftTimes);
        if (ftTimes) {
            UI.text(ctx, "Таймер после броска", LEFT + 4, TOP + 40, UI.TEXT);
            toggle(ctx, RIGHT - 32, TOP + 38, c.ftTimer, () -> c.ftTimer = !c.ftTimer);
            for (int i = 0; i < FtHelper.NAMES.length; i++) {
                int item = i, x = LEFT + i % 2 * (HALF + 8), y = TOP + 60 + i / 2 * 48;
                UI.panel(ctx, x, y, HALF, 44, 7, UI.CARD);
                slider(ctx, x + 8, y + 6, HALF - 16, FtHelper.NAMES[i] + ", сек", c.ftDuration[i], 1, 120,
                        v -> c.ftDuration[item] = v);
            }
            UI.text(ctx, "Сколько живёт трапка или пласт на твоём сервере: выставь сам.", LEFT + 4, TOP + 210, UI.GRAY);
            UI.text(ctx, "Мод не знает точное время: оно считается от твоего броска.", LEFT + 4, TOP + 224, UI.GRAY);
            return;
        }
        for (int i = 0; i < FtHelper.NAMES.length; i++) {
            int item = i, x = LEFT + i % 2 * (HALF + 8), y = TOP + 35 + i / 2 * 72;
            UI.panel(ctx, x, y, HALF, 68, 7, UI.CARD);
            UI.text(ctx, FtHelper.NAMES[i], x + 8, y + 7, UI.TEXT);
            button(ctx, x + 8, y + 23, HALF - 16, c.ftLanding[i] ? "Центр: где упадёт" : "Центр: вокруг меня", () -> {
                c.ftLanding[item] = !c.ftLanding[item];
                Config.save();
            });
            slider(ctx, x + 8, y + 45, HALF - 16, "Радиус, блоков", c.ftRadius[i], 1, 30, v -> c.ftRadius[item] = v);
        }
        UI.text(ctx, "Радиусы примерные: выставь как на своём сервере.", LEFT + 4, TOP + 257, 0xFFFFE08A);
        UI.text(ctx, "Белый: пусто. Красный: внутри игрок, которого видно.", LEFT + 4, TOP + 271, UI.GRAY);
    }

    private void trajectoryPage(DrawContext ctx) {
        Config c = Config.get();
        moduleHeader(ctx, Module.TRAJECTORY);
        UI.panel(ctx, LEFT, TOP + 35, RIGHT - LEFT, 120, 7, UI.CARD);
        for (int i = 0; i < Trajectory.NAMES.length; i++) {
            int item = i, y = TOP + 43 + i * 22;
            UI.text(ctx, Trajectory.NAMES[i], LEFT + 10, y + 2, UI.TEXT);
            toggle(ctx, RIGHT - 32, y, c.trajectory[i], () -> {
                c.trajectory[item] = !c.trajectory[item];
                Config.save();
            });
        }
        int y = TOP + 160;
        UI.panel(ctx, LEFT, y, RIGHT - LEFT, 122, 7, UI.CARD);
        UI.text(ctx, "Цвет линии (HEX)", LEFT + 10, y + 10, UI.GRAY);
        UI.round(ctx, RIGHT - 106, y + 9, 12, 12, 3, Config.rgb(c.trajColor));
        field(ctx, "trajcolor", RIGHT - 86, y + 6, 76, c.trajColor, "FFFFFF", false, 6,
                v -> c.trajColor = Config.hex(v, "FFFFFF"));
        slider(ctx, LEFT + 10, y + 30, RIGHT - LEFT - 20, "Толщина", c.trajThick, 1, 3, v -> c.trajThick = Math.round(v));
        pvpRow(ctx, LEFT, y + 58, "Метка места падения", c.trajMarker, () -> c.trajMarker = !c.trajMarker);
        pvpRow(ctx, LEFT, y + 76, "Время полёта", c.trajTime, () -> c.trajTime = !c.trajTime);
        pvpRow(ctx, LEFT, y + 94, "Видеть мобов и игроков", c.trajEntities, () -> c.trajEntities = !c.trajEntities);
    }

    private void music(DrawContext ctx) {
        Config c = Config.get();
        int inner = HALF - 4, x2 = LEFT + HALF + 8;
        String now = Music.isPlaying() ? Music.now() : "Ничего не играет";
        UI.text(ctx, UI.trim(now, inner), LEFT, TOP + 2, UI.TEXT);
        if (Music.isPlaying()) {
            UI.text(ctx, (Music.isPaused() ? "Пауза  " : "") + Music.time(Music.elapsed())
                    + (Music.length() > 0 ? " / " + Music.time(Music.length()) : ""), LEFT, TOP + 14, UI.GRAY);
        }
        int bw = (inner - 9) / 4;
        button(ctx, LEFT, TOP + 28, bw, "<<", () -> Music.next(-1));
        button(ctx, LEFT + bw + 3, TOP + 28, bw, Music.isPaused() ? "Играть" : "Пауза", () -> {
            if (Music.isPlaying()) Music.pause();
            else Music.next(1);
        });
        button(ctx, LEFT + 2 * (bw + 3), TOP + 28, bw, ">>", () -> Music.next(1));
        button(ctx, LEFT + 3 * (bw + 3), TOP + 28, bw, "Стоп", Music::stop);
        slider(ctx, LEFT, TOP + 50, inner, "Громкость", c.musicVolume, 0f, 1f, v -> c.musicVolume = v);
        pvpRow(ctx, LEFT - 10, TOP + 74, "Вперемешку", c.musicShuffle, () -> c.musicShuffle = !c.musicShuffle);
        pvpRow(ctx, LEFT - 10, TOP + 92, "Повтор", c.musicRepeat, () -> c.musicRepeat = !c.musicRepeat);

        List<String> names = new ArrayList<>(Music.playlists().keySet());
        if (!names.contains(c.musicPlaylist)) c.musicPlaylist = "";
        if (!names.contains(musicTarget)) musicTarget = names.isEmpty() ? "" : names.get(0);
        button(ctx, LEFT, TOP + 112, inner, "Играть: " + (c.musicPlaylist.isEmpty() ? "все треки" : c.musicPlaylist), () -> {
            int at = names.indexOf(c.musicPlaylist);
            c.musicPlaylist = at + 1 >= names.size() ? "" : names.get(at + 1);
            page = 0;
        });
        button(ctx, LEFT, TOP + 131, inner, "Добавлять в: " + (musicTarget.isEmpty() ? "нет плейлиста" : musicTarget), () -> {
            if (!names.isEmpty()) musicTarget = names.get((names.indexOf(musicTarget) + 1) % names.size());
        });
        field(ctx, "plname", LEFT, TOP + 151, inner - 62, playlistName, "Новый плейлист", false, 24, v -> playlistName = v);
        button(ctx, LEFT + inner - 58, TOP + 151, 58, "Создать", () -> {
            if (Music.createPlaylist(playlistName.trim())) {
                musicTarget = playlistName.trim();
                playlistName = "";
            }
        });
        if (!c.musicPlaylist.isEmpty()) {
            confirmButton(ctx, LEFT, TOP + 170, inner, "pl:" + c.musicPlaylist, "Удалить плейлист", () -> {
                Music.deletePlaylist(c.musicPlaylist);
                c.musicPlaylist = "";
            });
        }
        field(ctx, "musiclink", LEFT, TOP + 196, inner, musicLink, "Ссылка на .mp3 / .wav / .ogg", false, 300, v -> musicLink = v);
        button(ctx, LEFT, TOP + 215, inner / 2 - 2, "Скачать", () -> {
            Music.download(musicLink.trim());
            musicLink = "";
        });
        button(ctx, LEFT + inner / 2 + 2, TOP + 215, inner / 2 - 2, "Вставить", () -> musicLink = client.keyboard.getClipboard());
        int ty = TOP + 237;
        for (String part : wrap(Music.status.isEmpty() ? "Свою музыку кидай в папку или скачивай по ссылке." : Music.status, inner)) {
            if (ty < TOP + 262) UI.text(ctx, part, LEFT, ty, UI.GRAY);
            ty += 11;
        }
        button(ctx, LEFT, TOP + 266, inner / 2 - 2, "Открыть папку", Music::openFolder);
        button(ctx, LEFT + inner / 2 + 2, TOP + 266, inner / 2 - 2, "Обновить", Music::refresh);

        // справа список треков
        List<java.nio.file.Path> list = Music.queue();
        int per = 11, top = TOP;
        int start = pages(ctx, list.size(), per, H - 24);
        if (list.isEmpty()) UI.text(ctx, "Треков нет. Положи файлы в папку.", x2, top + 4, UI.GRAY);
        for (int i = start; i < Math.min(list.size(), start + per); i++) {
            java.nio.file.Path track = list.get(i);
            int y = top + (i - start) * 23;
            boolean playing = Music.isPlaying() && Music.title(track).equals(Music.now());
            UI.panel(ctx, x2, y, HALF, 21, 6, playing ? UI.ITEM : UI.CARD);
            UI.text(ctx, UI.trim(Music.title(track), HALF - 34), x2 + 8, y + 6, playing ? UI.ACCENT : UI.TEXT);
            click(x2, y, HALF, 21, () -> Music.play(track));
            boolean inList = !c.musicPlaylist.isEmpty();
            if (inList || !musicTarget.isEmpty()) {
                button(ctx, x2 + HALF - 24, y + 3, 20, inList ? "-" : "+", () -> {
                    if (inList) Music.removeFromPlaylist(c.musicPlaylist, track.getFileName().toString());
                    else Music.addToPlaylist(musicTarget, track);
                });
            }
        }
    }

    public static void openMusic() {
        selected = 10;
        net.minecraft.client.MinecraftClient.getInstance().setScreen(new MenuScreen());
    }

    // опасная кнопка: первое нажатие спрашивает, второе в течение 3 секунд выполняет
    private void confirmButton(DrawContext ctx, int x, int y, int w, String id, String label, Runnable action) {
        boolean waiting = armed.equals(id) && Util.getMeasuringTimeMs() - armedAt < 3000;
        button(ctx, x, y, w, waiting ? "Нажми ещё раз" : label, () -> {
            if (waiting) {
                armed = "";
                action.run();
            } else {
                armed = id;
                armedAt = Util.getMeasuringTimeMs();
            }
        });
    }

    private void configs(DrawContext ctx) {
        field(ctx, "cfgname", LEFT, TOP, RIGHT - LEFT - 84, configName, "Название конфига", false,
                ConfigStore.MAX_NAME, v -> configName = v);
        button(ctx, RIGHT - 78, TOP, 78, "Сохранить", () -> {
            boolean existed = ConfigStore.find(ConfigStore.clean(configName)) != null;
            if (ConfigStore.clean(configName).isEmpty()) {
                Hud.notify("Впиши название конфига.");
                return;
            }
            // чтобы случайно не затереть старый конфиг
            if (existed) {
                configSelected = ConfigStore.clean(configName);
                Hud.notify("Такой уже есть. Нажми «Перезаписать».");
                return;
            }
            ConfigStore.Profile saved = ConfigStore.save(configName);
            if (saved == null) {
                Hud.notify("Не удалось сохранить.");
                return;
            }
            configSelected = saved.name();
            configName = "";
            focus = "";
            Hud.notify("Конфиг " + saved.name() + " сохранён под номером " + saved.number() + ".");
        });
        button(ctx, LEFT, TOP + 21, HALF, "Вставить код друга", () -> {
            ConfigStore.Profile got = ConfigStore.importCode(client.keyboard.getClipboard());
            if (got == null) {
                Hud.notify("Сначала скопируй код целиком.");
            } else {
                configSelected = got.name();
                Hud.notify("Добавлен конфиг " + got.name() + ".");
            }
        });
        int x2 = LEFT + HALF + 8;
        confirmButton(ctx, x2, TOP + 21, HALF, "reset", "Сбросить настройки", () -> {
            Config.reset();
            Hud.notify("Настройки сброшены.");
        });

        UI.text(ctx, "Твои конфиги. Код идёт по нумерации: 1, 2 ... 1000", LEFT + 4, TOP + 43, UI.TEXT);
        List<ConfigStore.Profile> list = ConfigStore.list();
        int per = 9, top = TOP + 57;
        int start = pages(ctx, list.size(), per, H - 24, LEFT + HALF);
        if (list.isEmpty()) UI.text(ctx, "пока пусто", LEFT + 4, top + 4, UI.GRAY);
        for (int i = start; i < Math.min(list.size(), start + per); i++) {
            ConfigStore.Profile p = list.get(i);
            int y = top + (i - start) * 23;
            boolean chosen = p.name().equalsIgnoreCase(configSelected);
            UI.panel(ctx, LEFT, y, HALF, 21, 6, chosen ? UI.ITEM : UI.CARD);
            UI.text(ctx, UI.trim("#" + p.number() + "  " + p.name(), HALF - 24), LEFT + 8, y + 6, UI.TEXT);
            // жёлтая точка: пришёл по коду друга
            if (p.shared()) UI.round(ctx, LEFT + HALF - 13, y + 7, 6, 6, 3, 0xFFFFE08A);
            click(LEFT, y, HALF, 21, () -> configSelected = p.name());
        }

        UI.panel(ctx, x2, TOP + 43, HALF, H - TOP - 51, 7, UI.CARD);
        ConfigStore.Profile p = ConfigStore.find(configSelected);
        if (p == null) {
            UI.text(ctx, "Выбери конфиг слева.", x2 + 8, TOP + 53, UI.GRAY);
            return;
        }
        UI.text(ctx, UI.trim("#" + p.number() + "  " + p.name(), HALF - 16), x2 + 8, TOP + 50, UI.TEXT);
        UI.text(ctx, p.shared() ? "по коду друга" : "твой", x2 + 8, TOP + 62,
                p.shared() ? 0xFFFFE08A : UI.GRAY);
        int y = TOP + 80;
        for (String part : wrap("Код начинается с FV" + p.number() + ": номер конфига идёт по порядку, "
                + "первый 1, тысячный 1000. Копируй код целиком, вместе с номером.", HALF - 16)) {
            UI.text(ctx, part, x2 + 8, y, UI.GRAY);
            y += 11;
        }
        int inner = HALF - 16;
        button(ctx, x2 + 8, H - 83, inner, "Применить", () ->
                Hud.notify(ConfigStore.apply(p) ? "Конфиг " + p.name() + " применён." : "Конфиг повреждён."));
        button(ctx, x2 + 8, H - 65, inner, "Скопировать код", () -> {
            client.keyboard.setClipboard(ConfigStore.code(p));
            Hud.notify("Код скопирован. Отправь другу в мессенджере.");
        });
        confirmButton(ctx, x2 + 8, H - 47, inner, "write:" + p.name(), "Перезаписать нынешними", () ->
                Hud.notify(ConfigStore.save(p.name()) != null ? "Конфиг обновлён." : "Не удалось сохранить."));
        confirmButton(ctx, x2 + 8, H - 29, inner, "delete:" + p.name(), "Удалить", () -> {
            ConfigStore.delete(p);
            configSelected = "";
        });
    }

    // переносит длинную строку по словам
    private static List<String> wrap(String text, int width) {
        List<String> out = new ArrayList<>();
        String line = "";
        for (String word : text.split(" ")) {
            String next = line.isEmpty() ? word : line + " " + word;
            if (!line.isEmpty() && UI.width(next) > width) {
                out.add(line);
                line = word;
            } else {
                line = next;
            }
        }
        out.add(line);
        return out;
    }

    // Кнопки листания длинных списков
    private int pages(DrawContext ctx, int count, int perPage, int y) {
        return pages(ctx, count, perPage, y, RIGHT);
    }

    private int pages(DrawContext ctx, int count, int perPage, int y, int edge) {
        int total = Math.max(1, (count + perPage - 1) / perPage);
        page = Math.min(page, total - 1);
        if (total > 1) {
            button(ctx, edge - 74, y, 22, "<", () -> page = Math.max(0, page - 1));
            UI.center(ctx, (page + 1) + "/" + total, edge - 37, y + 3, UI.GRAY);
            button(ctx, edge - 22, y, 22, ">", () -> page = Math.min(total - 1, page + 1));
        }
        return page * perPage;
    }

    private void friends(DrawContext ctx) {
        Config c = Config.get();
        List<String> list = c.friends;
        int x2 = LEFT + HALF + 8;
        field(ctx, "friend", LEFT, TOP, RIGHT - LEFT - 78, friendInput, "Ник друга", false, 16, v -> friendInput = v);
        button(ctx, RIGHT - 72, TOP, 72, "Добавить", () -> {
            Friends.add(friendInput.trim());
            friendInput = "";
        });
        UI.text(ctx, "Бинд: добавить, на кого смотришь", LEFT + 4, TOP + 24, UI.GRAY);
        button(ctx, RIGHT - 54, TOP + 20, 54, Keys.name(c.friendKey), () -> binding = key -> {
            c.friendKey = key;
            Config.save();
        });

        UI.text(ctx, "Твои друзья", LEFT + 4, TOP + 43, UI.TEXT);
        UI.text(ctx, "Сейчас на сервере", x2 + 4, TOP + 43, UI.TEXT);
        int per = 9, top = TOP + 57;
        int start = pages(ctx, list.size(), per, H - 24, LEFT + HALF);
        for (int i = start; i < Math.min(list.size(), start + per); i++) {
            String nick = list.get(i);
            int y = top + (i - start) * 23;
            UI.panel(ctx, LEFT, y, HALF, 21, 6, UI.CARD);
            boolean online = client.getNetworkHandler() != null && client.getNetworkHandler().getPlayerListEntry(nick) != null;
            UI.round(ctx, LEFT + 7, y + 7, 6, 6, 3, online ? 0xFF55D675 : 0xFF55555C);
            UI.text(ctx, UI.trim(nick, HALF - 78), LEFT + 18, y + 6, UI.TEXT);
            button(ctx, LEFT + HALF - 52, y + 3, 48, "Убрать", () -> list.remove(nick));
        }

        List<String> others = Friends.online();
        if (others.isEmpty()) UI.text(ctx, "больше никого нет", x2 + 4, top + 4, UI.GRAY);
        onlinePage = Math.min(onlinePage, Math.max(0, (others.size() - 1) / per));
        for (int i = onlinePage * per; i < Math.min(others.size(), (onlinePage + 1) * per); i++) {
            String nick = others.get(i);
            int y = top + (i - onlinePage * per) * 23;
            UI.panel(ctx, x2, y, HALF, 21, 6, UI.CARD);
            UI.text(ctx, UI.trim(nick, HALF - 40), x2 + 8, y + 6, UI.TEXT);
            button(ctx, x2 + HALF - 28, y + 3, 24, "+", () -> Friends.add(nick));
        }
        if (others.size() > per) {
            int total = (others.size() + per - 1) / per;
            button(ctx, RIGHT - 74, H - 24, 22, "<", () -> onlinePage = Math.max(0, onlinePage - 1));
            UI.center(ctx, (onlinePage + 1) + "/" + total, RIGHT - 37, H - 21, UI.GRAY);
            button(ctx, RIGHT - 22, H - 24, 22, ">", () -> onlinePage = Math.min(total - 1, onlinePage + 1));
        }
    }

    private void waypoints(DrawContext ctx) {
        Config c = Config.get();
        UI.text(ctx, "Бинд метки", LEFT + 4, TOP + 4, UI.GRAY);
        button(ctx, LEFT + 76, TOP, 54, Keys.name(c.pointKey), () -> binding = key -> {
            c.pointKey = key;
            Config.save();
        });
        button(ctx, RIGHT - 120, TOP, 120, "Метка по прицелу", Waypoints::place);

        int row = TOP + 20;
        field(ctx, "pname", LEFT, row, 108, pointName, "Название", false, 24, v -> pointName = v);
        field(ctx, "px", LEFT + 112, row, 52, pointX, "X", false, 9, v -> pointX = v.replaceAll("[^0-9-]", ""));
        field(ctx, "py", LEFT + 168, row, 44, pointY, "Y", false, 5, v -> pointY = v.replaceAll("[^0-9-]", ""));
        field(ctx, "pz", LEFT + 216, row, 52, pointZ, "Z", false, 9, v -> pointZ = v.replaceAll("[^0-9-]", ""));
        button(ctx, LEFT + 272, row, RIGHT - LEFT - 272, "Поставить", () -> {
            if (Waypoints.addTyped(pointName, pointX, pointY, pointZ)) {
                pointName = pointX = pointY = pointZ = "";
                focus = "";
            }
        });

        List<Waypoint> list = new ArrayList<>();
        for (Waypoint w : c.waypoints) if (Waypoints.server().equals(w.server)) list.add(w);
        if (list.isEmpty()) UI.text(ctx, "На этом сервере меток пока нет.", LEFT + 4, TOP + 50, UI.GRAY);
        int start = pages(ctx, list.size(), 8, H - 24);
        for (int i = start; i < Math.min(list.size(), start + 8); i++) {
            Waypoint w = list.get(i);
            int y = TOP + 44 + (i - start) * 24;
            UI.panel(ctx, LEFT, y, RIGHT - LEFT, 21, 6, UI.CARD);
            // название можно переименовать: нажми на него
            field(ctx, "wp" + i, LEFT + 3, y + 2, 112, w.name, "Название", false, 24, v -> w.name = v);
            UI.text(ctx, w.x + " " + w.y + " " + w.z, LEFT + 122, y + 6, UI.GRAY);
            button(ctx, RIGHT - 104, y + 3, 52, "Отправить", () -> {
                if (!c.sharePoints) Hud.notify("Включи показ меток во вкладке Team.");
                else if (Team.members.isEmpty()) Hud.notify("В твоей группе пока никого нет.");
                else Team.sendPoint(w);
            });
            button(ctx, RIGHT - 48, y + 3, 44, "Удалить", () -> {
                c.waypoints.remove(w);
                focus = "";
            });
        }
    }

    private void team(DrawContext ctx) {
        Config c = Config.get();
        if (creating) {
            createWindow(ctx);
            return;
        }
        int x = LEFT, x2 = LEFT + HALF + 8, inner = HALF - 16;

        UI.panel(ctx, x, TOP, HALF, 130, 7, UI.CARD);
        UI.text(ctx, "Группа", x + 8, TOP + 6, UI.TEXT);
        field(ctx, "relay", x + 8, TOP + 19, inner, c.relayAddress, "Адрес сервера связи", false, 80, v -> c.relayAddress = v);
        field(ctx, "login", x + 8, TOP + 38, inner, c.groupLogin, "Логин группы", false, 24, v -> c.groupLogin = v);
        field(ctx, "pass", x + 8, TOP + 57, inner, c.groupPassword, "Пароль группы", true, 64, v -> c.groupPassword = v);
        if (Team.connected()) {
            button(ctx, x + 8, TOP + 78, inner, "Выйти из группы", Team::disconnect);
        } else {
            button(ctx, x + 8, TOP + 78, inner, "Войти в группу", () -> Team.connect(false));
            button(ctx, x + 8, TOP + 96, inner, "Создать группу", () -> {
                creating = true;
                focus = "";
            });
        }
        UI.text(ctx, UI.trim(Team.status, inner), x + 8, TOP + 116, UI.GRAY);

        UI.panel(ctx, x, TOP + 135, HALF, 58, 7, UI.CARD);
        UI.text(ctx, "Показывать координаты", x + 8, TOP + 143, UI.TEXT);
        UI.text(ctx, "тиммейту", x + 8, TOP + 154, UI.GRAY);
        toggle(ctx, x + HALF - 29, TOP + 146, c.shareCoords, () -> c.shareCoords = !c.shareCoords);
        UI.text(ctx, "Показывать метки", x + 8, TOP + 172, UI.TEXT);
        toggle(ctx, x + HALF - 29, TOP + 171, c.sharePoints, () -> {
            c.sharePoints = !c.sharePoints;
            if (!c.sharePoints) Team.stopSharingPoints();
        });

        UI.panel(ctx, x2, TOP, HALF, H - TOP - 28, 7, UI.CARD);
        UI.text(ctx, "Твоя группа", x2 + 8, TOP + 7, UI.TEXT);
        int y = TOP + 24;
        if (Team.members.isEmpty()) UI.text(ctx, "пока никого", x2 + 8, y, UI.GRAY);
        for (String member : Team.members) {
            if (y > H - 52) break;
            UI.text(ctx, member, x2 + 8, y, UI.TEXT);
            UI.text(ctx, UI.trim(Team.positions.getOrDefault(member, "координаты скрыты"), inner), x2 + 8, y + 11, UI.GRAY);
            y += 25;
        }
    }

    private void createWindow(DrawContext ctx) {
        Config c = Config.get();
        int w = 220, x = (LEFT + RIGHT - w) / 2, y = TOP + 40;
        UI.panel(ctx, x, y, w, 120, 9, UI.CARD);
        UI.center(ctx, "Создать группу", x + w / 2, y + 9, UI.TEXT);
        field(ctx, "newlogin", x + 12, y + 28, w - 24, c.groupLogin, "Логин группы", false, 24, v -> c.groupLogin = v);
        field(ctx, "newpass", x + 12, y + 49, w - 24, c.groupPassword, "Пароль группы", true, 64, v -> c.groupPassword = v);
        UI.center(ctx, "Не используй пароль от игры", x + w / 2, y + 72, UI.GRAY);
        button(ctx, x + 12, y + 92, 95, "Создать", () -> {
            creating = false;
            Team.connect(true);
        });
        button(ctx, x + w - 107, y + 92, 95, "Отмена", () -> creating = false);
    }

    private void commands(DrawContext ctx) {
        List<Command> list = Config.get().commands;
        int x = LEFT + HALF + 8, inner = HALF - 16;
        UI.panel(ctx, x, TOP, HALF, H - TOP - 8, 7, UI.CARD);
        UI.text(ctx, "Bind commands", x + 8, TOP + 7, UI.TEXT);
        for (int i = 0; i < list.size(); i++) {
            Command command = list.get(i);
            int y = TOP + 22 + i * 38;
            field(ctx, "cmd" + i, x + 8, y, inner, command.text, "/команда или текст", false, 200, v -> command.text = v);
            button(ctx, x + 8, y + 18, 70, Keys.name(command.key), () -> binding = key -> {
                command.key = key;
                Config.save();
            });
            button(ctx, x + HALF - 66, y + 18, 58, "Удалить", () -> {
                list.remove(command);
                focus = "";
            });
        }
        if (list.size() < 5) button(ctx, x + 8, H - 28, inner, "Добавить", () -> list.add(new Command()));
    }

    private void customSky(DrawContext ctx) {
        Config c = Config.get();
        String[] titles = {"Galaxy", "Aurora", "Sunset", "Starry Night"};
        String[] notes = {"Чёрная дыра и солнце", "Северное сияние", "Розовый закат и облака", "Звёзды и метеоры"};
        for (int i = 0; i < 4; i++) {
            int style = i + 1, x = LEFT + i % 2 * (HALF + 8), y = TOP + i / 2 * 66;
            boolean on = Shaders.fxActive() && c.skyStyle == style;
            UI.panel(ctx, x, y, HALF, 60, 7, UI.CARD);
            UI.text(ctx, titles[i], x + 8, y + 8, UI.TEXT);
            UI.text(ctx, UI.trim(notes[i], HALF - 16), x + 8, y + 22, UI.GRAY);
            button(ctx, x + 8, y + 39, HALF - 16, on ? "Выключить" : "Включить", () -> Shaders.setSky(on ? 0 : style));
            if (on) UI.round(ctx, x + HALF - 16, y + 9, 7, 7, 3, 0xFF55D675);
        }
        UI.text(ctx, "Нужен Iris. Небо можно совмещать с Atmospheric Floor.", LEFT + 4, TOP + 140, UI.GRAY);
    }

    private void extras(DrawContext ctx) {
        Config c = Config.get();
        UI.panel(ctx, LEFT, TOP, HALF, 150, 7, UI.CARD);
        UI.text(ctx, "Эффект убийства", LEFT + 8, TOP + 8, UI.TEXT);
        for (int i = 0; i < KillEffects.NAMES.length; i++) {
            int type = i, y = TOP + 24 + i * 20;
            button(ctx, LEFT + 8, y, HALF - 16, KillEffects.NAMES[i], () -> c.killEffect = type);
            if (c.killEffect == type) UI.round(ctx, LEFT + 14, y + 5, 5, 5, 2, 0xFF55D675);
        }
        button(ctx, LEFT + 8, TOP + 126, HALF - 16, "Показать пример", () -> {
            if (c.killEffect == 0) {
                Hud.notify("Сначала выбери эффект.");
                return;
            }
            close();
            KillEffects.preview();
        });

        int x = LEFT + HALF + 8;
        UI.panel(ctx, x, TOP, HALF, 80, 7, UI.CARD);
        UI.text(ctx, "Растянутый экран", x + 8, TOP + 8, UI.TEXT);
        button(ctx, x + 8, TOP + 28, HALF - 16, Stretch.NAMES[Math.floorMod(c.stretch, Stretch.NAMES.length)],
                () -> c.stretch = (c.stretch + 1) % Stretch.NAMES.length);
        UI.text(ctx, "Растягивает только мир.", x + 8, TOP + 52, UI.GRAY);
        UI.text(ctx, "Меню и HUD не меняются.", x + 8, TOP + 65, UI.GRAY);
    }

    private void atmosphericFloor(DrawContext ctx) {
        Config c = Config.get();
        boolean active = Shaders.fxActive();
        String[] titles = {"Shimmer", "After Rain", "Ice"};
        String[] notes = {"Цветные волны по полу", "Мокрый пол, лужи, капли", "Лёд с трещинами и искрами"};
        boolean[] on = {active && c.floorShimmer, active && c.floorRain, active && c.floorIce};
        for (int i = 0; i < 3; i++) {
            int kind = i + 1, y = TOP + i * 44;
            UI.panel(ctx, LEFT, y, HALF, 40, 7, UI.CARD);
            UI.text(ctx, titles[i], LEFT + 8, y + 8, UI.TEXT);
            UI.text(ctx, UI.trim(notes[i], HALF - 16), LEFT + 8, y + 23, UI.GRAY);
            toggle(ctx, LEFT + HALF - 29, y + 6, on[i], () -> Shaders.toggleFloor(kind));
        }
        UI.text(ctx, "Можно: Shimmer + After Rain", LEFT + 4, TOP + 140, UI.GRAY);
        UI.text(ctx, "или Shimmer + Ice", LEFT + 4, TOP + 153, UI.GRAY);
        if (!Shaders.hasIris()) UI.text(ctx, "Мод Iris не найден", LEFT + 4, TOP + 172, 0xFFFFE08A);

        int x = LEFT + HALF + 8, inner = HALF - 16;
        UI.panel(ctx, x, TOP, HALF, 150, 7, UI.CARD);
        UI.text(ctx, "Цвет переливания", x + 8, TOP + 8, UI.TEXT);
        String[] colors = {"A659FF", "35C8FF", "FF4FA8", "45F09A", "FFB347", "FF4F4F"};
        for (int i = 0; i < colors.length; i++) {
            String hex = colors[i];
            int cx = x + 10 + i * ((inner - 4) / 6), cy = TOP + 25;
            if (hex.equalsIgnoreCase(c.shimmerColor)) UI.round(ctx, cx - 2, cy - 2, 20, 20, 10, 0xFFFFFFFF);
            UI.round(ctx, cx, cy, 16, 16, 8, 0xFF000000 | Integer.parseInt(hex, 16));
            click(cx, cy, 16, 16, () -> {
                c.shimmerColor = hex;
                if (Shaders.fxActive()) Shaders.applyFx();
            });
        }
        UI.text(ctx, "Свой цвет, код RRGGBB:", x + 8, TOP + 52, UI.GRAY);
        field(ctx, "hex", x + 8, TOP + 65, inner - 26, c.shimmerColor, "A659FF", false, 6,
                v -> c.shimmerColor = v.replaceAll("[^0-9a-fA-F]", ""));
        if (c.shimmerColor.matches("[0-9a-fA-F]{6}")) {
            UI.round(ctx, x + HALF - 22, TOP + 66, 14, 14, 7, 0xFF000000 | Integer.parseInt(c.shimmerColor, 16));
        }
        button(ctx, x + 8, TOP + 88, inner, "Применить цвет", () -> {
            if (!c.shimmerColor.matches("[0-9a-fA-F]{6}")) Hud.notify("Нужно 6 символов: 0-9 и A-F.");
            else if (Shaders.fxActive()) Shaders.applyFx();
        });
        UI.text(ctx, "Пол работает на шейдере", x + 8, TOP + 112, UI.GRAY);
        UI.text(ctx, "FileVisuals (и с Galaxy).", x + 8, TOP + 125, UI.GRAY);
    }

    private void shaders(DrawContext ctx) {
        Config c = Config.get();
        for (int i = 0; i < Shaders.PACKS.length; i++) {
            Shaders.Pack pack = Shaders.PACKS[i];
            int y = TOP + i * 58;
            UI.panel(ctx, LEFT, y, HALF, 54, 7, UI.CARD);
            UI.text(ctx, pack.title(), LEFT + 8, y + 7, UI.TEXT);
            boolean found = Shaders.installed(pack);
            UI.text(ctx, UI.trim(found ? pack.name() : pack.name() + ": нет файла", HALF - 16), LEFT + 8, y + 20,
                    found ? UI.GRAY : 0xFFFFE08A);
            boolean on = Shaders.isActive(pack);
            button(ctx, LEFT + 8, y + 33, HALF - 16, on ? "Выключить" : "Включить", () -> Shaders.toggle(pack));
            if (on) UI.round(ctx, LEFT + HALF - 16, y + 9, 7, 7, 3, 0xFF55D675);
        }
        int half = (HALF - 4) / 2;
        button(ctx, LEFT, H - 25, half, "Папка паков", Shaders::openFolder);
        button(ctx, LEFT + half + 4, H - 25, half, "Меньше лагов", Shaders::lessLag);

        int x = LEFT + HALF + 8, inner = HALF - 16;
        UI.panel(ctx, x, TOP, HALF, H - TOP - 8, 7, UI.CARD);
        UI.text(ctx, "Новогодний шейдер", x + 8, TOP + 7, UI.TEXT);
        toggle(ctx, x + HALF - 29, TOP + 5, c.winter, Shaders::toggleWinter);
        option(ctx, x, TOP + 22, "Снег на всех блоках", c.winterCover, () -> winterOption(() -> c.winterCover = !c.winterCover));
        option(ctx, x, TOP + 36, "Русский снег", c.winterRussian, () -> winterOption(() -> c.winterRussian = !c.winterRussian));
        option(ctx, x, TOP + 50, "Метель", c.winterBlizzard, () -> winterOption(() -> c.winterBlizzard = !c.winterBlizzard));
        option(ctx, x, TOP + 64, "Звук метели", c.winterSound, () -> c.winterSound = !c.winterSound);
        option(ctx, x, TOP + 78, "Деды Морозы", c.winterShowSanta, () -> c.winterShowSanta = !c.winterShowSanta);
        option(ctx, x, TOP + 92, "Снеговики", c.winterShowSnowmen, () -> c.winterShowSnowmen = !c.winterShowSnowmen);
        slider(ctx, x + 8, TOP + 110, inner, "Густота снега", c.winterFlakes, 1, 100, v -> c.winterFlakes = v);
        slider(ctx, x + 8, TOP + 134, inner, "Туман (1 = нет)", c.winterFog, 1, 10, v -> c.winterFog = v);
        slider(ctx, x + 8, TOP + 158, inner, "Дед Мороз в минуту", c.winterSanta, 1, 10, v -> c.winterSanta = v);
        slider(ctx, x + 8, TOP + 182, inner, "Снеговики в чанке", c.winterSnowmen, 1, 10, v -> c.winterSnowmen = v);
        button(ctx, x + 8, TOP + 208, inner, "Применить снег и туман", () -> {
            if (Winter.usesShader()) Shaders.applyFx();
            else Hud.notify("Сначала включи новогодний шейдер.");
        });
        UI.text(ctx, UI.trim("Снеговиков рядом максимум 16", inner), x + 8, TOP + 232, UI.GRAY);
    }

    // эти настройки зашиты в шейдер, поэтому после них он перезагружается
    private void winterOption(Runnable change) {
        change.run();
        if (Winter.usesShader()) Shaders.applyFx();
    }

    private void boostOptions(DrawContext ctx) {
        Config c = Config.get();
        UI.panel(ctx, LEFT, TOP, RIGHT - LEFT, 190, 7, UI.CARD);
        UI.text(ctx, "Boost FPS", LEFT + 10, TOP + 9, UI.TEXT);
        toggle(ctx, RIGHT - 32, TOP + 7, Module.BOOST_FPS.enabled(), Module.BOOST_FPS::toggle);
        UI.text(ctx, "Что убрать:", LEFT + 10, TOP + 27, UI.GRAY);
        boostRow(ctx, 0, "Звуки и частицы тотемов", c.noTotem, () -> c.noTotem = !c.noTotem);
        boostRow(ctx, 1, "Туман вдали", c.noFog, () -> c.noFog = !c.noFog);
        boostRow(ctx, 2, "Дождь и молнии", c.noWeather, () -> c.noWeather = !c.noWeather);
        boostRow(ctx, 3, "Игроков", c.noPlayers, () -> c.noPlayers = !c.noPlayers);
        boostRow(ctx, 4, "Мобов и животных", c.noMobs, () -> c.noMobs = !c.noMobs);
        boostRow(ctx, 5, "Солнце и луну", c.noSunMoon, () -> c.noSunMoon = !c.noSunMoon);
        UI.text(ctx, "Пока Boost FPS включён: прорисовка не больше 8 чанков,", LEFT + 4, TOP + 199, UI.GRAY);
        UI.text(ctx, "без облаков и теней, минимум частиц, без VSync.", LEFT + 4, TOP + 212, UI.GRAY);
        UI.text(ctx, "Скрытых игроков не видно на экране, но они рядом!", LEFT + 4, TOP + 231, 0xFFFFE08A);
    }

    private void boostRow(DrawContext ctx, int row, String label, boolean on, Runnable action) {
        int y = TOP + 44 + row * 23;
        UI.text(ctx, label, LEFT + 10, y + 2, UI.TEXT);
        toggle(ctx, RIGHT - 32, y, on, action);
    }

    private void models(DrawContext ctx) {
        Config c = Config.get();
        UI.panel(ctx, LEFT, TOP, RIGHT - LEFT, 54, 7, UI.CARD);
        UI.text(ctx, "Включить модели", LEFT + 10, TOP + 11, UI.TEXT);
        toggle(ctx, RIGHT - 32, TOP + 9, c.models, () -> c.models = !c.models);
        UI.text(ctx, "Модели для друзей", LEFT + 10, TOP + 33, UI.TEXT);
        toggle(ctx, RIGHT - 32, TOP + 31, c.modelsFriends, () -> c.modelsFriends = !c.modelsFriends);
        String[] notes = {"Добрый толстый", "Белый хвост", "С морковкой", "С фонарём", "С когтями", "Лосось и соус"};
        int count = Cosmetics.ALLOWED.length;
        int w = (RIGHT - LEFT - 12) / 3;
        for (int i = 0; i < count; i++) {
            int type = Cosmetics.ALLOWED[i], x = LEFT + i % 3 * (w + 6), y = TOP + 61 + i / 3 * 78;
            boolean chosen = c.modelType == type;
            UI.panel(ctx, x, y, w, 73, 7, UI.CARD);
            UI.center(ctx, UI.trim(Cosmetics.NAMES[type], w - 8), x + w / 2, y + 12, UI.TEXT);
            UI.center(ctx, UI.trim(notes[type], w - 8), x + w / 2, y + 29, UI.GRAY);
            button(ctx, x + 8, y + 50, w - 16, chosen ? "Выбрано" : "Выбрать", () -> c.modelType = type);
            if (chosen) UI.round(ctx, x + w - 13, y + 5, 7, 7, 3, 0xFF55D675);
        }
        UI.text(ctx, "Модели видишь только ты. Свою целиком видно через F5.", LEFT + 4, TOP + 224, UI.GRAY);
        UI.text(ctx, "От первого лица меняется пустая рука.", LEFT + 4, TOP + 239, UI.GRAY);
        UI.text(ctx, "Друзья берутся из вкладки Friends (до 48 блоков).", LEFT + 4, TOP + 254, UI.GRAY);
    }

    private void animations(DrawContext ctx) {
        Config c = Config.get();
        UI.panel(ctx, LEFT, TOP, RIGHT - LEFT, 34, 7, UI.CARD);
        UI.text(ctx, "Анимация моделей", LEFT + 10, TOP + 12, UI.TEXT);
        toggle(ctx, RIGHT - 32, TOP + 11, c.modelAnimation, () -> c.modelAnimation = !c.modelAnimation);
        String[] lines = {"Когда включено, модель:", "ходит или прыгает вместе с тобой", "поворачивает голову туда, куда ты смотришь",
                "машет рукой при ударе, а Дед Мороз и другие", "иногда машут, когда стоят на месте", "приседает, дышит, качает мешком", "и хвостиком"};
        for (int i = 0; i < lines.length; i++) UI.text(ctx, lines[i], LEFT + 6, TOP + 46 + i * 15, i == 0 ? UI.TEXT : UI.GRAY);
        if (!c.models && !c.modelsFriends) UI.text(ctx, "Сначала включи модель во вкладке Models.", LEFT + 6, TOP + 162, 0xFFFFE08A);
    }

    private void option(DrawContext ctx, int x, int y, String label, boolean on, Runnable action) {
        UI.text(ctx, label, x + 8, y + 2, UI.GRAY);
        toggle(ctx, x + HALF - 29, y, on, action);
    }

    // ---------- мышь и клавиатура ----------

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (click.button() != 0) return super.mouseClicked(click, doubled);
        double x = localX(click.x()), y = localY(click.y());
        focus = "";
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit hit = hits.get(i);
            if (x >= hit.x() && x < hit.x() + hit.w() && y >= hit.y() && y < hit.y() + hit.h()) {
                if (hit.drag() != null) {
                    dragging = hit.drag();
                    dragging.accept(x);
                } else {
                    hit.action().run();
                    Config.save();
                }
                return true;
            }
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseDragged(Click click, double dx, double dy) {
        if (dragging == null) return super.mouseDragged(click, dx, dy);
        dragging.accept(localX(click.x()));
        return true;
    }

    @Override
    public boolean mouseReleased(Click click) {
        if (dragging != null) {
            dragging = null;
            Config.save();
        }
        return super.mouseReleased(click);
    }

    private void type(String added) {
        String clean = added.replaceAll("[\\p{Cntrl}§]", "");
        String next = focusValue + clean;
        if (next.length() > focusMax) next = next.substring(0, focusMax);
        focusValue = next;
        focusSet.accept(next);
    }

    @Override
    public boolean charTyped(CharInput input) {
        if (focus.isEmpty() || focusSet == null) return super.charTyped(input);
        type(input.asString());
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        int key = input.key();
        if (binding != null) {
            if (key == GLFW.GLFW_KEY_DELETE) binding.accept(-1);
            else if (key != GLFW.GLFW_KEY_ESCAPE && key != GLFW.GLFW_KEY_UNKNOWN
                    && !FileVisualsClient.openKey.matchesKey(input)) binding.accept(key);
            binding = null;
            return true;
        }
        if (!focus.isEmpty() && focusSet != null) {
            if (key == GLFW.GLFW_KEY_ESCAPE || key == GLFW.GLFW_KEY_ENTER) {
                focus = "";
                Config.save();
            } else if (key == GLFW.GLFW_KEY_BACKSPACE && !focusValue.isEmpty()) {
                focusValue = focusValue.substring(0, focusValue.length() - 1);
                focusSet.accept(focusValue);
            } else if (input.isPaste()) {
                type(client.keyboard.getClipboard());
            }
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
