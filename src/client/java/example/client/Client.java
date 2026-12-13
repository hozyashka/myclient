package example.client;

import com.mojang.blaze3d.platform.InputConstants;
import example.client.gui.ClickGuiScreen;
import example.client.gui.HudEditScreen;
import example.client.gui.FovHud;
import example.client.gui.HudRenderer;
import example.client.gui.Ui;
import example.client.module.Module;
import example.client.module.ModuleManager;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

import java.util.HashMap;
import java.util.Map;

public class Client implements ClientModInitializer {
    private final Map<Object, Boolean> wasDown = new HashMap<>();
    private KeyMapping openGui;
    private KeyMapping hudEdit;

    private boolean pressedNow(Object id, int key) {
        if (key < 0) return false;
        boolean down = InputConstants.isKeyDown(key);
        boolean was = wasDown.getOrDefault(id, false);
        wasDown.put(id, down);
        return down && !was;
    }

    @Override
    public void onInitializeClient() {
        ModuleManager.load();

        KeyMapping.Category category = KeyMapping.Category.register(
            Identifier.fromNamespaceAndPath("myclient", "main"));
        openGui = KeyMappingHelper.registerKeyMapping(new KeyMapping(
            "key.myclient.gui", InputConstants.Type.KEYBOARD, InputConstants.KEY_RSHIFT, category));
        hudEdit = KeyMappingHelper.registerKeyMapping(new KeyMapping(
            "key.myclient.hudedit", InputConstants.Type.KEYBOARD, InputConstants.KEY_RCONTROL, category));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            boolean inGame = mc.gui.screen() == null && mc.player != null;

            while (openGui.consumeClick()) {
                if (inGame) mc.gui.setScreen(new ClickGuiScreen());
            }
            while (hudEdit.consumeClick()) {
                if (inGame) mc.gui.setScreen(new HudEditScreen());
            }

            for (Module m : ModuleManager.ALL) {
                boolean pressed = pressedNow(m, m.key);
                if (inGame && pressed) m.toggle();
                if (m.isEnabled() && mc.player != null && (inGame || m.tickInScreens())) m.onTick(mc);
            }
        });

        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("myclient", "modules"), (graphics, tickCounter) -> {
            Minecraft mc = Minecraft.getInstance();
            int y = 6;
            for (Module m : ModuleManager.ALL) {
                if (!m.isEnabled() || ModuleManager.HUD.isEnabled()) continue;
                int tw = Ui.width(m.name) + 14;
                Ui.rrect(graphics, 6, y, tw, 14, 5, Ui.HUD_BG);
                Ui.rrect(graphics, 6, y + 3, 2, 8, 1, Ui.ACCENT);
                Ui.text(graphics, m.name, 12, y + 2, Ui.TEXT);
                y += 16;
            }
            FovHud.render(graphics, mc);
            HudRenderer.render(graphics, mc);
        });
    }
}
