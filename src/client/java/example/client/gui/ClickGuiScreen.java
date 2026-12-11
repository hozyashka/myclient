package example.client.gui;

import com.mojang.blaze3d.platform.InputConstants;
import example.client.module.Module;
import example.client.module.ModuleManager;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * ЛКМ по модулю - включить/выключить.
 * СКМ (колёсико) по модулю - окно назначения бинда.
 */
public class ClickGuiScreen extends Screen {
    private static final int W = 170, ROW = 16;

    private Module binding;

    public ClickGuiScreen() { super(Component.literal("MyClient")); }

    @Override
    public boolean isPauseScreen() { return false; }

    private int left() { return (this.width - W) / 2; }
    private int top() { return (this.height - ModuleManager.ALL.size() * ROW) / 2; }

    private static String keyName(int key) {
        if (key < 0) return "NONE";
        return "KEY " + key;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        super.extractRenderState(g, mx, my, delta);

        int x = left(), y0 = top();
        g.fill(x - 6, y0 - 22, x + W + 6, y0 + ModuleManager.ALL.size() * ROW + 6, 0xAA000000);
        g.centeredText(this.font, "MyClient  (LMB - on/off, MMB - bind)",
            this.width / 2, y0 - 14, 0xFFFFFFFF);

        int y = y0;
        for (Module m : ModuleManager.ALL) {
            boolean hover = binding == null && mx >= x && mx <= x + W && my >= y && my < y + ROW;
            int bg = m.isEnabled() ? 0xFF2E7D32 : 0xFF3A3A3A;
            if (hover) bg |= 0x00202020;
            g.fill(x, y, x + W, y + ROW - 2, bg);
            g.text(this.font, m.name, x + 4, y + 3, 0xFFFFFFFF, true);
            String k = "[" + keyName(m.key) + "]";
            g.text(this.font, k, x + W - 4 - this.font.width(k), y + 3, 0xFFFFFFAA, true);
            y += ROW;
        }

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

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (binding != null) {
            if (event.button() == InputConstants.MOUSE_BUTTON_MIDDLE) binding = null;
            return true;
        }
        double mx = event.x(), my = event.y();
        int x = left();
        int y = top();
        for (Module m : ModuleManager.ALL) {
            if (mx >= x && mx <= x + W && my >= y && my < y + ROW) {
                if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) m.toggle();
                else if (event.button() == InputConstants.MOUSE_BUTTON_MIDDLE) binding = m;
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
        return super.keyPressed(event);
    }
}
