package filevisuals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.GameOptions;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.registry.Registries;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Util;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

// Smooth PvP: спокойная камера и полезные подсказки на экране.
// Только показывает то, что игрок и так знает о себе. В бой не вмешивается.
public final class SmoothPvp {
    // как было в настройках игры до включения
    public static class Saved {
        public boolean bob;
        public double tilt, fov, distortion;
    }

    private static final long MARK_MS = 220;
    private static long hitAt = -MARK_MS;
    private static final ArrayDeque<Long> leftClicks = new ArrayDeque<>(), rightClicks = new ArrayDeque<>();
    private static boolean leftHeld, rightHeld;

    private static boolean on(boolean choice) {
        return choice && Module.SMOOTH_PVP.enabled();
    }

    // ---------- камера ----------

    public static void apply() {
        Config c = Config.get();
        GameOptions o = MinecraftClient.getInstance().options;
        Saved s = new Saved();
        s.bob = o.getBobView().getValue();
        s.tilt = o.getDamageTiltStrength().getValue();
        s.fov = o.getFovEffectScale().getValue();
        s.distortion = o.getDistortionEffectScale().getValue();
        c.pvpSaved = s;
        if (c.pvpCamera) {
            o.getBobView().setValue(false);
            o.getDamageTiltStrength().setValue(0.0);
        }
        if (c.pvpFov) o.getFovEffectScale().setValue(0.0);
        if (c.pvpNoDistortion) o.getDistortionEffectScale().setValue(0.0);
        o.write();
    }

    public static void restore() {
        Saved s = Config.get().pvpSaved;
        if (s == null) return;
        GameOptions o = MinecraftClient.getInstance().options;
        o.getBobView().setValue(s.bob);
        o.getDamageTiltStrength().setValue(s.tilt);
        o.getFovEffectScale().setValue(s.fov);
        o.getDistortionEffectScale().setValue(s.distortion);
        o.write();
        Config.get().pvpSaved = null;
    }

    // после изменения галочек камеры
    public static void reapply() {
        if (!Module.SMOOTH_PVP.enabled()) return;
        restore();
        apply();
    }

    // ---------- мини-меню ----------

    // панели 4..10 это мини-меню HUD, показываются при включённом HUD
    public static boolean panelVisible(int panel) {
        Config c = Config.get();
        if (!Module.HUD.enabled()) return false;
        return switch (panel) {
            case 4 -> c.pvpArmor;
            case 5 -> c.pvpItems;
            case 6 -> c.pvpEffects;
            case 7 -> c.pvpKeys;
            case 8 -> c.hudMusic;
            case 9 -> c.hudTargetEffects;
            default -> c.hudHits;
        };
    }

    // строки панели. Первая это заголовок, строка с «!» рисуется красным. Пусто: панель скрыта
    public static List<String> lines(int panel, boolean editing) {
        MinecraftClient mc = MinecraftClient.getInstance();
        List<String> out = new ArrayList<>();
        if (panel == 8) return Music.lines(editing);
        if (panel == 9) return targetEffects(editing);
        if (panel == 10) return hitsTaken(editing);
        if (panel == 4) {
            out.add("Броня");
            if (mc.player != null) {
                EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
                String[] names = {"Шлем", "Нагрудник", "Поножи", "Ботинки"};
                for (int i = 0; i < slots.length; i++) {
                    ItemStack stack = mc.player.getEquippedStack(slots[i]);
                    if (stack.isEmpty() || !stack.isDamageable()) continue;
                    int left = stack.getMaxDamage() - stack.getDamage();
                    boolean low = left * 100 < stack.getMaxDamage() * 15;
                    out.add((low ? "!" : "") + names[i] + " " + material(stack) + "  " + left + "/" + stack.getMaxDamage());
                }
            }
        } else if (panel == 5) {
            out.add("Запас");
            add(out, mc, "Тотемы", Items.TOTEM_OF_UNDYING);
            add(out, mc, "Яблоки", Items.GOLDEN_APPLE);
            add(out, mc, "Чар. яблоки", Items.ENCHANTED_GOLDEN_APPLE);
            add(out, mc, "Жемчуг", Items.ENDER_PEARL);
        } else if (panel == 6) {
            out.add("Эффекты");
            if (mc.player != null) {
                for (StatusEffectInstance effect : mc.player.getStatusEffects()) {
                    int seconds = effect.getDuration() / 20;
                    String time = effect.isInfinite() ? "∞" : seconds / 60 + ":" + String.format("%02d", seconds % 60);
                    String level = effect.getAmplifier() > 0 ? " " + (effect.getAmplifier() + 1) : "";
                    out.add((!effect.isInfinite() && seconds <= 5 ? "!" : "")
                            + effect.getEffectType().value().getName().getString() + level + "  " + time);
                    if (out.size() > 7) break;
                }
            }
        }
        if (out.size() == 1) {
            if (!editing) return new ArrayList<>();
            out.add("пусто");
        }
        return out;
    }

    // материал по названию предмета: diamond_helmet даёт «алмаз»
    private static String material(ItemStack stack) {
        String id = Registries.ITEM.getId(stack.getItem()).getPath();
        String prefix = id.contains("_") ? id.substring(0, id.indexOf('_')) : id;
        return switch (prefix) {
            case "netherite" -> "незерит";
            case "diamond" -> "алмаз";
            case "iron" -> "железо";
            case "golden" -> "золото";
            case "chainmail" -> "кольчуга";
            case "leather" -> "кожа";
            case "turtle" -> "черепаха";
            case "elytra" -> "элитры";
            default -> prefix;
        };
    }

    private static List<String> targetEffects(boolean editing) {
        List<String> out = new ArrayList<>();
        PlayerEntity p = LastTarget.recent();
        if (p == null) {
            if (!editing) return out;
            out.add("Эффекты цели");
            out.add("Сила 2  0:30");
            return out;
        }
        out.add("Эффекты: " + UI.trim(p.getName().getString(), 90));
        for (StatusEffectInstance effect : p.getStatusEffects()) {
            int seconds = effect.getDuration() / 20;
            String time = effect.isInfinite() ? "∞" : seconds / 60 + ":" + String.format("%02d", seconds % 60);
            String level = effect.getAmplifier() > 0 ? " " + (effect.getAmplifier() + 1) : "";
            out.add(effect.getEffectType().value().getName().getString() + level + "  " + time);
            if (out.size() > 8) break;
        }
        if (out.size() == 1) out.add("нет эффектов");
        return out;
    }

    private static List<String> hitsTaken(boolean editing) {
        List<String> out = new ArrayList<>();
        List<HitLog.Entry> entries = HitLog.recent();
        if (entries.isEmpty() && !editing) return out;
        out.add("Удары по тебе");
        if (entries.isEmpty()) out.add("Ник  3.00 бл.");
        for (HitLog.Entry e : entries) {
            // за обычной дальностью: возможен увеличенный хитбокс или reach
            out.add((e.distance() > HitLog.NORMAL ? "!" : "") + UI.trim(e.name(), 80) + "  "
                    + String.format(java.util.Locale.ROOT, "%.2f", e.distance()) + " бл.");
        }
        return out;
    }

    private static void add(List<String> out, MinecraftClient mc, String name, Item item) {
        if (mc.player == null) return;
        int count = 0;
        for (int i = 0; i < mc.player.getInventory().size(); i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (stack.getItem() == item) count += stack.getCount();
        }
        if (count > 0) out.add(name + "  " + count);
    }

    // сколько нажатий было за последнюю секунду
    private static int perSecond(ArrayDeque<Long> clicks, long now) {
        while (!clicks.isEmpty() && now - clicks.peekFirst() > 1000) clicks.pollFirst();
        return clicks.size();
    }

    // вызывается каждый кадр: так не теряются быстрые клики
    private static void countClicks(MinecraftClient mc, long now) {
        boolean left = mc.options.attackKey.isPressed(), right = mc.options.useKey.isPressed();
        if (left && !leftHeld) leftClicks.addLast(now);
        if (right && !rightHeld) rightClicks.addLast(now);
        leftHeld = left;
        rightHeld = right;
        perSecond(leftClicks, now);
        perSecond(rightClicks, now);
    }

    public static final int KEYS_W = 94, KEYS_H = 68;

    public static void drawKeys(DrawContext ctx, int x, int y) {
        MinecraftClient mc = MinecraftClient.getInstance();
        long now = Util.getMeasuringTimeMs();
        key(ctx, x + 36, y, 22, "W", mc.options.forwardKey.isPressed());
        key(ctx, x + 12, y + 17, 22, "A", mc.options.leftKey.isPressed());
        key(ctx, x + 36, y + 17, 22, "S", mc.options.backKey.isPressed());
        key(ctx, x + 60, y + 17, 22, "D", mc.options.rightKey.isPressed());
        key(ctx, x + 2, y + 34, 44, "ЛКМ " + perSecond(leftClicks, now), mc.options.attackKey.isPressed());
        key(ctx, x + 48, y + 34, 44, "ПКМ " + perSecond(rightClicks, now), mc.options.useKey.isPressed());
        key(ctx, x + 2, y + 51, 90, "Пробел", mc.options.jumpKey.isPressed());
    }

    private static void key(DrawContext ctx, int x, int y, int w, String label, boolean down) {
        UI.round(ctx, x, y, w, 15, 4, down ? 0xE0D8D8DE : 0xB0141416);
        UI.center(ctx, label, x + w / 2, y + 3, down ? 0xFF202024 : UI.TEXT);
    }

    // ---------- отметка удара и мало здоровья ----------

    public static void hit() {
        hitAt = Util.getMeasuringTimeMs();
    }

    public static void renderOverlay(DrawContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || !Module.SMOOTH_PVP.enabled()) return;
        long now = Util.getMeasuringTimeMs();
        countClicks(mc, now);
        Config c = Config.get();
        int w = ctx.getScaledWindowWidth(), h = ctx.getScaledWindowHeight();
        float health = mc.player.getHealth() + mc.player.getAbsorptionAmount();
        if (c.pvpLowHealth && mc.player.isAlive() && health <= 6f) {
            // мягкая красная рамка, середина экрана остаётся чистой
            for (int i = 0; i < 14; i++) {
                int color = (int) (70 * (1 - i / 14f)) << 24 | 0xE01818;
                int d = i * 2;
                ctx.fill(d, d, w - d, d + 2, color);
                ctx.fill(d, h - d - 2, w - d, h - d, color);
                ctx.fill(d, d + 2, d + 2, h - d - 2, color);
                ctx.fill(w - d - 2, d + 2, w - d, h - d - 2, color);
            }
        }
        if (c.pvpHitWeapon && now - hitAt < MARK_MS * 2) {
            // подсвечиваем оружие в руке на панели предметов выбранным цветом
            int slot = mc.player.getInventory().getSelectedSlot();
            int fade = (int) (150 * (1 - (now - hitAt) / (float) (MARK_MS * 2)));
            ctx.fill(w / 2 - 91 + slot * 20 + 3, h - 19, w / 2 - 91 + slot * 20 + 19, h - 3,
                    (fade << 24) | (Config.rgb(c.hitColor) & 0xFFFFFF));
        }
        if (c.pvpHitMarker && now - hitAt < MARK_MS && mc.options.getPerspective().isFirstPerson()) {
            int color = (int) (255 * (1 - (now - hitAt) / (float) MARK_MS)) << 24 | 0xFFFFFF;
            ctx.getMatrices().pushMatrix();
            ctx.getMatrices().translate(w / 2f, h / 2f);
            ctx.getMatrices().rotate((float) (Math.PI / 4));
            ctx.fill(-9, 0, -4, 1, color);
            ctx.fill(4, 0, 9, 1, color);
            ctx.fill(0, -9, 1, -4, color);
            ctx.fill(0, 4, 1, 9, color);
            ctx.getMatrices().popMatrix();
        }
    }
}
