package example.client.module;

import java.util.Arrays;

/** HUD: набор информационных панелей. Что показывать, выбирается в настройках (ПКМ). */
public class Hud extends Module {
    public static final int EFFECTS = 0, KEYS = 1, TARGET = 2, ITEMS = 3, ISLAND = 4,
        WORLD = 5, PLAYER = 6, ARMOR = 7, TOTEMS = 8, PERSONAL = 9;

    public static final String[] LABELS = {
        "Эффекты", "Клавиши", "Цель", "Бинд предметов", "Динамический остров",
        "Мир", "Игрок", "Броня", "Счетчик тотемов", "Персонал"
    };
    /** Ключи для сохранения в конфиге. */
    public static final String[] IDS = {
        "effects", "keys", "target", "items", "island",
        "world", "player", "armor", "totems", "personal"
    };

    private final boolean[] on = new boolean[LABELS.length];

    public Hud() {
        super("HUD");
        Arrays.fill(on, true);
    }

    public boolean is(int i) { return on[i]; }
    public void set(int i, boolean v) { on[i] = v; }
    public void flip(int i) { on[i] = !on[i]; }
}
