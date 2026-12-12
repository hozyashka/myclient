package example.client.gui;

import example.client.module.Hud;
import example.client.module.ModuleManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/** Отрисовка панелей HUD. Какие панели показывать - решает модуль Hud. */
public final class HudRenderer {
    private HudRenderer() {}

    private static final int WHITE = 0xFFFFFFFF;
    private static final int GRAY = 0xFFAAAAAA;
    private static final int PURPLE = 0xFF8B5CF6;

    // Уведомления для "динамического острова"
    private static String note = "";
    private static long noteUntil;

    // Счётчик FPS
    private static int frames, fps;
    private static long lastFps = System.currentTimeMillis();

    public static void notify(String text) {
        note = text;
        noteUntil = System.currentTimeMillis() + 2000;
    }

    public static void render(GuiGraphicsExtractor g, Minecraft mc) {
        Hud hud = ModuleManager.HUD;
        if (!hud.isEnabled() || mc.player == null || mc.level == null) return;

        frames++;
        long now = System.currentTimeMillis();
        if (now - lastFps >= 1000) {
            fps = frames;
            frames = 0;
            lastFps = now;
        }

        int w = mc.getWindow().getGuiScaledWidth();
        int h = mc.getWindow().getGuiScaledHeight();

        if (hud.is(Hud.ISLAND)) island(g, mc, w);
        if (hud.is(Hud.EFFECTS)) effects(g, mc, w);
        if (hud.is(Hud.KEYS)) keys(g, mc, h);
        if (hud.is(Hud.TARGET)) target(g, mc, w, h);
        if (hud.is(Hud.ITEMS)) items(g, mc, w, h);
        if (hud.is(Hud.WORLD)) world(g, mc, h);
        if (hud.is(Hud.PLAYER)) player(g, mc, h);
        if (hud.is(Hud.ARMOR)) armor(g, mc, w, h);
        if (hud.is(Hud.TOTEMS)) totems(g, mc, w, h);
        if (hud.is(Hud.PERSONAL)) personal(g, mc);
    }

    // ---------------- Вспомогательное ----------------

    private static void box(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, 0x99000000);
    }

    private static void pill(GuiGraphicsExtractor g, int x, int y, int w, int h, int color) {
        g.fill(x + 2, y, x + w - 2, y + h, color);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, color);
        g.fill(x, y + 2, x + w, y + h - 2, color);
    }

    private static String cut(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max - 1) + ".";
    }

    // ---------------- Панели ----------------

    /** Динамический остров: сверху по центру. Ник и FPS, а при переключении модуля - уведомление. */
    private static void island(GuiGraphicsExtractor g, Minecraft mc, int w) {
        String text = System.currentTimeMillis() < noteUntil
            ? note
            : mc.player.getName().getString() + "  |  " + fps + " FPS";
        int tw = mc.font.width(text) + 20;
        pill(g, (w - tw) / 2, 4, tw, 14, 0xCC000000);
        g.centeredText(mc.font, text, w / 2, 7, WHITE);
    }

    /** Активные эффекты: справа сверху. */
    private static void effects(GuiGraphicsExtractor g, Minecraft mc, int w) {
        Collection<MobEffectInstance> list = mc.player.getActiveEffects();
        if (list.isEmpty()) return;
        int x = w - 120, y = 24;
        box(g, x - 4, y - 4, 120, list.size() * 10 + 8);
        for (MobEffectInstance e : list) {
            String name = e.getEffect().value().getDisplayName().getString();
            if (e.getAmplifier() > 0) name += " " + (e.getAmplifier() + 1);
            String time;
            if (e.isInfiniteDuration()) {
                time = "inf";
            } else {
                int s = e.getDuration() / 20;
                time = String.format("%d:%02d", s / 60, s % 60);
            }
            g.text(mc.font, cut(name, 16), x, y, WHITE, true);
            g.text(mc.font, time, x + 112 - mc.font.width(time), y, GRAY, true);
            y += 10;
        }
    }

    /** Клавиши WASD и кнопки мыши: слева по центру. */
    private static void keys(GuiGraphicsExtractor g, Minecraft mc, int h) {
        int x = 8, y = h / 2 - 20;
        key(g, mc, x + 18, y, 16, "W", mc.options.keyUp.isDown());
        key(g, mc, x, y + 18, 16, "A", mc.options.keyLeft.isDown());
        key(g, mc, x + 18, y + 18, 16, "S", mc.options.keyDown.isDown());
        key(g, mc, x + 36, y + 18, 16, "D", mc.options.keyRight.isDown());
        key(g, mc, x, y + 36, 26, "LMB", mc.options.keyAttack.isDown());
        key(g, mc, x + 26, y + 36, 26, "RMB", mc.options.keyUse.isDown());
    }

    private static void key(GuiGraphicsExtractor g, Minecraft mc, int x, int y, int w, String label, boolean down) {
        g.fill(x, y, x + w, y + 16, down ? 0xCC8B5CF6 : 0x99000000);
        g.centeredText(mc.font, label, x + w / 2, y + 4, WHITE);
    }

    /** Цель: игрок под прицелом или ближайший в 8 блоках. Рядом с прицелом. */
    private static void target(GuiGraphicsExtractor g, Minecraft mc, int w, int h) {
        Player me = mc.player;
        Player t = null;
        if (mc.hitResult instanceof EntityHitResult hit && hit.getEntity() instanceof Player p) {
            t = p;
        } else {
            double best = 64.0;
            for (Player p : mc.level.players()) {
                if (p == me || !p.isAlive()) continue;
                double d = me.distanceToSqr(p);
                if (d < best) { best = d; t = p; }
            }
        }
        if (t == null) return;

        int x = w / 2 + 14, y = h / 2 + 14;
        box(g, x, y, 116, 34);
        g.text(mc.font, cut(t.getName().getString(), 18), x + 4, y + 3, WHITE, true);

        float hp = t.getHealth();
        float max = Math.max(1f, t.getMaxHealth());
        float ratio = Math.max(0f, Math.min(1f, hp / max));
        int color = ratio > 0.6f ? 0xFF55FF55 : ratio > 0.3f ? 0xFFFFFF55 : 0xFFFF5555;
        g.fill(x + 4, y + 14, x + 112, y + 18, 0xFF333333);
        g.fill(x + 4, y + 14, x + 4 + (int) (108 * ratio), y + 18, color);
        String info = String.format("%.1f HP  %.1f m", hp + t.getAbsorptionAmount(), me.distanceTo(t));
        g.text(mc.font, info, x + 4, y + 22, GRAY, true);
    }

    /** Предметы хотбара: справа по центру. */
    private static void items(GuiGraphicsExtractor g, Minecraft mc, int w, int h) {
        Inventory inv = mc.player.getInventory();
        List<String> rows = new ArrayList<>();
        int selected = inv.getSelectedSlot();
        List<Boolean> sel = new ArrayList<>();
        for (int i = 0; i < 9; i++) {
            ItemStack s = inv.getItem(i);
            if (s.isEmpty()) continue;
            String n = cut(s.getHoverName().getString(), 14);
            rows.add(s.getCount() > 1 ? n + " x" + s.getCount() : n);
            sel.add(i == selected);
        }
        if (rows.isEmpty()) return;
        int x = w - 120, y = h / 2 - 40;
        box(g, x - 4, y - 4, 120, rows.size() * 10 + 8);
        for (int i = 0; i < rows.size(); i++) {
            g.text(mc.font, rows.get(i), x, y, sel.get(i) ? PURPLE : WHITE, true);
            y += 10;
        }
    }

    /** Мир: координаты, направление, игроков вокруг. Слева снизу. */
    private static void world(GuiGraphicsExtractor g, Minecraft mc, int h) {
        Player p = mc.player;
        int x = 4, y = h - 30;
        box(g, x, y - 2, 150, 28);
        g.text(mc.font, String.format("XYZ: %.0f %.0f %.0f", p.getX(), p.getY(), p.getZ()),
            x + 4, y + 2, WHITE, true);
        g.text(mc.font, "Facing: " + p.getDirection().getName() + "  Players: " + mc.level.players().size(),
            x + 4, y + 14, GRAY, true);
    }

    /** Игрок: здоровье, голод, скорость. Слева снизу, над панелью мира. */
    private static void player(GuiGraphicsExtractor g, Minecraft mc, int h) {
        Player p = mc.player;
        Vec3 v = p.getDeltaMovement();
        double speed = Math.sqrt(v.x * v.x + v.z * v.z) * 20.0;
        int x = 4, y = h - 62;
        box(g, x, y - 2, 150, 28);
        g.text(mc.font, String.format("HP %.1f   Food %d", p.getHealth(), p.getFoodData().getFoodLevel()),
            x + 4, y + 2, WHITE, true);
        g.text(mc.font, String.format("Speed: %.1f b/s", speed), x + 4, y + 14, GRAY, true);
    }

    /** Броня и прочность: справа снизу. */
    private static void armor(GuiGraphicsExtractor g, Minecraft mc, int w, int h) {
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        String[] names = {"Helmet", "Chest", "Legs", "Boots"};
        int x = w - 116, y = h - 70;
        box(g, x - 4, y - 4, 116, 48);
        for (int i = 0; i < 4; i++) {
            ItemStack s = mc.player.getItemBySlot(slots[i]);
            String t;
            int color;
            if (s.isEmpty()) {
                t = names[i] + ": -";
                color = 0xFF888888;
            } else if (s.isDamageableItem() && s.getMaxDamage() > 0) {
                int pct = 100 - s.getDamageValue() * 100 / s.getMaxDamage();
                t = names[i] + " " + pct + "%";
                color = pct > 60 ? 0xFF55FF55 : pct > 30 ? 0xFFFFFF55 : 0xFFFF5555;
            } else {
                t = names[i] + " ok";
                color = WHITE;
            }
            g.text(mc.font, t, x, y, color, true);
            y += 11;
        }
    }

    /** Количество тотемов бессмертия в инвентаре и второй руке: справа снизу. */
    private static void totems(GuiGraphicsExtractor g, Minecraft mc, int w, int h) {
        Inventory inv = mc.player.getInventory();
        int n = 0;
        for (int i = 0; i < 36; i++) {
            ItemStack s = inv.getItem(i);
            if (s.is(Items.TOTEM_OF_UNDYING)) n += s.getCount();
        }
        ItemStack off = mc.player.getOffhandItem();
        if (off.is(Items.TOTEM_OF_UNDYING)) n += off.getCount();

        String t = "Totems: " + n;
        int x = w - 116, y = h - 20;
        box(g, x - 4, y - 3, 116, 14);
        g.text(mc.font, t, x, y, n > 0 ? WHITE : 0xFFFF5555, true);
    }

    /** Персонал: игроки в режиме наблюдателя из списка игроков (слева под списком модулей). */
    private static void personal(GuiGraphicsExtractor g, Minecraft mc) {
        var conn = mc.getConnection();
        if (conn == null) return;
        List<String> names = new ArrayList<>();
        for (PlayerInfo info : conn.getOnlinePlayers()) {
            if (info.getGameMode() == GameType.SPECTATOR) names.add(info.getProfile().name());
        }
        if (names.isEmpty()) return;
        int x = 8, y = 72;
        box(g, x - 4, y - 4, 130, names.size() * 10 + 18);
        g.text(mc.font, "Staff (spectators)", x, y, PURPLE, true);
        y += 12;
        for (String n : names) {
            g.text(mc.font, cut(n, 18), x, y, WHITE, true);
            y += 10;
        }
    }
}
