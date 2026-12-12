package example.client.module;

import net.minecraft.client.Minecraft;

/** Сам нажимает «Возродиться» на экране смерти. */
public class AutoRespawn extends Module {
    public AutoRespawn() { super("AutoRespawn"); }

    @Override
    public boolean tickInScreens() { return true; }

    @Override
    public void onTick(Minecraft mc) {
        if (mc.player != null && mc.player.isDeadOrDying()) {
            mc.player.respawn();
        }
    }
}
