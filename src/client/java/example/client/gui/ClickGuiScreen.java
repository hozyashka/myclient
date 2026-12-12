package example.client.gui;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import example.client.module.Hud;
import example.client.module.KillAura;
import example.client.module.Module;
import example.client.module.ModuleManager;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * ЛКМ по модулю - включить/выключить.
 * СКМ (колёсико) - окно назначения бинда.
 * ПКМ по KillAura или HUD - окно настроек.
 */
public class ClickGuiScreen extends Screen {
    private static final int W = 230, ROW = 16;

    // Окно настроек KillAura
    private static final int PW = 210, PH = 122, PAD = 12;
    // Окно настроек HUD
    private static final int HW = 270;

    private Module binding;
    /** 0 - закрыто, 1 - KillAura, 2 - HUD. */
    private int settings;
    /** 0 - нет, 1 - слайдер дальности, 2 - слайдер FOV. */
    private int dragging;

    // Раскладка "таблеток" HUD (считается один раз, когда доступен шрифт)
    private int[] chipX, chipY, chipW;
    private int hudH;
    private int editY;

    public ClickGuiScreen() { super(Component.literal("MyClient")); }

    @Override
    public boolean isPauseScreen() { return false; }

    private int left() { return (this.width - W) / 2; }
    private int top() { return (this.height - ModuleManager.ALL.size() * ROW) / 2; }

    private int pLeft() { return (this.width - PW) / 2; }
    private int pTop() { return (this.height - PH) / 2; }
    private int sx() { return pLeft() + PAD; }
    private int sw() { return PW - 2 * PAD; }

    private int modeY() { return pTop() + 22; }
    private int rangeSliderY() { return pTop() + 56; }
    private int fovSliderY() { return pTop() + 84; }
    private int showY() { return pTop() + 100; }

    private int hLeft() { return (this.width - HW) / 2; }
    private int hTop() { ensureChips(); return (this.height - hudH) / 2; }

    private void ensureChips() {
        if (chipX != null) return;
        int n = Hud.LABELS.length;
        chipX = new int[n];
        chipY = new int[n];
        chipW = new int[n];
        int x = PAD, y = 26, maxX = HW - PAD;
        for (int i = 0; i < n; i++) {
            int cw = this.font.width(Hud.LABELS[i]) + 14;
            if (x + cw > maxX && x > PAD) { x = PAD; y += 18; }
            chipX[i] = x;
            chipY[i] = y;
            chipW[i] = cw;
            x += cw + 4;
        }
        editY = y + 14 + 8;
        hudH = editY + 14 + 10;
    }

    private static String keyName(int key) {
        return KeyNames.of(key);
    }

    // ---------------- Отрисовка ----------------

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        super.extractRenderState(g, mx, my, delta);

        int x = left(), y0 = top();
        g.fill(x - 6, y0 - 22, x + W + 6, y0 + ModuleManager.ALL.size() * ROW + 6, 0xAA000000);
        g.centeredText(this.font, "MyClient  LMB on/off | MMB bind | RMB settings",
            this.width / 2, y0 - 14, 0xFFFFFFFF);

        boolean covered = binding != null || settings != 0;
        int y = y0;
        for (Module m : ModuleManager.ALL) {
            boolean hover = !covered && mx >= x && mx <= x + W && my >= y && my < y + ROW;
            int bg = m.isEnabled() ? 0xFF2E7D32 : 0xFF3A3A3A;
            if (hover) bg |= 0x00202020;
            g.fill(x, y, x + W, y + ROW - 2, bg);
            g.text(this.font, m.name, x + 4, y + 3, 0xFFFFFFFF, true);
            String k = keyName(m.key);
            g.text(this.font, k, x + W - 4 - this.font.width(k), y + 3, 0xFFFFFFAA, true);
            y += ROW;
        }

        if (settings == 1) drawKillAura(g);
        else if (settings == 2) drawHud(g);

        if (binding != null) {
            int cx = this.width / 2, cy = this.height / 2;
            g.fill(cx - 110, cy - 34, cx + 110, cy + 34, 0xFF111111);
            g.outline(cx - 110, cy - 34, 220, 68, 0xFFFFFFFF);
            g.centeredText(this.font, "Bind: " + binding.name, cx, cy - 26, 0xFFFFFFFF);
            g.centeredText(this.font, "Press a key", cx, cy - 12, 0xFFFFFFAA);
            g.centeredText(this.font, "Current: " + keyName(binding.key), cx, cy + 2, 0xFFFFFFFF);
            g.centeredText(this.font, "Backspace - clear, Esc - cancel", cx, cy + 18, 0xFFAAAAAA);
        }
    }

    private void drawKillAura(GuiGraphicsExtractor g) {
        KillAura ka = ModuleManager.KILL_AURA;
        int px = pLeft(), py = pTop(), sx = sx(), sw = sw();

        g.fill(px, py, px + PW, py + PH, 0xFF111111);
        g.outline(px, py, PW, PH, 0xFFFFFFFF);
        g.centeredText(this.font, "KillAura - settings", this.width / 2, py + 8, 0xFFFFFFFF);

        button(g, sx, modeY(), sw, 14,
            "Mode: " + (ka.mode == KillAura.Mode.NORMAL ? "NORMAL" : "FOV"), true);

        g.text(this.font, "Range: " + ka.range + " blocks", sx, py + 44, 0xFFFFFFFF, true);
        slider(g, sx, rangeSliderY(), sw, (ka.range - 1.0) / 6.0, true);

        boolean fovMode = ka.mode == KillAura.Mode.FOV;
        g.text(this.font, "FOV angle: " + (int) ka.fov + " deg", sx, py + 72,
            fovMode ? 0xFFFFFFFF : 0xFF888888, true);
        slider(g, sx, fovSliderY(), sw, (ka.fov - 10.0) / 350.0, fovMode);

        button(g, sx, showY(), sw, 14, "Show FOV: " + (ka.showFov ? "ON" : "OFF"), ka.showFov);
    }

    /** Окно HUD: "таблетки", фиолетовые = показывается. */
    private void drawHud(GuiGraphicsExtractor g) {
        ensureChips();
        Hud hud = ModuleManager.HUD;
        int px = hLeft(), py = hTop();

        g.fill(px, py, px + HW, py + hudH, 0xFF111111);
        g.outline(px, py, HW, hudH, 0xFFFFFFFF);
        g.centeredText(this.font, "HUD - what to show", this.width / 2, py + 8, 0xFFFFFFFF);

        for (int i = 0; i < Hud.LABELS.length; i++) {
            int bx = px + chipX[i], by = py + chipY[i], bw = chipW[i];
            int color = hud.is(i) ? 0xFF8B5CF6 : 0xFF3A3A3A;
            g.fill(bx + 1, by, bx + bw - 1, by + 14, color);
            g.fill(bx, by + 1, bx + bw, by + 13, color);
            g.centeredText(this.font, Hud.LABELS[i], bx + bw / 2, by + 3, 0xFFFFFFFF);
        }

        button(g, px + PAD, py + editY, HW - 2 * PAD, 14, "Edit positions (move panels)", true);
    }

    private void button(GuiGraphicsExtractor g, int x, int y, int w, int h, String text, boolean active) {
        g.fill(x, y, x + w, y + h, active ? 0xFF2E7D32 : 0xFF3A3A3A);
        g.centeredText(this.font, text, x + w / 2, y + 3, 0xFFFFFFFF);
    }

    private void slider(GuiGraphicsExtractor g, int x, int y, int w, double f, boolean active) {
        f = Math.max(0.0, Math.min(1.0, f));
        int kx = x + (int) (w * f);
        g.fill(x, y + 3, x + w, y + 5, 0xFF555555);
        g.fill(x, y + 3, kx, y + 5, active ? 0xFF2E7D32 : 0xFF444444);
        g.fill(kx - 2, y, kx + 2, y + 8, active ? 0xFFFFFFFF : 0xFF888888);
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

    private static boolean in(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private void killAuraClick(double mx, double my) {
        KillAura ka = ModuleManager.KILL_AURA;
        int sx = sx(), sw = sw();

        if (in(mx, my, sx, modeY(), sw, 14)) {
            ka.mode = ka.mode == KillAura.Mode.NORMAL ? KillAura.Mode.FOV : KillAura.Mode.NORMAL;
            ModuleManager.save();
        } else if (in(mx, my, sx - 3, rangeSliderY() - 3, sw + 6, 14)) {
            dragging = 1;
            updateSlider(mx);
        } else if (in(mx, my, sx - 3, fovSliderY() - 3, sw + 6, 14)) {
            dragging = 2;
            updateSlider(mx);
        } else if (in(mx, my, sx, showY(), sw, 14)) {
            ka.showFov = !ka.showFov;
            ModuleManager.save();
        }
    }

    private void hudClick(double mx, double my) {
        ensureChips();
        int px = hLeft(), py = hTop();
        if (in(mx, my, px + PAD, py + editY, HW - 2 * PAD, 14)) {
            ModuleManager.save();
            Minecraft.getInstance().gui.setScreen(new HudEditScreen());
            return;
        }
        for (int i = 0; i < Hud.LABELS.length; i++) {
            if (in(mx, my, px + chipX[i], py + chipY[i], chipW[i], 14)) {
                ModuleManager.HUD.flip(i);
                ModuleManager.save();
                return;
            }
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x(), my = event.y();
        int btn = event.button();

        if (binding != null) {
            if (btn == InputConstants.MOUSE_BUTTON_MIDDLE) binding = null;
            return true;
        }

        if (settings != 0) {
            boolean inside = settings == 1
                ? in(mx, my, pLeft(), pTop(), PW, PH)
                : in(mx, my, hLeft(), hTop(), HW, hudH);
            if (inside) {
                if (btn == InputConstants.MOUSE_BUTTON_LEFT) {
                    if (settings == 1) killAuraClick(mx, my);
                    else hudClick(mx, my);
                }
            } else {
                settings = 0;
                ModuleManager.save();
            }
            return true;
        }

        int x = left();
        int y = top();
        for (Module m : ModuleManager.ALL) {
            if (mx >= x && mx <= x + W && my >= y && my < y + ROW) {
                if (btn == InputConstants.MOUSE_BUTTON_LEFT) {
                    m.toggle();
                } else if (btn == InputConstants.MOUSE_BUTTON_MIDDLE) {
                    binding = m;
                } else if (btn == InputConstants.MOUSE_BUTTON_RIGHT) {
                    if (m == ModuleManager.KILL_AURA) settings = 1;
                    else if (m == ModuleManager.HUD) settings = 2;
                }
                return true;
            }
            y += ROW;
        }
        return super.mouseClicked(event, doubleClick);
    }

    // Без @Override: если сигнатура в 26.3 другая, сборка не сломается,
    // просто слайдер будет задаваться кликом, а не перетаскиванием.
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (dragging != 0) {
            updateSlider(event.x());
            return true;
        }
        return false;
    }

    public boolean mouseReleased(MouseButtonEvent event) {
        if (dragging != 0) {
            dragging = 0;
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
