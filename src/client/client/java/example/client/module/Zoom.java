package example.client.module;

import net.minecraft.client.Minecraft;

/** Приближение: временно уменьшает угол обзора. */
public class Zoom extends Module {
    private final NumSetting zoomFov = num("Zoom FOV", 30, 30, 60, 1);
    private int saved = -1;

    public Zoom() { super("Zoom"); }

    @Override
    protected void onEnable() {
        Minecraft mc = Minecraft.getInstance();
        saved = mc.options.fov().get();
        mc.options.fov().set((int) zoomFov.value);
    }

    @Override
    public void onTick(Minecraft mc) {
        int want = (int) zoomFov.value;
        if (mc.options.fov().get() != want) mc.options.fov().set(want);
    }

    @Override
    protected void onDisable() {
        if (saved > 0) Minecraft.getInstance().options.fov().set(saved);
    }
}
