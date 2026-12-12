package example.client.module;

import java.util.Arrays;

/** HUD: набор информационных панелей. Что показывать и где - настраивается пользователем. */
public class Hud extends Module {
    public static final int EFFECTS = 0, KEYS = 1, TARGET = 2, BINDS = 3, ISLAND = 4,
        WORLD = 5, PLAYER = 6, ARMOR = 7, TOTEMS = 8, PERSONAL = 9;

    public static final String[] LABELS = {
        "Эффекты", "Клавиши", "Цель", "Бинды", "Динамический остров",
        "Мир", "Игрок", "Броня", "Счетчик тотемов", "Персонал"
    };
    /** Ключи для сохранения в конфиге. */
    public static final String[] IDS = {
        "effects", "keys", "target", "binds", "island",
        "world", "player", "armor", "totems", "personal"
    };
    public static final int COUNT = LABELS.length;

    private final boolean[] on = new boolean[COUNT];
    /** Смещение каждой панели от её стандартного места (перетаскивается мышью при открытом чате). */
    public final int[] offX = new int[COUNT];
    public final int[] offY = new int[COUNT];

    public Hud() {
        super("HUD");
        Arrays.fill(on, true);
    }

    public boolean is(int i) { return on[i]; }
    public void set(int i, boolean v) { on[i] = v; }
    public void flip(int i) { on[i] = !on[i]; }
}
