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
 * и скруглённые фигуры. Всё рисуется в разрешении экрана (а не в крупных
 * "пикселях" интерфейса), поэтому края и текст получаются гладкими.
 * Координаты и размеры везде задаются в единицах интерфейса.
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

    /** Подстройка шрифта по вертикали в единицах интерфейса (если текст стоит выше или ниже). */
    public static final int DY = 0;

    private static final Style[] STYLES = new Style[7];

    /** Масштаб интерфейса: сколько пикселей экрана в одной единице. */
    public static int scale() {
        Minecraft mc = Minecraft.getInstance();
        int gw = mc.getWindow().getGuiScaledWidth();
        if (gw <= 0) return 2;
        double s = (double) mc.getWindow().getScreenWidth() / gw;
        return Math.max(1, Math.min(6, (int) Math.round(s)));
    }

    private static Style style(int s) {
        if (STYLES[s] == null) {
            STYLES[s] = Style.EMPTY.withFont(
                new FontDescription.Resource(Identifier.fromNamespaceAndPath("myclient", "ui" + s)));
        }
        return STYLES[s];
    }

    public static int alpha(int color, double f) {
        int a = (int) Math.round((color >>> 24) * Math.max(0.0, Math.min(1.0, f)));
        return (a << 24) | (color & 0xFFFFFF);
    }

    // ---------------- Текст ----------------

    public static Font font() { return Minecraft.getInstance().font; }

    public static int width(String s) {
        int sc = scale();
        Component c = Component.literal(s).withStyle(style(sc));
        return (int) Math.ceil(font().width(c) / (double) sc);
    }

    public static void text(GuiGraphicsExtractor g, String s, int x, int y, int color) {
        int sc = scale();
        Component c = Component.literal(s).withStyle(style(sc));
        var m = g.pose();
        m.pushMatrix();
        m.scale(1f / sc, 1f / sc);
        g.text(font(), c, x * sc, (y + DY) * sc, color, false);
        m.popMatrix();
    }

    public static void centered(GuiGraphicsExtractor g, String s, int cx, int y, int color) {
        text(g, s, cx - width(s) / 2, y, color);
    }

    public static void right(GuiGraphicsExtractor g, String s, int rx, int y, int color) {
        text(g, s, rx - width(s), y, color);
    }

    // ---------------- Фигуры ----------------

    /** Скруглённый прямоугольник: рисуется в пикселях экрана со сглаженными краями. */
    public static void rrect(GuiGraphicsExtractor g, int x, int y, int w, int h, int r, int color) {
        if (w <= 0 || h <= 0) return;
        int s = scale();
        var m = g.pose();
        m.pushMatrix();
        m.scale(1f / s, 1f / s);
        rrectRaw(g, x * s, y * s, w * s, h * s, r * s, color);
        m.popMatrix();
    }

    private static void rrectRaw(GuiGraphicsExtractor g, int x, int y, int w, int h, int r, int color) {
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

    /** Кольцо радиуса r и толщины t (единицы интерфейса) с центром в (cx, cy). */
    public static void ring(GuiGraphicsExtractor g, double cx, double cy, double r, double t, int color) {
        int s = scale();
        var m = g.pose();
        m.pushMatrix();
        m.scale(1f / s, 1f / s);
        double big = r * s, small = Math.max(0.0, (r - t) * s), x0 = cx * s, y0 = cy * s;
        int top = (int) Math.floor(y0 - big), bottom = (int) Math.ceil(y0 + big);
        for (int py = top; py <= bottom; py++) {
            double dy = py + 0.5 - y0;
            double ho = big * big - dy * dy;
            if (ho <= 0) continue;
            double wo = Math.sqrt(ho);
            double hi = small * small - dy * dy;
            int ox0 = (int) Math.round(x0 - wo), ox1 = (int) Math.round(x0 + wo);
            if (hi <= 0) {
                if (ox0 < ox1) g.fill(ox0, py, ox1, py + 1, color);
            } else {
                double wi = Math.sqrt(hi);
                int ix0 = (int) Math.round(x0 - wi), ix1 = (int) Math.round(x0 + wi);
                if (ox0 < ix0) g.fill(ox0, py, ix0, py + 1, color);
                if (ix1 < ox1) g.fill(ix1, py, ox1, py + 1, color);
            }
        }
        m.popMatrix();
    }

    /** Дуга-кольцо: заполненная доля frac (0..1) по часовой стрелке от верха. */
    public static void arc(GuiGraphicsExtractor g, double cx, double cy, double r, double t, double frac, int color) {
        if (frac <= 0.0) return;
        if (frac >= 0.999) {
            ring(g, cx, cy, r, t, color);
            return;
        }
        int s = scale();
        var m = g.pose();
        m.pushMatrix();
        m.scale(1f / s, 1f / s);
        double big = r * s, small = Math.max(0.0, (r - t) * s), x0 = cx * s, y0 = cy * s;
        double limit = frac * 2.0 * Math.PI;
        int top = (int) Math.floor(y0 - big), bottom = (int) Math.ceil(y0 + big);
        int left = (int) Math.floor(x0 - big), rightEdge = (int) Math.ceil(x0 + big);
        for (int py = top; py <= bottom; py++) {
            double dy = py + 0.5 - y0;
            for (int px = left; px <= rightEdge; px++) {
                double dx = px + 0.5 - x0;
                double d2 = dx * dx + dy * dy;
                if (d2 > big * big || d2 < small * small) continue;
                double ang = Math.atan2(dx, -dy);
                if (ang < 0) ang += 2.0 * Math.PI;
                if (ang <= limit) g.fill(px, py, px + 1, py + 1, color);
            }
        }
        m.popMatrix();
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
        int s = scale();
        var m = g.pose();
        m.pushMatrix();
        m.scale(1f / s, 1f / s);
        int x = cx * s, y = cy * s, n = 4 * s;
        if (open) {
            for (int i = 0; i < n; i++) g.fill(x - n + 1 + i, y - s + i, x + n - i, y - s + i + 1, color);
        } else {
            for (int i = 0; i < n; i++) g.fill(x - s + i, y - n + 1 + i, x - s + i + 1, y + n - i, color);
        }
        m.popMatrix();
    }
}
