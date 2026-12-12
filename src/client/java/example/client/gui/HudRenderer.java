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
 * Отрисовка панелей HUD в едином современном стиле (скруглённые карточки,
 * шрифт мода). При открытом чате (T) или в редакторе панели можно перетаскивать.
 */
public final class HudRenderer {
    private HudRenderer() {}

    private static final int N = Hud.COUNT;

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
        if (hud.is(Hud.BINDS)) binds(g, hud, w, h);
        if (hud.is(Hud.WORLD)) world(g, mc, hud, h);
        if (hud.is(Hud.PLAYER)) player(g, mc, hud, h);
        if (hud.is(Hud.ARMOR)) armor(g, mc, hud, w, h);
        if (hud.is(Hud.TOTEMS)) totems(g, mc, hud, w, h);
        if (hud.is(Hud.PERSONAL)) personal(g, mc, hud);

        if (editing && scr instanceof ChatScreen) {
            String hint = String.format("HUD edit: drag panels  [mouse %.0f,%.0f L=%s]",
                dbgX, dbgY, dbgDown ? "1" : "0");
            Ui.centered(g, hint, w / 2, 28, Ui.DIM);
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
        if (editing) {
            Ui.rrect(g, x - 1, y - 1, w + 2, h + 2, 8, idx == dragging ? 0x558B7CFF : 0x22FFFFFF);
        }
    }

    // ---------------- Вспомогательное ----------------

    private static void card(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        Ui.rrect(g, x, y, w, h, 7, Ui.HUD_BG);
    }

    private static void title(GuiGraphicsExtractor g, String s, int x, int y) {
        Ui.text(g, s, x + 8, y + 5, Ui.ACCENT);
    }

    private static String cut(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max - 1) + ".";
    }

    // ---------------- Панели ----------------

    /** Динамический остров: ник и FPS, при переключении модуля - уведомление. */
    private static void island(GuiGraphicsExtractor g, Minecraft mc, Hud hud, int w) {
        boolean noteOn = System.currentTimeMillis() < noteUntil;
        String text = noteOn ? note : mc.player.getName().getString() + "   " + fps + " FPS";
        int tw = Ui.width(text) + 36;
        int x = (w - tw) / 2 + hud.offX[Hud.ISLAND];
        int y = 6 + hud.offY[Hud.ISLAND];
        Ui.rrect(g, x, y, tw, 20, 10, 0xD0101018);
        Ui.rrect(g, x + 8, y + 7, 6, 6, 3, noteOn ? Ui.GREEN : Ui.ACCENT);
        Ui.text(g, text, x + 20, y + 5, Ui.TEXT);
        reg(g, Hud.ISLAND, x, y, tw, 20);
    }

    /** Активные эффекты. */
    private static void effects(GuiGraphicsExtractor g, Minecraft mc, Hud hud, int w) {
        Collection<MobEffectInstance> list = mc.player.getActiveEffects();
        if (list.isEmpty() && !editing) return;
        int rows = Math.max(1, list.size());
        int bw = 136, bh = 22 + rows * 12 + 4;
        int x = w - bw - 6 + hud.offX[Hud.EFFECTS];
        int y = 34 + hud.offY[Hud.EFFECTS];
        card(g, x, y, bw, bh);
        title(g, "Effects", x, y);
        int ty = y + 21;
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
            Ui.text(g, cut(name, 15), x + 8, ty, Ui.TEXT);
            Ui.right(g, time, x + bw - 8, ty, Ui.DIM);
            ty += 12;
        }
        reg(g, Hud.EFFECTS, x, y, bw, bh);
    }

    /** Клавиши WASD и кнопки мыши. */
    private static void keys(GuiGraphicsExtractor g, Minecraft mc, Hud hud, int h) {
        int x = 8 + hud.offX[Hud.KEYS];
        int y = h / 2 - 30 + hud.offY[Hud.KEYS];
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

        int bw = 132, bh = 46;
        int x = w / 2 + 16 + hud.offX[Hud.TARGET];
        int y = h / 2 + 16 + hud.offY[Hud.TARGET];
        card(g, x, y, bw, bh);
        if (t == null) {
            title(g, "Target", x, y);
            reg(g, Hud.TARGET, x, y, bw, bh);
            return;
        }
        Ui.text(g, cut(t.getName().getString(), 16), x + 8, y + 6, Ui.TEXT);

        float hp = t.getHealth();
        float max = Math.max(1f, t.getMaxHealth());
        float ratio = Math.max(0f, Math.min(1f, hp / max));
        int color = ratio > 0.6f ? Ui.GREEN : ratio > 0.3f ? Ui.YELLOW : Ui.RED;
        Ui.rrect(g, x + 8, y + 22, bw - 16, 6, 3, 0x40FFFFFF);
        int fw = (int) ((bw - 16) * ratio);
        if (fw > 0) Ui.rrect(g, x + 8, y + 22, Math.max(fw, 6), 6, 3, color);
        String info = String.format("%.1f HP   %.1f m", hp + t.getAbsorptionAmount(), me.distanceTo(t));
        Ui.text(g, info, x + 8, y + 31, Ui.DIM);
        reg(g, Hud.TARGET, x, y, bw, bh);
    }

    /** Бинды: клавиши, назначенные на функции (включённые подсвечены). */
    private static void binds(GuiGraphicsExtractor g, Hud hud, int w, int h) {
        List<Module> bound = new ArrayList<>();
        for (Module m : ModuleManager.ALL) {
            if (m.key >= 0) bound.add(m);
        }
        int bw = 136, bh = 22 + Math.max(1, bound.size()) * 14 + 4;
        int x = w - bw - 6 + hud.offX[Hud.BINDS];
        int y = h / 2 - 40 + hud.offY[Hud.BINDS];
        card(g, x, y, bw, bh);
        title(g, "Binds", x, y);
        int ty = y + 21;
        if (bound.isEmpty()) {
            Ui.text(g, "none", x + 8, ty, Ui.DIM);
        }
        for (Module m : bound) {
            String k = KeyNames.of(m.key);
            int kw = Ui.width(k) + 10;
            Ui.text(g, m.name, x + 8, ty, m.isEnabled() ? Ui.GREEN : Ui.TEXT);
            Ui.rrect(g, x + bw - 8 - kw, ty - 2, kw, 13, 4, 0x33FFFFFF);
            Ui.centered(g, k, x + bw - 8 - kw / 2, ty, Ui.TEXT);
            ty += 14;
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

    /** Игрок: здоровье, голод, скорость. */
    private static void player(GuiGraphicsExtractor g, Minecraft mc, Hud hud, int h) {
        Player p = mc.player;
        Vec3 v = p.getDeltaMovement();
        double speed = Math.sqrt(v.x * v.x + v.z * v.z) * 20.0;
        int bw = 170, bh = 36;
        int x = 6 + hud.offX[Hud.PLAYER];
        int y = h - bh * 2 - 12 + hud.offY[Hud.PLAYER];
        card(g, x, y, bw, bh);
        Ui.text(g, String.format("HP %.1f    Food %d", p.getHealth(), p.getFoodData().getFoodLevel()),
            x + 8, y + 6, Ui.TEXT);
        Ui.text(g, String.format("%.1f blocks/s", speed), x + 8, y + 20, Ui.DIM);
        reg(g, Hud.PLAYER, x, y, bw, bh);
    }

    /** Броня и прочность. */
    private static void armor(GuiGraphicsExtractor g, Minecraft mc, Hud hud, int w, int h) {
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        String[] names = {"Helmet", "Chest", "Legs", "Boots"};
        int bw = 136, bh = 22 + 4 * 13 + 4;
        int x = w - bw - 6 + hud.offX[Hud.ARMOR];
        int y = h - bh - 36 + hud.offY[Hud.ARMOR];
        card(g, x, y, bw, bh);
        title(g, "Armor", x, y);
        int ty = y + 21;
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

        int bw = 136, bh = 22;
        int x = w - bw - 6 + hud.offX[Hud.TOTEMS];
        int y = h - bh - 8 + hud.offY[Hud.TOTEMS];
        card(g, x, y, bw, bh);
        Ui.text(g, "Totems", x + 8, y + 6, Ui.TEXT);
        Ui.right(g, String.valueOf(n), x + bw - 8, y + 6, n > 0 ? Ui.GREEN : Ui.RED);
        reg(g, Hud.TOTEMS, x, y, bw, bh);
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
        int bw = 140, bh = 22 + rows * 12 + 4;
        int x = 8 + hud.offX[Hud.PERSONAL];
        int y = 76 + hud.offY[Hud.PERSONAL];
        card(g, x, y, bw, bh);
        title(g, "Staff (spectators)", x, y);
        int ty = y + 21;
        if (names.isEmpty()) {
            Ui.text(g, "none", x + 8, ty, Ui.DIM);
        }
        for (String n : names) {
            Ui.text(g, cut(n, 18), x + 8, ty, Ui.TEXT);
            ty += 12;
        }
        reg(g, Hud.PERSONAL, x, y, bw, bh);
    }
}
