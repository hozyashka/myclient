package example.client.module;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class ModuleManager {
    public static final Esp ESP = new Esp();
    public static final NameTags NAME_TAGS = new NameTags();
    public static final AutoSwap AUTO_SWAP = new AutoSwap();
    public static final KillAura KILL_AURA = new KillAura(AUTO_SWAP);

    public static final List<Module> ALL = List.of(ESP, NAME_TAGS, KILL_AURA, AUTO_SWAP);

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("myclient.json");
    }

    public static void load() {
        try {
            if (!Files.exists(file())) return;
            Map<String, Integer> map = GSON.fromJson(Files.readString(file()),
                new TypeToken<Map<String, Integer>>() {}.getType());
            if (map == null) return;
            for (Module m : ALL) m.key = map.getOrDefault(m.name, -1);
        } catch (Exception ignored) {}
    }

    public static void save() {
        try {
            Map<String, Integer> map = new LinkedHashMap<>();
            for (Module m : ALL) map.put(m.name, m.key);
            Files.writeString(file(), GSON.toJson(map));
        } catch (IOException ignored) {}
    }
}
