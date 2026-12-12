package example.client.module;

import example.client.gui.HudRenderer;
import net.minecraft.client.Minecraft;

public abstract class Module {
    public final String name;
    /** Код клавиши, -1 = не назначена. Назначается пользователем в GUI. */
    public int key = -1;
    private boolean enabled;

    protected Module(String name) { this.name = name; }

    public boolean isEnabled() { return enabled; }

    public void toggle() {
        enabled = !enabled;
        if (!enabled) onDisable();
        HudRenderer.notify(name + (enabled ? " ON" : " OFF"));
    }

    protected void onDisable() {}

    public void onTick(Minecraft mc) {}
}
