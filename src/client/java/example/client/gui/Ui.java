package example.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;

/**
 * Единый стиль меню и HUD: палитра, современный шрифт (Inter из ресурсов мода)
 * и скруглённые фигуры.
 */
public final class Ui {
    private Ui() {}

    // ---- Палитра ----
    public static final int ACCENT = 0xFF7C6CF0;
    public static final int ACCENT_HOVER = 0xFF9488F5;
    public static final int BG = 0xFF121218;
    public static final int ROW = 0xFF1C1C26;
    public static final int ROW_HOVER = 0xFF282836;
    public static final int BORDER = 0xFF2E2E40;
    public static final int TRACK = 0xFF2A2A3A;
    public static final int HUD_BG = 0xB8101018;
    public static final int TEXT = 0xFFF2F2F8;
    public static final int DIM = 0xFF8E8EA8;
    public static final int GREEN = 0xFF4ADE80;
    public static final int YELLOW = 0xFFFACC15;
    public static final int RED = 0xFFF87171;

    /** Подстройка шрифта по вертикали в пикселях (если текст стоит выше или ниже). */
    public static final int DY = 0;

    private static final Style STYLE = Style.EMPTY.withFont(
        new FontDescription.Resource(Identifier.fromNamespaceAndPath("myclient", "ui")));

    // ---------------- Текст ----------------

    public static Font font() { return Minecraft.getInstance().font; }

    public static Component c(String s) { return Component.literal(s).withStyle(STYLE); }

    public static int width(String s) { return font().width(c(s)); }

    public static void text(GuiGraphicsExtractor g, String s, int x, int y, int color) {
        g.text(font(), c(s), x, y + DY, color, false);
    }

    public static void centered(GuiGraphicsExtractor g, String s, int cx, int y, int color) {
        text(g, s, cx - width(s) / 2, y, color);
    }

    public static void right(GuiGraphicsExtractor g, String s, int rx, int y, int color) {
        text(g, s, rx - width(s), y, color);
    }

    // ---------------- Фигуры ----------------

    /** Скруглённый прямоугольник со сглаженными краями. */
    public static void rrect(GuiGraphicsExtractor g, int x, int y, int w, int h, int r, int color) {
        if (w <= 0 || h <= 0) return;
        r = Math.max(0, Math.min(r, Math.min(w, h) / 2));
        if (r == 0) {
            g.fill(x, y, x + w, y + h, color);
            return;
        }
        int a = color >>> 24;
        int rgb = color & 0xFFFFFF;
        g.fill(x, y + r, x + w, y + h - r, color);
        for (int i = 0; i < r; i++) {
            double dy = r - i - 0.5;
            double cut = r - Math.sqrt((double) r * r - dy * dy);
            int fl = (int) Math.floor(cut);
            double cov = 1.0 - (cut - fl);
            int full = fl + 1;
            if (x + full < x + w - full) {
                g.fill(x + full, y + i, x + w - full, y + i + 1, color);
                g.fill(x + full, y + h - 1 - i, x + w - full, y + h - i, color);
            }
            if (cov > 0.05) {
                int ca = ((int) (a * cov) << 24) | rgb;
                g.fill(x + fl, y + i, x + fl + 1, y + i + 1, ca);
                g.fill(x + w - fl - 1, y + i, x + w - fl, y + i + 1, ca);
                g.fill(x + fl, y + h - 1 - i, x + fl + 1, y + h - i, ca);
                g.fill(x + w - fl - 1, y + h - 1 - i, x + w - fl, y + h - i, ca);
            }
        }
    }

    /** Панель с тонкой скруглённой рамкой. */
    public static void panel(GuiGraphicsExtractor g, int x, int y, int w, int h, int r, int fill, int border) {
        rrect(g, x, y, w, h, r, border);
        rrect(g, x + 1, y + 1, w - 2, h - 2, Math.max(0, r - 1), fill);
    }

    /** Окно настроек: панель и заголовок по центру. */
    public static void window(GuiGraphicsExtractor g, int x, int y, int w, int h, String title) {
        panel(g, x, y, w, h, 8, BG, BORDER);
        centered(g, title, x + w / 2, y + 10, TEXT);
    }

    public static void button(GuiGraphicsExtractor g, int x, int y, int w, int h, String label, boolean active) {
        rrect(g, x, y, w, h, 5, active ? ACCENT : ROW);
        centered(g, label, x + w / 2, y + (h - 9) / 2, TEXT);
    }

    /** Переключатель 22x12. */
    public static void toggle(GuiGraphicsExtractor g, int x, int y, boolean on) {
        rrect(g, x, y, 22, 12, 6, on ? ACCENT : 0xFF3A3A4A);
        rrect(g, on ? x + 11 : x + 1, y + 1, 10, 10, 5, 0xFFFFFFFF);
    }

    /** Слайдер: дорожка, заполнение и круглый ползунок. Высота 10. */
    public static void slider(GuiGraphicsExtractor g, int x, int y, int w, double f, boolean active) {
        f = Math.max(0.0, Math.min(1.0, f));
        int kx = x + (int) (w * f);
        rrect(g, x, y + 3, w, 4, 2, TRACK);
        if (kx > x) rrect(g, x, y + 3, kx - x, 4, 2, active ? ACCENT : 0xFF4A4A5C);
        rrect(g, kx - 5, y, 10, 10, 5, active ? 0xFFFFFFFF : 0xFF8A8A9C);
    }

    /** Маленькая стрелка-треугольник: вниз (раскрыто) или вправо (свёрнуто). */
    public static void arrow(GuiGraphicsExtractor g, int cx, int cy, boolean open, int color) {
        if (open) {
            for (int i = 0; i < 4; i++) g.fill(cx - 3 + i, cy - 1 + i, cx + 4 - i, cy + i, color);
        } else {
            for (int i = 0; i < 4; i++) g.fill(cx - 1 + i, cy - 3 + i, cx + i, cy + 4 - i, color);
        }
    }
}
