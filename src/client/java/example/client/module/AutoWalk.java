package example.client.module;

import net.minecraft.client.Minecraft;

/** Сам идёт вперёд, пока включён. */
public class AutoWalk extends Module {
    public AutoWalk() { super("AutoWalk"); }

    @Override
    public void onTick(Minecraft mc) {
        if (mc.player == null) return;
        mc.options.keyUp.setDown(true);
    }

    @Override
    protected void onDisable() {
        Minecraft.getInstance().options.keyUp.setDown(false);
    }
}
