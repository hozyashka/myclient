package example.client.gui;

import com.mojang.blaze3d.platform.InputConstants;
import example.client.module.Hud;
import example.client.module.ModuleManager;
import example.client.module.NumSetting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * Редактор HUD. Сверху слева панель размера: ползунок, кнопки "-" и "+", Reset.
 * Клик по панели HUD берёт её, она следует за курсором, следующий клик кладёт
 * (можно и зажать кнопку и тащить). Esc - выйти. Всё сохраняется автоматически.
 */
public class HudEditScreen extends Screen {
    // Панель размера (координаты экрана)
    private static final int TX = 12, TY = 12, TW = 276, TH = 52;
    private static final int MINUS_X = 24, SL_X = 48, SL_W = 136, PLUS_X = 192, RESET_X = 218;

    private double pickX, pickY;
    private boolean moved;
    private boolean dragSize;

    public HudEditScreen() { super(Component.literal("HUD edit")); }

    @Override
    public boolean isPauseScreen() { return false; }

    private static boolean in(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private void setSize(double v) {
        ModuleManager.HUD.scale.set(v);
    }

    private void updateSize(double mx) {
        NumSetting sz = ModuleManager.HUD.scale;
        double f = Math.max(0.0, Math.min(1.0, (mx - SL_X) / SL_W));
        sz.set(sz.min + f * (sz.max - sz.min));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        // Без super: фон не затемняется и не размывается, панели хорошо видны
        if (HudRenderer.isDragging()) {
            HudRenderer.dragTo(mx, my, this.width, this.height);
            if (Math.abs(mx - pickX) + Math.abs(my - pickY) > 4) moved = true;
        }

        NumSetting sz = ModuleManager.HUD.scale;
        Ui.panel(g, TX, TY, TW, TH, 8, Ui.BG, Ui.BORDER);
        Ui.text(g, "HUD size", TX + 12, TY + 8, Ui.TEXT);
        Ui.right(g, String.format("%.2fx", sz.value), TX + TW - 12, TY + 8, Ui.DIM);
        Ui.button(g, MINUS_X, TY + 28, 18, 16, "-", false);
        Ui.slider(g, SL_X, TY + 31, SL_W, (sz.value - sz.min) / (sz.max - sz.min), true);
        Ui.button(g, PLUS_X, TY + 28, 18, 16, "+", false);
        Ui.button(g, RESET_X, TY + 28, 52, 16, "Reset", false);

        String hint = "Click a panel to pick it up, click again to drop (or hold and drag). Esc - done";
        int tw = Ui.width(hint) + 24;
        Ui.rrect(g, (this.width - tw) / 2, 70, tw, 20, 10, 0xCC0B0C10);
        Ui.centered(g, hint, this.width / 2, 75, Ui.TEXT);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x(), my = event.y();

        if (in(mx, my, TX, TY, TW, TH)) {
            if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return true;
            NumSetting sz = ModuleManager.HUD.scale;
            if (in(mx, my, MINUS_X, TY + 28, 18, 16)) {
                setSize(sz.value - 0.05);
                ModuleManager.save();
            } else if (in(mx, my, PLUS_X, TY + 28, 18, 16)) {
                setSize(sz.value + 0.05);
                ModuleManager.save();
            } else if (in(mx, my, RESET_X, TY + 28, 52, 16)) {
                Hud hud = ModuleManager.HUD;
                setSize(1.0);
                for (int i = 0; i < Hud.COUNT; i++) {
                    hud.offX[i] = 0;
                    hud.offY[i] = 0;
                }
                ModuleManager.save();
            } else if (in(mx, my, SL_X - 5, TY + 27, SL_W + 10, 18)) {
                dragSize = true;
                updateSize(mx);
            }
            return true;
        }

        if (HudRenderer.isDragging()) {
            HudRenderer.endDrag();
            return true;
        }
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT && HudRenderer.beginDrag(mx, my)) {
            pickX = mx;
            pickY = my;
            moved = false;
        }
        return true;
    }

    // Без @Override: если сигнатура в 26.3 другая, остаётся режим "клик - клик".
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (dragSize) {
            updateSize(event.x());
            return true;
        }
        return false;
    }

    public boolean mouseReleased(MouseButtonEvent event) {
        if (dragSize) {
            dragSize = false;
            ModuleManager.save();
            return true;
        }
        if (HudRenderer.isDragging() && moved) HudRenderer.endDrag();
        return true;
    }

    public void removed() {
        dragSize = false;
        HudRenderer.endDrag();
        ModuleManager.save();
    }
}
