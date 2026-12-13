package example.client.module;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class ModuleManager {
    // Бой
    public static final AutoSwap AUTO_SWAP = new AutoSwap();
    public static final KillAura KILL_AURA = new KillAura(AUTO_SWAP);
    public static final TriggerBot TRIGGER_BOT = new TriggerBot(AUTO_SWAP);
    // Рендер
    public static final Esp ESP = new Esp();
    public static final MobEsp MOB_ESP = new MobEsp();
    public static final ItemEsp ITEM_ESP = new ItemEsp();
    public static final NameTags NAME_TAGS = new NameTags();
    public static final Fullbright FULLBRIGHT = new Fullbright();
    public static final Zoom ZOOM = new Zoom();
    public static final Hud HUD = new Hud();
    // Движение
    public static final Sprint SPRINT = new Sprint();
    public static final AutoWalk AUTO_WALK = new AutoWalk();
    public static final Fly FLY = new Fly();
    public static final Speed SPEED = new Speed();
    public static final Glide GLIDE = new Glide();
    // Разное
    public static final AutoRespawn AUTO_RESPAWN = new AutoRespawn();
    public static final AutoTool AUTO_TOOL = new AutoTool();

    public static final List<Module> ALL = List.of(
        KILL_AURA, TRIGGER_BOT, AUTO_SWAP,
        SPRINT, AUTO_WALK, FLY, SPEED, GLIDE,
        ESP, MOB_ESP, ITEM_ESP, NAME_TAGS, FULLBRIGHT, ZOOM,
        AUTO_RESPAWN, AUTO_TOOL,
        HUD);

    /** Раскрыт ли раздел в меню (по порядку Category). */
    public static final boolean[] CAT_OPEN = {true, true, true, true, true};

    static {
        cat(Category.COMBAT, KILL_AURA, TRIGGER_BOT, AUTO_SWAP);
        cat(Category.MOVEMENT, SPRINT, AUTO_WALK, FLY, SPEED, GLIDE);
        cat(Category.VISUAL, ESP, MOB_ESP, ITEM_ESP, NAME_TAGS, FULLBRIGHT, ZOOM);
        cat(Category.PLAYER, AUTO_RESPAWN, AUTO_TOOL);
        cat(Category.CLIENT, HUD);
    }

    private static void cat(Category c, Module... modules) {
        for (Module m : modules) m.category = c;
    }

    /** Модули раздела в порядке списка. */
    public static List<Module> inCategory(Category c) {
        List<Module> out = new ArrayList<>();
        for (Module m : ALL) {
            if (m.category == c) out.add(m);
        }
        return out;
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("myclient.json");
    }

    public static void load() {
        try {
            if (!Files.exists(file())) return;
            JsonObject root = GSON.fromJson(Files.readString(file()), JsonObject.class);
            if (root == null) return;

            // Новый формат: "binds": {...}. Старый: бинды лежат прямо в корне.
            JsonObject binds = root.has("binds") && root.get("binds").isJsonObject()
                ? root.getAsJsonObject("binds") : root;
            for (Module m : ALL) {
                if (binds.has(m.name) && binds.get(m.name).isJsonPrimitive()) {
                    m.key = binds.get(m.name).getAsInt();
                }
            }

            if (root.has("killaura") && root.get("killaura").isJsonObject()) {
                JsonObject k = root.getAsJsonObject("killaura");
                KillAura ka = KILL_AURA;
                if (k.has("mode")) {
                    try { ka.mode = KillAura.Mode.valueOf(k.get("mode").getAsString()); }
                    catch (IllegalArgumentException ignored) {}
                }
                if (k.has("range")) ka.range = Math.max(1.0, Math.min(7.0, k.get("range").getAsDouble()));
                if (k.has("fov")) ka.fov = Math.max(10f, Math.min(360f, k.get("fov").getAsFloat()));
                if (k.has("showFov")) ka.showFov = k.get("showFov").getAsBoolean();
            }

            if (root.has("hud") && root.get("hud").isJsonObject()) {
                JsonObject h = root.getAsJsonObject("hud");
                for (int i = 0; i < Hud.COUNT; i++) {
                    if (h.has(Hud.IDS[i]) && h.get(Hud.IDS[i]).isJsonPrimitive()) {
                        HUD.set(i, h.get(Hud.IDS[i]).getAsBoolean());
                    }
                }
                if (h.has("offsets") && h.get("offsets").isJsonObject()) {
                    JsonObject off = h.getAsJsonObject("offsets");
                    for (int i = 0; i < Hud.COUNT; i++) {
                        if (off.has(Hud.IDS[i]) && off.get(Hud.IDS[i]).isJsonObject()) {
                            JsonObject o = off.getAsJsonObject(Hud.IDS[i]);
                            if (o.has("x")) HUD.offX[i] = o.get("x").getAsInt();
                            if (o.has("y")) HUD.offY[i] = o.get("y").getAsInt();
                        }
                    }
                }
            }

            if (root.has("categories") && root.get("categories").isJsonObject()) {
                JsonObject c = root.getAsJsonObject("categories");
                for (Category cat : Category.values()) {
                    if (c.has(cat.name()) && c.get(cat.name()).isJsonPrimitive()) {
                        CAT_OPEN[cat.ordinal()] = c.get(cat.name()).getAsBoolean();
                    }
                }
            }

            // Настройки остальных модулей
            if (root.has("settings") && root.get("settings").isJsonObject()) {
                JsonObject all = root.getAsJsonObject("settings");
                for (Module m : ALL) {
                    if (m.settings.isEmpty() || !all.has(m.name) || !all.get(m.name).isJsonObject()) continue;
                    JsonObject o = all.getAsJsonObject(m.name);
                    for (Setting s : m.settings) {
                        if (!o.has(s.name) || !o.get(s.name).isJsonPrimitive()) continue;
                        if (s instanceof BoolSetting b) b.value = o.get(s.name).getAsBoolean();
                        else if (s instanceof NumSetting n) n.set(o.get(s.name).getAsDouble());
                    }
                }
            }
        } catch (Exception ignored) {}
    }

    public static void save() {
        try {
            JsonObject root = new JsonObject();
            JsonObject binds = new JsonObject();
            for (Module m : ALL) binds.addProperty(m.name, m.key);
            root.add("binds", binds);

            KillAura ka = KILL_AURA;
            JsonObject k = new JsonObject();
            k.addProperty("mode", ka.mode.name());
            k.addProperty("range", ka.range);
            k.addProperty("fov", ka.fov);
            k.addProperty("showFov", ka.showFov);
            root.add("killaura", k);

            JsonObject h = new JsonObject();
            JsonObject off = new JsonObject();
            for (int i = 0; i < Hud.COUNT; i++) {
                h.addProperty(Hud.IDS[i], HUD.is(i));
                JsonObject o = new JsonObject();
                o.addProperty("x", HUD.offX[i]);
                o.addProperty("y", HUD.offY[i]);
                off.add(Hud.IDS[i], o);
            }
            h.add("offsets", off);
            root.add("hud", h);

            JsonObject all = new JsonObject();
            for (Module m : ALL) {
                if (m.settings.isEmpty()) continue;
                JsonObject o = new JsonObject();
                for (Setting s : m.settings) {
                    if (s instanceof BoolSetting b) o.addProperty(s.name, b.value);
                    else if (s instanceof NumSetting n) o.addProperty(s.name, n.value);
                }
                all.add(m.name, o);
            }
            root.add("settings", all);

            JsonObject cats = new JsonObject();
            for (Category cat : Category.values()) cats.addProperty(cat.name(), CAT_OPEN[cat.ordinal()]);
            root.add("categories", cats);

            Files.writeString(file(), GSON.toJson(root));
        } catch (IOException ignored) {}
    }
}
