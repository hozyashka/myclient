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
 * HUD по образцу современных клиентов: мелкий аккуратный текст, почти прозрачные
 * тёмные карточки с едва заметной кромкой, тонкие индикаторы, кольца-таймеры и
 * пиксельные иконки. Базовый масштаб BASE делает его мельче интерфейса меню;
 * настройка Size в меню HUD умножает его. Позиции панелей перетаскиваются
 * в чате (T), клавишей редактора HUD (Right Ctrl) или кнопкой Edit positions.
 * Координаты ниже - в единицах HUD (экран делится на итоговый масштаб).
 */
public final class HudRenderer {
    private HudRenderer() {}

    private static final int N = Hud.COUNT;
    /** Базовый масштаб HUD относительно меню (при Size = 1.0). */
    private static final double BASE = 0.62;

    // Цвета HUD
    private static final int CARD = 0x8C0B0C10;
    private static final int EDGE = 0x26FFFFFF;
    private static final int WHITE = 0xFFEDEDF0;
    private static final int GREY = 0xFF9C9CA8;
    private static final int DOT = 0xFFFF5D6C;
    private static final int PINK = 0xFFFF7EB6;
    private static final int HP_RED = 0xFFE5484D;
    private static final int FOOD_ORANGE = 0xFFF59E0B;

    // Уведомления под островом
    private record Toast(String name, boolean on, long time) {}
    private static final List<Toast> TOASTS = new ArrayList<>();
    private static final long TOAST_LIFE = 2200, TOAST_FADE = 300;

    // Счётчик FPS
    private static int frames, fps;
    private static long lastFps = System.currentTimeMillis();

    // Максимальная длительность каждого эффекта (для кольца остатка)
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
        double k = hud.scale.value * BASE;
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
        if (hud.is(Hud.EFFECTS)) effects(g, mc, hud, vw, vh);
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
            Ui.centered(g, hint, vw / 2, vh - 150, WHITE);
            Ui.centered(g, "chat hooks: render " + dbgRender + "  click " + dbgClick, vw / 2, vh - 138, GREY);
        }
    }

    // ---------------- Перетаскивание ----------------

    public static boolean isDragging() { return dragging >= 0; }

    /** Берёт панель под курсором. Координаты мыши - в единицах интерфейса (без масштаба HUD). */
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
            Ui.rrect(g, x - 2, y - 2, w + 4, h + 4, 8, idx == dragging ? 0x55FF5D6C : 0x30FFFFFF);
        }
    }

    // ---------------- Оформление ----------------

    private static void card(GuiGraphicsExtractor g, int x, int y, int w, int h, int r) {
        card(g, x, y, w, h, r, 1.0);
    }

    private static void card(GuiGraphicsExtractor g, int x, int y, int w, int h, int r, double f) {
        Ui.rrect(g, x, y, w, h, r, Ui.alpha(EDGE, f));
        Ui.rrect(g, x + 1, y + 1, w - 2, h - 2, Math.max(0, r - 1), Ui.alpha(CARD, f));
    }

    private static String cut(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max - 1) + ".";
    }

    private static void thin(GuiGraphicsExtractor g, int x, int y, int w, int h, double ratio, int color) {
        ratio = Math.max(0.0, Math.min(1.0, ratio));
        Ui.rrect(g, x, y, w, h, h / 2, 0x33FFFFFF);
        int fw = (int) (w * ratio);
        if (fw > 0) Ui.rrect(g, x, y, Math.max(fw, h), h, h / 2, color);
    }

    private static int segment(GuiGraphicsExtractor g, String[] icon, int iconColor, String text, int cx, int y, int h, int textColor) {
        Ui.icon(g, icon, cx, y + (h - icon.length) / 2, 1.0, iconColor);
        Ui.text(g, text, cx + 13, y + (h - 9) / 2, textColor);
        return cx + 13 + Ui.width(text);
    }

    // ---------------- Панели ----------------

    /** Остров: клиент, ник, пинг, FPS (с иконками). Под ним уведомления о включении функций. */
    private static void island(GuiGraphicsExtractor g, Minecraft mc, Hud hud, int vw) {
        String user = mc.player.getName().getString();
        int ping = 0;
        var conn = mc.getConnection();
        if (conn != null) {
            PlayerInfo info = conn.getPlayerInfo(mc.player.getUUID());
            if (info != null) ping = info.getLatency();
        }
        String brand = "MyClient", pingS = ping + " ms", fpsS = fps + " fps";

        int pad = 12, gap = 16, bh = 20;
        int tw = pad * 2 + 4 * 13 + Ui.width(brand) + Ui.width(user) + Ui.width(pingS) + Ui.width(fpsS) + 3 * gap;
        int x = (vw - tw) / 2 + hud.offX[Hud.ISLAND];
        int y = 26 + hud.offY[Hud.ISLAND];

        card(g, x, y, tw, bh, 7);
        int cx = x + pad;
        cx = segment(g, Icons.FLOWER, PINK, brand, cx, y, bh, WHITE) + gap;
        cx = segment(g, Icons.USER, GREY, user, cx, y, bh, WHITE) + gap;
        cx = segment(g, Icons.PING, GREY, pingS, cx, y, bh, WHITE) + gap;
        segment(g, Icons.MONITOR, GREY, fpsS, cx, y, bh, WHITE);
        reg(g, Hud.ISLAND, x, y, tw, bh);

        // Уведомления
        long now = System.currentTimeMillis();
        int ty = y + bh + 10;
        int mid = x + tw / 2;
        int statusW = Ui.width("Disabled");
        for (Iterator<Toast> it = TOASTS.iterator(); it.hasNext(); ) {
            Toast t = it.next();
            long age = now - t.time();
            if (age > TOAST_LIFE) {
                it.remove();
                continue;
            }
            double f = age > TOAST_LIFE - TOAST_FADE ? (TOAST_LIFE - age) / (double) TOAST_FADE : 1.0;
            int nameW = Ui.width(t.name());
            int bw = 10 + 5 + 6 + nameW + 12 + statusW + 12 + 10 + 8;
            int bx = mid - bw / 2;
            card(g, bx, ty, bw, 22, 7, f);
            Ui.rrect(g, bx + 10, ty + 9, 5, 5, 2, Ui.alpha(DOT, f));
            Ui.text(g, t.name(), bx + 21, ty + 6, Ui.alpha(WHITE, f));
            Ui.text(g, t.on() ? "Enabled" : "Disabled", bx + 21 + nameW + 12, ty + 6, Ui.alpha(GREY, f));
            double left = 1.0 - age / (double) TOAST_LIFE;
            Ui.ring(g, bx + bw - 14, ty + 11, 4.5, 1.2, Ui.alpha(0x33FFFFFF, f));
            Ui.arc(g, bx + bw - 14, ty + 11, 4.5, 1.2, left, Ui.alpha(0xCCFFFFFF, f));
            ty += 34;
        }
    }

    /** Potions: заголовок со счётчиком, эффекты с кольцом остатка времени. */
    private static void effects(GuiGraphicsExtractor g, Minecraft mc, Hud hud, int vw, int vh) {
        Collection<MobEffectInstance> list = mc.player.getActiveEffects();
        if (list.isEmpty() && !editing) return;
        int rows = Math.max(1, list.size());
        int bw = 136, bh = 22 + rows * 17 + 3;
        int x = 24 + hud.offX[Hud.EFFECTS];
        int y = (int) (vh * 0.36) + hud.offY[Hud.EFFECTS];
        card(g, x, y, bw, bh, 7);
        Ui.icon(g, Icons.FLASK, x + 9, y + 6, 1.0, GREY);
        Ui.text(g, "Potions", x + 21, y + 5, WHITE);
        Ui.right(g, String.valueOf(list.size()), x + bw - 10, y + 5, GREY);
        int ty = y + 22;
        if (list.isEmpty()) {
            Ui.text(g, "none", x + 10, ty + 2, GREY);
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
            Ui.rrect(g, x + 9, ty + 2, 11, 11, 3, Ui.alpha(color, 0.85));
            Ui.text(g, cut(name, 15), x + 25, ty + 3, WHITE);
            Ui.right(g, time, x + bw - 26, ty + 3, GREY);
            Ui.ring(g, x + bw - 14, ty + 8, 4.5, 1.2, 0x33FFFFFF);
            Ui.arc(g, x + bw - 14, ty + 8, 4.5, 1.2, frac, 0xCCFFFFFF);
            ty += 17;
        }
        reg(g, Hud.EFFECTS, x, y, bw, bh);
    }

    /** Клавиши WASD и кнопки мыши. */
    private static void keys(GuiGraphicsExtractor g, Minecraft mc, Hud hud, int vh) {
        int x = 24 + hud.offX[Hud.KEYS];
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
        Ui.rrect(g, x, y, w, 19, 6, EDGE);
        Ui.rrect(g, x + 1, y + 1, w - 2, 17, 5, down ? 0xCCFFFFFF : CARD);
        Ui.centered(g, label, x + w / 2, y + 5, down ? 0xFF101014 : GREY);
    }

    /** Цель: аватар, ник, "+поглощение" и кольцо здоровья с числом. */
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

        int bw = 150, bh = 40;
        int x = vw / 2 - 64 + hud.offX[Hud.TARGET];
        int y = vh / 2 + 36 + hud.offY[Hud.TARGET];
        card(g, x, y, bw, bh, 8);
        if (t == null) {
            Ui.text(g, "Target", x + 14, y + 15, GREY);
            reg(g, Hud.TARGET, x, y, bw, bh);
            return;
        }

        String name = t.getName().getString();
        int hue = (name.hashCode() & 0x7FFFFFFF) % 6;
        int[] avatarColors = {0xFFE0824B, 0xFF5B9BD5, 0xFF6BBF59, 0xFFB06BD6, 0xFFD65B7A, 0xFFD6B04B};
        Ui.rrect(g, x + 6, y + 6, 28, 28, 7, avatarColors[hue]);
        Ui.centered(g, name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase(), x + 20, y + 15, 0xFF101014);

        Ui.text(g, cut(name, 12), x + 42, y + 7, WHITE);
        Ui.text(g, "+" + Math.round(t.getAbsorptionAmount()), x + 42, y + 21, GREY);

        double ratio = Math.max(0.0, Math.min(1.0, t.getHealth() / Math.max(1f, t.getMaxHealth())));
        double rx = x + bw - 22, ry = y + bh / 2.0;
        Ui.ring(g, rx, ry, 12, 1.5, 0x33FFFFFF);
        Ui.arc(g, rx, ry, 12, 1.5, ratio, 0xDDFFFFFF);
        Ui.centered(g, String.valueOf(Math.round(t.getHealth())), (int) rx, (int) ry - 5, WHITE);
        reg(g, Hud.TARGET, x, y, bw, bh);
    }

    /** Keybinds: функции с назначенными клавишами. */
    private static void binds(GuiGraphicsExtractor g, Hud hud, int vw, int vh) {
        List<Module> bound = new ArrayList<>();
        for (Module m : ModuleManager.ALL) {
            if (m.key >= 0) bound.add(m);
        }
        int bw = 98, bh = 22 + Math.max(1, bound.size()) * 15 + 3;
        int x = (int) (vw * 0.675) + hud.offX[Hud.BINDS];
        int y = (int) (vh * 0.32) + hud.offY[Hud.BINDS];
        card(g, x, y, bw, bh, 7);
        Ui.icon(g, Icons.KEYBOARD, x + 9, y + 7, 1.0, GREY);
        Ui.text(g, "Keybinds", x + 22, y + 5, WHITE);
        Ui.right(g, String.valueOf(bound.size()), x + bw - 9, y + 5, GREY);
        int ty = y + 22;
        if (bound.isEmpty()) {
            Ui.text(g, "none", x + 10, ty, GREY);
        }
        for (Module m : bound) {
            Ui.icon(g, Icons.CROSS, x + 10, ty + 2, 1.0, m.isEnabled() ? DOT : GREY);
            Ui.text(g, m.name, x + 21, ty, WHITE);
            Ui.right(g, KeyNames.of(m.key), x + bw - 9, ty, GREY);
            ty += 15;
        }
        reg(g, Hud.BINDS, x, y, bw, bh);
    }

    /** Мир: координаты, направление, игроков вокруг. */
    private static void world(GuiGraphicsExtractor g, Minecraft mc, Hud hud, int vh) {
        Player p = mc.player;
        int bw = 140, bh = 32;
        int x = 24 + hud.offX[Hud.WORLD];
        int y = vh - bh - 10 + hud.offY[Hud.WORLD];
        card(g, x, y, bw, bh, 7);
        Ui.text(g, String.format("XYZ  %.0f  %.0f  %.0f", p.getX(), p.getY(), p.getZ()), x + 10, y + 5, WHITE);
        Ui.text(g, p.getDirection().getName() + "  |  " + mc.level.players().size() + " players",
            x + 10, y + 18, GREY);
        reg(g, Hud.WORLD, x, y, bw, bh);
    }

    /** Здоровье и голод: иконка, тонкая линия, число (как над хотбаром в образце). */
    private static void vitals(GuiGraphicsExtractor g, Minecraft mc, Hud hud, int vw, int vh) {
        Player p = mc.player;
        String hp = String.valueOf(Math.round(p.getHealth()));
        String food = String.valueOf(p.getFoodData().getFoodLevel());
        int bar = 92, wHp = Ui.width(hp), wFood = Ui.width(food);

        int total = 9 + 6 + bar + 6 + wHp + 26 + wFood + 6 + bar + 6 + 9;
        int rowH = 12;
        int x = (vw - total) / 2 + hud.offX[Hud.PLAYER];
        int y = vh - 84 + hud.offY[Hud.PLAYER];

        int cx = x;
        Ui.icon(g, Icons.HEART, cx, y + 2, 1.0, HP_RED);
        cx += 9 + 6;
        thin(g, cx, y + 5, bar, 2, p.getHealth() / Math.max(1f, p.getMaxHealth()), HP_RED);
        cx += bar + 6;
        Ui.text(g, hp, cx, y + 1, WHITE);
        cx += wHp + 26;
        Ui.text(g, food, cx, y + 1, WHITE);
        cx += wFood + 6;
        thin(g, cx, y + 5, bar, 2, p.getFoodData().getFoodLevel() / 20.0, FOOD_ORANGE);
        cx += bar + 6;
        Ui.icon(g, Icons.FOOD, cx, y + 2, 1.0, FOOD_ORANGE);
        reg(g, Hud.PLAYER, x - 6, y - 4, total + 12, rowH + 8);
    }

    /** Броня: прочность каждой части. */
    private static void armor(GuiGraphicsExtractor g, Minecraft mc, Hud hud, int vw, int vh) {
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        String[] names = {"Helmet", "Chest", "Legs", "Boots"};
        int bw = 120, bh = 22 + 4 * 16 + 3;
        int x = vw - bw - 24 + hud.offX[Hud.ARMOR];
        int y = vh - bh - 40 + hud.offY[Hud.ARMOR];
        card(g, x, y, bw, bh, 7);
        Ui.text(g, "Armor", x + 10, y + 5, WHITE);
        int ty = y + 22;
        for (int i = 0; i < 4; i++) {
            ItemStack s = mc.player.getItemBySlot(slots[i]);
            String value;
            int color;
            double frac;
            if (s.isEmpty()) {
                value = "-";
                color = GREY;
                frac = 0;
            } else if (s.isDamageableItem() && s.getMaxDamage() > 0) {
                int pct = 100 - s.getDamageValue() * 100 / s.getMaxDamage();
                value = pct + "%";
                color = pct > 60 ? 0xFF4ADE80 : pct > 30 ? 0xFFFACC15 : 0xFFF87171;
                frac = pct / 100.0;
            } else {
                value = "ok";
                color = WHITE;
                frac = 1.0;
            }
            Ui.text(g, names[i], x + 10, ty, WHITE);
            Ui.right(g, value, x + bw - 10, ty, color);
            thin(g, x + 10, ty + 11, bw - 20, 2, frac, color);
            ty += 16;
        }
        reg(g, Hud.ARMOR, x, y, bw, bh);
    }

    /** Тотемы бессмертия в инвентаре и второй руке. */
    private static void totems(GuiGraphicsExtractor g, Minecraft mc, Hud hud, int vw, int vh) {
        Inventory inv = mc.player.getInventory();
        int n = 0;
        for (int i = 0; i < 36; i++) {
            ItemStack s = inv.getItem(i);
            if (s.is(Items.TOTEM_OF_UNDYING)) n += s.getCount();
        }
        ItemStack off = mc.player.getOffhandItem();
        if (off.is(Items.TOTEM_OF_UNDYING)) n += off.getCount();

        int bw = 120, bh = 20;
        int x = vw - bw - 24 + hud.offX[Hud.TOTEMS];
        int y = vh - bh - 10 + hud.offY[Hud.TOTEMS];
        card(g, x, y, bw, bh, 7);
        Ui.text(g, "Totems", x + 10, y + 5, WHITE);
        Ui.right(g, String.valueOf(n), x + bw - 10, y + 5, n > 0 ? 0xFF4ADE80 : 0xFFF87171);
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
        int bw = 120, bh = 22 + rows * 14 + 3;
        int x = vw - bw - 24 + hud.offX[Hud.PERSONAL];
        int y = 40 + hud.offY[Hud.PERSONAL];
        card(g, x, y, bw, bh, 7);
        Ui.text(g, "Staff", x + 10, y + 5, WHITE);
        Ui.right(g, String.valueOf(names.size()), x + bw - 10, y + 5, GREY);
        int ty = y + 22;
        if (names.isEmpty()) {
            Ui.text(g, "none", x + 10, ty, GREY);
        }
        for (String n : names) {
            Ui.text(g, cut(n, 18), x + 10, ty, WHITE);
            ty += 14;
        }
        reg(g, Hud.PERSONAL, x, y, bw, bh);
    }
}
