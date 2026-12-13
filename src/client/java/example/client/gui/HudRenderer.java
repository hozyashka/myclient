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
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * HUD в стиле "стекло": тёмные полупрозрачные карточки с тонкой кромкой,
 * акцентные метки, кольца и тонкие индикаторы. Размер всего HUD задаётся
 * настройкой Size, позиции панелей перетаскиваются в чате (T) или в редакторе.
 * Все координаты ниже - в единицах HUD (экран делится на размер HUD).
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

    // Максимальная длительность каждого эффекта (для полоски остатка)
    private static final Map<String, Integer> MAXDUR = new HashMap<>();

    // Прямоугольники панелей прошлого кадра (в единицах HUD)
    private static final int[] RX = new int[N], RY = new int[N], RW = new int[N], RH = new int[N];
    private static final boolean[] SHOWN = new boolean[N];
    private static int dragging = -1, grabX, grabY, baseX, baseY;
    private static boolean editing;
    private static double curK = 1.0;

    // Мышь в чате (приходит из ChatScreenMixin) и счётчики для диагностики
    private static int chatMx, chatMy, dbgRender, dbgClick;

    public static void notify(String name, boolean on) {
        TOASTS.add(new Toast(name, on, System.currentTimeMillis()));
        while (TOASTS.size() > 4) TOASTS.remove(0);
    }

    // ---------------- Вход из миксина чата ----------------

    public static void chatMouse(int mx, int my) {
        chatMx = mx;
        chatMy = my;
        dbgRender++;
    }

    /** Клик в чате: берёт панель под курсором или кладёт взятую. true - клик израсходован. */
    public static boolean chatClick(double x, double y, int button) {
        dbgClick++;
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
        double k = hud.scale.value;
        curK = k;
        Ui.setUserScale(k);
        try {
            draw(g, mc, hud, k);
        } finally {
            Ui.setUserScale(1.0);
        }
    }

    private static void draw(GuiGraphicsExtractor g, Minecraft mc, Hud hud, double k) {
        int w = mc.getWindow().getGuiScaledWidth();
        int h = mc.getWindow().getGuiScaledHeight();
        int vw = (int) (w / k), vh = (int) (h / k);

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

        if (hud.is(Hud.ISLAND)) island(g, mc, hud, vw);
        if (hud.is(Hud.EFFECTS)) effects(g, mc, hud, vh);
        if (hud.is(Hud.KEYS)) keys(g, mc, hud, vh);
        if (hud.is(Hud.TARGET)) target(g, mc, hud, vw, vh);
        if (hud.is(Hud.BINDS)) binds(g, hud, vw, vh);
        if (hud.is(Hud.WORLD)) world(g, mc, hud, vh);
        if (hud.is(Hud.PLAYER)) vitals(g, mc, hud, vw, vh);
        if (hud.is(Hud.ARMOR)) armor(g, mc, hud, vw, vh);
        if (hud.is(Hud.TOTEMS)) totems(g, mc, hud, vw, vh);
        if (hud.is(Hud.PERSONAL)) personal(g, mc, hud, vw);

        if (chat) {
            String hint = dragging >= 0
                ? "Click to drop the panel"
                : "HUD edit: click a panel to pick it up, click again to drop";
            Ui.centered(g, hint, vw / 2, vh - 120, Ui.TEXT);
            Ui.centered(g, "chat hooks: render " + dbgRender + "  click " + dbgClick, vw / 2, vh - 108, Ui.DIM);
        }
    }

    // ---------------- Перетаскивание ----------------

    public static boolean isDragging() { return dragging >= 0; }

    /** Берёт панель под курсором. Координаты мыши - в единицах интерфейса (без размера HUD). */
    public static boolean beginDrag(double mx, double my) {
        Hud hud = ModuleManager.HUD;
        double ux = mx / curK, uy = my / curK;
        for (int i = N - 1; i >= 0; i--) {
            if (SHOWN[i] && ux >= RX[i] && ux < RX[i] + RW[i] && uy >= RY[i] && uy < RY[i] + RH[i]) {
                dragging = i;
                grabX = (int) ux - RX[i];
                grabY = (int) uy - RY[i];
                baseX = RX[i] - hud.offX[i];
                baseY = RY[i] - hud.offY[i];
                return true;
            }
        }
        return false;
    }

    /** Переносит взятую панель к курсору (не выходя за экран). w и h - размер экрана в единицах интерфейса. */
    public static void dragTo(double mx, double my, int w, int h) {
        if (dragging < 0) return;
        Hud hud = ModuleManager.HUD;
        int vw = (int) (w / curK), vh = (int) (h / curK);
        int nx = Math.max(0, Math.min((int) (mx / curK) - grabX, Math.max(0, vw - RW[dragging])));
        int ny = Math.max(0, Math.min((int) (my / curK) - grabY, Math.max(0, vh - RH[dragging])));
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
            Ui.rrect(g, x - 2, y - 2, w + 4, h + 4, 10, idx == dragging ? 0x558B7CFF : 0x22FFFFFF);
        }
    }

    // ---------------- Элементы оформления ----------------

    private static void glass(GuiGraphicsExtractor g, int x, int y, int w, int h, int r) {
        glass(g, x, y, w, h, r, 1.0);
    }

    private static void glass(GuiGraphicsExtractor g, int x, int y, int w, int h, int r, double f) {
        Ui.rrect(g, x, y, w, h, r, Ui.alpha(Ui.GLASS_EDGE, f));
        Ui.rrect(g, x + 1, y + 1, w - 2, h - 2, Math.max(0, r - 1), Ui.alpha(Ui.GLASS, f));
    }

    /** Заголовок карточки: акцентная метка, название и счётчик справа. */
    private static void head(GuiGraphicsExtractor g, String title, String count, int x, int y, int w) {
        Ui.rrect(g, x + 8, y + 8, 3, 11, 1, Ui.ACCENT);
        Ui.text(g, title, x + 16, y + 9, Ui.TEXT);
        if (count != null) {
            int cw = Ui.width(count) + 12;
            Ui.rrect(g, x + w - 8 - cw, y + 7, cw, 14, 7, 0x337C6CF0);
            Ui.centered(g, count, x + w - 8 - cw / 2, y + 9, Ui.TEXT);
        }
    }

    private static String cut(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max - 1) + ".";
    }

    private static void thinBar(GuiGraphicsExtractor g, int x, int y, int w, int h, double ratio, int color) {
        ratio = Math.max(0.0, Math.min(1.0, ratio));
        Ui.rrect(g, x, y, w, h, h / 2, 0x26FFFFFF);
        int fw = (int) (w * ratio);
        if (fw > 0) Ui.rrect(g, x, y, Math.max(fw, h), h, h / 2, color);
    }

    // ---------------- Панели ----------------

    /** Остров сверху: логотип, ник, пинг и FPS. Под ним уведомления о включении функций. */
    private static void island(GuiGraphicsExtractor g, Minecraft mc, Hud hud, int vw) {
        String name = mc.player.getName().getString();
        int ping = 0;
        var conn = mc.getConnection();
        if (conn != null) {
            PlayerInfo info = conn.getPlayerInfo(mc.player.getUUID());
            if (info != null) ping = info.getLatency();
        }
        String pingS = ping + " ms", fpsS = fps + " fps";
        int gap = 16;
        int tw = 30 + Ui.width(name) + gap + Ui.width(pingS) + gap + Ui.width(fpsS) + 12;
        int bh = 22;
        int x = (vw - tw) / 2 + hud.offX[Hud.ISLAND];
        int y = 6 + hud.offY[Hud.ISLAND];

        glass(g, x, y, tw, bh, 11);
        Ui.rrect(g, x + 5, y + 4, 14, 14, 5, Ui.ACCENT);
        Ui.centered(g, "M", x + 12, y + 6, Ui.TEXT);

        int cx = x + 26;
        Ui.text(g, name, cx, y + 6, Ui.TEXT);
        cx += Ui.width(name) + gap / 2;
        Ui.rrect(g, cx - 1, y + 10, 2, 2, 1, 0x55FFFFFF);
        cx += gap / 2;
        int pc = ping < 60 ? Ui.GREEN : ping < 120 ? Ui.YELLOW : Ui.RED;
        Ui.text(g, pingS, cx, y + 6, pc);
        cx += Ui.width(pingS) + gap / 2;
        Ui.rrect(g, cx - 1, y + 10, 2, 2, 1, 0x55FFFFFF);
        cx += gap / 2;
        Ui.text(g, fpsS, cx, y + 6, Ui.DIM);
        reg(g, Hud.ISLAND, x, y, tw, bh);

        // Уведомления
        long now = System.currentTimeMillis();
        int ty = y + bh + 4;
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
            int bw = 20 + Ui.width(t.name()) + 12 + Ui.width(status) + 32;
            int bx = mid - bw / 2;
            glass(g, bx, ty, bw, 20, 10, f);
            int col = t.on() ? Ui.GREEN : Ui.RED;
            Ui.rrect(g, bx + 8, ty + 7, 6, 6, 3, Ui.alpha(col, f));
            Ui.text(g, t.name(), bx + 20, ty + 5, Ui.alpha(Ui.TEXT, f));
            Ui.right(g, status, bx + bw - 28, ty + 5, Ui.alpha(Ui.DIM, f));
            double left = 1.0 - age / (double) TOAST_LIFE;
            Ui.ring(g, bx + bw - 14, ty + 10, 5, 1.5, Ui.alpha(0x33FFFFFF, f));
            Ui.arc(g, bx + bw - 14, ty + 10, 5, 1.5, left, Ui.alpha(col, f));
            ty += 24;
        }
    }

    /** Potions: активные эффекты с полоской остатка времени. */
    private static void effects(GuiGraphicsExtractor g, Minecraft mc, Hud hud, int vh) {
        Collection<MobEffectInstance> list = mc.player.getActiveEffects();
        if (list.isEmpty() && !editing) return;
        int rows = Math.max(1, list.size());
        int bw = 164, bh = 30 + rows * 17 + 4;
        int x = 6 + hud.offX[Hud.EFFECTS];
        int y = vh / 2 - 60 + hud.offY[Hud.EFFECTS];
        glass(g, x, y, bw, bh, 9);
        head(g, "Potions", String.valueOf(list.size()), x, y, bw);
        int ty = y + 29;
        if (list.isEmpty()) {
            Ui.text(g, "none", x + 10, ty, Ui.DIM);
        }
        for (MobEffectInstance e : list) {
            String name = e.getEffect().value().getDisplayName().getString();
            if (e.getAmplifier() > 0) name += " " + (e.getAmplifier() + 1);
            int dur = e.getDuration();
            int max = MAXDUR.merge(name, dur, Math::max);
            double frac = e.isInfiniteDuration() ? 1.0 : dur / (double) Math.max(1, max);
            String time;
            if (e.isInfiniteDuration()) {
                time = "inf";
            } else {
                int s = dur / 20;
                time = String.format("%d:%02d", s / 60, s % 60);
            }
            int color = 0xFF000000 | e.getEffect().value().getColor();
            Ui.rrect(g, x + 10, ty + 2, 6, 6, 3, color);
            Ui.text(g, cut(name, 16), x + 21, ty, Ui.TEXT);
            Ui.right(g, time, x + bw - 10, ty, Ui.DIM);
            thinBar(g, x + 10, ty + 12, bw - 20, 2, frac, color);
            ty += 17;
        }
        reg(g, Hud.EFFECTS, x, y, bw, bh);
    }

    /** Клавиши WASD и кнопки мыши. */
    private static void keys(GuiGraphicsExtractor g, Minecraft mc, Hud hud, int vh) {
        int x = 6 + hud.offX[Hud.KEYS];
        int y = vh - 46 - 64 + hud.offY[Hud.KEYS];
        key(g, x + 21, y, 19, "W", mc.options.keyUp.isDown());
        key(g, x, y + 21, 19, "A", mc.options.keyLeft.isDown());
        key(g, x + 21, y + 21, 19, "S", mc.options.keyDown.isDown());
        key(g, x + 42, y + 21, 19, "D", mc.options.keyRight.isDown());
        key(g, x, y + 42, 30, "LMB", mc.options.keyAttack.isDown());
        key(g, x + 31, y + 42, 30, "RMB", mc.options.keyUse.isDown());
        reg(g, Hud.KEYS, x, y, 61, 61);
    }

    private static void key(GuiGraphicsExtractor g, int x, int y, int w, String label, boolean down) {
        Ui.rrect(g, x, y, w, 19, 6, Ui.GLASS_EDGE);
        Ui.rrect(g, x + 1, y + 1, w - 2, 17, 5, down ? Ui.ACCENT : Ui.GLASS);
        Ui.centered(g, label, x + w / 2, y + 5, down ? Ui.TEXT : Ui.DIM);
    }

    /** Цель: игрок под прицелом или ближайший в 8 блоках. Аватар, имя, полоска и кольцо здоровья. */
    private static void target(GuiGraphicsExtractor g, Minecraft mc, Hud hud, int vw, int vh) {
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

        int bw = 178, bh = 54;
        int x = vw / 2 + 16 + hud.offX[Hud.TARGET];
        int y = vh / 2 + 16 + hud.offY[Hud.TARGET];
        glass(g, x, y, bw, bh, 10);
        if (t == null) {
            Ui.text(g, "Target", x + 14, y + 22, Ui.DIM);
            reg(g, Hud.TARGET, x, y, bw, bh);
            return;
        }

        String name = t.getName().getString();
        Ui.rrect(g, x + 9, y + 11, 32, 32, 9, 0x447C6CF0);
        Ui.centered(g, name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase(), x + 25, y + 22, Ui.TEXT);

        Ui.text(g, cut(name, 13), x + 49, y + 10, Ui.TEXT);
        Ui.text(g, String.format("%.1f m", me.distanceTo(t)), x + 49, y + 24, Ui.DIM);

        double ratio = Math.max(0.0, Math.min(1.0, t.getHealth() / Math.max(1f, t.getMaxHealth())));
        int color = ratio > 0.6 ? Ui.GREEN : ratio > 0.3 ? Ui.YELLOW : Ui.RED;
        thinBar(g, x + 49, y + 40, bw - 49 - 46, 4, ratio, color);

        double rx = x + bw - 26, ry = y + 27;
        Ui.ring(g, rx, ry, 14, 3, 0x26FFFFFF);
        Ui.arc(g, rx, ry, 14, 3, ratio, color);
        long shown = Math.round(t.getHealth() + t.getAbsorptionAmount());
        Ui.centered(g, String.valueOf(shown), (int) rx, (int) ry - 5, Ui.TEXT);
        reg(g, Hud.TARGET, x, y, bw, bh);
    }

    /** Keybinds: клавиши, назначенные на функции. */
    private static void binds(GuiGraphicsExtractor g, Hud hud, int vw, int vh) {
        List<Module> bound = new ArrayList<>();
        for (Module m : ModuleManager.ALL) {
            if (m.key >= 0) bound.add(m);
        }
        int bw = 160, bh = 30 + Math.max(1, bound.size()) * 16 + 4;
        int x = vw - bw - 6 + hud.offX[Hud.BINDS];
        int y = vh / 2 - 40 + hud.offY[Hud.BINDS];
        glass(g, x, y, bw, bh, 9);
        head(g, "Keybinds", String.valueOf(bound.size()), x, y, bw);
        int ty = y + 29;
        if (bound.isEmpty()) {
            Ui.text(g, "none", x + 10, ty, Ui.DIM);
        }
        for (Module m : bound) {
            String k = KeyNames.of(m.key);
            int kw = Ui.width(k) + 12;
            Ui.rrect(g, x + 10, ty + 2, 5, 5, 2, m.isEnabled() ? Ui.GREEN : 0x55FFFFFF);
            Ui.text(g, m.name, x + 21, ty, Ui.TEXT);
            Ui.rrect(g, x + bw - 10 - kw, ty - 2, kw, 15, 6, 0x33FFFFFF);
            Ui.centered(g, k, x + bw - 10 - kw / 2, ty, Ui.TEXT);
            ty += 16;
        }
        reg(g, Hud.BINDS, x, y, bw, bh);
    }

    /** Мир: координаты, направление, игроков вокруг. */
    private static void world(GuiGraphicsExtractor g, Minecraft mc, Hud hud, int vh) {
        Player p = mc.player;
        int bw = 176, bh = 40;
        int x = 6 + hud.offX[Hud.WORLD];
        int y = vh - bh - 6 + hud.offY[Hud.WORLD];
        glass(g, x, y, bw, bh, 9);
        Ui.rrect(g, x + 8, y + 9, 3, 22, 1, Ui.ACCENT);
        Ui.text(g, String.format("%.0f   %.0f   %.0f", p.getX(), p.getY(), p.getZ()), x + 17, y + 7, Ui.TEXT);
        Ui.text(g, p.getDirection().getName() + "  |  " + mc.level.players().size() + " players",
            x + 17, y + 22, Ui.DIM);
        reg(g, Hud.WORLD, x, y, bw, bh);
    }

    /** Игрок: тонкие индикаторы здоровья и голода над хотбаром. */
    private static void vitals(GuiGraphicsExtractor g, Minecraft mc, Hud hud, int vw, int vh) {
        Player p = mc.player;
        int bw = 214, bh = 34;
        int x = (vw - bw) / 2 + hud.offX[Hud.PLAYER];
        int y = vh - 78 + hud.offY[Hud.PLAYER];
        glass(g, x, y, bw, bh, 9);

        int gw = (bw - 28) / 2;
        float hp = p.getHealth();
        group(g, x + 10, y + 6, gw, "HP", String.format("%.0f", hp), hp / Math.max(1f, p.getMaxHealth()), Ui.RED);
        int food = p.getFoodData().getFoodLevel();
        group(g, x + 18 + gw, y + 6, gw, "Food", String.valueOf(food), food / 20.0, 0xFFFB923C);
        reg(g, Hud.PLAYER, x, y, bw, bh);
    }

    private static void group(GuiGraphicsExtractor g, int x, int y, int w, String label, String value, double ratio, int color) {
        Ui.text(g, label, x, y, Ui.DIM);
        Ui.right(g, value, x + w, y, Ui.TEXT);
        thinBar(g, x, y + 16, w, 4, ratio, color);
    }

    /** Броня: прочность каждой части. */
    private static void armor(GuiGraphicsExtractor g, Minecraft mc, Hud hud, int vw, int vh) {
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        String[] names = {"Helmet", "Chest", "Legs", "Boots"};
        int bw = 160, bh = 30 + 4 * 18 + 2;
        int x = vw - bw - 6 + hud.offX[Hud.ARMOR];
        int y = vh - bh - 34 + hud.offY[Hud.ARMOR];
        glass(g, x, y, bw, bh, 9);
        head(g, "Armor", null, x, y, bw);
        int ty = y + 29;
        for (int i = 0; i < 4; i++) {
            ItemStack s = mc.player.getItemBySlot(slots[i]);
            String value;
            int color;
            double frac;
            if (s.isEmpty()) {
                value = "-";
                color = Ui.DIM;
                frac = 0;
            } else if (s.isDamageableItem() && s.getMaxDamage() > 0) {
                int pct = 100 - s.getDamageValue() * 100 / s.getMaxDamage();
                value = pct + "%";
                color = pct > 60 ? Ui.GREEN : pct > 30 ? Ui.YELLOW : Ui.RED;
                frac = pct / 100.0;
            } else {
                value = "ok";
                color = Ui.TEXT;
                frac = 1.0;
            }
            Ui.text(g, names[i], x + 10, ty, Ui.TEXT);
            Ui.right(g, value, x + bw - 10, ty, color);
            thinBar(g, x + 10, ty + 12, bw - 20, 2, frac, color);
            ty += 18;
        }
        reg(g, Hud.ARMOR, x, y, bw, bh);
    }

    /** Количество тотемов бессмертия в инвентаре и второй руке. */
    private static void totems(GuiGraphicsExtractor g, Minecraft mc, Hud hud, int vw, int vh) {
        Inventory inv = mc.player.getInventory();
        int n = 0;
        for (int i = 0; i < 36; i++) {
            ItemStack s = inv.getItem(i);
            if (s.is(Items.TOTEM_OF_UNDYING)) n += s.getCount();
        }
        ItemStack off = mc.player.getOffhandItem();
        if (off.is(Items.TOTEM_OF_UNDYING)) n += off.getCount();

        int bw = 160, bh = 24;
        int x = vw - bw - 6 + hud.offX[Hud.TOTEMS];
        int y = vh - bh - 6 + hud.offY[Hud.TOTEMS];
        glass(g, x, y, bw, bh, 9);
        Ui.rrect(g, x + 8, y + 7, 3, 10, 1, n > 0 ? Ui.GREEN : Ui.RED);
        Ui.text(g, "Totems", x + 16, y + 7, Ui.TEXT);
        String c = String.valueOf(n);
        int cw = Ui.width(c) + 12;
        Ui.rrect(g, x + bw - 8 - cw, y + 5, cw, 14, 7, n > 0 ? 0x334ADE80 : 0x33F87171);
        Ui.centered(g, c, x + bw - 8 - cw / 2, y + 7, Ui.TEXT);
        reg(g, Hud.TOTEMS, x, y, bw, bh);
    }

    /** Staff: игроки в режиме наблюдателя из списка игроков. */
    private static void personal(GuiGraphicsExtractor g, Minecraft mc, Hud hud, int vw) {
        List<String> names = new ArrayList<>();
        var conn = mc.getConnection();
        if (conn != null) {
            for (PlayerInfo info : conn.getOnlinePlayers()) {
                if (info.getGameMode() == GameType.SPECTATOR) names.add(info.getProfile().name());
            }
        }
        if (names.isEmpty() && !editing) return;

        int rows = Math.max(1, names.size());
        int bw = 160, bh = 30 + rows * 14 + 4;
        int x = vw - bw - 6 + hud.offX[Hud.PERSONAL];
        int y = 40 + hud.offY[Hud.PERSONAL];
        glass(g, x, y, bw, bh, 9);
        head(g, "Staff", String.valueOf(names.size()), x, y, bw);
        int ty = y + 29;
        if (names.isEmpty()) {
            Ui.text(g, "none", x + 10, ty, Ui.DIM);
        }
        for (String n : names) {
            Ui.text(g, cut(n, 20), x + 10, ty, Ui.TEXT);
            ty += 14;
        }
        reg(g, Hud.PERSONAL, x, y, bw, bh);
    }
}
