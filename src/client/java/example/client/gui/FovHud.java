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
        double cx = w / 2.0, cy = h / 2.0;

        double vfov = Math.toRadians(mc.options.fov().get());
        double half = Math.toRadians(ka.fov / 2.0);
        double rd = half >= Math.PI / 2 - 0.01
            ? h
            : (h / 2.0) * Math.tan(half) / Math.tan(vfov / 2.0);
        double r = Math.max(4.0, Math.min(rd, h));

        Ui.ring(g, cx, cy, r, 1.5, 0xCC55FF55);

        if (r < h / 2.0) {
            Ui.centered(g, "FOV " + (int) ka.fov, (int) cx, (int) (cy + r + 4), Ui.TEXT);
        }
    }
}
