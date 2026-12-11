package example.client.module;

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
    }

    protected void onDisable() {}

    public void onTick(Minecraft mc) {}
}
