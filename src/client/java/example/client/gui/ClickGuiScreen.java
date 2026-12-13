package example.client.gui;

import com.mojang.blaze3d.platform.InputConstants;
import example.client.module.BoolSetting;
import example.client.module.Category;
import example.client.module.Hud;
import example.client.module.KillAura;
import example.client.module.Module;
import example.client.module.ModuleManager;
import example.client.module.NumSetting;
import example.client.module.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.List;

/**
 * Меню в стиле HUD: пять раскрывающихся разделов (Combat, Movement, Visual,
 * Player, Client) в виде полупрозрачных карточек с мелким текстом.
 * Клик по заголовку раздела раскрывает или сворачивает его.
 * В разделе: ЛКМ по функции - вкл/выкл, СКМ - бинд, ПКМ - настройки.
 * Всё считается в единицах меню (экран / K), мышь пересчитывается.
 */
public class ClickGuiScreen extends Screen {
    /** Масштаб меню относительно обычного интерфейса. */
    private static final double K = 0.8;

    private static final Category[] CATS = Category.values();
    private static final String[][] CAT_ICONS = {Icons.SWORD, Icons.MOVE, Icons.EYE, Icons.USER, Icons.GEAR};

    private static final int GAP = 8, HEAD_H = 24, ROW_H = 20, ITEM_H = 18;

    // Окно настроек KillAura
    private static final int PW = 224, PH = 142, PAD = 14;
    // Окно настроек HUD
    private static final int HW = 300;
    // Окно общих настроек
    private static final int GW = 232;

    private Module binding;
    /** 0 - закрыто, 1 - KillAura, 2 - HUD, 3 - общие настройки модуля cur. */
    private int settings;
    /** 0 - нет, 1 - слайдер дальности, 2 - слайдер FOV (окно KillAura). */
    private int dragging;
    private Module cur;
    private NumSetting dragNum;
    private boolean dragHud;

    private int[] chipX, chipY, chipW;
    private int hudH;
    private int editY;
    private int sizeY;

    public ClickGuiScreen() { super(Component.literal("MyClient")); }

    @Override
    public boolean isPauseScreen() { return false; }

    // ---------------- Раскладка (единицы меню) ----------------

    private int vw() { return (int) (this.width / K); }
    private int vh() { return (int) (this.height / K); }

    private int colW() {
        int w = (vw() - 24 - (CATS.length - 1) * GAP) / CATS.length;
        return Math.max(92, Math.min(138, w));
    }
    private int left() { return (vw() - (CATS.length * colW() + (CATS.length - 1) * GAP)) / 2; }
    private int top() { return 40; }
    private int catX(int c) { return left() + c * (colW() + GAP); }
    private int rowY(int j) { return top() + HEAD_H + 4 + j * ROW_H; }

    private int pLeft() { return (vw() - PW) / 2; }
    private int pTop() { return (vh() - PH) / 2; }
    private int sx() { return pLeft() + PAD; }
    private int sw() { return PW - 2 * PAD; }

    private int modeY() { return pTop() + 30; }
    private int rangeSliderY() { return pTop() + 70; }
    private int fovSliderY() { return pTop() + 100; }
    private int showY() { return pTop() + 118; }

    private int hLeft() { return (vw() - HW) / 2; }
    private int hTop() { ensureChips(); return (vh() - hudH) / 2; }

    private int gH() {
        int h = 38;
        for (Setting s : cur.settings) h += s instanceof NumSetting ? 36 : 24;
        return h + 4;
    }
    private int gL() { return (vw() - GW) / 2; }
    private int gT() { return (vh() - gH()) / 2; }

    private void ensureChips() {
        if (chipX != null) return;
        int n = Hud.LABELS.length;
        chipX = new int[n];
        chipY = new int[n];
        chipW = new int[n];
        int x = PAD, y = 32, maxX = HW - PAD;
        for (int i = 0; i < n; i++) {
            int cw = Ui.width(Hud.LABELS[i]) + 20;
            if (x + cw > maxX && x > PAD) { x = PAD; y += 22; }
            chipX[i] = x;
            chipY[i] = y;
            chipW[i] = cw;
            x += cw + 6;
        }
        editY = y + 18 + 12;
        sizeY = editY + 18 + 12;
        hudH = sizeY + 34 + 8;
    }

    private static boolean hasSettings(Module m) {
        return m == ModuleManager.KILL_AURA || m == ModuleManager.HUD || !m.settings.isEmpty();
    }

    // ---------------- Отрисовка ----------------

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        super.extractRenderState(g, mx, my, delta);
        Ui.setUserScale(K);
        try {
            draw(g, (int) (mx / K), (int) (my / K));
        } finally {
            Ui.setUserScale(1.0);
        }
    }

    private void draw(GuiGraphicsExtractor g, int mx, int my) {
        int cw = colW();
        int totalW = CATS.length * cw + (CATS.length - 1) * GAP;

        Ui.icon(g, Icons.FLOWER, left(), 16, 1.0, 0xFFFF7EB6);
        Ui.text(g, "MyClient", left() + 14, 14, Ui.TEXT);
        Ui.right(g, "Click a section to open    LMB toggle    MMB bind    RMB settings",
            left() + totalW, 14, Ui.DIM);

        boolean covered = binding != null || settings != 0;
        for (int c = 0; c < CATS.length; c++) {
            List<Module> mods = ModuleManager.inCategory(CATS[c]);
            boolean open = ModuleManager.CAT_OPEN[c];
            int x = catX(c), y = top();
            int bodyH = open ? mods.size() * ROW_H + 6 : 0;

            Ui.panel(g, x, y, cw, HEAD_H + bodyH, 8, 0xB00B0C10, Ui.BORDER);

            boolean headHover = !covered && in(mx, my, x, y, cw, HEAD_H);
            if (headHover) Ui.rrect(g, x + 3, y + 3, cw - 6, HEAD_H - 6, 6, Ui.ROW);
            Ui.icon(g, CAT_ICONS[c], x + 10, y + (HEAD_H - CAT_ICONS[c].length) / 2, 1.0, Ui.DIM);
            Ui.text(g, CATS[c].label, x + 24, y + 7, Ui.TEXT);

            int on = 0;
            for (Module m : mods) if (m.isEnabled()) on++;
            Ui.right(g, on + "/" + mods.size(), x + cw - 24, y + 7, on > 0 ? Ui.ACCENT : Ui.DIM);
            Ui.arrow(g, x + cw - 12, y + HEAD_H / 2, open, Ui.DIM);

            if (!open) continue;
            Ui.rrect(g, x + 8, y + HEAD_H, cw - 16, 1, 0, 0x1FFFFFFF);
            for (int j = 0; j < mods.size(); j++) {
                Module m = mods.get(j);
                int rx = x + 4, ry = rowY(j), rw = cw - 8;
                boolean hover = !covered && in(mx, my, rx, ry, rw, ITEM_H);
                if (m.isEnabled()) {
                    Ui.rrect(g, rx, ry, rw, ITEM_H, 6, hover ? 0x40FF5D6C : 0x2EFF5D6C);
                } else if (hover) {
                    Ui.rrect(g, rx, ry, rw, ITEM_H, 6, Ui.ROW_HOVER);
                }
                Ui.rrect(g, rx + 8, ry + 7, 4, 4, 2, m.isEnabled() ? Ui.ACCENT : 0x55FFFFFF);
                Ui.text(g, m.name, rx + 18, ry + 4, m.isEnabled() ? Ui.TEXT : 0xFFC9C9D2);

                int nameW = Ui.width(m.name);
                if (hasSettings(m) && nameW + 40 <= rw) {
                    Ui.text(g, "...", rx + 22 + nameW, ry + 3, Ui.DIM);
                }
                if (m.key >= 0) {
                    String k = KeyNames.of(m.key);
                    if (nameW + Ui.width(k) + 44 <= rw) {
                        Ui.right(g, k, rx + rw - 8, ry + 4, Ui.DIM);
                    }
                }
            }
        }

        if (settings == 1) drawKillAura(g);
        else if (settings == 2) drawHud(g);
        else if (settings == 3 && cur != null) drawGeneric(g);

        if (binding != null) {
            int cx = vw() / 2, cy = vh() / 2;
            Ui.window(g, cx - 120, cy - 42, 240, 84, "Bind: " + binding.name);
            Ui.centered(g, "Press a key", cx, cy - 14, Ui.ACCENT);
            Ui.centered(g, "Current: " + KeyNames.of(binding.key), cx, cy + 2, Ui.TEXT);
            Ui.centered(g, "Backspace - clear    Esc - cancel", cx, cy + 22, Ui.DIM);
        }
    }

    private void drawKillAura(GuiGraphicsExtractor g) {
        KillAura ka = ModuleManager.KILL_AURA;
        int px = pLeft(), py = pTop(), sx = sx(), sw = sw();
        Ui.window(g, px, py, PW, PH, "KillAura");

        Ui.button(g, sx, modeY(), sw, 18,
            "Mode: " + (ka.mode == KillAura.Mode.NORMAL ? "NORMAL" : "FOV"), true);

        Ui.text(g, "Range", sx, py + 54, Ui.TEXT);
        Ui.right(g, ka.range + " blocks", sx + sw, py + 54, Ui.DIM);
        Ui.slider(g, sx, rangeSliderY(), sw, (ka.range - 1.0) / 6.0, true);

        boolean fovMode = ka.mode == KillAura.Mode.FOV;
        Ui.text(g, "FOV angle", sx, py + 84, fovMode ? Ui.TEXT : Ui.DIM);
        Ui.right(g, (int) ka.fov + " deg", sx + sw, py + 84, Ui.DIM);
        Ui.slider(g, sx, fovSliderY(), sw, (ka.fov - 10.0) / 350.0, fovMode);

        Ui.text(g, "Show FOV", sx, showY() + 3, Ui.TEXT);
        Ui.toggle(g, sx + sw - 22, showY() + 1, ka.showFov);
    }

    private void drawHud(GuiGraphicsExtractor g) {
        ensureChips();
        Hud hud = ModuleManager.HUD;
        int px = hLeft(), py = hTop();
        Ui.window(g, px, py, HW, hudH, "HUD");

        for (int i = 0; i < Hud.LABELS.length; i++) {
            int bx = px + chipX[i], by = py + chipY[i], bw = chipW[i];
            Ui.rrect(g, bx, by, bw, 18, 9, hud.is(i) ? 0x55FF5D6C : Ui.ROW);
            Ui.centered(g, Hud.LABELS[i], bx + bw / 2, by + 4, hud.is(i) ? Ui.TEXT : Ui.DIM);
        }
        Ui.button(g, px + PAD, py + editY, HW - 2 * PAD, 18, "Edit positions and size", false);

        NumSetting sz = hud.scale;
        Ui.text(g, "Size", px + PAD, py + sizeY, Ui.TEXT);
        Ui.right(g, String.format("%.2fx", sz.value), px + HW - PAD, py + sizeY, Ui.DIM);
        Ui.slider(g, px + PAD, py + sizeY + 16, HW - 2 * PAD, (sz.value - sz.min) / (sz.max - sz.min), true);
    }

    private void updateHudScale(double mx) {
        NumSetting sz = ModuleManager.HUD.scale;
        double f = Math.max(0.0, Math.min(1.0, (mx - (hLeft() + PAD)) / (HW - 2 * PAD)));
        sz.set(sz.min + f * (sz.max - sz.min));
    }

    private void drawGeneric(GuiGraphicsExtractor g) {
        int px = gL(), py = gT(), sx = px + PAD, sw = GW - 2 * PAD;
        Ui.window(g, px, py, GW, gH(), cur.name);

        int y = py + 34;
        for (Setting s : cur.settings) {
            if (s instanceof BoolSetting b) {
                Ui.text(g, b.name, sx, y + 3, Ui.TEXT);
                Ui.toggle(g, sx + sw - 22, y + 1, b.value);
                y += 24;
            } else if (s instanceof NumSetting n) {
                Ui.text(g, n.name, sx, y, Ui.TEXT);
                Ui.right(g, n.text(), sx + sw, y, Ui.DIM);
                Ui.slider(g, sx, y + 16, sw, (n.value - n.min) / (n.max - n.min), true);
                y += 36;
            }
        }
    }

    // ---------------- Ввод ----------------

    private void updateSlider(double mx) {
        KillAura ka = ModuleManager.KILL_AURA;
        double f = Math.max(0.0, Math.min(1.0, (mx - sx()) / sw()));
        if (dragging == 1) {
            ka.range = Math.round((1.0 + f * 6.0) * 10.0) / 10.0;
        } else if (dragging == 2) {
            ka.fov = Math.round(10.0 + f * 350.0);
        }
    }

    private void updateNum(double mx) {
        if (dragNum == null) return;
        double f = Math.max(0.0, Math.min(1.0, (mx - (gL() + PAD)) / (GW - 2 * PAD)));
        dragNum.set(dragNum.min + f * (dragNum.max - dragNum.min));
    }

    private static boolean in(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private void killAuraClick(double mx, double my) {
        KillAura ka = ModuleManager.KILL_AURA;
        int sx = sx(), sw = sw();

        if (in(mx, my, sx, modeY(), sw, 18)) {
            ka.mode = ka.mode == KillAura.Mode.NORMAL ? KillAura.Mode.FOV : KillAura.Mode.NORMAL;
            ModuleManager.save();
        } else if (in(mx, my, sx - 5, rangeSliderY() - 3, sw + 10, 16)) {
            dragging = 1;
            updateSlider(mx);
        } else if (in(mx, my, sx - 5, fovSliderY() - 3, sw + 10, 16)) {
            dragging = 2;
            updateSlider(mx);
        } else if (in(mx, my, sx, showY(), sw, 16)) {
            ka.showFov = !ka.showFov;
            ModuleManager.save();
        }
    }

    private void hudClick(double mx, double my) {
        ensureChips();
        int px = hLeft(), py = hTop();
        if (in(mx, my, px + PAD, py + editY, HW - 2 * PAD, 18)) {
            ModuleManager.save();
            Minecraft.getInstance().gui.setScreen(new HudEditScreen());
            return;
        }
        if (in(mx, my, px + PAD - 5, py + sizeY + 13, HW - 2 * PAD + 10, 16)) {
            dragHud = true;
            updateHudScale(mx);
            return;
        }
        for (int i = 0; i < Hud.LABELS.length; i++) {
            if (in(mx, my, px + chipX[i], py + chipY[i], chipW[i], 18)) {
                ModuleManager.HUD.flip(i);
                ModuleManager.save();
                return;
            }
        }
    }

    private void genericClick(double mx, double my) {
        int px = gL(), py = gT(), sx = px + PAD, sw = GW - 2 * PAD;
        int y = py + 34;
        for (Setting s : cur.settings) {
            if (s instanceof BoolSetting b) {
                if (in(mx, my, sx, y, sw, 18)) {
                    b.value = !b.value;
                    ModuleManager.save();
                    return;
                }
                y += 24;
            } else if (s instanceof NumSetting n) {
                if (in(mx, my, sx - 5, y + 13, sw + 10, 16)) {
                    dragNum = n;
                    updateNum(mx);
                    return;
                }
                y += 36;
            }
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        Ui.setUserScale(K);
        try {
            return click(event.x() / K, event.y() / K, event.button(), event, doubleClick);
        } finally {
            Ui.setUserScale(1.0);
        }
    }

    private boolean click(double mx, double my, int btn, MouseButtonEvent event, boolean doubleClick) {
        if (binding != null) {
            if (btn == InputConstants.MOUSE_BUTTON_MIDDLE) binding = null;
            return true;
        }

        if (settings != 0) {
            boolean inside;
            if (settings == 1) inside = in(mx, my, pLeft(), pTop(), PW, PH);
            else if (settings == 2) inside = in(mx, my, hLeft(), hTop(), HW, hudH);
            else inside = cur != null && in(mx, my, gL(), gT(), GW, gH());

            if (inside) {
                if (btn == InputConstants.MOUSE_BUTTON_LEFT) {
                    if (settings == 1) killAuraClick(mx, my);
                    else if (settings == 2) hudClick(mx, my);
                    else genericClick(mx, my);
                }
            } else {
                settings = 0;
                ModuleManager.save();
            }
            return true;
        }

        int cw = colW();
        for (int c = 0; c < CATS.length; c++) {
            // Заголовок раздела: раскрыть или свернуть
            if (in(mx, my, catX(c), top(), cw, HEAD_H)) {
                ModuleManager.CAT_OPEN[c] = !ModuleManager.CAT_OPEN[c];
                ModuleManager.save();
                return true;
            }
            if (!ModuleManager.CAT_OPEN[c]) continue;

            List<Module> mods = ModuleManager.inCategory(CATS[c]);
            for (int j = 0; j < mods.size(); j++) {
                Module m = mods.get(j);
                if (in(mx, my, catX(c) + 4, rowY(j), cw - 8, ITEM_H)) {
                    if (btn == InputConstants.MOUSE_BUTTON_LEFT) {
                        m.toggle();
                    } else if (btn == InputConstants.MOUSE_BUTTON_MIDDLE) {
                        binding = m;
                    } else if (btn == InputConstants.MOUSE_BUTTON_RIGHT) {
                        if (m == ModuleManager.KILL_AURA) {
                            settings = 1;
                        } else if (m == ModuleManager.HUD) {
                            settings = 2;
                        } else if (!m.settings.isEmpty()) {
                            cur = m;
                            settings = 3;
                        }
                    }
                    return true;
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    // Без @Override: если сигнатура в 26.3 другая, сборка не сломается,
    // просто слайдер будет задаваться кликом, а не перетаскиванием.
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        double mx = event.x() / K;
        if (dragHud) {
            updateHudScale(mx);
            return true;
        }
        if (dragging != 0) {
            updateSlider(mx);
            return true;
        }
        if (dragNum != null) {
            updateNum(mx);
            return true;
        }
        return false;
    }

    public boolean mouseReleased(MouseButtonEvent event) {
        if (dragging != 0 || dragNum != null || dragHud) {
            dragging = 0;
            dragNum = null;
            dragHud = false;
            ModuleManager.save();
            return true;
        }
        return false;
    }

    public void removed() {
        ModuleManager.save();
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        if (binding != null) {
            if (key == InputConstants.KEY_ESCAPE) {
                binding = null;
            } else {
                boolean clear = key == InputConstants.KEY_BACKSPACE || key == InputConstants.KEY_DELETE;
                binding.key = clear ? -1 : key;
                ModuleManager.save();
                binding = null;
            }
            return true;
        }
        if (settings != 0 && key == InputConstants.KEY_ESCAPE) {
            settings = 0;
            ModuleManager.save();
            return true;
        }
        return super.keyPressed(event);
    }
}
