package example.client.module;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public class ModuleManager {
    public static final Esp ESP = new Esp();
    public static final NameTags NAME_TAGS = new NameTags();
    public static final AutoSwap AUTO_SWAP = new AutoSwap();
    public static final KillAura KILL_AURA = new KillAura(AUTO_SWAP);
    public static final TriggerBot TRIGGER_BOT = new TriggerBot(AUTO_SWAP);
    public static final Hud HUD = new Hud();

    public static final List<Module> ALL =
        List.of(ESP, NAME_TAGS, KILL_AURA, TRIGGER_BOT, HUD, AUTO_SWAP);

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

            Files.writeString(file(), GSON.toJson(root));
        } catch (IOException ignored) {}
    }
}
