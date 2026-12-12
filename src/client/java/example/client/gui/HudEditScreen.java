package example.client.gui;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * Редактор позиций HUD. Клик по панели берёт её, она следует за курсором,
 * следующий клик кладёт на место. Можно и зажать кнопку и тащить.
 * Esc - выйти. Позиции сохраняются автоматически.
 */
public class HudEditScreen extends Screen {
    private double pickX, pickY;
    private boolean moved;

    public HudEditScreen() { super(Component.literal("HUD edit")); }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        // Без super: фон не затемняется и не размывается, панели хорошо видны
        if (HudRenderer.isDragging()) {
            HudRenderer.dragTo(mx, my, this.width, this.height);
            if (Math.abs(mx - pickX) + Math.abs(my - pickY) > 4) moved = true;
        }
        String hint = "Click a panel to pick it up, click again to drop (or hold and drag). Esc - done";
        int tw = Ui.width(hint) + 24;
        Ui.rrect(g, (this.width - tw) / 2, 38, tw, 20, 10, 0xCC101018);
        Ui.centered(g, hint, this.width / 2, 43, Ui.TEXT);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (HudRenderer.isDragging()) {
            HudRenderer.endDrag();
            return true;
        }
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT
                && HudRenderer.beginDrag(event.x(), event.y())) {
            pickX = event.x();
            pickY = event.y();
            moved = false;
        }
        return true;
    }

    // Без @Override: если сигнатура в 26.3 другая, остаётся режим "клик - клик".
    public boolean mouseReleased(MouseButtonEvent event) {
        if (HudRenderer.isDragging() && moved) HudRenderer.endDrag();
        return true;
    }

    public void removed() {
        HudRenderer.endDrag();
    }
}
