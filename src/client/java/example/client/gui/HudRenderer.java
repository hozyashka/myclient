package example.client.gui;

import example.client.module.Hud;
import example.client.module.Module;
import example.client.module.ModuleManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.EntityHitResult;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Iterator;
import java.util.List;

/**
 * Панели HUD в стиле современных клиентов: скруглённые полупрозрачные карточки,
 * динамический остров с уведомлениями, кольцо здоровья цели.
 * Панели перетаскиваются в чате (T): клик берёт панель, следующий клик кладёт.
 * Всё рисуется через Ui в разрешении экрана.
 */
public final class HudRenderer {
    private HudRenderer() {}

    private static final int N = Hud.COUNT;

    // Уведомления под островом
    private record Toast(String name, boolean on, long time) {}
    private static final List<Toast> TOASTS = new ArrayList<>();
    private static final long TOAST_LIFE = 2200, TOAST_FADE = 300;

    // Счётчик FPS
    private static int frames, fps;
    private static long lastFps = System.currentTimeMillis();

    // Прямоугольники панелей прошлого кадра (для перетаскивания)
    private static final int[] RX = new int[N], RY = new int[N], RW = new int[N], RH = new int[N];
    private static final boolean[] SHOWN = new boolean[N];
    private static int dragging = -1, grabX, grabY, baseX, baseY;
    private static boolean editing;

    // Мышь в чате (приходит из ChatScreenMixin)
    private static int chatMx, chatMy;

    public static void notify(String name, boolean on) {
        TOASTS.add(new Toast(name, on, System.currentTimeMillis()));
        while (TOASTS.size() > 4) TOASTS.remove(0);
    }

    // ---------------- Вход из миксина чата ----------------

    public static void chatMouse(int mx, int my) {
        chatMx = mx;
        chatMy = my;
    }

    /** Клик в чате: берёт панель под курсором или кладёт взятую. true - клик израсходован. */
    public static boolean chatClick(double x, double y, int button) {
        Hud hud = ModuleManager.HUD;
        if (!hud.isEnabled() || button != 0) return false;
        if (dragging >= 0) {
            endDrag();
            return true;
        }
        return beginDrag(x, y);
    }

    // ---------------- Основная отрисовка ----------------

    public static void render(GuiGraphicsExtractor g, Minecraft mc) {
        Hud hud = ModuleManager.HUD;
        if (!hud.isEnabled() || mc.player == null || mc.level == null) {
            dragging = -1;
            return;
        }

        int w = mc.getWindow().getGuiScaledWidth();
        int h = mc.getWindow().getGuiScaledHeight();

        var scr = mc.gui.screen();
        boolean chat = scr instanceof ChatScreen;
        editing = chat || scr instanceof HudEditScreen;
        if (!editing) endDrag();
        if (chat && dragging >= 0) dragTo(chatMx, chatMy, w, h);
        Arrays.fill(SHOWN, false);

        frames++;
        long now = System.currentTimeMillis();
        if (now - lastFps >= 1000) {
            fps = frames;
            frames = 0;
            lastFps = now;
        }

        if (hud.is(Hud.ISLAND)) island(g, mc, hud, w);
        if (hud.is(Hud.EFFECTS)) effects(g, mc, hud, h);
        if (hud.is(Hud.KEYS)) keys(g, mc, hud, h);
        if (hud.is(Hud.TARGET)) target(g, mc, hud, w, h);
        if (hud.is(Hud.BINDS)) binds(g, hud, w, h);
        if (hud.is(Hud.WORLD)) world(g, mc, hud, h);
        if (hud.is(Hud.PLAYER)) player(g, mc, hud, h);
        if (hud.is(Hud.ARMOR)) armor(g, mc, hud, w, h);
        if (hud.is(Hud.TOTEMS)) totems(g, mc, hud, w, h);
        if (hud.is(Hud.PERSONAL)) personal(g, mc, hud, w);

        if (chat) {
            String hint = dragging >= 0
                ? "Click to drop the panel"
                : "HUD edit: click a panel to pick it up, click again to drop";
            Ui.centered(g, hint, w / 2, 54, Ui.DIM);
        }
    }

    // ---------------- Перетаскивание ----------------

    public static boolean isDragging() { return dragging >= 0; }

    /** Берёт панель под курсором. Координаты - в единицах интерфейса. */
    public static boolean beginDrag(double mx, double my) {
        Hud hud = ModuleManager.HUD;
        for (int i = N - 1; i >= 0; i--) {
            if (SHOWN[i] && mx >= RX[i] && mx < RX[i] + RW[i] && my >= RY[i] && my < RY[i] + RH[i]) {
                dragging = i;
                grabX = (int) mx - RX[i];
                grabY = (int) my - RY[i];
                baseX = RX[i] - hud.offX[i];
                baseY = RY[i] - hud.offY[i];
                return true;
            }
        }
        return false;
    }

    /** Переносит взятую панель к курсору (не выходя за экран). */
    public static void dragTo(double mx, double my, int w, int h) {
        if (dragging < 0) return;
        Hud hud = ModuleManager.HUD;
        int nx = Math.max(0, Math.min((int) mx - grabX, Math.max(0, w - RW[dragging])));
        int ny = Math.max(0, Math.min((int) my - grabY, Math.max(0, h - RH[dragging])));
        hud.offX[dragging] = nx - baseX;
        hud.offY[dragging] = ny - baseY;
    }

    /** Отпускает панель и сохраняет позиции. */
    public static void endDrag() {
        if (dragging >= 0) {
            dragging = -1;
            ModuleManager.save();
        }
    }

    private static void reg(GuiGraphicsExtractor g, int idx, int x, int y, int w, int h) {
        RX[idx] = x;
        RY[idx] = y;
        RW[idx] = w;
        RH[idx] = h;
        SHOWN[idx] = true;
        if (editing) {
            Ui.rrect(g, x - 1, y - 1, w + 2, h + 2, 8, idx == dragging ? 0x668B7CFF : 0x26FFFFFF);
        }
    }

    // ---------------- Вспомогательное ----------------

    private static void card(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        Ui.rrect(g, x, y, w, h, 7, Ui.HUD_BG);
    }

    /** Заголовок карточки: название слева, число справа. */
    private static void header(GuiGraphicsExtractor g, String s, String count, int x, int y, int w) {
        Ui.text(g, s, x + 8, y + 6, Ui.TEXT);
        if (count != null) Ui.right(g, count, x + w - 8, y + 6, Ui.DIM);
        Ui.rrect(g, x + 8, y + 19, w - 16, 1, 0, 0x22FFFFFF);
    }

    private static String cut(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max - 1) + ".";
    }

    // ---------------- Панели ----------------

    /** Динамический остров: ник, пинг, FPS; ниже - уведомления о включении функций. */
    private static void island(GuiGraphicsExtractor g, Minecraft mc, Hud hud, int w) {
        String name = mc.player.getName().getString();
        int ping = 0;
        var conn = mc.getConnection();
        if (conn != null) {
            PlayerInfo info = conn.getPlayerInfo(mc.player.getUUID());
            if (info != null) ping = info.getLatency();
        }
        String[] parts = {name, ping + " ms", fps + " fps"};
        int[] colors = {Ui.TEXT, Ui.DIM, Ui.DIM};

        int gap = 14;
        int tw = 0;
        for (String p : parts) tw += Ui.width(p);
        tw += gap * (parts.length - 1) + 40;
        int x = (w - tw) / 2 + hud.offX[Hud.ISLAND];
        int y = 6 + hud.offY[Hud.ISLAND];

        Ui.rrect(g, x, y, tw, 20, 10, 0xD0101018);
        Ui.rrect(g, x + 9, y + 7, 6, 6, 3, Ui.ACCENT);
        int cx = x + 22;
        for (int i = 0; i < parts.length; i++) {
            Ui.text(g, parts[i], cx, y + 5, colors[i]);
            cx += Ui.width(parts[i]);
            if (i < parts.length - 1) {
                Ui.rrect(g, cx + gap / 2, y + 6, 1, 8, 0, 0x33FFFFFF);
                cx += gap;
            }
        }
        reg(g, Hud.ISLAND, x, y, tw, 20);

        // Уведомления под островом
        long now = System.currentTimeMillis();
        int ty = y + 24;
        int mid = x + tw / 2;
        for (Iterator<Toast> it = TOASTS.iterator(); it.hasNext(); ) {
            Toast t = it.next();
            long age = now - t.time();
            if (age > TOAST_LIFE) {
                it.remove();
                continue;
            }
            double f = age > TOAST_LIFE - TOAST_FADE ? (TOAST_LIFE - age) / (double) TOAST_FADE : 1.0;
            String status = t.on() ? "Enabled" : "Disabled";
            int bw = 20 + Ui.width(t.name()) + 10 + Ui.width(status) + 12;
            int bx = mid - bw / 2;
            Ui.rrect(g, bx, ty, bw, 18, 9, Ui.alpha(0xD0101018, f));
            Ui.rrect(g, bx + 8, ty + 6, 6, 6, 3, Ui.alpha(t.on() ? Ui.GREEN : Ui.RED, f));
            Ui.text(g, t.name(), bx + 20, ty + 4, Ui.alpha(Ui.TEXT, f));
            Ui.right(g, status, bx + bw - 10, ty + 4, Ui.alpha(Ui.DIM, f));
            ty += 22;
        }
    }

    /** Эффекты (зелья): слева по центру. */
    private static void effects(GuiGraphicsExtractor g, Minecraft mc, Hud hud, int h) {
        Collection<MobEffectInstance> list = mc.player.getActiveEffects();
        if (list.isEmpty() && !editing) return;
        int rows = Math.max(1, list.size());
        int bw = 154, bh = 26 + rows * 13 + 4;
        int x = 6 + hud.offX[Hud.EFFECTS];
        int y = h / 2 - 60 + hud.offY[Hud.EFFECTS];
        card(g, x, y, bw, bh);
        header(g, "Potions", String.valueOf(list.size()), x, y, bw);
        int ty = y + 25;
        if (list.isEmpty()) {
            Ui.text(g, "none", x + 8, ty, Ui.DIM);
        }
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
            int color = 0xFF000000 | e.getEffect().value().getColor();
            Ui.rrect(g, x + 8, ty + 2, 5, 5, 2, color);
            Ui.text(g, cut(name, 16), x + 18, ty, Ui.TEXT);
            Ui.right(g, time, x + bw - 8, ty, Ui.DIM);
            ty += 13;
        }
        reg(g, Hud.EFFECTS, x, y, bw, bh);
    }

    /** Клавиши WASD и кнопки мыши. */
    private static void keys(GuiGraphicsExtractor g, Minecraft mc, Hud hud, int h) {
        int x = 6 + hud.offX[Hud.KEYS];
        int y = h - 42 - 52 - 64 + hud.offY[Hud.KEYS];
        key(g, x + 20, y, 18, "W", mc.options.keyUp.isDown());
        key(g, x, y + 20, 18, "A", mc.options.keyLeft.isDown());
        key(g, x + 20, y + 20, 18, "S", mc.options.keyDown.isDown());
        key(g, x + 40, y + 20, 18, "D", mc.options.keyRight.isDown());
        key(g, x, y + 40, 29, "LMB", mc.options.keyAttack.isDown());
        key(g, x + 29, y + 40, 29, "RMB", mc.options.keyUse.isDown());
        reg(g, Hud.KEYS, x, y, 58, 58);
    }

    private static void key(GuiGraphicsExtractor g, int x, int y, int w, String label, boolean down) {
        Ui.rrect(g, x, y, w - 2, 18, 5, down ? Ui.ACCENT : Ui.HUD_BG);
        Ui.centered(g, label, x + (w - 2) / 2, y + 5, down ? Ui.TEXT : Ui.DIM);
    }

    /** Цель: игрок под прицелом или ближайший в 8 блоках. Аватар, ник и кольцо здоровья. */
    private static void target(GuiGraphicsExtractor g, Minecraft mc, Hud hud, int w, int h) {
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
        if (t == null && !editing) return;

        int bw = 168, bh = 46;
        int x = w / 2 + 16 + hud.offX[Hud.TARGET];
        int y = h / 2 + 16 + hud.offY[Hud.TARGET];
        card(g, x, y, bw, bh);
        if (t == null) {
            Ui.text(g, "Target", x + 10, y + 16, Ui.DIM);
            reg(g, Hud.TARGET, x, y, bw, bh);
            return;
        }

        String name = t.getName().getString();
        Ui.rrect(g, x + 8, y + 9, 28, 28, 8, 0x66000000);
        Ui.centered(g, name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase(), x + 22, y + 18, Ui.ACCENT);

        Ui.text(g, cut(name, 12), x + 42, y + 10, Ui.TEXT);
        Ui.text(g, String.format("%.1f m", me.distanceTo(t)), x + 42, y + 24, Ui.DIM);

        float hp = t.getHealth() + t.getAbsorptionAmount();
        float max = Math.max(1f, t.getMaxHealth());
        double ratio = Math.max(0.0, Math.min(1.0, t.getHealth() / max));
        int color = ratio > 0.6 ? Ui.GREEN : ratio > 0.3 ? Ui.YELLOW : Ui.RED;
        double rx = x + bw - 24, ry = y + 23;
        Ui.ring(g, rx, ry, 12, 2.5, 0x33FFFFFF);
        Ui.arc(g, rx, ry, 12, 2.5, ratio, color);
        Ui.centered(g, String.valueOf(Math.round(hp)), (int) rx, (int) ry - 4, Ui.TEXT);
        reg(g, Hud.TARGET, x, y, bw, bh);
    }

    /** Keybinds: клавиши, назначенные на функции (включённые подсвечены). */
    private static void binds(GuiGraphicsExtractor g, Hud hud, int w, int h) {
        List<Module> bound = new ArrayList<>();
        for (Module m : ModuleManager.ALL) {
            if (m.key >= 0) bound.add(m);
        }
        int bw = 150, bh = 26 + Math.max(1, bound.size()) * 15 + 4;
        int x = w - bw - 6 + hud.offX[Hud.BINDS];
        int y = h / 2 - 40 + hud.offY[Hud.BINDS];
        card(g, x, y, bw, bh);
        header(g, "Keybinds", String.valueOf(bound.size()), x, y, bw);
        int ty = y + 25;
        if (bound.isEmpty()) {
            Ui.text(g, "none", x + 8, ty, Ui.DIM);
        }
        for (Module m : bound) {
            String k = KeyNames.of(m.key);
            int kw = Ui.width(k) + 10;
            Ui.text(g, m.name, x + 8, ty, m.isEnabled() ? Ui.GREEN : Ui.TEXT);
            Ui.rrect(g, x + bw - 8 - kw, ty - 2, kw, 14, 5, 0x33FFFFFF);
            Ui.centered(g, k, x + bw - 8 - kw / 2, ty, Ui.TEXT);
            ty += 15;
        }
        reg(g, Hud.BINDS, x, y, bw, bh);
    }

    /** Мир: координаты, направление, игроков вокруг. */
    private static void world(GuiGraphicsExtractor g, Minecraft mc, Hud hud, int h) {
        Player p = mc.player;
        int bw = 170, bh = 36;
        int x = 6 + hud.offX[Hud.WORLD];
        int y = h - bh - 6 + hud.offY[Hud.WORLD];
        card(g, x, y, bw, bh);
        Ui.text(g, String.format("XYZ  %.0f  %.0f  %.0f", p.getX(), p.getY(), p.getZ()),
            x + 8, y + 6, Ui.TEXT);
        Ui.text(g, p.getDirection().getName() + "   players " + mc.level.players().size(),
            x + 8, y + 20, Ui.DIM);
        reg(g, Hud.WORLD, x, y, bw, bh);
    }

    /** Игрок: полоски здоровья и голода. */
    private static void player(GuiGraphicsExtractor g, Minecraft mc, Hud hud, int h) {
        Player p = mc.player;
        int bw = 170, bh = 44;
        int x = 6 + hud.offX[Hud.PLAYER];
        int y = h - 36 - 6 - bh - 6 + hud.offY[Hud.PLAYER];
        card(g, x, y, bw, bh);

        float hp = p.getHealth();
        float max = Math.max(1f, p.getMaxHealth());
        bar(g, x + 8, y + 8, bw - 16, "HP", String.format("%.0f", hp), hp / max, Ui.RED);

        int food = p.getFoodData().getFoodLevel();
        bar(g, x + 8, y + 25, bw - 16, "Food", String.valueOf(food), food / 20.0, 0xFFFB923C);
        reg(g, Hud.PLAYER, x, y, bw, bh);
    }

    private static void bar(GuiGraphicsExtractor g, int x, int y, int w, String label, String value, double ratio, int color) {
        ratio = Math.max(0.0, Math.min(1.0, ratio));
        Ui.text(g, label, x, y, Ui.DIM);
        int bx = x + 34, bw = w - 34 - 30;
        Ui.rrect(g, bx, y + 3, bw, 7, 3, 0x33FFFFFF);
        int fw = (int) (bw * ratio);
        if (fw > 0) Ui.rrect(g, bx, y + 3, Math.max(fw, 6), 7, 3, color);
        Ui.right(g, value, x + w, y, Ui.TEXT);
    }

    /** Броня и прочность. */
    private static void armor(GuiGraphicsExtractor g, Minecraft mc, Hud hud, int w, int h) {
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        String[] names = {"Helmet", "Chest", "Legs", "Boots"};
        int bw = 150, bh = 26 + 4 * 13 + 4;
        int x = w - bw - 6 + hud.offX[Hud.ARMOR];
        int y = h - bh - 36 + hud.offY[Hud.ARMOR];
        card(g, x, y, bw, bh);
        header(g, "Armor", null, x, y, bw);
        int ty = y + 25;
        for (int i = 0; i < 4; i++) {
            ItemStack s = mc.player.getItemBySlot(slots[i]);
            String value;
            int color;
            if (s.isEmpty()) {
                value = "-";
                color = Ui.DIM;
            } else if (s.isDamageableItem() && s.getMaxDamage() > 0) {
                int pct = 100 - s.getDamageValue() * 100 / s.getMaxDamage();
                value = pct + "%";
                color = pct > 60 ? Ui.GREEN : pct > 30 ? Ui.YELLOW : Ui.RED;
            } else {
                value = "ok";
                color = Ui.TEXT;
            }
            Ui.text(g, names[i], x + 8, ty, Ui.TEXT);
            Ui.right(g, value, x + bw - 8, ty, color);
            ty += 13;
        }
        reg(g, Hud.ARMOR, x, y, bw, bh);
    }

    /** Количество тотемов бессмертия в инвентаре и второй руке. */
    private static void totems(GuiGraphicsExtractor g, Minecraft mc, Hud hud, int w, int h) {
        Inventory inv = mc.player.getInventory();
        int n = 0;
        for (int i = 0; i < 36; i++) {
            ItemStack s = inv.getItem(i);
            if (s.is(Items.TOTEM_OF_UNDYING)) n += s.getCount();
        }
        ItemStack off = mc.player.getOffhandItem();
        if (off.is(Items.TOTEM_OF_UNDYING)) n += off.getCount();

        int bw = 150, bh = 22;
        int x = w - bw - 6 + hud.offX[Hud.TOTEMS];
        int y = h - bh - 8 + hud.offY[Hud.TOTEMS];
        card(g, x, y, bw, bh);
        Ui.text(g, "Totems", x + 8, y + 6, Ui.TEXT);
        Ui.right(g, String.valueOf(n), x + bw - 8, y + 6, n > 0 ? Ui.GREEN : Ui.RED);
        reg(g, Hud.TOTEMS, x, y, bw, bh);
    }

    /** Персонал: игроки в режиме наблюдателя из списка игроков. */
    private static void personal(GuiGraphicsExtractor g, Minecraft mc, Hud hud, int w) {
        List<String> names = new ArrayList<>();
        var conn = mc.getConnection();
        if (conn != null) {
            for (PlayerInfo info : conn.getOnlinePlayers()) {
                if (info.getGameMode() == GameType.SPECTATOR) names.add(info.getProfile().name());
            }
        }
        if (names.isEmpty() && !editing) return;

        int rows = Math.max(1, names.size());
        int bw = 150, bh = 26 + rows * 13 + 4;
        int x = w - bw - 6 + hud.offX[Hud.PERSONAL];
        int y = 50 + hud.offY[Hud.PERSONAL];
        card(g, x, y, bw, bh);
        header(g, "Staff", String.valueOf(names.size()), x, y, bw);
        int ty = y + 25;
        if (names.isEmpty()) {
            Ui.text(g, "none", x + 8, ty, Ui.DIM);
        }
        for (String n : names) {
            Ui.text(g, cut(n, 18), x + 8, ty, Ui.TEXT);
            ty += 13;
        }
        reg(g, Hud.PERSONAL, x, y, bw, bh);
    }
}
