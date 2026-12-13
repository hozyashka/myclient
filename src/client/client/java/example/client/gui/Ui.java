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
 * и скруглённые фигуры. Всё рисуется в разрешении экрана, поэтому края и текст
 * гладкие. Координаты и размеры задаются в единицах интерфейса; дополнительно
 * действует пользовательский множитель (размер HUD).
 */
public final class Ui {
    private Ui() {}

    // ---- Палитра ----
    public static final int ACCENT = 0xFFFF5D6C;
    public static final int ACCENT_HOVER = 0xFFFF7A87;
    public static final int BG = 0xE60B0C10;
    public static final int ROW = 0x14FFFFFF;
    public static final int ROW_HOVER = 0x24FFFFFF;
    public static final int BORDER = 0x26FFFFFF;
    public static final int TRACK = 0x33FFFFFF;
    public static final int HUD_BG = 0xB8101018;
    public static final int GLASS = 0xB00C0D12;
    public static final int GLASS_EDGE = 0x2EFFFFFF;
    public static final int TEXT = 0xFFF2F2F8;
    public static final int DIM = 0xFF8E8EA8;
    public static final int GREEN = 0xFF4ADE80;
    public static final int YELLOW = 0xFFFACC15;
    public static final int RED = 0xFFF87171;

    /** Дополнительная подстройка текста по вертикали в единицах интерфейса. */
    public static final double DY = 0.0;

    private static final Style[] STYLES = new Style[97];

    /** Размер HUD: пока не 1.0, все размеры и координаты умножаются на него. */
    private static double userK = 1.0;

    public static void setUserScale(double k) { userK = Math.max(0.3, Math.min(4.0, k)); }

    // ---------------- Масштаб ----------------

    /** Масштаб интерфейса: сколько пикселей экрана в одной единице. */
    public static int scale() {
        Minecraft mc = Minecraft.getInstance();
        int gw = mc.getWindow().getGuiScaledWidth();
        if (gw <= 0) return 2;
        double s = (double) mc.getWindow().getScreenWidth() / gw;
        return Math.max(1, Math.min(6, (int) Math.round(s)));
    }

    /** Размер шрифта в пикселях экрана (шрифты ui6..ui96): 11 единиц с учётом масштабов. */
    private static int fontScale() {
        return Math.max(6, Math.min(96, (int) Math.round(11.0 * userK * scale())));
    }

    /** Единицы интерфейса -> пиксели экрана. */
    private static int d(double v) {
        return (int) Math.round(v * userK * scale());
    }

    private static Style style(int fs) {
        if (STYLES[fs] == null) {
            STYLES[fs] = Style.EMPTY.withFont(
                new FontDescription.Resource(Identifier.fromNamespaceAndPath("myclient", "ui" + fs)));
        }
        return STYLES[fs];
    }

    public static int alpha(int color, double f) {
        int a = (int) Math.round((color >>> 24) * Math.max(0.0, Math.min(1.0, f)));
        return (a << 24) | (color & 0xFFFFFF);
    }

    // ---------------- Текст ----------------

    public static Font font() { return Minecraft.getInstance().font; }

    public static int width(String s) {
        int fs = fontScale();
        Component c = Component.literal(s).withStyle(style(fs));
        return (int) Math.ceil(font().width(c) / (userK * scale()));
    }

    /** y - верх строки высотой 9 единиц; текст центрируется внутри неё. */
    public static void text(GuiGraphicsExtractor g, String s, int x, int y, int color) {
        int sc = scale();
        int fs = fontScale();
        Component c = Component.literal(s).withStyle(style(fs));
        // Игра ставит базовую линию шрифта на 7 пикселей ниже верха строки. При размере
        // шрифта 11*fs базовая линия должна быть на 8,5*fs ниже верха, отсюда поправка.
        int py = d(y + DY) + (int) Math.round(8.5 * fs / 11.0 - 7.0);
        var m = g.pose();
        m.pushMatrix();
        m.scale(1f / sc, 1f / sc);
        g.text(font(), c, d(x), py, color, false);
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
        int x0 = d(x), y0 = d(y), x1 = d(x + w), y1 = d(y + h);
        if (x1 <= x0 || y1 <= y0) return;
        int s = scale();
        var m = g.pose();
        m.pushMatrix();
        m.scale(1f / s, 1f / s);
        rrectRaw(g, x0, y0, x1 - x0, y1 - y0, d(r), color);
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
        double f = userK * s;
        var m = g.pose();
        m.pushMatrix();
        m.scale(1f / s, 1f / s);
        double big = r * f, small = Math.max(0.0, (r - t) * f), x0 = cx * f, y0 = cy * f;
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
        double f = userK * s;
        var m = g.pose();
        m.pushMatrix();
        m.scale(1f / s, 1f / s);
        double big = r * f, small = Math.max(0.0, (r - t) * f), x0 = cx * f, y0 = cy * f;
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

    /** Пиксельная иконка: строки из '#' (закрашено) и '.' (пусто); pu - размер "пикселя" в единицах. */
    public static void icon(GuiGraphicsExtractor g, String[] rows, int x, int y, double pu, int color) {
        int s = scale();
        var m = g.pose();
        m.pushMatrix();
        m.scale(1f / s, 1f / s);
        for (int r = 0; r < rows.length; r++) {
            String row = rows[r];
            int c = 0;
            while (c < row.length()) {
                if (row.charAt(c) != '#') {
                    c++;
                    continue;
                }
                int c2 = c;
                while (c2 < row.length() && row.charAt(c2) == '#') c2++;
                int x0 = d(x + c * pu), x1 = d(x + c2 * pu);
                int y0 = d(y + r * pu), y1 = d(y + (r + 1) * pu);
                if (x1 > x0 && y1 > y0) g.fill(x0, y0, x1, y1, color);
                c = c2;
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
        rrect(g, x, y, w, h, 5, active ? 0x55FF5D6C : ROW);
        centered(g, label, x + w / 2, y + (h - 9) / 2, TEXT);
    }

    /** Переключатель 22x12. */
    public static void toggle(GuiGraphicsExtractor g, int x, int y, boolean on) {
        rrect(g, x, y, 22, 12, 6, on ? ACCENT : 0x40FFFFFF);
        rrect(g, on ? x + 11 : x + 1, y + 1, 10, 10, 5, 0xFFFFFFFF);
    }

    /** Слайдер: тонкая дорожка, заполнение и круглый ползунок. Высота 10. */
    public static void slider(GuiGraphicsExtractor g, int x, int y, int w, double f, boolean active) {
        f = Math.max(0.0, Math.min(1.0, f));
        int kx = x + (int) (w * f);
        rrect(g, x, y + 4, w, 2, 1, TRACK);
        if (kx > x) rrect(g, x, y + 4, kx - x, 2, 1, active ? ACCENT : 0x66FFFFFF);
        rrect(g, kx - 4, y + 1, 8, 8, 4, active ? 0xFFFFFFFF : 0xFF8A8A9C);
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
