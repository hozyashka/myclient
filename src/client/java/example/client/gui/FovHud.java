package example.client.gui;

import example.client.module.KillAura;
import example.client.module.ModuleManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Круг FOV вокруг прицела. Радиус считается по перспективной проекции,
 * поэтому круг на экране точно соответствует конусу, в котором аура бьёт.
 */
public final class FovHud {
    private FovHud() {}

    public static void render(GuiGraphicsExtractor g, Minecraft mc) {
        KillAura ka = ModuleManager.KILL_AURA;
        if (!ka.isEnabled() || !ka.showFov || ka.mode != KillAura.Mode.FOV) return;
        if (mc.player == null) return;

        int h = mc.getWindow().getGuiScaledHeight();
        int w = mc.getWindow().getGuiScaledWidth();
        int cx = w / 2, cy = h / 2;

        double vfov = Math.toRadians(mc.options.fov().get());
        double half = Math.toRadians(ka.fov / 2.0);
        double rd = half >= Math.PI / 2 - 0.01
            ? h
            : (h / 2.0) * Math.tan(half) / Math.tan(vfov / 2.0);
        int r = (int) Math.max(4, Math.min(rd, h));

        int color = 0xCC55FF55;
        for (int dy = -r; dy <= r; dy++) {
            int wCur = (int) Math.round(Math.sqrt((double) r * r - (double) dy * dy));
            int wNext = dy + 1 > r ? 0
                : (int) Math.round(Math.sqrt((double) r * r - (double) (dy + 1) * (dy + 1)));
            int a = Math.min(wCur, wNext);
            int b = Math.max(wCur, wNext);
            g.fill(cx - b, cy + dy, cx - a + 1, cy + dy + 1, color);
            g.fill(cx + a, cy + dy, cx + b + 1, cy + dy + 1, color);
        }

        if (r < h / 2) {
            g.text(mc.font, "FOV " + (int) ka.fov, cx - 18, cy + r + 4, 0xFFFFFFFF, true);
        }
    }
}
