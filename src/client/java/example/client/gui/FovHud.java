package example.client.gui;

import example.client.module.KillAura;
import example.client.module.ModuleManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * Мини-радар (вид сверху): зелёный сектор показывает зону FOV перед камерой,
 * красные точки - игроки вокруг. Радиус радара равен дальности битья.
 */
public final class FovHud {
    private static final int R = 44;
    private static final int CX = 64, CY = 120;

    private FovHud() {}

    public static void render(GuiGraphicsExtractor g, Minecraft mc) {
        KillAura ka = ModuleManager.KILL_AURA;
        if (!ka.isEnabled() || !ka.showFov || ka.mode != KillAura.Mode.FOV) return;
        if (mc.player == null || mc.level == null) return;

        double halfDeg = ka.fov / 2.0;
        double half = Math.toRadians(halfDeg);

        for (int dy = -R; dy <= R; dy++) {
            int w = (int) Math.floor(Math.sqrt((double) R * R - (double) dy * dy));
            // Фон-круг
            g.fill(CX - w, CY + dy, CX + w + 1, CY + dy + 1, 0x66000000);

            // Сектор: вперёд (вверх по экрану) от центра
            if (dy < 0) {
                int lim = halfDeg >= 90 ? w : (int) Math.min(w, -dy * Math.tan(half));
                span(g, -lim, lim, dy);
            } else if (dy == 0) {
                if (halfDeg >= 90) span(g, -w, w, 0);
            } else if (halfDeg > 90) {
                int t = (int) Math.ceil(dy * Math.tan(Math.PI - half));
                if (t <= 0) {
                    span(g, -w, w, dy);
                } else if (t <= w) {
                    span(g, -w, -t, dy);
                    span(g, t, w, dy);
                }
            }

            // Контур круга
            if (Math.abs(dy) >= R - 1) {
                g.fill(CX - w, CY + dy, CX + w + 1, CY + dy + 1, 0xAAFFFFFF);
            } else {
                g.fill(CX - w, CY + dy, CX - w + 1, CY + dy + 1, 0xAAFFFFFF);
                g.fill(CX + w, CY + dy, CX + w + 1, CY + dy + 1, 0xAAFFFFFF);
            }
        }

        // Игрок в центре
        g.fill(CX - 1, CY - 1, CX + 2, CY + 2, 0xFFFFFFFF);

        // Остальные игроки (направление вперёд = вверх)
        LocalPlayer me = mc.player;
        double yaw = Math.toRadians(me.getYRot());
        double fx = -Math.sin(yaw), fz = Math.cos(yaw);
        double rx = -Math.cos(yaw), rz = -Math.sin(yaw);
        double scale = R / ka.range;
        for (Player p : mc.level.players()) {
            if (p == me || !p.isAlive()) continue;
            double dx = p.getX() - me.getX();
            double dz = p.getZ() - me.getZ();
            double sx = (dx * rx + dz * rz) * scale;
            double sy = (dx * fx + dz * fz) * scale;
            if (sx * sx + sy * sy > (double) R * R) continue;
            int px = CX + (int) Math.round(sx);
            int py = CY - (int) Math.round(sy);
            g.fill(px - 1, py - 1, px + 2, py + 2, 0xFFFF4444);
        }

        g.text(mc.font, "FOV " + (int) ka.fov, CX - 18, CY - R - 12, 0xFFFFFFFF, true);
    }

    private static void span(GuiGraphicsExtractor g, int x0, int x1, int dy) {
        g.fill(CX + x0, CY + dy, CX + x1 + 1, CY + dy + 1, 0x8855FF55);
    }
}
