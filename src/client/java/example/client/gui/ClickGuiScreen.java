package example.client.gui;

import com.mojang.blaze3d.platform.InputConstants;
import example.client.module.Module;
import example.client.module.ModuleManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/**
 * ЛКМ по модулю — включить/выключить.
 * СКМ (колёсико) по модулю — окно назначения бинда.
 */
public class ClickGuiScreen extends Screen {
    private static final int W = 170, ROW = 16, X = 20, Y = 30;

    private Module binding; // модуль, для которого открыто окно бинда

    public ClickGuiScreen() { super(Component.literal("MyClient")); }

    @Override
    public boolean isPauseScreen() { return false; }

    private static String keyName(int key) {
        if (key < 0) return "NONE";
        return InputConstants.Type.KEYSYM.getOrCreate(key).getDisplayName().getString();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        super.extractRenderState(g, mx, my, delta);

        g.fill(X - 4, Y - 18, X + W + 4, Y + ModuleManager.ALL.size() * ROW + 4, 0xAA000000);
        g.text(this.font, "MyClient  (ЛКМ - вкл/выкл, СКМ - бинд)", X, Y - 12, 0xFFFFFFFF, true);

        int y = Y;
        for (Module m : ModuleManager.ALL) {
            boolean hover = binding == null && mx >= X && mx <= X + W && my >= y && my < y + ROW;
            int bg = m.isEnabled() ? 0xFF2E7D32 : 0xFF3A3A3A;
            if (hover) bg |= 0x00202020;
            g.fill(X, y, X + W, y + ROW - 2, bg);
            g.text(this.font, m.name, X + 4, y + 3, 0xFFFFFFFF, true);
            String k = "[" + keyName(m.key) + "]";
            g.text(this.font, k, X + W - 4 - this.font.width(k), y + 3, 0xFFFFFFAA, true);
            y += ROW;
        }

        if (binding != null) {
            int cx = this.width / 2, cy = this.height / 2;
            g.fill(cx - 110, cy - 34, cx + 110, cy + 34, 0xFF111111);
            g.outline(cx - 110, cy - 34, 220, 68, 0xFFFFFFFF);
            g.centeredText(this.font, "Бинд: " + binding.name, cx, cy - 26, 0xFFFFFFFF);
            g.centeredText(this.font, "Нажмите клавишу", cx, cy - 12, 0xFFFFFFAA);
            g.centeredText(this.font, "Текущий: " + keyName(binding.key), cx, cy + 2, 0xFFFFFFFF);
            g.centeredText(this.font, "Backspace - сбросить, Esc - отмена", cx, cy + 18, 0xFFAAAAAA);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (binding != null) {
            if (event.button() == GLFW.GLFW_MOUSE_BUTTON_MIDDLE) binding = null; // СКМ закрывает окно
            return true;
        }
        double mx = event.x(), my = event.y();
        int y = Y;
        for (Module m : ModuleManager.ALL) {
            if (mx >= X && mx <= X + W && my >= y && my < y + ROW) {
                if (event.button() == GLFW.GLFW_MOUSE_BUTTON_LEFT) m.toggle();
                else if (event.button() == GLFW.GLFW_MOUSE_BUTTON_MIDDLE) binding = m;
                return true;
            }
            y += ROW;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (binding != null) {
            int key = event.key();
            if (key == GLFW.GLFW_KEY_ESCAPE) {
                binding = null;
            } else {
                binding.key = (key == GLFW.GLFW_KEY_BACKSPACE || key == GLFW.GLFW_KEY_DELETE) ? -1 : key;
                ModuleManager.save();
                binding = null;
            }
            return true;
        }
        return super.keyPressed(event);
    }
}
