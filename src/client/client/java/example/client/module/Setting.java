package example.client.module;

/** Базовый класс настройки модуля. */
public abstract class Setting {
    public final String name;

    protected Setting(String name) { this.name = name; }
}
