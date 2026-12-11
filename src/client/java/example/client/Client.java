package example.client;

import com.mojang.blaze3d.platform.InputConstants;
import example.client.gui.ClickGuiScreen;
import example.client.module.Module;
import example.client.module.ModuleManager;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

import java.util.HashMap;
import java.util.Map;

public class Client implements ClientModInitializer {
    /** Клавиша открытия меню: Right Shift (код GLFW 344). */
    private static final int GUI_KEY = 344;

    private final Map<Object, Boolean> wasDown = new HashMap<>();

    private boolean pressedNow(Minecraft mc, Object id, int key) {
        if (key < 0) return false;
        boolean down = InputConstants.isKeyDown(mc.getWindow(), key);
        boolean was = wasDown.getOrDefault(id, false);
        wasDown.put(id, down);
        return down && !was;
    }

    @Override
    public void onInitializeClient() {
        ModuleManager.load();

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            boolean inGame = mc.gui.screen() == null && mc.player != null;

            boolean guiPressed = pressedNow(mc, "gui", GUI_KEY);
            if (inGame && guiPressed) mc.gui.setScreen(new ClickGuiScreen());

            for (Module m : ModuleManager.ALL) {
                boolean pressed = pressedNow(mc, m, m.key);
                if (inGame && pressed) m.toggle();
                if (mc.player != null && m.isEnabled()) m.onTick(mc);
            }
        });

        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("myclient", "modules"), (graphics, tickCounter) -> {
            Minecraft mc = Minecraft.getInstance();
            int y = 4;
            for (Module m : ModuleManager.ALL) {
                if (!m.isEnabled()) continue;
                graphics.text(mc.font, m.name, 4, y, 0xFF55FF55, true);
                y += 10;
            }
        });
    }
}
