package example.client.module;

import example.client.gui.HudRenderer;
import net.minecraft.client.Minecraft;

import java.util.ArrayList;
import java.util.List;

public abstract class Module {
    public final String name;
    /** Код клавиши, -1 = не назначена. Назначается пользователем в GUI. */
    public int key = -1;
    /** Раздел меню (назначается в ModuleManager). */
    public Category category = Category.CLIENT;
    /** Настройки модуля (открываются по ПКМ в меню). */
    public final List<Setting> settings = new ArrayList<>();
    private boolean enabled;

    protected Module(String name) { this.name = name; }

    public boolean isEnabled() { return enabled; }

    public void toggle() {
        enabled = !enabled;
        if (enabled) onEnable();
        else onDisable();
        HudRenderer.notify(name + (enabled ? " ON" : " OFF"));
    }

    protected BoolSetting bool(String name, boolean def) {
        BoolSetting s = new BoolSetting(name, def);
        settings.add(s);
        return s;
    }

    protected NumSetting num(String name, double def, double min, double max, double step) {
        NumSetting s = new NumSetting(name, def, min, max, step);
        settings.add(s);
        return s;
    }

    protected void onEnable() {}

    protected void onDisable() {}

    /** Должен ли модуль работать, пока открыт экран (например, экран смерти). */
    public boolean tickInScreens() { return false; }

    public void onTick(Minecraft mc) {}
}
