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
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;

/**
 * Отрисовка панелей HUD. Какие панели показывать - решает модуль Hud.
 * При открытом чате (T) панели можно перетаскивать мышью, позиции сохраняются.
 */
public final class HudRenderer {
    private HudRenderer() {}

    private static final int N = Hud.COUNT;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int GRAY = 0xFFAAAAAA;
    private static final int PURPLE = 0xFF8B5CF6;

    // Уведомления для "динамического острова"
    private static String note = "";
    private static long noteUntil;

    // Счётчик FPS
    private static int frames, fps;
    private static long lastFps = System.currentTimeMillis();

    // Прямоугольники панелей прошлого кадра (для перетаскивания)
    private static final int[] RX = new int[N], RY = new int[N], RW = new int[N], RH = new int[N];
    private static final boolean[] SHOWN = new boolean[N];
    private static int dragging = -1, grabX, grabY, baseX, baseY;
    private static boolean prevDown;
    private static boolean editing;

    public static void notify(String text) {
        note = text;
        noteUntil = System.currentTimeMillis() + 2000;
    }

    public static void render(GuiGraphicsExtractor g, Minecraft mc) {
        Hud hud = ModuleManager.HUD;
        if (!hud.isEnabled() || mc.player == null || mc.level == null) {
            dragging = -1;
            return;
        }

        int w = mc.getWindow().getGuiScaledWidth();
        int h = mc.getWindow().getGuiScaledHeight();

        var scr = mc.gui.screen();
        editing = scr instanceof ChatScreen || scr instanceof HudEditScreen;
        handleMouse(mc, hud, w, h);
        Arrays.fill(SHOWN, false);

        frames++;
        long now = System.currentTimeMillis();
        if (now - lastFps >= 1000) {
            fps = frames;
            frames = 0;
            lastFps = now;
        }

        if (hud.is(Hud.ISLAND)) island(g, mc, hud, w);
        if (hud.is(Hud.EFFECTS)) effects(g, mc, hud, w);
        if (hud.is(Hud.KEYS)) keys(g, mc, hud, h);
        if (hud.is(Hud.TARGET)) target(g, mc, hud, w, h);
        if (hud.is(Hud.BINDS)) binds(g, mc, hud, w, h);
        if (hud.is(Hud.WORLD)) world(g, mc, hud, h);
        if (hud.is(Hud.PLAYER)) player(g, mc, hud, h);
        if (hud.is(Hud.ARMOR)) armor(g, mc, hud, w, h);
        if (hud.is(Hud.TOTEMS)) totems(g, mc, hud, w, h);
        if (hud.is(Hud.PERSONAL)) personal(g, mc, hud);

        if (editing) {
            String hint = mc.gui.screen() instanceof ChatScreen
                ? String.format("HUD edit: drag panels  [mouse %.0f,%.0f L=%s]", dbgX, dbgY, dbgDown ? "1" : "0")
                : "HUD edit";
            g.centeredText(mc.font, hint, w / 2, 24, GRAY);
        }
    }

    // ---------------- Перетаскивание ----------------

    private static double dbgX, dbgY;
    private static boolean dbgDown;

    public static boolean isDragging() { return dragging >= 0; }

    /** Берёт панель под курсором. Координаты - в пикселях интерфейса. */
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

    /** Перетаскивание в чате: положение мыши и кнопка читаются напрямую. */
    private static void handleMouse(Minecraft mc, Hud hud, int w, int h) {
        if (!editing) {
            endDrag();
            prevDown = false;
            return;
        }
        // В редакторе HUD перетаскивание ведёт сам экран
        if (!(mc.gui.screen() instanceof ChatScreen)) {
            prevDown = false;
            return;
        }

        double mx = mc.mouseHandler.xpos() * w / mc.getWindow().getScreenWidth();
        double my = mc.mouseHandler.ypos() * h / mc.getWindow().getScreenHeight();
        boolean down = mc.mouseHandler.isLeftPressed();
        dbgX = mx;
        dbgY = my;
        dbgDown = down;

        if (down && !prevDown) beginDrag(mx, my);
        if (down && dragging >= 0) dragTo(mx, my, w, h);
        if (!down && dragging >= 0) endDrag();
        prevDown = down;
    }

    private static void reg(GuiGraphicsExtractor g, int idx, int x, int y, int w, int h) {
        RX[idx] = x;
        RY[idx] = y;
        RW[idx] = w;
        RH[idx] = h;
        SHOWN[idx] = true;
        if (editing) g.outline(x, y, w, h, idx == dragging ? PURPLE : 0x88FFFFFF);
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

    /** Динамический остров: ник и FPS, а при переключении модуля - уведомление. */
    private static void island(GuiGraphicsExtractor g, Minecraft mc, Hud hud, int w) {
        String text = System.currentTimeMillis() < noteUntil
            ? note
            : mc.player.getName().getString() + "  |  " + fps + " FPS";
        int tw = mc.font.width(text) + 20;
        int x = (w - tw) / 2 + hud.offX[Hud.ISLAND];
        int y = 4 + hud.offY[Hud.ISLAND];
        pill(g, x, y, tw, 14, 0xCC000000);
        g.centeredText(mc.font, text, x + tw / 2, y + 3, WHITE);
        reg(g, Hud.ISLAND, x, y, tw, 14);
    }

    /** Активные эффекты. */
    private static void effects(GuiGraphicsExtractor g, Minecraft mc, Hud hud, int w) {
        Collection<MobEffectInstance> list = mc.player.getActiveEffects();
        if (list.isEmpty() && !editing) return;
        int rows = Math.max(1, list.size());
        int bw = 120, bh = rows * 10 + 8;
        int x = w - 124 + hud.offX[Hud.EFFECTS];
        int y = 24 + hud.offY[Hud.EFFECTS];
        box(g, x, y, bw, bh);
        int ty = y + 4;
        if (list.isEmpty()) {
            g.text(mc.font, "Effects", x + 4, ty, GRAY, true);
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
            g.text(mc.font, cut(name, 16), x + 4, ty, WHITE, true);
            g.text(mc.font, time, x + bw - 4 - mc.font.width(time), ty, GRAY, true);
            ty += 10;
        }
        reg(g, Hud.EFFECTS, x, y, bw, bh);
    }

    /** Клавиши WASD и кнопки мыши. */
    private static void keys(GuiGraphicsExtractor g, Minecraft mc, Hud hud, int h) {
        int x = 8 + hud.offX[Hud.KEYS];
        int y = h / 2 - 20 + hud.offY[Hud.KEYS];
        key(g, mc, x + 18, y, 16, "W", mc.options.keyUp.isDown());
        key(g, mc, x, y + 18, 16, "A", mc.options.keyLeft.isDown());
        key(g, mc, x + 18, y + 18, 16, "S", mc.options.keyDown.isDown());
        key(g, mc, x + 36, y + 18, 16, "D", mc.options.keyRight.isDown());
        key(g, mc, x, y + 36, 26, "LMB", mc.options.keyAttack.isDown());
        key(g, mc, x + 26, y + 36, 26, "RMB", mc.options.keyUse.isDown());
        reg(g, Hud.KEYS, x, y, 52, 52);
    }

    private static void key(GuiGraphicsExtractor g, Minecraft mc, int x, int y, int w, String label, boolean down) {
        g.fill(x, y, x + w, y + 16, down ? 0xCC8B5CF6 : 0x99000000);
        g.centeredText(mc.font, label, x + w / 2, y + 4, WHITE);
    }

    /** Цель: игрок под прицелом или ближайший в 8 блоках. */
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

        int x = w / 2 + 14 + hud.offX[Hud.TARGET];
        int y = h / 2 + 14 + hud.offY[Hud.TARGET];
        box(g, x, y, 116, 34);
        if (t == null) {
            g.text(mc.font, "Target", x + 4, y + 3, GRAY, true);
            reg(g, Hud.TARGET, x, y, 116, 34);
            return;
        }
        g.text(mc.font, cut(t.getName().getString(), 18), x + 4, y + 3, WHITE, true);

        float hp = t.getHealth();
        float max = Math.max(1f, t.getMaxHealth());
        float ratio = Math.max(0f, Math.min(1f, hp / max));
        int color = ratio > 0.6f ? 0xFF55FF55 : ratio > 0.3f ? 0xFFFFFF55 : 0xFFFF5555;
        g.fill(x + 4, y + 14, x + 112, y + 18, 0xFF333333);
        g.fill(x + 4, y + 14, x + 4 + (int) (108 * ratio), y + 18, color);
        String info = String.format("%.1f HP  %.1f m", hp + t.getAbsorptionAmount(), me.distanceTo(t));
        g.text(mc.font, info, x + 4, y + 22, GRAY, true);
        reg(g, Hud.TARGET, x, y, 116, 34);
    }

    /** Бинды: клавиши, назначенные на функции (включённые подсвечены). */
    private static void binds(GuiGraphicsExtractor g, Minecraft mc, Hud hud, int w, int h) {
        List<Module> bound = new ArrayList<>();
        for (Module m : ModuleManager.ALL) {
            if (m.key >= 0) bound.add(m);
        }
        int bw = 120, bh = Math.max(1, bound.size()) * 10 + 18;
        int x = w - 124 + hud.offX[Hud.BINDS];
        int y = h / 2 - 40 + hud.offY[Hud.BINDS];
        box(g, x, y, bw, bh);
        g.text(mc.font, "Binds", x + 4, y + 3, PURPLE, true);
        int ty = y + 15;
        if (bound.isEmpty()) {
            g.text(mc.font, "none", x + 4, ty, GRAY, true);
        }
        for (Module m : bound) {
            String k = KeyNames.of(m.key);
            g.text(mc.font, m.name, x + 4, ty, m.isEnabled() ? 0xFF55FF55 : WHITE, true);
            g.text(mc.font, k, x + bw - 4 - mc.font.width(k), ty, GRAY, true);
            ty += 10;
        }
        reg(g, Hud.BINDS, x, y, bw, bh);
    }

    /** Мир: координаты, направление, игроков вокруг. */
    private static void world(GuiGraphicsExtractor g, Minecraft mc, Hud hud, int h) {
        Player p = mc.player;
        int x = 4 + hud.offX[Hud.WORLD];
        int y = h - 32 + hud.offY[Hud.WORLD];
        box(g, x, y, 150, 28);
        g.text(mc.font, String.format("XYZ: %.0f %.0f %.0f", p.getX(), p.getY(), p.getZ()),
            x + 4, y + 4, WHITE, true);
        g.text(mc.font, "Facing: " + p.getDirection().getName() + "  Players: " + mc.level.players().size(),
            x + 4, y + 16, GRAY, true);
        reg(g, Hud.WORLD, x, y, 150, 28);
    }

    /** Игрок: здоровье, голод, скорость. */
    private static void player(GuiGraphicsExtractor g, Minecraft mc, Hud hud, int h) {
        Player p = mc.player;
        Vec3 v = p.getDeltaMovement();
        double speed = Math.sqrt(v.x * v.x + v.z * v.z) * 20.0;
        int x = 4 + hud.offX[Hud.PLAYER];
        int y = h - 64 + hud.offY[Hud.PLAYER];
        box(g, x, y, 150, 28);
        g.text(mc.font, String.format("HP %.1f   Food %d", p.getHealth(), p.getFoodData().getFoodLevel()),
            x + 4, y + 4, WHITE, true);
        g.text(mc.font, String.format("Speed: %.1f b/s", speed), x + 4, y + 16, GRAY, true);
        reg(g, Hud.PLAYER, x, y, 150, 28);
    }

    /** Броня и прочность. */
    private static void armor(GuiGraphicsExtractor g, Minecraft mc, Hud hud, int w, int h) {
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        String[] names = {"Helmet", "Chest", "Legs", "Boots"};
        int x = w - 120 + hud.offX[Hud.ARMOR];
        int y = h - 74 + hud.offY[Hud.ARMOR];
        box(g, x, y, 116, 48);
        int ty = y + 4;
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
            g.text(mc.font, t, x + 4, ty, color, true);
            ty += 11;
        }
        reg(g, Hud.ARMOR, x, y, 116, 48);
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

        int x = w - 120 + hud.offX[Hud.TOTEMS];
        int y = h - 22 + hud.offY[Hud.TOTEMS];
        box(g, x, y, 116, 14);
        g.text(mc.font, "Totems: " + n, x + 4, y + 3, n > 0 ? WHITE : 0xFFFF5555, true);
        reg(g, Hud.TOTEMS, x, y, 116, 14);
    }

    /** Персонал: игроки в режиме наблюдателя из списка игроков. */
    private static void personal(GuiGraphicsExtractor g, Minecraft mc, Hud hud) {
        List<String> names = new ArrayList<>();
        var conn = mc.getConnection();
        if (conn != null) {
            for (PlayerInfo info : conn.getOnlinePlayers()) {
                if (info.getGameMode() == GameType.SPECTATOR) names.add(info.getProfile().name());
            }
        }
        if (names.isEmpty() && !editing) return;

        int rows = Math.max(1, names.size());
        int bw = 130, bh = rows * 10 + 18;
        int x = 4 + hud.offX[Hud.PERSONAL];
        int y = 68 + hud.offY[Hud.PERSONAL];
        box(g, x, y, bw, bh);
        g.text(mc.font, "Staff (spectators)", x + 4, y + 3, PURPLE, true);
        int ty = y + 15;
        if (names.isEmpty()) {
            g.text(mc.font, "none", x + 4, ty, GRAY, true);
        }
        for (String n : names) {
            g.text(mc.font, cut(n, 18), x + 4, ty, WHITE, true);
            ty += 10;
        }
        reg(g, Hud.PERSONAL, x, y, bw, bh);
    }
}
